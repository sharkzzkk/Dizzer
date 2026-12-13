package dev.shark.dizzer.playback

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class CentreExtractorTest {

    @Test
    fun resetDropsQueuedAudioAndStartsWithCleanLatencyWindow() {
        val extractor = CentreExtractor()
        val oldTrack = ShortArray(FRAMES * 2) { if (it % 2 == 0) 12_000 else -12_000 }
        extractor.process(oldTrack, FRAMES, SAMPLE_RATE, 1f)

        extractor.reset()

        val newTrack = ShortArray(FRAMES * 2) { 7_000 }
        extractor.process(newTrack, FRAMES, SAMPLE_RATE, 1f)
        assertArrayEquals(ShortArray(FRAMES * 2), newTrack)
    }

    @Test
    fun sampleRateChangeDropsFramesFromPreviousRate() {
        val extractor = CentreExtractor()
        val first = ShortArray(FRAMES * 2) { 10_000 }
        extractor.process(first, FRAMES, 44_100, 1f)

        val nextRate = ShortArray(FRAMES * 2) { 6_000 }
        extractor.process(nextRate, FRAMES, 48_000, 1f)
        assertArrayEquals(ShortArray(FRAMES * 2), nextRate)
    }

    @Test
    fun disabledAmountLeavesPcmUntouched() {
        val extractor = CentreExtractor()
        val pcm = ShortArray(512) { (it * 17).toShort() }
        val original = pcm.copyOf()

        extractor.process(pcm, 256, SAMPLE_RATE, 0f)

        assertArrayEquals(original, pcm)
    }

    @Test
    fun invalidFrameCountDoesNotReadPastPcmArray() {
        val extractor = CentreExtractor()
        val pcm = ShortArray(32) { 123 }

        extractor.process(pcm, 100, SAMPLE_RATE, 1f)

        assertEquals(123.toShort(), pcm[0])
        assertEquals(123.toShort(), pcm.last())
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val FRAMES = 4_096
    }
}
