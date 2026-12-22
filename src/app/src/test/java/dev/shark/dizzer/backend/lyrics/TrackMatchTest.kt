package dev.shark.dizzer.backend.lyrics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackMatchTest {
    @Test fun titleMustMatchAfterHarmlessFormattingIsRemoved() {
        assertTrue(TrackMatch.title("DJ da ZL", "dj da zl"))
        assertTrue(TrackMatch.title("Café", "Cafe"))
        assertFalse(TrackMatch.title("Música 2025", "Música 2026"))
        assertFalse(TrackMatch.title("Faixa original", "Faixa original (Live)"))
    }

    @Test fun artistMustMatch() {
        assertTrue(TrackMatch.artist("DJ da ZL", "DJ da ZL"))
        assertFalse(TrackMatch.artist("DJ da ZL", "DJ de outra região"))
        // Substring matches can select a completely different artist and mix lyrics.
        assertFalse(TrackMatch.artist("The Weeknd", "Week"))
        assertFalse(TrackMatch.artist("Adele", "Adele X"))
        assertTrue(TrackMatch.artist("Adele", "Adele feat. Sam Smith"))
    }

    @Test fun durationRejectsDifferentRecordings() {
        assertTrue(TrackMatch.duration(180_000, 183_000))
        assertFalse(TrackMatch.duration(180_000, 195_000))
        assertTrue(TrackMatch.duration(0, 195_000))
    }
}
