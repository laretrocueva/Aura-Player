package com.aura.desktop.audio

import com.aura.desktop.model.DspParams
import com.aura.desktop.model.ReverbPreset
import com.aura.desktop.model.Aura10BandFreqs
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure-Kotlin 64/32-bit Floating-Point Studio Mastering DSP Chain:
 * - Preamp (-12..+12 dB)
 * - 10-Band Classic Aura Player Parametric Peaking Biquad Equalizer (31Hz..16kHz)
 * - Low-Shelf Sub-Bass Boost (80Hz)
 * - Mid/Side 3D Stereo Widener
 * - True Stereo Schroeder/Freeverb Acoustic Reverb (4 Comb + 2 All-Pass per channel)
 * - Smart Soft-Knee Normalizer / Limiter
 * - Stereo Balance L/R + Mono Downmix + Master Volume
 * - Real-Time Radix-2 1024-pt FFT Spectrum (32 bands) + 128-pt Oscilloscope + Stereo VU Meters
 */
class StudioDspChain(private val sampleRate: Float = 44100f) {

    private class StereoBiquad {
        @Volatile var b0 = 1f; @Volatile var b1 = 0f; @Volatile var b2 = 0f
        @Volatile var a1 = 0f; @Volatile var a2 = 0f
        private var z1L = 0f; private var z2L = 0f
        private var z1R = 0f; private var z2R = 0f

        fun setPeaking(freq: Float, sr: Float, q: Float, gainDb: Float) {
            if (abs(gainDb) < 0.05f) {
                b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
                return
            }
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * (freq.coerceIn(20f, sr * 0.45f)) / sr
            val alpha = sin(w0) / (2.0 * q)
            val cosW0 = cos(w0)
            val a0 = 1.0 + alpha / a
            b0 = ((1.0 + alpha * a) / a0).toFloat()
            b1 = ((-2.0 * cosW0) / a0).toFloat()
            b2 = ((1.0 - alpha * a) / a0).toFloat()
            a1 = ((-2.0 * cosW0) / a0).toFloat()
            a2 = ((1.0 - alpha / a) / a0).toFloat()
        }

