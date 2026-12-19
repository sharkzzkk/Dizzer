package dev.shark.dizzer.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoplayRetryTest {
    private val track = "spotify:track:123"
    private var clock = 1_000L
    private fun retry(delay: Long = 2_000L) = AutoplayRetry(
        nowMillis = { clock },
        retryDelayMs = delay,
    )

    @Test
    fun `a failed fetch allows the same track to be tried again after the pause`() {
        val retry = retry()
        retry.markStarted()
        retry.markFailed()

        assertFalse("not before the pause", retry.shouldFetch(track))
        clock += 2_000L
        assertTrue("after the pause the track is eligible again", retry.shouldFetch(track))
    }

    @Test
    fun `a successful fetch is not repeated for the same track`() {
        val retry = retry()
        retry.markStarted()
        retry.markSucceeded(track)

        assertFalse(retry.shouldFetch(track))
    }

    @Test
    fun `switching tracks resets the per-track answer`() {
        val retry = retry()
        retry.markStarted()
        retry.markSucceeded(track)

        assertTrue(retry.shouldFetch("spotify:track:456"))
    }

    @Test
    fun `only one fetch runs at a time`() {
        val retry = retry()
        assertTrue(retry.shouldFetch(track))
        retry.markStarted()

        assertFalse("the in-flight guard still holds", retry.shouldFetch(track))
    }

    @Test
    fun `reset clears everything after a failure`() {
        val retry = retry()
        retry.markStarted()
        retry.markFailed()
        retry.reset()

        assertTrue(retry.shouldFetch(track))
        assertTrue(retry.shouldFetch("spotify:track:456"))
    }
}
