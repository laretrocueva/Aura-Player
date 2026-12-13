package com.aura.musicplayer.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import android.os.Build
import com.aura.musicplayer.model.AudioProState
import com.aura.musicplayer.model.DefaultEqPresets
import com.aura.musicplayer.model.ReverbSpace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Flagship Android Hardware DSP & Real-Time FFT Visualizer Engine attached to ExoPlayer's audioSessionId.
 * Supports: Equalizer, BassBoost, 3D Virtualizer, LoudnessEnhancer, PresetReverb (Slowed + Reverb),
 * DynamicsProcessing Smart Normalization/Limiter (API 28+), and live 48-bin FFT spectrum capture.
 */
@Suppress("DEPRECATION")
class AudioEffectsEngine {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var visualizer: Visualizer? = null

    private val _fftBands = MutableStateFlow(FloatArray(48) { 0f })
    val fftBands: StateFlow<FloatArray> = _fftBands.asStateFlow()

    private val _isRealFftActive = MutableStateFlow(false)
    val isRealFftActive: StateFlow<Boolean> = _isRealFftActive.asStateFlow()

    var minLevelMb: Int = -1500
        private set
    var maxLevelMb: Int = 1500
        private set
    var bandFreqLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
        private set
    var isAvailable: Boolean = false
        private set

    fun attachToSession(sessionId: Int, currentState: AudioProState, enableFft: Boolean): AudioProState {
        if (sessionId <= 0) return currentState
        if (sessionId == currentSessionId && equalizer != null) {
            applyAll(currentState)
            setVisualizerEnabled(enableFft)
            return currentState
        }

        release()
        currentSessionId = sessionId

        try {
            val eq = Equalizer(0, sessionId)
            val bands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            minLevelMb = range[0].toInt()
            maxLevelMb = range[1].toInt()
            bandFreqLabels = List(bands) { band ->
                val hz = eq.getCenterFreq(band.toShort()) / 1000
                if (hz >= 1000) {
                    val khz = hz / 1000f
                    if (khz == khz.toInt().toFloat()) "${khz.toInt()}kHz" else String.format("%.1fkHz", khz)
                } else {
                    "${hz}Hz"
                }
            }
            equalizer = eq
            isAvailable = true
        } catch (_: Throwable) {
            isAvailable = false
        }

        try { bassBoost = BassBoost(0, sessionId) } catch (_: Throwable) { bassBoost = null }
        try { virtualizer = Virtualizer(0, sessionId) } catch (_: Throwable) { virtualizer = null }
        try { loudnessEnhancer = LoudnessEnhancer(sessionId) } catch (_: Throwable) { loudnessEnhancer = null }
        try { presetReverb = PresetReverb(0, sessionId) } catch (_: Throwable) { presetReverb = null }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    true, 1,
                    false, 0,
                    true
                ).build()
                val dp = DynamicsProcessing(0, sessionId, cfg)
                val mbc = DynamicsProcessing.Mbc(true, true, 1)
                val band = mbc.getBand(0)
                band.isEnabled = true
                band.cutoffFrequency = 20000f
                band.attackTime = 12f
                band.releaseTime = 140f
                band.ratio = 2.6f
                band.threshold = -18f
                band.kneeWidth = 6f
                band.preGain = 3.5f
                band.postGain = 1.5f
                dp.setMbcAllChannelsTo(mbc)

