package dev.shark.dizzer.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The Media3 processor the YouTube Music and local-file players run vocal
 * reduction through, exercised the way ExoPlayer drives it: configured with
 * the decoded stream's format, fed packets that do not align with the
 * extractor's window, read back from its output buffer.
 *
 * This is the chain a YouTube Music track actually takes. The extractor's own
 * tests prove the maths; these prove the processor in front of it is wired,
 * configured and fed correctly — including refusing the float stream that
 * would otherwise bypass it entirely (see the sink builders, which now force
 * 16-bit so this refusal should never be reached in the app).
 */
@OptIn(UnstableApi::class)
class VocalAudioProcessorTest {

    @After
    fun clearKaraoke() {
        AudioEffects.setKaraoke(0f)
    }

    @Test
    fun centredLeadIsReducedInTheChainYouTubeMusicUses() {
        val sampleRate = 48_000
        val frames = sampleRate
        val input = ByteBuffer
            .allocateDirect(frames * 2 * Short.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
        for (frame in 0 until frames) {
            val voice = (0.5 * sin(2.0 * PI * 1_000.0 * frame / sampleRate) * Short.MAX_VALUE)
                .toInt().toShort()
            input.putShort(voice)
            input.putShort(voice)
        }
        input.flip()

        val processor = VocalAudioProcessor()
        try {
            processor.configure(AudioProcessor.AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT))
            processor.flush()
            AudioEffects.setKaraoke(1f)

            // Decoder-shaped packets: 997 frames at a time, none of them a
            // multiple of the extractor's 512-frame hop.
            val samples = ShortArray(frames * 2)
            var written = 0
            val chunkFrames = 997
            while (input.hasRemaining()) {
                val chunk = minOf(chunkFrames * 4, input.remaining())
                val packet = input.duplicate()
                packet.limit(input.position() + chunk)
                input.position(input.position() + chunk)
                processor.queueInput(packet)
                val out = processor.output.order(ByteOrder.LITTLE_ENDIAN)
                assertEquals("every packet must come back whole", chunk, out.remaining())
                while (out.hasRemaining() && written < samples.size) {
                    samples[written++] = out.short
                }
            }

            // Past the one-window latency and the frame edges.
            val skip = (2048 + sampleRate / 10) * 2
            var energy = 0.0
            var count = 0
            for (i in skip until samples.size step 2) {
                val value = samples[i].toDouble() / Short.MAX_VALUE
                energy += value * value
                count++
            }
            val rms = if (count == 0) 0.0 else sqrt(energy / count)
            assertTrue("a centred lead should be reduced, rms=$rms", rms < 0.025)
        } finally {
            processor.reset()
        }
    }

    @Test
    fun passthroughWhenKaraokeIsOff() {
        val input = ByteBuffer
            .allocateDirect(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putShort(12_000).putShort(-12_000)
            .putShort(6_000).putShort(-6_000)
        input.flip()

        val processor = VocalAudioProcessor()
        try {
            processor.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
            processor.flush()
            AudioEffects.setKaraoke(0f)
            // Snapshot the expected samples, not the buffer: ByteBuffer's
            // duplicate() does not preserve byte order (it comes back
            // big-endian), so reading the duplicate back gave byte-swapped
            // shorts and a perfectly good passthrough looked broken.
            val expected = input.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            processor.queueInput(input)
            val actual = processor.output.order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(expected.remaining(), actual.remaining())
            while (expected.hasRemaining()) {
                assertEquals(expected.short, actual.short)
            }
        } finally {
            processor.reset()
        }
    }

    @Test
    fun floatStreamIsRefusedRatherThanProcessedBadly() {
        val processor = VocalAudioProcessor()
        try {
            processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
            fail("a float stream must be refused so the sink bypasses this processor knowingly")
        } catch (expected: AudioProcessor.UnhandledAudioFormatException) {
            // The sink builders force 16-bit; this is the contract if a float
            // stream ever arrives anyway.
        } finally {
            processor.reset()
        }
    }

    @Test
    fun chainRunsVocalsBeforeTheStretcher() {
        val chain = BungeeProcessorChain()
        val processors = chain.getAudioProcessors()
        assertTrue(
            "vocal removal must precede time-stretching, got ${processors.map { it.javaClass.simpleName }}",
            processors[0] is VocalAudioProcessor && processors[1] is BungeeAudioProcessor,
        )
    }
}
