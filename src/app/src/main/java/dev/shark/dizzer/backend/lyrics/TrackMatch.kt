package dev.shark.dizzer.backend.lyrics

import java.text.Normalizer
import kotlin.math.abs

/**
 * Conservative identity checks for search results. A lyric provider may return
 * several editions with the same display title; never accept a different song
 * merely because it was the first result.
 */
internal object TrackMatch {
    private fun key(value: String): String = Normalizer.normalize(
        value.lowercase().replace(Regex("[‘’'\u0060]"), ""),
        Normalizer.Form.NFD,
    ).replace(Regex("\\p{Mn}+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim().replace(Regex("\\s+"), " ")

    fun title(expected: String, candidate: String): Boolean {
        val a = key(expected.songTitle())
        val b = key(candidate.songTitle())
        return a.isNotBlank() && b.isNotBlank() && a == b
    }

    fun artist(expected: String, candidate: String): Boolean {
        val a = key(expected.primaryArtist())
        val b = key(candidate.primaryArtist())
        return a.isNotBlank() && b.isNotBlank() && (a == b || a in b || b in a)
    }

    fun duration(expectedMs: Long, candidateMs: Long, toleranceMs: Long = 5_000L): Boolean =
        expectedMs <= 0L || candidateMs <= 0L || abs(candidateMs - expectedMs) <= toleranceMs
}