                val limiter = DynamicsProcessing.Limiter(true, true, 0, 4f, 60f, 10f, -1.0f, 0f)
                dp.setLimiterAllChannelsTo(limiter)
                dynamicsProcessing = dp
            } catch (_: Throwable) {
                dynamicsProcessing = null
            }
        }

        if (enableFft) {
            initVisualizer(sessionId)
        }

        val normalizedLevels = if (currentState.bandLevelsMb.size == bandFreqLabels.size) {
            currentState.bandLevelsMb
        } else {
            val preset = DefaultEqPresets.firstOrNull { it.name == currentState.activePreset }
                ?: DefaultEqPresets.first()
            mapPresetCurveToBands(preset.curve, bandFreqLabels.size, minLevelMb, maxLevelMb)
        }

        val updated = currentState.copy(
            eqAvailable = isAvailable,
            bandFreqLabels = bandFreqLabels,
            bandLevelsMb = normalizedLevels,
            minLevelMb = minLevelMb,
            maxLevelMb = maxLevelMb
        )
        applyAll(updated)
        return updated
    }

    fun setVisualizerEnabled(enable: Boolean) {
        if (!enable) {
            try { visualizer?.enabled = false } catch (_: Throwable) {}
            _isRealFftActive.value = false
            return
        }
        if (visualizer == null && currentSessionId > 0) {
            initVisualizer(currentSessionId)
        } else {
            try {
                visualizer?.enabled = true
                _isRealFftActive.value = visualizer != null
            } catch (_: Throwable) {
                _isRealFftActive.value = false
            }
        }
    }

    private fun initVisualizer(sessionId: Int) {
        try {
            visualizer?.release()
            val v = Visualizer(sessionId)
            val range = Visualizer.getCaptureSizeRange()
            v.captureSize = range[1].coerceAtMost(1024).coerceAtLeast(range[0])
            val prevBands = FloatArray(48)
            v.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) = Unit

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (fft == null || fft.size < 4) return
                        val nBins = fft.size / 2
                        val out = FloatArray(48)
                        for (i in 0 until 48) {
                            // Logarithmic frequency mapping for musical low/mid/high balance
                            val startBin = (1 + (i * i * nBins) / (48 * 48)).coerceIn(1, nBins - 1)
                            val endBin = (1 + ((i + 1) * (i + 1) * nBins) / (48 * 48)).coerceIn(startBin, nBins - 1)
                            var maxMag = 0f
                            for (b in startBin..endBin) {
                                val re = fft[b * 2].toFloat()
                                val im = fft[b * 2 + 1].toFloat()
                                val mag = hypot(re.toDouble(), im.toDouble()).toFloat()
                                if (mag > maxMag) maxMag = mag
                            }
                            val dbNorm = if (maxMag > 1f) {
                                (log10(maxMag.toDouble()).toFloat() / 2.15f).coerceIn(0f, 1f)
                            } else 0f
                            // Smooth exponential decay so visuals glide fluidly
                            val smoothed = prevBands[i] * 0.42f + dbNorm * 0.58f
                            prevBands[i] = smoothed
                            out[i] = smoothed
                        }
                        _fftBands.value = out
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                false,
                true
            )
            v.enabled = true
            visualizer = v
            _isRealFftActive.value = true
        } catch (_: Throwable) {
            visualizer = null
            _isRealFftActive.value = false
        }
    }

    fun applyAll(state: AudioProState) {
        try {
            equalizer?.let { eq ->
                eq.enabled = state.eqEnabled
                val count = eq.numberOfBands.toInt()
                for (i in 0 until count) {
                    val lvl = state.bandLevelsMb.getOrElse(i) { 0 }
                        .coerceIn(minLevelMb, maxLevelMb)
                        .toShort()
                    eq.setBandLevel(i.toShort(), lvl)
                }
            }
        } catch (_: Throwable) {}

        try {
            bassBoost?.let { bb ->
                val strength = (state.bassBoostStrength.coerceIn(0f, 1f) * 1000f).roundToInt().toShort()
                bb.enabled = state.eqEnabled && strength > 0
                if (bb.strengthSupported) bb.setStrength(strength)
            }
        } catch (_: Throwable) {}

        try {
            virtualizer?.let { virt ->
                val strength = (state.virtualizerStrength.coerceIn(0f, 1f) * 1000f).roundToInt().toShort()
                virt.enabled = state.eqEnabled && strength > 0
                if (virt.strengthSupported) virt.setStrength(strength)
            }
        } catch (_: Throwable) {}

        try {
            loudnessEnhancer?.let { le ->
                val gain = state.loudnessGainMb.coerceIn(0, 1000)
                le.enabled = state.eqEnabled && gain > 0
                le.setTargetGain(gain)
            }
        } catch (_: Throwable) {}

        try {
            presetReverb?.let { rv ->
                val on = state.eqEnabled && state.reverbSpace != ReverbSpace.OFF
                rv.preset = state.reverbSpace.androidPreset
                rv.enabled = on
            }
        } catch (_: Throwable) {}

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                dynamicsProcessing?.enabled = state.eqEnabled && state.smartNormalization
            } catch (_: Throwable) {}
        }
    }

    fun mapPresetCurveToBands(
        curve: List<Float>,
        bandCount: Int,
        minMb: Int,
        maxMb: Int
    ): List<Int> {
        if (bandCount <= 0) return emptyList()
        val halfSpan = ((maxMb - minMb) / 2f) * 0.78f
        return List(bandCount) { idx ->
            val pos = if (bandCount == 1) 0f else idx.toFloat() / (bandCount - 1)
            val curvePos = pos * (curve.size - 1)
            val lo = curvePos.toInt().coerceIn(0, curve.size - 1)
            val hi = (lo + 1).coerceIn(0, curve.size - 1)
            val frac = curvePos - lo
            val interpolated = curve[lo] * (1f - frac) + curve[hi] * frac
            (interpolated * halfSpan).roundToInt().coerceIn(minMb, maxMb)
        }
    }

    fun release() {
        try { visualizer?.enabled = false; visualizer?.release() } catch (_: Throwable) {}
        try { equalizer?.release() } catch (_: Throwable) {}
        try { bassBoost?.release() } catch (_: Throwable) {}
        try { virtualizer?.release() } catch (_: Throwable) {}
        try { loudnessEnhancer?.release() } catch (_: Throwable) {}
        try { presetReverb?.release() } catch (_: Throwable) {}
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try { dynamicsProcessing?.release() } catch (_: Throwable) {}
        }
        visualizer = null
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        presetReverb = null
        dynamicsProcessing = null
        currentSessionId = 0
        _isRealFftActive.value = false
    }
}
