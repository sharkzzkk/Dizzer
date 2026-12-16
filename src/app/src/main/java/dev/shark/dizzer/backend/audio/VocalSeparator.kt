package dev.shark.dizzer.backend.audio

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Offline vocal extraction using CrispASR's Mini-BS-RoFormer V2.5 backend.
 *
 * The quantized GGUF is fetched once into app-private storage; audio decoding,
 * resampling and separation happen locally in the native runtime.
 */
object VocalSeparator {
    private const val MODEL_URL =
        "https://huggingface.co/cstr/mini-bs-roformer-GGUF/resolve/main/mini-bs-roformer-q4_k.gguf?download=true"
    private const val MODEL_NAME = "mini-bs-roformer-q4_k.gguf"

    init {
        System.loadLibrary("crispasr")
        System.loadLibrary("vocalbridge")
    }

    private external fun nativeSeparate(modelPath: String, inputPath: String, outputPath: String): String

    fun separate(context: Context, input: File): File {
        require(input.isFile && input.length() > 0L) { "The selected audio file is empty." }
        val model = modelFile(context)
        if (!model.isFile || model.length() < 30_000_000L) downloadModel(model)
        val outputDir = File(context.cacheDir, "vocal-separation").apply { mkdirs() }
        val output = File(outputDir, input.nameWithoutExtension + "_vocals.wav")
        check(nativeSeparate(model.absolutePath, input.absolutePath, output.absolutePath) != null) {
            "The vocal separator returned no output."
        }
        check(output.isFile && output.length() > 44L) { "The vocal stem was not written." }
        return output
    }

    private fun modelFile(context: Context) =
        File(File(context.filesDir, "models").apply { mkdirs() }, MODEL_NAME)

    private fun downloadModel(destination: File) {
        val partial = File(destination.parentFile, destination.name + ".part")
        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Dizzer/0.2")
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) {
                "Model download failed (HTTP ${connection.responseCode})."
            }
            connection.inputStream.use { input ->
                partial.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            check(partial.length() >= 30_000_000L) { "The downloaded model is incomplete." }
            if (destination.exists()) destination.delete()
            check(partial.renameTo(destination)) { "Could not save the downloaded model." }
        } finally {
            connection.disconnect()
            if (partial.exists()) partial.delete()
        }
    }
}
