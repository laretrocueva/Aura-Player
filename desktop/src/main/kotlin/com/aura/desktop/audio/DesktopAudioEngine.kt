package com.aura.desktop.audio

import com.aura.desktop.model.DesktopTrack
import com.aura.desktop.model.DspParams
import javazoom.jl.decoder.Bitstream
import javazoom.jl.decoder.Decoder
import javazoom.jl.decoder.SampleBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jflac.FLACDecoder
import org.jflac.PCMProcessor
import org.jflac.metadata.StreamInfo
import org.jflac.util.ByteData
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ArrayBlockingQueue
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Cross-platform Pure-JVM Audio Engine for Windows, macOS & Linux.
 * - Plays WAV, MP3, OGG, FLAC, and live HTTP/HTTPS MP3 Radio Streams
 * - Runs all audio through StudioDspChain (10-band EQ, Reverb, Bass Boost, 3D Widener, Normalizer, Balance, Mono)
 * - Supports instant waveform seeking, varispeed Speed/Pitch, Tape-Stop turntable spin-down,
 *   Skip Silence, A-B Loop, Dual-Stream Equal-Power Crossfade, and 60fps real-time FFT/Oscilloscope/VU!
 */
class DesktopAudioEngine {

    companion object {
        const val SAMPLE_RATE = 44100
        const val CHANNELS = 2
        const val BLOCK_FRAMES = 1024
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val dsp = StudioDspChain(SAMPLE_RATE.toFloat())

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _isCrossfading = MutableStateFlow(false)
    val isCrossfading: StateFlow<Boolean> = _isCrossfading.asStateFlow()

    private val _waveformEnvelope = MutableStateFlow<List<Float>>(emptyList())
    val waveformEnvelope: StateFlow<List<Float>> = _waveformEnvelope.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    var onTrackFinished: (() -> Unit)? = null
    var onAutoCrossfadeTrigger: (() -> Unit)? = null

    @Volatile private var dspParams = DspParams()
    @Volatile private var abLoopStartMs: Long? = null
    @Volatile private var abLoopEndMs: Long? = null

    // Primary decoded track stereo PCM (interleaved L, R at 44100 Hz)
    @Volatile private var primaryPcm: ShortArray = ShortArray(0)
    @Volatile private var primaryTotalFrames: Int = 0
    @Volatile private var primaryCursor: Double = 0.0
    @Volatile private var isLiveStream: Boolean = false
    @Volatile private var crossfadeTriggered: Boolean = false

    // Outgoing crossfade tail PCM
    @Volatile private var outgoingPcm: ShortArray? = null
    @Volatile private var outgoingTotalFrames: Int = 0
    @Volatile private var outgoingCursor: Double = 0.0
    @Volatile private var crossfadeProgress: Float = 1f
    @Volatile private var crossfadeStepPerFrame: Float = 0f

    // Tape-stop smooth turntable deceleration
    @Volatile private var tapeStopActive: Boolean = false
    @Volatile private var tapeStopRate: Float = 1f
    @Volatile private var tapeStopFinishAction: Int = 0 // 1 = pause, 2 = stop

    // Radio live stream PCM queue
    private val streamQueue = ArrayBlockingQueue<FloatArray>(48)
    private var streamReaderJob: Job? = null
    private var loadJob: Job? = null
    private var playbackJob: Job? = null
    private var audioLine: SourceDataLine? = null

    init {
        startAudioOutputLoop()
    }

    fun updateDsp(params: DspParams) {
        dspParams = params
        dsp.updateParams(params)
    }

    fun setAbLoop(startMs: Long?, endMs: Long?) {
        abLoopStartMs = startMs
        abLoopEndMs = endMs
    }

    fun loadAndPlay(track: DesktopTrack, useCrossfade: Boolean = false, startPositionMs: Long = 0L) {
        loadJob?.cancel()
        streamReaderJob?.cancel()
        streamQueue.clear()
        tapeStopActive = false
        tapeStopRate = 1f
        crossfadeTriggered = false

        val canCrossfade = useCrossfade &&
            dspParams.crossfadeSeconds > 0 &&
            !track.isStream &&
            !isLiveStream &&
            _isPlaying.value &&
            primaryTotalFrames > SAMPLE_RATE * 2

        if (canCrossfade) {
            outgoingPcm = primaryPcm
            outgoingTotalFrames = primaryTotalFrames
            outgoingCursor = primaryCursor
            crossfadeProgress = 0f
            crossfadeStepPerFrame = 1f / (dspParams.crossfadeSeconds * SAMPLE_RATE).coerceAtLeast(1)
            _isCrossfading.value = true
        } else {
            outgoingPcm = null
            crossfadeProgress = 1f
            _isCrossfading.value = false
        }

        if (track.isStream) {
            isLiveStream = true
            primaryPcm = ShortArray(0)
            primaryTotalFrames = 0
            primaryCursor = 0.0
            _durationMs.value = 0L
            _positionMs.value = 0L
            _waveformEnvelope.value = List(60) { i ->
                (0.28f + 0.55f * abs(kotlin.math.sin(i * 0.45))).toFloat()
            }
            _isPaused.value = false
            _isPlaying.value = true
            startRadioStreamDecoder(track.pathOrUrl)
            return
        }

        isLiveStream = false
        loadJob = scope.launch {
            _statusMessage.value = "Cargando ${track.title}..."
            val file = File(track.pathOrUrl)
            if (!file.exists()) {
                _statusMessage.value = "Archivo no encontrado: ${file.name}"
                return@launch
            }
            try {
                val decoded = decodeLocalFileToStereo44k(file)
                if (!isActive) return@launch
                if (decoded.isEmpty()) {
                    _statusMessage.value = "Formato no soportado o archivo vacío"
                    return@launch
                }
                val frames = decoded.size / 2
                primaryPcm = decoded
                primaryTotalFrames = frames
                val durMs = (frames * 1000L) / SAMPLE_RATE
                _durationMs.value = durMs
                val startFrame = ((startPositionMs.coerceIn(0L, durMs) * SAMPLE_RATE) / 1000.0)
                primaryCursor = startFrame
                _positionMs.value = startPositionMs.coerceIn(0L, durMs)
                _waveformEnvelope.value = computeWaveformEnvelope(decoded, 64)
                _isPaused.value = false
                _isPlaying.value = true
                _statusMessage.value = null
            } catch (t: Throwable) {
                _statusMessage.value = "Error decodificando: ${t.message}"
            }
        }
    }

    fun togglePlayPause() {
        if (_isPlaying.value) {
            if (dspParams.tapeStopEffect && !isLiveStream) {
                tapeStopActive = true
                tapeStopRate = 1f
                tapeStopFinishAction = 1
            } else {
                _isPlaying.value = false
                _isPaused.value = true
            }
        } else if (primaryTotalFrames > 0 || isLiveStream) {
            tapeStopActive = false
            tapeStopRate = 1f
            _isPaused.value = false
            _isPlaying.value = true
        }
    }

    fun pauseImmediate() {
        tapeStopActive = false
        _isPlaying.value = false
        _isPaused.value = true
    }

    fun stop() {
        if (_isPlaying.value && dspParams.tapeStopEffect && !isLiveStream) {
            tapeStopActive = true
            tapeStopRate = 1f
            tapeStopFinishAction = 2
        } else {
            finishStop()
        }
    }

    private fun finishStop() {
        streamReaderJob?.cancel()
        streamQueue.clear()
        outgoingPcm = null
        _isCrossfading.value = false
        tapeStopActive = false
        _isPlaying.value = false
        _isPaused.value = false
        primaryCursor = 0.0
        _positionMs.value = 0L
        dsp.resetState()
    }

    fun seekTo(ms: Long) {
        if (isLiveStream || primaryTotalFrames <= 0) return
        val dur = _durationMs.value.coerceAtLeast(1L)
        val clamped = ms.coerceIn(0L, dur)
        primaryCursor = (clamped * SAMPLE_RATE) / 1000.0
        _positionMs.value = clamped
    }

    fun getCurrentPcmSnapshot(): ShortArray = primaryPcm

    private fun startAudioOutputLoop() {
        playbackJob = scope.launch {
            val format = AudioFormat(SAMPLE_RATE.toFloat(), 16, CHANNELS, true, false)
            val info = DataLine.Info(SourceDataLine::class.java, format)
            val line = try {
                (AudioSystem.getLine(info) as SourceDataLine).apply {
                    open(format, BLOCK_FRAMES * 4 * 6)
                    start()
                }
            } catch (t: Throwable) {
                _statusMessage.value = "No se encontró salida de audio: ${t.message}"
                return@launch
            }
            audioLine = line

            val mixBuf = FloatArray(BLOCK_FRAMES * 2)
            val pcmOut = ByteArray(BLOCK_FRAMES * 4)

            while (isActive) {
                if (!_isPlaying.value) {
                    delay(20L)
                    continue
                }

                if (isLiveStream) {
                    val block = streamQueue.poll()
                    if (block != null) {
                        val frames = (block.size / 2).coerceAtMost(BLOCK_FRAMES)
                        dsp.processStereoBuffer(block, frames, pcmOut)
                        line.write(pcmOut, 0, frames * 4)
                    } else {
                        delay(15L)
                    }
                    continue
                }

                val pcm = primaryPcm
                val total = primaryTotalFrames
                if (total <= 0) {
                    delay(25L)
                    continue
                }

                val baseRate = (dspParams.speed * dspParams.pitch).coerceIn(0.35f, 2.8f).toDouble()
                var trackEnded = false
                val loopA = abLoopStartMs?.let { (it * SAMPLE_RATE) / 1000.0 }
                val loopB = abLoopEndMs?.let { (it * SAMPLE_RATE) / 1000.0 }

                for (f in 0 until BLOCK_FRAMES) {
                    var step = baseRate
                    if (tapeStopActive) {
                        tapeStopRate = (tapeStopRate - 0.000075f).coerceAtLeast(0f)
                        step *= tapeStopRate
                        if (tapeStopRate <= 0.01f) {
                            tapeStopActive = false
                            if (tapeStopFinishAction == 2) finishStop()
                            else {
                                _isPlaying.value = false
                                _isPaused.value = true
                            }
                            mixBuf[f * 2] = 0f
                            mixBuf[f * 2 + 1] = 0f
                            continue
                        }
                    }

                    // Sample interpolation for buttery Speed/Pitch & Tape-Stop
                    val idx0 = primaryCursor.toInt()
                    var l = 0f
                    var r = 0f
                    if (idx0 in 0 until total) {
                        val idx1 = (idx0 + 1).coerceAtMost(total - 1)
                        val frac = (primaryCursor - idx0).toFloat()
                        l = (pcm[idx0 * 2] * (1f - frac) + pcm[idx1 * 2] * frac) / 32768f
                        r = (pcm[idx0 * 2 + 1] * (1f - frac) + pcm[idx1 * 2 + 1] * frac) / 32768f

                        // Skip Silence boost when frame is virtually silent
                        val silenceBoost = if (dspParams.skipSilence && abs(l) < 0.004f && abs(r) < 0.004f) 4.0 else 1.0
                        primaryCursor += step * silenceBoost

                        // Enforce A-B Loop
                        if (loopA != null && loopB != null && loopB > loopA + SAMPLE_RATE * 0.5 && primaryCursor >= loopB) {
                            primaryCursor = loopA
                        }
                    } else {
                        trackEnded = true
                    }

                    // Dual-Stream Equal-Power Crossfade mix
                    val outPcm = outgoingPcm
                    if (outPcm != null && crossfadeProgress < 1f) {
                        val oIdx = outgoingCursor.toInt()
                        if (oIdx in 0 until outgoingTotalFrames) {
                            val oL = outPcm[oIdx * 2] / 32768f
                            val oR = outPcm[oIdx * 2 + 1] / 32768f
                            outgoingCursor += baseRate
                            val inGain = sqrt(crossfadeProgress.coerceIn(0f, 1f))
                            val outGain = sqrt((1f - crossfadeProgress).coerceIn(0f, 1f))
                            l = l * inGain + oL * outGain
                            r = r * inGain + oR * outGain
                        }
                        crossfadeProgress += crossfadeStepPerFrame
                        if (crossfadeProgress >= 1f) {
                            outgoingPcm = null
                            _isCrossfading.value = false
                        }
                    }

                    mixBuf[f * 2] = l
                    mixBuf[f * 2 + 1] = r
                }

                dsp.processStereoBuffer(mixBuf, BLOCK_FRAMES, pcmOut)
                line.write(pcmOut, 0, BLOCK_FRAMES * 4)

                val posMs = ((primaryCursor / SAMPLE_RATE) * 1000.0).toLong().coerceIn(0L, _durationMs.value)
                _positionMs.value = posMs

                // Auto-Crossfade check before track end
                val cfSec = dspParams.crossfadeSeconds
                if (cfSec > 0 && !crossfadeTriggered && loopB == null) {
                    val remaining = _durationMs.value - posMs
                    if (_durationMs.value > (cfSec * 1000L + 2000L) && remaining in 250L..(cfSec * 1000L)) {
                        crossfadeTriggered = true
                        onAutoCrossfadeTrigger?.invoke()
                    }
                }

                if (trackEnded) {
                    _isPlaying.value = false
                    onTrackFinished?.invoke()
                }
            }
        }
    }

    private fun startRadioStreamDecoder(urlStr: String) {
        streamReaderJob = scope.launch {
            _statusMessage.value = "Conectando a radio..."
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "Aura-Player-Ultimate/2.2")
                    instanceFollowRedirects = true
                }
                val stream = BufferedInputStream(conn.inputStream, 32768)
                val bitstream = Bitstream(stream)
                val decoder = Decoder()
                _statusMessage.value = null

                var acc = FloatArray(BLOCK_FRAMES * 2)
                var accIdx = 0

                while (isActive && isLiveStream) {
                    val header = bitstream.readFrame() ?: break
                    val output = decoder.decodeFrame(header, bitstream) as SampleBuffer
                    val raw = output.buffer
                    val len = output.bufferLength
                    val ch = output.channelCount.coerceAtLeast(1)

                    var i = 0
                    while (i < len) {
                        val l = raw[i] / 32768f
                        val r = if (ch >= 2 && i + 1 < len) raw[i + 1] / 32768f else l
                        acc[accIdx++] = l
                        acc[accIdx++] = r
                        if (accIdx >= acc.size) {
                            while (isActive && !streamQueue.offer(acc)) {
                                delay(10L)
                            }
                            acc = FloatArray(BLOCK_FRAMES * 2)
                            accIdx = 0
                        }
                        i += ch
                    }
                    bitstream.closeFrame()
                }
                bitstream.close()
            } catch (t: Throwable) {
                if (isActive) _statusMessage.value = "Stream desconectado: ${t.message}"
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun decodeLocalFileToStereo44k(file: File): ShortArray {
        val ext = file.extension.lowercase()
        return when (ext) {
            "mp3" -> decodeMp3WithJLayer(file)
            "flac" -> decodeFlac(file)
            else -> decodeViaAudioSystem(file)
        }
    }

    private fun decodeMp3WithJLayer(file: File): ShortArray {
        val out = ByteArrayOutputStream(2_000_000)
        var srcRate = SAMPLE_RATE
        var srcChannels = 2
        BufferedInputStream(FileInputStream(file), 65536).use { bis ->
            val bitstream = Bitstream(bis)
            val decoder = Decoder()
            while (true) {
                val header = bitstream.readFrame() ?: break
                val sb = decoder.decodeFrame(header, bitstream) as SampleBuffer
                srcRate = sb.sampleFrequency
                srcChannels = sb.channelCount.coerceAtLeast(1)
                val buf = sb.buffer
                val len = sb.bufferLength
                for (i in 0 until len) {
                    val v = buf[i].toInt()
                    out.write(v and 0xFF)
                    out.write((v shr 8) and 0xFF)
                }
                bitstream.closeFrame()
            }
            bitstream.close()
        }
        return normalizePcmBytesToStereo44k(out.toByteArray(), srcRate, srcChannels)
    }

    private fun decodeFlac(file: File): ShortArray {
        val out = ByteArrayOutputStream(4_000_000)
        var srcRate = SAMPLE_RATE
        var srcChannels = 2
        FileInputStream(file).use { fis ->
            val decoder = FLACDecoder(fis)
            decoder.addPCMProcessor(object : PCMProcessor {
                override fun processStreamInfo(streamInfo: StreamInfo) {
                    srcRate = streamInfo.sampleRate
                    srcChannels = streamInfo.channels
                }
                override fun processPCM(pcm: ByteData) {
                    out.write(pcm.data, 0, pcm.len)
                }
            })
            decoder.decode()
        }
        return normalizePcmBytesToStereo44k(out.toByteArray(), srcRate, srcChannels)
    }

    private fun decodeViaAudioSystem(file: File): ShortArray {
        AudioSystem.getAudioInputStream(file).use { rawIn ->
            val base = rawIn.format
            val decodedFmt = AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                base.sampleRate.takeIf { it > 0 } ?: SAMPLE_RATE.toFloat(),
                16,
                base.channels.coerceIn(1, 2),
                base.channels.coerceIn(1, 2) * 2,
                base.sampleRate.takeIf { it > 0 } ?: SAMPLE_RATE.toFloat(),
                false
            )
            AudioSystem.getAudioInputStream(decodedFmt, rawIn).use { pcmIn ->
                val bytes = pcmIn.readBytes()
                return normalizePcmBytesToStereo44k(
                    bytes,
                    decodedFmt.sampleRate.roundToInt(),
                    decodedFmt.channels
                )
            }
        }
    }

