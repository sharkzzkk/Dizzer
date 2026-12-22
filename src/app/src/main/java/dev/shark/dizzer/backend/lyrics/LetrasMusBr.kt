package dev.shark.dizzer.backend.lyrics

import android.text.Html
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Public Brazilian lyrics pages, used as an unsynchronised fallback. */
object LetrasMusBr {
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    suspend fun lyrics(title: String, artist: String, durationMs: Long): dev.shark.dizzer.data.Lyrics? =
        withContext(Dispatchers.IO) {
            val query = "${artist.primaryArtist()} ${title.songTitle()}".trim()
            if (query.isBlank()) return@withContext null
            val search = get("https://www.letras.mus.br/?q=${encode(query)}") ?: return@withContext null
            val links = Regex("""href=['"](/[^'\"]+/[^'\"]+/)['"]""")
                .findAll(search)
                .map { "https://www.letras.mus.br${it.groupValues[1]}" }
                .distinct()
                .take(8)
                .toList()
            links.asSequence()
                .mapNotNull { page(it) }
                .firstOrNull { candidate ->
                    TrackMatch.title(title, candidate.first) && TrackMatch.artist(artist, candidate.second)
                }
                ?.third
        }

    private fun page(url: String): Triple<String, String, dev.shark.dizzer.data.Lyrics>? {
        val html = get(url) ?: return null
        val title = Regex("<h1[^>]*>(.*?)</h1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.let(::plain).orEmpty()
        val artist = Regex("<h2[^>]*>(.*?)</h2>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.let(::plain).orEmpty()
        val body = Regex(
            """<(?:div|p)[^>]+(?:class=['"][^'"]*lyric[^'"]*['"]|data-lyrics-container=['"]true['"])[^>]*>(.*?)</(?:div|p)>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ).findAll(html).map { plain(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
        if (body.isEmpty()) return null
        return Triple(title, artist, dev.shark.dizzer.data.Lyrics(
            lines = body.flatMap { it.lines() }.map { dev.shark.dizzer.data.LyricLine(null, it.trim()) }
                .filter { it.text.isNotBlank() },
            synced = false,
            source = LyricsSource.LETRAS_MUS_BR.name,
        ))
    }

    private fun get(url: String): String? = runCatching {
        val request = Request.Builder().url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.7")
            .build()
        http.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string()?.takeIf(String::isNotBlank) else null
        }
    }.getOrNull()

    private fun plain(value: String): String =
        Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("\\s+"), " ").trim()

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
    private const val USER_AGENT = "DizzerMusicApp/1.0"
}
