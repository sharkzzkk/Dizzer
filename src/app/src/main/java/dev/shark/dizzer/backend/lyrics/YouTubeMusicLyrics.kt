package dev.shark.dizzer.backend.lyrics

import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.WatchEndpoint
import dev.shark.dizzer.backend.youtube.YouTubeBackend
import dev.shark.dizzer.data.LyricLine
import dev.shark.dizzer.data.Lyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The lyrics tab YouTube Music itself exposes for a song.
 *
 * It is not available for every track and is not word-timed, but it is the
 * provider's own transcription and often contains songs missing from the
 * public archives. The endpoint is obtained from the same `next` response the
 * YouTube Music player uses, so no guessed browse id is needed.
 */
object YouTubeMusicLyrics {

    suspend fun lyrics(uri: String): Lyrics? = withContext(Dispatchers.IO) {
        if (!uri.startsWith(YouTubeBackend.TRACK_PREFIX) &&
            !uri.startsWith(YouTubeBackend.VIDEO_PREFIX)
        ) return@withContext null

        val videoId = YouTubeBackend.videoIdOfUri(uri)
        val next = YouTube.next(WatchEndpoint(videoId = videoId)).getOrNull()
            ?: return@withContext null
        val endpoint = next.lyricsEndpoint ?: return@withContext null
        val text = YouTube.lyrics(endpoint).getOrNull()
            ?.replace("\r\n", "\n")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext null

        text.lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .map { LyricLine(startTimeMs = null, text = it) }
            .toList()
            .takeIf { it.isNotEmpty() }
            ?.let { Lyrics(lines = it, synced = false) }
    }
}