    private fun normalizePcmBytesToStereo44k(bytes: ByteArray, srcRate: Int, srcChannels: Int): ShortArray {
        val ch = srcChannels.coerceIn(1, 2)
        val srcFrames = bytes.size / (2 * ch)
        if (srcFrames <= 0) return ShortArray(0)

        val srcStereo = ShortArray(srcFrames * 2)
        var bIdx = 0
        for (f in 0 until srcFrames) {
            val l = ((bytes[bIdx].toInt() and 0xFF) or (bytes[bIdx + 1].toInt() shl 8)).toShort()
            bIdx += 2
            val r = if (ch == 2) {
                val rv = ((bytes[bIdx].toInt() and 0xFF) or (bytes[bIdx + 1].toInt() shl 8)).toShort()
                bIdx += 2
                rv
            } else l
            srcStereo[f * 2] = l
            srcStereo[f * 2 + 1] = r
        }

        if (srcRate == SAMPLE_RATE || srcRate <= 0) return srcStereo

        // Linear resample to 44100 Hz
        val ratio = srcRate.toDouble() / SAMPLE_RATE.toDouble()
        val dstFrames = (srcFrames / ratio).toInt().coerceAtLeast(1)
        val dst = ShortArray(dstFrames * 2)
        for (i in 0 until dstFrames) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceIn(0, srcFrames - 1)
            val i1 = (i0 + 1).coerceAtMost(srcFrames - 1)
            val frac = (pos - i0).toFloat()
            dst[i * 2] = (srcStereo[i0 * 2] * (1f - frac) + srcStereo[i1 * 2] * frac).toInt().toShort()
            dst[i * 2 + 1] = (srcStereo[i0 * 2 + 1] * (1f - frac) + srcStereo[i1 * 2 + 1] * frac).toInt().toShort()
        }
        return dst
    }

    private fun computeWaveformEnvelope(pcm: ShortArray, bars: Int): List<Float> {
        val totalFrames = pcm.size / 2
        if (totalFrames <= 0) return List(bars) { 0.3f }
        val step = (totalFrames / bars).coerceAtLeast(1)
        val raw = FloatArray(bars)
        for (b in 0 until bars) {
            val start = b * step
            val end = ((b + 1) * step).coerceAtMost(totalFrames)
            var sum = 0.0
            val stride = ((end - start) / 64).coerceAtLeast(1)
            var count = 0
            var f = start
            while (f < end) {
                sum += (abs(pcm[f * 2].toInt()) + abs(pcm[f * 2 + 1].toInt())) * 0.5
                count++
                f += stride
            }
            raw[b] = if (count > 0) (sum / count).toFloat() else 0f
        }
        val max = raw.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        return raw.map { (0.15f + 0.85f * (it / max)).coerceIn(0.15f, 1f) }
    }

    fun release() {
        loadJob?.cancel()
        streamReaderJob?.cancel()
        playbackJob?.cancel()
        try { audioLine?.stop(); audioLine?.close() } catch (_: Throwable) {}
    }
}
