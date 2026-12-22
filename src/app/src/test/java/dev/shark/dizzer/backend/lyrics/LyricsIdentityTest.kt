package dev.shark.dizzer.backend.lyrics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsIdentityTest {
    private val base = LyricsQuery("track:one", "Song", "Artist", 180_000L)

    @Test fun sameTrackRequiresUriTitleAndArtist() {
        val identity = LyricsIdentity(base)
        assertTrue(identity.matches(LyricsQuery("track:one", " song ", "artist", 183_000L)))
        assertFalse(identity.matches(base.copy(uri = "track:two")))
        assertFalse(identity.matches(base.copy(title = "Other Song")))
        assertFalse(identity.matches(base.copy(artist = "Other Artist")))
    }

    @Test fun unknownDurationDoesNotRejectOtherwiseMatchingTrack() {
        val identity = LyricsIdentity(base)
        assertTrue(identity.matches(base.copy(durationMs = 0L)))
    }

    @Test fun distantDurationRejectsAnotherRecording() {
        val identity = LyricsIdentity(base)
        assertFalse(identity.matches(base.copy(durationMs = 200_000L)))
    }
}
