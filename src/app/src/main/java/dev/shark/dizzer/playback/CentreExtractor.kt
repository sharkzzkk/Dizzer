package dev.shark.dizzer.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Arrays
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Takes the singing out of a finished stereo mix, one frequency at a time.
 *
 * The idea is the one DUET is built on: in a two-channel recording, each source
 * has its own place on the stage, and that place shows up as a pair of numbers
 * between the channels — how much louder it is on one side, and how much later
 * it arrives there. Cut the sound into short overlapping frames and look at
 * every frequency of every frame separately, and each of those little cells
 * belongs almost entirely to whichever source is loudest there. A lead voice
 * sits dead centre: equal in both channels, no delay. So the cells that look
 * centred can be turned down while everything to the sides is left alone.
 *
 * The earlier attempt here subtracted one channel from the other across the
 * whole signal at once, which is the same idea with no ears: everything centred
 * went, everything else stayed, and a record is not built in those two boxes.
 * Working per cell is what makes the difference audible — a guitar panned three
 * degrees off centre survives, cymbals survive, and so does most of what the
 * voice's reverb throws to the sides.
 *
 * The centre is *subtracted*, not used as a gain for both channels. If L and R
 * are written as a centre C = (L + R) / 2 and a side S = (L - R) / 2, then
 * scaling both channels by a gain would scale S too, and the instruments would
 * duck along with the voice. Removing `amount * C` from each channel leaves S
 * exactly where it was: only what the two channels have in common goes.
 *
 * The pipeline is deliberate about its own time. A frame can only be judged
 * once it is whole, so the wet signal necessarily trails the input by one
 * window. That delay is a FIFO pre-filled with silence, not a hole punched in
 * the output whenever a packet does not happen to fill it: the same number of
 * samples always comes out as went in, at a constant offset. Resetting the
 * extractor at a stream boundary empties the FIFO, so no tail of the previous
 * track can be heard over the next one.
 *
 * References: Rickard, "The DUET blind source separation algorithm" (2007);
 * Yilmaz & Rickard, "Blind separation of speech mixtures via time-frequency
 * masking" (2004). The masking here is soft rather than binary, because a
 * listener asked for a slider rather than a switch.
 *
 * What it is not: the separation Apple ships, which is not separation at all —
 * those are the label's own multitrack stems. Nothing a player can compute from
 * a finished mix comes close to a recording that never had the voice in it.
 */
class CentreExtractor {

    private var rate = 0

    /** Interleaved stereo samples waiting for a whole analysis window. */
    private var input = FloatArray(0)

    /** Overlap-add accumulator, aligned with [input]. */
    private var overlap = FloatArray(0)

    /**
     * Finished wet samples waiting to be played, already delayed by one
     * window. Pre-filled with [LATENCY_SAMPLES] zeros by [begin].
     */
    private var out = FloatArray(LATENCY_SAMPLES)

    /** Samples used in [input]. */
    private var pending = 0

    /** Samples waiting in [out]. */
    private var ready = 0

    private var scratch = ShortArray(0)

    private val leftReal = FloatArray(WINDOW)
    private val leftImaginary = FloatArray(WINDOW)
    private val rightReal = FloatArray(WINDOW)
    private val rightImaginary = FloatArray(WINDOW)

    /** Per-bin magnitudes of the previous frame, for transient detection. */
    private val prevLeftMag = FloatArray(BINS)
    private val prevRightMag = FloatArray(BINS)
    private var havePrevFrame = false

    private val window = FloatArray(WINDOW) { i ->
        // Hann, and at three-quarters overlap it sums to a constant, so the
        // frames can be added back together without the level breathing.
        (0.5f - 0.5f * cos(2.0 * PI * i / WINDOW).toFloat())
    }

    /** Delay this adds, in frames: one window, since a frame is only whole once. */
    val latencyFrames: Int get() = WINDOW

    /**
     * Throws away every queued sample, including the delay line.
     *
     * Called when the effect is switched off and at stream boundaries. It keeps
     * the allocated arrays: this may run on the audio thread, and reserving
     * memory there is exactly what causes a dropout.
     */
    @Synchronized
    fun reset() {
        rate = 0
        pending = 0
        ready = 0
        Arrays.fill(input, 0f)
        Arrays.fill(overlap, 0f)
        Arrays.fill(out, 0f)
        Arrays.fill(prevLeftMag, 0f)
        Arrays.fill(prevRightMag, 0f)
        havePrevFrame = false
    }

