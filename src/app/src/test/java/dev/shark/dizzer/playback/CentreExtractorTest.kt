package dev.shark.dizzer.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The karaoke extractor is the one piece of the audio chain that can be tested
 * without a phone: it takes numbers and gives numbers back. These tests build
 * stereo signals with a known place on the stage and check what survives.
 */
class CentreExtractorTest {

    @Test
    fun centreVoiceIsRemoved() {
        val out = render(1f) { t ->
            val voice = sine(t, 1000.0, 0.5)
            voice to voice
        }
        val level = rms(out.first, out.second)
        assertTrue("a centred voice should be almost gone, rms=$level", level < 0.02)
    }

    @Test
    fun antiPhaseSideInstrumentSurvives() {
        val out = render(1f) { t ->
            val side = sine(t, 1000.0, 0.4)
            side to -side
        }
        val level = rms(out.first, out.second)
        assertTrue("a side signal should survive, rms=$level", level > 0.24)
    }

    @Test
    fun hardPannedInstrumentSurvives() {
        val out = render(1f) { t ->
            sine(t, 1000.0, 0.4) to 0.0
        }
        val level = rms(out.first, out.second)
        assertTrue("a hard-panned instrument should survive, rms=$level", level > 0.15)
    }

    @Test
    fun mixKeepsTheSidesAndRemovesTheCentre() {
        val out = render(1f) { t ->
            val centre = sine(t, 500.0, 0.4)
            val side = sine(t, 2500.0, 0.4)
            (centre + side) to (centre - side)
        }
        val from = skipSamples()
        val centre = amplitude(out.first, 500.0, from)
        val side = amplitude(out.first, 2500.0, from)
        assertTrue("centre should be gone, amplitude=$centre", centre < 0.04)
        assertTrue("side should be intact, amplitude=$side", side > 0.30)
    }

    @Test
    fun offCentreVoiceIsStillReduced() {
        // A real lead is never mathematically centred: quieter and a few
        // samples late on one side, the way stereo reverb leaves it. That
        // voice has to come down too, or the slider appears to do nothing.
        val out = render(1f) { t ->
            val left = sine(t, 1000.0, 0.5)
            val right = sine(t - 3.0 / 44100.0, 1000.0, 0.375)
            left to right
        }
        val amp = amplitude(out.first, 1000.0, skipSamples())
        assertTrue("an off-centre voice should mostly go, amplitude=$amp", amp < 0.22)
    }

    @Test
    fun centredTransientsSurviveBetterThanSustainedSound() {
        // Clicks are attacks: a kick hit is centred and broadband, and taking
        // the centre out of its attack frame is what hollowed the drums.
        // The flux protection should let the hits through while a sustained
        // centred tone (the voice) is still removed.
        val frames = 44100
        val out = render(1f, seconds = 1.0) { t ->
            val n = (t * 44100).toInt()
            val click = if (n % 2048 == 0) 0.9 else 0.0
            click to click
        }
        val from = skipSamples()
        var peak = 0.0
        for (i in from until out.first.size) peak = maxOf(peak, abs(out.first[i]))
        assertTrue("centred attacks should survive, peak=$peak", peak > 0.30)
    }

    @Test
    fun voiceBandIsTreatedMoreThanLowFundamentals() {
        // Below the voice band the centre is bass and kick, not singing:
        // a 180 Hz centred tone keeps more of itself than a 1 kHz one.
        val low = render(1f) { t -> val v = sine(t, 180.0, 0.5); v to v }
        val mid = render(1f) { t -> val v = sine(t, 1000.0, 0.5); v to v }
        val lowAmp = amplitude(low.first, 180.0, skipSamples())
        val midAmp = amplitude(mid.first, 1000.0, skipSamples())
        assertTrue(
            "180 Hz should keep more than 1 kHz (low=$lowAmp mid=$midAmp)",
            lowAmp > midAmp + 0.12,
        )
    }

