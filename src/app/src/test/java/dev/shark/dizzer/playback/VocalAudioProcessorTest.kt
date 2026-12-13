package dev.shark.dizzer.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercises the exact Media3 processor used by the YouTube Music audio sink. */
@OptIn(UnstableApi::class)
class VocalAudioProcessorTest {

    @After
    fun clearKaraoke() {
        AudioEffects.setKaraoke(0f)
    }

    @Test
    fun centredLeadIsReducedByTheYouTubeAudioProcessor() {
        val sampleRate = 44_100
        val frames = sampleRate
        val pcm = ByteBuffer
            .allocateDirect(frames * 2 * Short.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)

        for (frame in 0 until frames) {
            val voice = (0.5 * sin(2.0 * PI * 1_000.0 * frame / sampleRate) * Short.MAX_VALUE)
                .toInt()
                .toShort()
            pcm.putShort(voice)
            pcm.putShort(voice)
        }
        pcm.flip()

        val processor = VocalAudioProcessor()
        try {
            val format = AudioProcessor.AudioFormat(
                sampleRate,
                2,
                C.ENCODING_PCM_16BIT,
            )
            val configured = processor.configure(format)
            assertEquals(sampleRate, configured.sampleRate)
            assertEquals(2, configured.channelCount)
            processor.flush()

            AudioEffects.setKaraoke(1f)
            processor.queueInput(pcm)

            val result = processor.output.order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(frames * 2 * Short.SIZE_BYTES, result.remaining())
            val samples = ShortArray(result.remaining() / Short.SIZE_BYTES)
            result.asShortBuffer().get(samples)

            // Ignore the known one-window latency and frame-edge settling.
            val skip = ((2048 + sampleRate / 10) * 2).coerceAtMost(samples.size)
            var energy = 0.0
            var count = 0
            for (i in skip until samples.size step 2) {
                val value = samples[i].toDouble() / Short.MAX_VALUE
                energy += value * value
                count++
            }
            val rms = if (count == 0) 0.0 else sqrt(energy / count)
            assertTrue(
                "a centred lead should be reduced in the YouTube processor, rms=$rms",
                rms < 0.025,
            )
            assertEquals(frames * 2, samples.size)
        } finally {
            processor.reset()
        }
    }

    @Test
    fun processorPassesAudioThroughWhenKaraokeIsOff() {
        val input = ByteBuffer
            .allocateDirect(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putShort(12_000)
            .putShort(-12_000)
            .putShort(6_000)
            .putShort(-6_000)
        input.flip()

        val processor = VocalAudioProcessor()
        try {
            val format = AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT)
            processor.configure(format)
            processor.flush()
            AudioEffects.setKaraoke(0f)
            val expected = input.duplicate()
            processor.queueInput(input)
            val actual = processor.output.order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(expected.remaining(), actual.remaining())
            while (expected.hasRemaining()) {
                assertEquals(expected.getShort(), actual.getShort())
            }
        } finally {
            processor.reset()
        }
    }
}
