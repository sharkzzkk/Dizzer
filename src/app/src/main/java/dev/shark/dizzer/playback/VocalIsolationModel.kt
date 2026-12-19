package dev.shark.dizzer.playback

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Optional local model used by the vocal/instrumental separation effect.
 *
 * The model is not bundled in the APK. It is large and most listeners never
 * need it, so it is downloaded only after an explicit action in Settings, and
 * a partial download is kept so a retry resumes instead of starting over.
 *
 * The download runs in this object's own scope rather than the screen's: it is
 * minutes long, and leaving Settings must not cancel it.
 */
object VocalIsolationModel {

    sealed interface State {
        data object Missing : State
        data class Downloading(val progress: Int) : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    private const val MODEL_NAME = "demucs.onnx"

    /**
     * A Demucs ONNX export published by `jackjiangxinfa/demucs-onnx`
     * (Apache-2.0), the single-file kind: no sidecar weights to fetch.
     */
    private const val MODEL_URL =
        "https://huggingface.co/jackjiangxinfa/demucs-onnx/resolve/main/model.onnx"

    private val _state = MutableStateFlow<State>(State.Missing)
    val state: StateFlow<State> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var context: Context? = null

    fun attach(context: Context) {
        this.context = context.applicationContext
        _state.value = if (modelFile().exists()) State.Ready else State.Missing
    }

    fun modelFile(): File {
        val base = context?.filesDir ?: error("VocalIsolationModel.attach was not called")
        return File(File(base, "models"), MODEL_NAME)
    }

    /** Starts the download, or resumes the partial file left by the last one. */
    fun download() {
        if (_state.value is State.Downloading) return
        // Set here, on the caller's thread, so two quick taps cannot both get
        // past the check above.
        _state.value = State.Downloading(0)
        scope.launch { runDownload() }
    }

    private suspend fun runDownload() = withContext(Dispatchers.IO) {
        val target = modelFile()
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "$MODEL_NAME.part")

        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()
            val startAt = temporary.takeIf { it.exists() }?.length() ?: 0L
            val request = Request.Builder()
                .url(MODEL_URL)
                .apply { if (startAt > 0) header("Range", "bytes=$startAt-") }
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("empty model response")
                // A server that ignores the range answers 200 with the whole
                // file, so the partial one is dropped rather than appended to.
                val append = startAt > 0 && response.code == 206
                val already = if (append) startAt else 0L
                val total = if (body.contentLength() > 0) body.contentLength() + already else -1L
                var received = already
                body.byteStream().use { input ->
                    FileOutputStream(temporary, append).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            received += count
                            if (total > 0) {
                                _state.value = State.Downloading(
                                    (received * 100 / total).toInt().coerceIn(0, 100),
                                )
                            }
                        }
                    }
                }
            }
            if (temporary.length() < MIN_MODEL_BYTES) {
                temporary.delete()
                error("invalid model file")
            }
            check(temporary.renameTo(target)) { "could not install model" }
            _state.value = State.Ready
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Throwable) {
            // The partial file stays: the next attempt resumes from it.
            _state.value = State.Failed(error.message ?: "download failed")
        }
    }

    fun delete() {
        modelFile().let { file ->
            file.delete()
            File(file.parentFile, "$MODEL_NAME.part").delete()
        }
        _state.value = State.Missing
    }

    private const val MIN_MODEL_BYTES = 1_000_000L
}
