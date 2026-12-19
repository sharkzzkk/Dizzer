package dev.shark.dizzer.playback

/**
 * The small piece of state behind autoplay's "should I look for more songs?".
 *
 * Kept on its own so the rule can be tested without starting a Media3 service:
 * one fetch at a time, one successful answer per track, and a short pause after
 * a failure. A failed fetch is not an answer — the same track may be tried
 * again — which is the difference between music that stops when the network
 * blinks and music that carries on.
 */
internal class AutoplayRetry(
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
) {
    private var inFlight = false
    private var completedUri: String? = null
    private var retryAfterMillis = 0L

    /** Whether a fetch for [uri] is allowed right now. */
    fun shouldFetch(uri: String): Boolean =
        !inFlight && uri != completedUri && nowMillis() >= retryAfterMillis

    /** One fetch is running; nobody else may start one. */
    fun markStarted() {
        inFlight = true
    }

    /** The fetch answered, even if it found nothing to append. */
    fun markSucceeded(uri: String) {
        inFlight = false
        completedUri = uri
        retryAfterMillis = 0L
    }

    /** The fetch failed; the same track may be tried again after a pause. */
    fun markFailed() {
        inFlight = false
        retryAfterMillis = nowMillis() + retryDelayMs
    }

    /** Forget everything, e.g. when the queue is replaced. */
    fun reset() {
        inFlight = false
        completedUri = null
        retryAfterMillis = 0L
    }

    private companion object {
        const val DEFAULT_RETRY_DELAY_MS = 2_000L
    }
}
