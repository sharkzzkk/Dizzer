package dev.shark.dizzer.backend.lyrics

import android.text.Html
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Genius page fallback; it is intentionally last because its markup changes often. */
object Genius {
    private val http = OkHttpClient.Builder()
        .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    suspend fun lyrics(title: String, artist: String, durationMs: Long): dev.shark.dizzer.data.Lyrics? =
        withContext(Dispatchers.IO) {
            val query = "${artist.primaryArtist()} ${title.songTitle()}".trim()
            if (query.isBlank()) return@withContext null
            val search = get("https://genius.com/search?q=${URLEncoder.encode(query, Charsets.UTF_8.name())}")
                ?: return@withContext null
            val links = Regex("href=\\\"(https://genius.com/[^\\\"]+-lyrics)\\\"")
                .findAll(search)
                .map { it.groupValues[1].substringBefore('?') }
                .distinct()
                .take(6)
                .toList()
            links.asSequence()
                .mapNotNull { page(it, artist) }
                .firstOrNull { TrackMatch.title(title, it.first) && TrackMatch.artist(artist, it.second) }
                ?.third
        }

    private fun page(url: String, expectedArtist: String): Triple<String, String, dev.shark.dizzer.data.Lyrics>? {
        val html = get(url) ?: return null
        val title = Regex("<title[^>]*>(.*?) Lyrics", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.let(::plain).orEmpty()
        val containers = Regex(
            "data-lyrics-container=\\\"true\\\"[^>]*>(.*?)</div>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ).findAll(html).map { plain(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
        if (title.isBlank() || containers.isEmpty()) return null
        val artist = Regex(
            """<a[^>]+href=['"]/artists/[^'"]+['"][^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ).find(html)?.groupValues?.get(1)?.let(::plain)
            ?.takeIf(String::isNotBlank)
            ?: expectedArtist
        val lines = containers.flatMap { it.lines() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { dev.shark.dizzer.data.LyricLine(null, it) }
        if (lines.isEmpty()) return null
        return Triple(title, artist, dev.shark.dizzer.data.Lyrics(
            lines = lines,
            synced = false,
            source = LyricsSource.GENIUS.name,
        ))
    }

    private fun get(url: String): String? = runCatching {
        val request = Request.Builder().url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.8")
            .build()
        http.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string()?.takeIf(String::isNotBlank) else null
        }
    }.getOrNull()

    private fun plain(value: String): String =
        Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("\\s+"), " ").trim()

    private const val USER_AGENT = "DizzerMusicApp/1.0"
}