        fun setLowShelf(freq: Float, sr: Float, gainDb: Float) {
            if (abs(gainDb) < 0.05f) {
                b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
                return
            }
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freq / sr
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / 2.0 * sqrt(2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
            b0 = ((a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0).toFloat()
            b1 = ((2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0).toFloat()
            b2 = ((a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0).toFloat()
            a1 = ((-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0).toFloat()
            a2 = (((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0).toFloat()
        }

        fun processLeft(x: Float): Float {
            val y = b0 * x + z1L
            z1L = b1 * x - a1 * y + z2L
            z2L = b2 * x - a2 * y
            return y
        }

        fun processRight(x: Float): Float {
            val y = b0 * x + z1R
            z1R = b1 * x - a1 * y + z2R
            z2R = b2 * x - a2 * y
            return y
        }

        fun reset() {
            z1L = 0f; z2L = 0f; z1R = 0f; z2R = 0f
        }
    }

    private class CombFilter(size: Int) {
        private val buf = FloatArray(size)
        private var idx = 0
        private var store = 0f
        fun process(input: Float, feedback: Float, damp: Float): Float {
            val out = buf[idx]
            store = out * (1f - damp) + store * damp
            buf[idx] = input + store * feedback
            idx = (idx + 1) % buf.size
            return out
        }
        fun clear() { buf.fill(0f); store = 0f }
    }

    private class AllPassFilter(size: Int) {
        private val buf = FloatArray(size)
        private var idx = 0
        fun process(input: Float): Float {
            val bufOut = buf[idx]
            val out = -input + bufOut
            buf[idx] = input + bufOut * 0.5f
            idx = (idx + 1) % buf.size
            return out
        }
        fun clear() { buf.fill(0f) }
    }

    private val eqBands = Array(10) { StereoBiquad() }
    private val bassShelf = StereoBiquad()

    // Stereo Schroeder Reverb tanks (slightly offset prime lengths for rich stereo width)
    private val combsL = arrayOf(CombFilter(1116), CombFilter(1188), CombFilter(1277), CombFilter(1356))
    private val combsR = arrayOf(CombFilter(1139), CombFilter(1211), CombFilter(1300), CombFilter(1379))
    private val allPassL = arrayOf(AllPassFilter(556), AllPassFilter(441))
    private val allPassR = arrayOf(AllPassFilter(579), AllPassFilter(464))

    @Volatile private var params = DspParams()
    private var preampLinear = 1f
    private var rmsEnv = 0.25f

    // Real-Time FFT & Visualizer Analysis buffers
    private val fftSize = 1024
    private val analysisRing = FloatArray(fftSize)
    private var analysisWriteIdx = 0
    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val fftRe = FloatArray(fftSize)
    private val fftIm = FloatArray(fftSize)
    private val smoothedBands = FloatArray(32)
    private val peakCaps = FloatArray(32)
    private var vuL = 0f
    private var vuR = 0f

    @Volatile var latestSpectrum: FloatArray = FloatArray(32)
        private set
    @Volatile var latestPeakCaps: FloatArray = FloatArray(32)
        private set
    @Volatile var latestWaveform: FloatArray = FloatArray(128)
        private set
    @Volatile var latestVuLeft: Float = 0f
        private set
    @Volatile var latestVuRight: Float = 0f
        private set

    init {
        updateParams(DspParams())
    }

    fun updateParams(newParams: DspParams) {
        params = newParams
        preampLinear = 10.0.pow(newParams.preampDb / 20.0).toFloat()
        for (i in 0 until 10) {
            val gain = if (newParams.eqEnabled) newParams.bandsDb.getOrElse(i) { 0f } else 0f
            eqBands[i].setPeaking(Aura10BandFreqs[i], sampleRate, 1.41f, gain)
        }
        val bassDb = if (newParams.eqEnabled) newParams.bassBoost.coerceIn(0f, 1f) * 9.5f else 0f
        bassShelf.setLowShelf(85f, sampleRate, bassDb)
    }

    fun resetState() {
        eqBands.forEach { it.reset() }
        bassShelf.reset()
        combsL.forEach { it.clear() }
        combsR.forEach { it.clear() }
        allPassL.forEach { it.clear() }
        allPassR.forEach { it.clear() }
        smoothedBands.fill(0f)
        peakCaps.fill(0f)
        vuL = 0f; vuR = 0f
        latestSpectrum = FloatArray(32)
        latestPeakCaps = FloatArray(32)
        latestWaveform = FloatArray(128)
        latestVuLeft = 0f; latestVuRight = 0f
    }

    /**
     * Processes a stereo interleaved float buffer (frameCount * 2 samples) in-place,
     * writes 16-bit little-endian PCM bytes to outBytes, and updates real-time FFT/VU telemetry.
     */
    fun processStereoBuffer(
        interleaved: FloatArray,
        frameCount: Int,
        outBytes: ByteArray
    ) {
        val p = params
        val eqOn = p.eqEnabled
        val vol = p.volume.coerceIn(0f, 1f)
        val bal = p.stereoBalance.coerceIn(-1f, 1f)
        val leftBal = if (bal > 0f) 1f - bal else 1f
        val rightBal = if (bal < 0f) 1f + bal else 1f
        val wide = if (eqOn) (1f + p.stereoWidener.coerceIn(0f, 1f) * 0.85f) else 1f
        val rev = if (eqOn) p.reverb else ReverbPreset.OFF
        val revWet = rev.wetMix
        val revFb = 0.72f + rev.roomSize * 0.21f
        val revDamp = 0.25f

        var peakBlockL = 0f
        var peakBlockR = 0f
        var outByteIdx = 0

        for (f in 0 until frameCount) {
            var l = interleaved[f * 2]
            var r = interleaved[f * 2 + 1]

            // 1. Preamp + 10-Band Parametric Graphic EQ + Low-Shelf Bass Boost
            if (eqOn) {
                l *= preampLinear
                r *= preampLinear
                for (b in 0 until 10) {
                    l = eqBands[b].processLeft(l)
                    r = eqBands[b].processRight(r)
                }
                l = bassShelf.processLeft(l)
                r = bassShelf.processRight(r)
            }

            // 2. Mid/Side 3D Stereo Widener
            if (wide > 1.01f && !p.monoDownmix) {
                val mid = (l + r) * 0.5f
                val side = (l - r) * 0.5f * wide
                l = mid + side
                r = mid - side
            }

            // 3. Real Schroeder Studio Reverb (Slowed + Reverb!)
            if (revWet > 0.01f) {
                val inMix = (l + r) * 0.16f
                var wetL = 0f
                var wetR = 0f
                for (c in 0 until 4) {
                    wetL += combsL[c].process(inMix, revFb, revDamp)
                    wetR += combsR[c].process(inMix, revFb, revDamp)
                }
                for (a in 0 until 2) {
                    wetL = allPassL[a].process(wetL)
                    wetR = allPassR[a].process(wetR)
                }
                val dry = 1f - revWet * 0.45f
                l = l * dry + wetL * revWet
                r = r * dry + wetR * revWet
            }

            // 4. Smart Loudness Normalizer + Soft-Knee Limiter
            if (p.smartNormalizer) {
                val inst = maxOf(abs(l), abs(r))
                rmsEnv = rmsEnv * 0.9992f + inst * 0.0008f
                val targetGain = (0.38f / rmsEnv.coerceAtLeast(0.06f)).coerceIn(0.65f, 2.2f)
                l *= targetGain
                r *= targetGain
            }

            // 5. Mono Downmix + Stereo Balance + Master Volume
            if (p.monoDownmix) {
                val mono = (l + r) * 0.5f
                l = mono
                r = mono
            }
            l = tanh((l * leftBal * vol).toDouble()).toFloat()
            r = tanh((r * rightBal * vol).toDouble()).toFloat()

            val al = abs(l)
            val ar = abs(r)
            if (al > peakBlockL) peakBlockL = al
            if (ar > peakBlockR) peakBlockR = ar

            // Feed FFT analysis ring buffer
            analysisRing[analysisWriteIdx] = (l + r) * 0.5f
            analysisWriteIdx = (analysisWriteIdx + 1) % fftSize

            // Convert to 16-bit signed LE PCM
            val sL = (l * 32767f).toInt().coerceIn(-32768, 32767)
            val sR = (r * 32767f).toInt().coerceIn(-32768, 32767)
            outBytes[outByteIdx++] = (sL and 0xFF).toByte()
            outBytes[outByteIdx++] = ((sL shr 8) and 0xFF).toByte()
            outBytes[outByteIdx++] = (sR and 0xFF).toByte()
            outBytes[outByteIdx++] = ((sR shr 8) and 0xFF).toByte()
        }

        vuL = if (peakBlockL > vuL) peakBlockL else vuL * 0.84f
        vuR = if (peakBlockR > vuR) peakBlockR else vuR * 0.84f
        latestVuLeft = vuL.coerceIn(0f, 1f)
        latestVuRight = vuR.coerceIn(0f, 1f)

        computeLiveFftAndOscilloscope()
    }

    private fun computeLiveFftAndOscilloscope() {
        // Copy ring into windowed FFT input & 128-pt oscilloscope snapshot
        val wave = FloatArray(128)
        for (i in 0 until fftSize) {
            val sample = analysisRing[(analysisWriteIdx + i) % fftSize]
            fftRe[i] = sample * hannWindow[i]
            fftIm[i] = 0f
            if (i % 8 == 0) wave[i / 8] = sample
        }
        latestWaveform = wave

        // In-place Cooley-Tukey Radix-2 FFT
        var j = 0
        for (i in 1 until fftSize) {
            var bit = fftSize shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = fftRe[i]; fftRe[i] = fftRe[j]; fftRe[j] = tr
                val ti = fftIm[i]; fftIm[i] = fftIm[j]; fftIm[j] = ti
            }
        }
        var len = 2
        while (len <= fftSize) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < fftSize) {
                var wRe = 1f
                var wIm = 0f
                val half = len shr 1
                for (k in 0 until half) {
                    val uRe = fftRe[i + k]
                    val uIm = fftIm[i + k]
                    val vRe = fftRe[i + k + half] * wRe - fftIm[i + k + half] * wIm
                    val vIm = fftRe[i + k + half] * wIm + fftIm[i + k + half] * wRe
                    fftRe[i + k] = uRe + vRe
                    fftIm[i + k] = uIm + vIm
                    fftRe[i + k + half] = uRe - vRe
                    fftIm[i + k + half] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }

        // Map 512 positive frequency bins logarithmically into 32 crisp Retro LED bands + falling peak caps
        val bands = FloatArray(32)
        val caps = FloatArray(32)
        val maxBin = fftSize / 2 - 1
        for (b in 0 until 32) {
            val f0 = (2.0.pow(b / 31.0 * 9.0)).toInt().coerceIn(1, maxBin)
            val f1 = (2.0.pow((b + 1) / 31.0 * 9.0)).toInt().coerceIn(f0, maxBin)
            var peak = 0f
            for (k in f0..f1) {
                val mag = hypot(fftRe[k].toDouble(), fftIm[k].toDouble()).toFloat() / (fftSize * 0.25f)
                if (mag > peak) peak = mag
            }
            val db = if (peak > 1e-5f) (20.0 * log10(peak.toDouble())).toFloat() else -70f
            val norm = ((db + 52f) / 50f).coerceIn(0f, 1f)
            val smooth = if (norm > smoothedBands[b]) {
                smoothedBands[b] * 0.25f + norm * 0.75f
            } else {
                smoothedBands[b] * 0.72f + norm * 0.28f
            }
            smoothedBands[b] = smooth
            bands[b] = smooth

            val cap = if (smooth >= peakCaps[b]) smooth else (peakCaps[b] - 0.016f).coerceAtLeast(smooth)
            peakCaps[b] = cap
            caps[b] = cap
        }
        latestSpectrum = bands
        latestPeakCaps = caps
    }
}