    /**
     * The same, for audio arriving as bytes.
     *
     * Interleaved 16-bit stereo only: there is nothing to compare in one
     * channel, and no other depth reaches either of this app's outputs. The
     * caller's buffer position and byte order are left untouched.
     */
    @Synchronized
    fun apply(
        data: ByteBuffer,
        sizeInBytes: Int,
        channels: Int,
        sampleRate: Int,
        amount: Float,
    ) {
        if (amount <= 0f || !amount.isFinite() || channels != 2 ||
            sampleRate <= 0 || sizeInBytes < 4 || sizeInBytes > data.remaining()
        ) return

        val frames = sizeInBytes / 4
        if (frames <= 0) return
        if (scratch.size < frames * 2) scratch = ShortArray(frames * 2)

        val shorts = data.duplicate().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        shorts.get(scratch, 0, frames * 2)
        processInternal(scratch, frames, sampleRate, amount)
        shorts.position(0)
        shorts.put(scratch, 0, frames * 2)
    }

    /**
     * Rewrites [pcm] in place: interleaved stereo, 16-bit, [frames] frames.
     *
     * The same number of frames comes back as went in, one window later. While
     * the delay line is being filled the output is silence; that is the
     * effect's own latency, not a gap between packets.
     */
    @Synchronized
    fun process(pcm: ShortArray, frames: Int, sampleRate: Int, amount: Float) {
        if (frames <= 0 || frames > pcm.size / 2 || sampleRate <= 0 ||
            amount <= 0f || !amount.isFinite()
        ) return
        processInternal(pcm, frames, sampleRate, amount)
    }

    private fun processInternal(pcm: ShortArray, frames: Int, sampleRate: Int, amount: Float) {
        if (sampleRate != rate) begin(sampleRate)

        val samples = frames * 2
        val wanted = pending + samples + WINDOW * 4
        if (input.size < wanted) input = input.copyOf(wanted)
        if (overlap.size < wanted + WINDOW * 2) overlap = overlap.copyOf(wanted + WINDOW * 2)

        // Everything arriving joins what was left over from last time.
        for (i in 0 until samples) input[pending + i] = pcm[i] / SCALE
        pending += samples

        // Every whole frame that can be built is built.
        var done = 0
        while (pending - done >= WINDOW * 2) {
            transformFrame(done, amount)
            done += HOP * 2
        }

        // What the overlap has finished with — everything before the next frame
        // start — moves to the queue waiting to be played.
        if (done > 0) {
            ensureOut(ready + done)
            System.arraycopy(overlap, 0, out, ready, done)
            ready += done

            val left = pending - done
            // The last frame processed still overlaps one window past its own
            // start, minus the hop already taken: that tail is the only part
            // of the accumulator later frames will add to. Everything past it
            // belongs to output already handed over, and adding the next
            // frames on top of it would fold the past into the present.
            val tail = WINDOW * 2 - HOP * 2
            System.arraycopy(overlap, done, overlap, 0, tail)
            Arrays.fill(overlap, tail, overlap.size, 0f)
            System.arraycopy(input, done, input, 0, left)
            pending = left
        }

        // Exactly as much as came in goes out. The first window is the delay
        // line, and is silence by construction.
        val take = min(samples, ready)
        for (i in 0 until take) pcm[i] = clamp(out[i])
        for (i in take until samples) pcm[i] = 0
        if (take > 0) {
            System.arraycopy(out, take, out, 0, ready - take)
            ready -= take
        }
    }

    /**
     * Starts a stream at [sampleRate], with the delay line full of silence.
     *
     * A new format invalidates every queued frame: the bin frequencies, the
     * hop and the old tail all belong to the previous stream.
     */
    private fun begin(sampleRate: Int) {
        rate = sampleRate
        pending = 0
        Arrays.fill(input, 0f)
        Arrays.fill(overlap, 0f)
        Arrays.fill(prevLeftMag, 0f)
        Arrays.fill(prevRightMag, 0f)
        havePrevFrame = false
        ensureOut(LATENCY_SAMPLES)
        Arrays.fill(out, 0, LATENCY_SAMPLES, 0f)
        ready = LATENCY_SAMPLES
    }

    private fun ensureOut(needed: Int) {
        if (out.size < needed) out = out.copyOf(max(needed, out.size * 2))
    }

