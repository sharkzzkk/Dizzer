package dev.shark.dizzer.backend.lyrics

import dev.shark.dizzer.data.LyricLine
import dev.shark.dizzer.data.Lyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsCleaningTest {
    @Test fun keepsTimestampedEmptyLinesAsInstrumentalGaps() {
        val input = Lyrics(
            lines = listOf(
                LyricLine(0L, "First line"),
                LyricLine(1_500L, ""),
                LyricLine(2_000L, "Second line"),
                LyricLine(null, ""),
            ),
            synced = true,
        )

        val cleaned = LyricsLibrary.clean(input)

        assertEquals(listOf("First line", "", "Second line"), cleaned.lines.map { it.text })
        assertEquals(listOf(0L, 1_500L, 2_000L), cleaned.lines.map { it.startTimeMs })
        assertTrue(cleaned.synced)
    }
}