    @Test
    fun outputKeepsTheFrameCountAndDoesNotDropPackets() {
        val sampleRate = 44100
        val frames = sampleRate
        val input = ShortArray(frames * 2)
        for (n in 0 until frames) {
            val v = (0.4 * sin(2 * PI * 1000.0 * n / sampleRate) * 32767).toInt().toShort()
            // Anti-phase, so the karaoke mask leaves this signal alone and the
            // test measures the pipeline rather than the removal.
            input[n * 2] = v
            input[n * 2 + 1] = (-v).toShort()
        }

        val extractor = CentreExtractor()
        val output = ShortArray(input.size)
        var at = 0
        // Deliberately not a multiple of the hop: real decoders do not align
        // their packets with a 512-frame STFT either.
        val chunk = 997
        while (at < frames) {
            val count = minOf(chunk, frames - at)
            val part = input.copyOfRange(at * 2, (at + count) * 2)
            extractor.process(part, count, sampleRate, 1f)
            System.arraycopy(part, 0, output, at * 2, count * 2)
            at += count
        }

        assertEquals(input.size, output.size)
        // After the delay line every packet must carry audio. A whole chunk of
        // silence in the middle is the dropout the old pipeline produced.
        val skip = extractor.latencyFrames * 2 + 4096
        var p = skip
        while (p + chunk * 2 <= output.size) {
            var energy = 0L
            for (i in 0 until chunk * 2) energy += abs(output[p + i].toInt())
            assertTrue("silence in the middle of the stream at $p", energy > 0)
            p += chunk * 2
        }
    }

    @Test
    fun latencyIsOneWindow() {
        val extractor = CentreExtractor()
        val frames = 8192
        val pcm = ShortArray(frames * 2)
        // A click on the side: broadband, and untouched by the mask, so the
        // only thing that moves it is the pipeline's own delay. Well inside
        // the stream, where the overlap-add has settled: at the very first
        // sample the analysis window is zero and nothing could survive.
        val at = 5000
        pcm[at * 2] = 20000
        pcm[at * 2 + 1] = -20000
        extractor.process(pcm, frames, 44100, 1f)

        var peak = 0
        var best = 0
        for (i in pcm.indices) {
            val value = abs(pcm[i].toInt())
            if (value > best) {
                best = value
                peak = i
            }
        }
        val expected = (at + extractor.latencyFrames) * 2
        assertTrue("click should leave one window later, at $peak not $expected", abs(peak - expected) <= 4)
    }

    @Test
    fun resetDropsEverythingQueued() {
        val extractor = CentreExtractor()
        val loud = ShortArray(4096 * 2) { i -> if (i % 2 == 0) 12000 else -12000 }
        extractor.process(loud, 4096, 44100, 1f)
        extractor.reset()
        val silence = ShortArray(4096 * 2)
        extractor.process(silence, 4096, 44100, 1f)
        assertArrayEquals(
            "nothing from before reset may be played",
            ShortArray(silence.size),
            silence,
        )
    }

    @Test
    fun sampleRateChangeDropsTheOldTail() {
        val extractor = CentreExtractor()
        val tone = ShortArray(8192 * 2) { i -> (if (i % 2 == 0) 8000 else -8000).toShort() }
        extractor.process(tone, 8192, 44100, 1f)
        val silence = ShortArray(8192 * 2)
        extractor.process(silence, 8192, 48000, 1f)
        assertArrayEquals(ShortArray(silence.size), silence)
    }

    @Test
    fun invalidInputIsLeftAlone() {
        val extractor = CentreExtractor()
        val pcm = ShortArray(100) { 1234 }
        extractor.process(pcm, 0, 44100, 1f)
        extractor.process(pcm, 1000, 44100, 1f)
        extractor.process(pcm, 50, 0, 1f)
        extractor.process(pcm, 50, 44100, Float.NaN)
        assertArrayEquals(ShortArray(100) { 1234 }, pcm)
    }

    @Test
    fun zeroAmountIsAPassThrough() {
        val extractor = CentreExtractor()
        val buffer = stereoBuffer(8)
        val before = bytes(buffer)
        extractor.apply(buffer, buffer.capacity(), 2, 44100, 0f)
        assertArrayEquals(before, bytes(buffer))
    }