    /** One frame: window it, look at every bin, put it back. */
    private fun transformFrame(at: Int, amount: Float) {
        for (i in 0 until WINDOW) {
            val w = window[i]
            leftReal[i] = input[at + i * 2] * w
            leftImaginary[i] = 0f
            rightReal[i] = input[at + i * 2 + 1] * w
            rightImaginary[i] = 0f
        }
        fft(leftReal, leftImaginary, false)
        fft(rightReal, rightImaginary, false)

        val lowBin = (KEEP_BELOW_HZ * WINDOW / rate).toInt().coerceIn(0, BINS - 1)
        val highBin = (KEEP_ABOVE_HZ * WINDOW / rate).toInt().coerceIn(lowBin, BINS - 1)

        // Transient protection. Spectral flux against the previous frame says
        // "something just attacked" — a kick or a snare hit is centred too,
        // and removing the centre from its attack frame is what hollowed the
        // drums out. Sustained sound (a held vocal note) has near-zero flux
        // and is removed in full; an attack frame keeps most of its centre.
        // The magnitudes are taken before any modification below.
        var flux = 0f
        var energy = 0f
        for (bin in 0 until BINS) {
            val lm = hypot(leftReal[bin], leftImaginary[bin])
            val rm = hypot(rightReal[bin], rightImaginary[bin])
            if (havePrevFrame) {
                flux += max(0f, lm - prevLeftMag[bin]) + max(0f, rm - prevRightMag[bin])
            }
            energy += lm + rm
            prevLeftMag[bin] = lm
            prevRightMag[bin] = rm
        }
        havePrevFrame = true
        val fluxRatio = if (energy > TINY) flux / energy else 0f
        val transientScale = 1f - TRANSIENT_PROTECT *
            ((fluxRatio - FLUX_START) / (FLUX_FULL - FLUX_START)).coerceIn(0f, 1f)

        for (bin in 0 until BINS) {
            val lr = leftReal[bin]
            val li = leftImaginary[bin]
            val rr = rightReal[bin]
            val ri = rightImaginary[bin]

            if (bin < lowBin || bin > highBin) continue

            val freq = bin.toFloat() * rate / WINDOW
            val removal = amount * centreWeight(lr, li, rr, ri) *
                bandWeight(freq) * transientScale
            if (removal <= 0f) continue

            // The common part, taken out of both channels. The difference
            // between them — everything panned off centre — is untouched.
            val cr = 0.5f * (lr + rr)
            val ci = 0.5f * (li + ri)
            leftReal[bin] = lr - removal * cr
            leftImaginary[bin] = li - removal * ci
            rightReal[bin] = rr - removal * cr
            rightImaginary[bin] = ri - removal * ci

            // The upper half of the spectrum is the mirror of the lower one.
            if (bin in 1 until BINS - 1) {
                val mirror = WINDOW - bin
                leftReal[mirror] = leftReal[bin]
                leftImaginary[mirror] = -leftImaginary[bin]
                rightReal[mirror] = rightReal[bin]
                rightImaginary[mirror] = -rightImaginary[bin]
            }
        }

        fft(leftReal, leftImaginary, true)
        fft(rightReal, rightImaginary, true)

        for (i in 0 until WINDOW) {
            val w = window[i] * NORMALISE
            overlap[at + i * 2] += leftReal[i] * w
            overlap[at + i * 2 + 1] += rightReal[i] * w
        }
    }

    /**
     * How much of this cell is the centre, given where it sits on the stage.
     *
     * Two measurements, both DUET's: how far apart the two channels are in
     * level, and how far apart in phase. A cell in the middle scores near one
     * on both, and the further it is from there the less of the slider applies
     * to it.
     */
    /**
     * How strongly this frequency is treated as voice band, 0 to 1.
     *
     * The lead lives roughly between 250 Hz and 4 kHz; below that the centre
     * is mostly bass and kick fundamentals, above it mostly sibilance and
     * cymbal air, and taking those out at full strength is what made the
     * result sound like a hole rather than a backing track. The taper is
     * smooth on purpose — a hard edge in the mask is audible as a whistle at
     * exactly the frequency where it sits.
     */
    private fun bandWeight(freq: Float): Float = when {
        freq < KEEP_BELOW_HZ -> 0f
        freq < VOICE_LOW_HZ -> (freq - KEEP_BELOW_HZ) / (VOICE_LOW_HZ - KEEP_BELOW_HZ)
        freq < VOICE_HIGH_HZ -> 1f
        freq < KEEP_ABOVE_HZ -> 1f - (1f - HIGH_TAPER) *
            ((freq - VOICE_HIGH_HZ) / (KEEP_ABOVE_HZ - VOICE_HIGH_HZ))
        else -> HIGH_TAPER
    }

    private fun centreWeight(lr: Float, li: Float, rr: Float, ri: Float): Float {
        val leftSize = hypot(lr, li)
        val rightSize = hypot(rr, ri)
        if (leftSize < TINY && rightSize < TINY) return 0f

        // Symmetric, so a voice pushed slightly left scores the same as one
        // pushed slightly right.
        val level = abs(leftSize - rightSize) / (leftSize + rightSize)

        // The angle between the two channels at this frequency.
        val crossReal = lr * rr + li * ri
        val crossImaginary = li * rr - lr * ri
        val phase = abs(atan2(crossImaginary, crossReal))

        return exp(
            -(level * level) / (LEVEL_WIDTH * LEVEL_WIDTH) -
                (phase * phase) / (PHASE_WIDTH * PHASE_WIDTH),
        )
    }

    /**
     * Radix-2, in place, iterative.
     *
     * Written out rather than pulled in: this runs on the audio thread a
     * hundred and seventy times a second and the app has no other use for a
     * transform, so a dependency would be all cost.
     */
    private fun fft(re: FloatArray, im: FloatArray, inverse: Boolean) {
        var j = 0
        for (i in 1 until WINDOW) {
            var bit = WINDOW shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }

        var length = 2
        while (length <= WINDOW) {
            val angle = (if (inverse) 2.0 * PI else -2.0 * PI) / length
            val stepReal = cos(angle).toFloat()
            val stepImaginary = sin(angle).toFloat()
            var i = 0
            while (i < WINDOW) {
                var wr = 1f
                var wi = 0f
                for (k in 0 until length / 2) {
                    val ar = re[i + k]
                    val ai = im[i + k]
                    val br = re[i + k + length / 2] * wr - im[i + k + length / 2] * wi
                    val bi = re[i + k + length / 2] * wi + im[i + k + length / 2] * wr
                    re[i + k] = ar + br
                    im[i + k] = ai + bi
                    re[i + k + length / 2] = ar - br
                    im[i + k + length / 2] = ai - bi
                    val nextR = wr * stepReal - wi * stepImaginary
                    wi = wr * stepImaginary + wi * stepReal
                    wr = nextR
                }
                i += length
            }
            length = length shl 1
        }

        if (inverse) {
            for (i in 0 until WINDOW) {
                re[i] /= WINDOW
                im[i] /= WINDOW
            }
        }
    }

    private fun clamp(value: Float): Short {
        val scaled = value * SCALE
        return when {
            scaled > Short.MAX_VALUE -> Short.MAX_VALUE
            scaled < Short.MIN_VALUE -> Short.MIN_VALUE
            else -> scaled.toInt().toShort()
        }
    }

    private companion object {
        /**
         * ~46 ms at 44.1 kHz: long enough to tell a voice from a snare, short
         * enough that switching the effect on does not feel like a pause.
         */
        const val WINDOW = 2048
        const val HOP = WINDOW / 4
        const val BINS = WINDOW / 2 + 1

        /** Stereo samples the wet signal trails the input by: one whole frame. */
        const val LATENCY_SAMPLES = WINDOW * 2

        /**
         * How near the middle a cell has to be before it counts as the voice.
         *
         * In the two numbers DUET works in: how far the level may differ
         * between the channels, and how far the phase may. Both are generous —
         * a voice is never mathematically centred once a room has been added to
         * it — and the mask falls away smoothly rather than at an edge, which
         * is what keeps this from sounding like a gate.
         */
        // Wider than a textbook DUET mask, deliberately. A real lead vocal
        // is never mathematically centred: stereo reverb decorrelates the
        // channels in level (a few hundredths) and in phase (tenths of a
        // radian at the top, where the room is widest). Narrow widths left
        // most of that voice standing while still eating the perfectly
        // centred kick. The widths are the tradeoff dial: too wide and
        // centred instruments hollow out with the voice.
        const val LEVEL_WIDTH = 0.45f
        const val PHASE_WIDTH = 0.9f

        /** Below this the record keeps its bass and its kick, centred or not. */
        const val KEEP_BELOW_HZ = 120f

        /** And above this the air, where a voice has only its sibilance. */
        const val KEEP_ABOVE_HZ = 12_000f

        /** Full-strength voice band: [VOICE_LOW_HZ] to [VOICE_HIGH_HZ]. */
        const val VOICE_LOW_HZ = 250f
        const val VOICE_HIGH_HZ = 4_000f

        /** Removal strength remaining at [KEEP_ABOVE_HZ], after the taper. */
        const val HIGH_TAPER = 0.35f

        /**
         * Spectral-flux ratio where transient protection starts ([FLUX_START],
         * no protection) and reaches its full extent ([FLUX_FULL]).
         * [TRANSIENT_PROTECT] is the most removal an attack frame keeps back.
         */
        const val FLUX_START = 0.25f
        const val FLUX_FULL = 0.75f
        const val TRANSIENT_PROTECT = 0.8f

        const val SCALE = 32768f
        const val TINY = 1e-7f

        /** Hann at three-quarters overlap sums to 1.5; this takes that back out. */
        const val NORMALISE = 2f / 3f
    }
}