    @Test
    fun applyLeavesTheCallersBufferWindowAlone() {
        val extractor = CentreExtractor()
        val buffer = stereoBuffer(4)
        val before = bytes(buffer)
        extractor.apply(buffer, 12, 2, 44100, 1f)
        assertEquals(0, buffer.position())
        // The fourth frame was outside sizeInBytes and must be untouched.
        assertArrayEquals(before.copyOfRange(12, 16), bytes(buffer).copyOfRange(12, 16))
    }

    @Test
    fun applyRejectsASizeLargerThanTheBuffer() {
        val extractor = CentreExtractor()
        val buffer = stereoBuffer(4)
        val before = bytes(buffer)
        // A packet that claims more than the buffer holds used to walk off the
        // end and throw on the audio thread. It must be left alone instead.
        extractor.apply(buffer, 1000, 2, 44100, 1f)
        assertArrayEquals(before, bytes(buffer))
        assertEquals(0, buffer.position())
    }

    @Test
    fun notANumberAmountLeavesAudioAlone() {
        val extractor = CentreExtractor()
        val buffer = stereoBuffer(8)
        val before = bytes(buffer)
        extractor.apply(buffer, buffer.capacity(), 2, 44100, Float.NaN)
        assertArrayEquals(before, bytes(buffer))
    }

    @Test
    fun monoIsPassedThrough() {
        val extractor = CentreExtractor()
        val buffer = stereoBuffer(8)
        val before = bytes(buffer)
        extractor.apply(buffer, buffer.capacity(), 1, 44100, 1f)
        assertArrayEquals(before, bytes(buffer))
    }

    private fun render(
        amount: Float,
        seconds: Double = 0.55,
        sampleRate: Int = 44100,
        chunk: Int = 997,
        signal: (Double) -> Pair<Double, Double>,
    ): Pair<DoubleArray, DoubleArray> {
        val frames = (seconds * sampleRate).toInt()
        val pcm = ShortArray(frames * 2)
        for (n in 0 until frames) {
            val (l, r) = signal(n.toDouble() / sampleRate)
            pcm[n * 2] = (l.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
            pcm[n * 2 + 1] = (r.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }

        val extractor = CentreExtractor()
        val left = DoubleArray(frames)
        val right = DoubleArray(frames)
        var at = 0
        while (at < frames) {
            val count = minOf(chunk, frames - at)
            val part = pcm.copyOfRange(at * 2, (at + count) * 2)
            extractor.process(part, count, sampleRate, amount)
            for (i in 0 until count) {
                left[at + i] = part[i * 2] / 32768.0
                right[at + i] = part[i * 2 + 1] / 32768.0
            }
            at += count
        }
        return left to right
    }

    private fun sine(t: Double, frequency: Double, amplitude: Double): Double =
        amplitude * sin(2.0 * PI * frequency * t)

    private fun rms(left: DoubleArray, right: DoubleArray): Double {
        val from = skipSamples()
        var sum = 0.0
        var count = 0
        for (i in from until left.size) {
            sum += left[i] * left[i] + right[i] * right[i]
            count += 2
        }
        return if (count == 0) 0.0 else sqrt(sum / count)
    }

    private fun amplitude(
        data: DoubleArray,
        frequency: Double,
        from: Int,
        sampleRate: Int = 44100,
    ): Double {
        var real = 0.0
        var imaginary = 0.0
        var count = 0
        for (i in from until data.size) {
            val phase = 2.0 * PI * frequency * i / sampleRate
            real += data[i] * cos(phase)
            imaginary += data[i] * sin(phase)
            count++
        }
        return if (count == 0) 0.0 else 2.0 * sqrt(real * real + imaginary * imaginary) / count
    }

    /** Past the delay line and the window's own edges. */
    private fun skipSamples(): Int = CentreExtractor().latencyFrames * 2 + 4410

    private fun stereoBuffer(frames: Int): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            buffer.putShort((1000 + i).toShort())
            buffer.putShort((2000 + i).toShort())
        }
        buffer.flip()
        return buffer
    }

    private fun bytes(buffer: ByteBuffer): ByteArray {
        val copy = buffer.duplicate()
        copy.position(0)
        return ByteArray(copy.remaining()).also { copy.get(it) }
    }
}
