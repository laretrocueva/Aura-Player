package com.aura.musicplayer.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.aura.musicplayer.MainActivity
import com.aura.musicplayer.data.ArtworkAndColorExtractor
import com.aura.musicplayer.model.AudioProState
import com.aura.musicplayer.model.OutputDeviceType
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.widget.AuraAppWidgetProvider
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object AuraPlaybackController {
    internal var service: AuraPlaybackService? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentMediaId = MutableStateFlow<String?>(null)
    val currentMediaId: StateFlow<String?> = _currentMediaId.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _isCrossfading = MutableStateFlow(false)
    val isCrossfading: StateFlow<Boolean> = _isCrossfading.asStateFlow()

    private val _outputDevice = MutableStateFlow(OutputDeviceType.SPEAKER)
    val outputDevice: StateFlow<OutputDeviceType> = _outputDevice.asStateFlow()

    private val _fftBands = MutableStateFlow(FloatArray(48) { 0f })
    val fftBands: StateFlow<FloatArray> = _fftBands.asStateFlow()

    private val _isRealFftActive = MutableStateFlow(false)
    val isRealFftActive: StateFlow<Boolean> = _isRealFftActive.asStateFlow()

    internal var onTrackEndedCallback: (() -> Unit)? = null
    internal var onWidgetNextRequested: (() -> Unit)? = null
    internal var onWidgetPrevRequested: (() -> Unit)? = null
    internal var onWidgetPlayPauseRequested: (() -> Unit)? = null

    internal fun updatePlaybackState(
        isPlaying: Boolean,
        mediaId: String?,
        positionMs: Long,
        durationMs: Long,
        sessionId: Int
    ) {
        _isPlaying.value = isPlaying
        _currentMediaId.value = mediaId
        _positionMs.value = positionMs
        _durationMs.value = durationMs
        if (sessionId > 0) _audioSessionId.value = sessionId
    }

    internal fun setCrossfading(active: Boolean) {
        _isCrossfading.value = active
    }

    internal fun updateOutputDevice(type: OutputDeviceType) {
        _outputDevice.value = type
    }

    internal fun updateFft(bands: FloatArray, realActive: Boolean) {
        _fftBands.value = bands
        _isRealFftActive.value = realActive
    }
}

class AuraPlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var primaryPlayer: ExoPlayer
    private lateinit var crossfadeTailPlayer: ExoPlayer
    private val stereoProcessor = StereoBalanceMonoProcessor()
    private var mediaSession: MediaSession? = null
    private lateinit var audioManager: AudioManager
    private var deviceCallback: AudioDeviceCallback? = null

    val effectsEngine = AudioEffectsEngine()
    private var lastAudioProState = AudioProState()
    private var fftPermissionGranted = false
    private var crossfadeJob: Job? = null
    private var sleepFadeJob: Job? = null
    private var positionPollerJob: Job? = null
    private var currentTrack: Track? = null
    private var crossfadeTriggeredForTrackId: String? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Custom RenderersFactory attaching our real-time Stereo Balance + Mono AudioProcessor
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(stereoProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }

        primaryPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        crossfadeTailPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, false)
            .build()

        primaryPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncState()
                updateHomeWidget()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncState()
                if (playbackState == Player.STATE_ENDED) {
                    AuraPlaybackController.onTrackEndedCallback?.invoke()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    lastAudioProState = effectsEngine.attachToSession(
                        audioSessionId,
                        lastAudioProState,
                        fftPermissionGranted
                    )
                    syncState()
                }
            }
        })

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // ForwardingPlayer exposes Next/Prev commands to Android Lockscreen & Bluetooth headsets
        val sessionPlayer = object : ForwardingPlayer(primaryPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .addAll(
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                    )
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun hasNextMediaItem(): Boolean = true
            override fun hasPreviousMediaItem(): Boolean = true

            override fun seekToNext() {
                AuraPlaybackController.onWidgetNextRequested?.invoke()
            }

            override fun seekToNextMediaItem() {
                AuraPlaybackController.onWidgetNextRequested?.invoke()
            }

            override fun seekToPrevious() {
                AuraPlaybackController.onWidgetPrevRequested?.invoke()
            }

            override fun seekToPreviousMediaItem() {
                AuraPlaybackController.onWidgetPrevRequested?.invoke()
            }
        }

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(openAppIntent)
            .build()

        AuraPlaybackController.service = this

        if (primaryPlayer.audioSessionId > 0) {
            lastAudioProState = effectsEngine.attachToSession(
                primaryPlayer.audioSessionId,
                lastAudioProState,
                fftPermissionGranted
            )
        }

        registerAudioDeviceMonitor()
        observeFftStream()
        startPositionPoller()
    }

    private fun registerAudioDeviceMonitor() {
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                AuraPlaybackController.updateOutputDevice(detectCurrentOutputDevice())
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                AuraPlaybackController.updateOutputDevice(detectCurrentOutputDevice())
            }
        }
        deviceCallback = cb
        audioManager.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
        AuraPlaybackController.updateOutputDevice(detectCurrentOutputDevice())
    }

    fun detectCurrentOutputDevice(): OutputDeviceType {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasBluetooth = outputs.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (hasBluetooth) return OutputDeviceType.BLUETOOTH

        val hasWired = outputs.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        if (hasWired) return OutputDeviceType.WIRED

        return OutputDeviceType.SPEAKER
    }

    private fun observeFftStream() {
        serviceScope.launch {
            effectsEngine.fftBands.collect { bands ->
                AuraPlaybackController.updateFft(bands, effectsEngine.isRealFftActive.value)
            }
        }
    }

    fun setFftPermissionGranted(granted: Boolean) {
        fftPermissionGranted = granted
        effectsEngine.setVisualizerEnabled(granted)
        AuraPlaybackController.updateFft(effectsEngine.fftBands.value, effectsEngine.isRealFftActive.value)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!primaryPlayer.playWhenReady || primaryPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        AuraPlaybackController.service = null
        deviceCallback?.let { audioManager.unregisterAudioDeviceCallback(it) }
        positionPollerJob?.cancel()
        crossfadeJob?.cancel()
        sleepFadeJob?.cancel()
        effectsEngine.release()
        mediaSession?.release()
        mediaSession = null
        crossfadeTailPlayer.release()
        primaryPlayer.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    fun playTrack(
        track: Track,
        useCrossfade: Boolean,
        crossfadeSec: Int,
        speed: Float,
        pitch: Float
    ) {
        sleepFadeJob?.cancel()
        val outgoingTrack = currentTrack
        val outgoingPos = primaryPlayer.currentPosition
        val outgoingWasPlaying = primaryPlayer.isPlaying

        currentTrack = track
        crossfadeTriggeredForTrackId = null

        val newItem = buildMediaItem(track)
        val shouldCrossfade = useCrossfade && crossfadeSec > 0 &&
            outgoingTrack != null && !outgoingTrack.isStream && !track.isStream &&
            outgoingTrack.id != track.id && outgoingWasPlaying && outgoingPos > 500L

        if (shouldCrossfade) {
            performDualPlayerCrossfade(
                outgoingTrack = outgoingTrack!!,
                outgoingPosMs = outgoingPos,
                incomingItem = newItem,
                crossfadeSec = crossfadeSec,
                speed = speed,
                pitch = pitch
            )
        } else {
            crossfadeJob?.cancel()
            crossfadeTailPlayer.stop()
            AuraPlaybackController.setCrossfading(false)

            primaryPlayer.volume = 1f
            primaryPlayer.setMediaItem(newItem)
            primaryPlayer.playbackParameters = if (track.isStream) {
                PlaybackParameters(1.0f, 1.0f)
            } else {
                PlaybackParameters(speed, pitch)
            }
            primaryPlayer.prepare()
            primaryPlayer.play()
        }
        syncState()
        updateHomeWidget()
        attachLockscreenArtwork(track)
    }

    private fun attachLockscreenArtwork(track: Track) {
        serviceScope.launch {
            try {
                val bmp = ArtworkAndColorExtractor.loadArtwork(this@AuraPlaybackService, track)
                if (currentTrack?.id != track.id) return@launch
                val scaled = Bitmap.createScaledBitmap(bmp, 320, 320, true)
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                val bytes = baos.toByteArray()
                val curItem = primaryPlayer.currentMediaItem ?: return@launch
                if (curItem.mediaId != track.id) return@launch
                val updatedMeta = curItem.mediaMetadata.buildUpon()
                    .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    .build()
                primaryPlayer.replaceMediaItem(
                    primaryPlayer.currentMediaItemIndex,
                    curItem.buildUpon().setMediaMetadata(updatedMeta).build()
                )
            } catch (_: Throwable) {
            }
        }
    }

    private fun performDualPlayerCrossfade(
        outgoingTrack: Track,
        outgoingPosMs: Long,
        incomingItem: MediaItem,
        crossfadeSec: Int,
        speed: Float,
        pitch: Float
    ) {
        crossfadeJob?.cancel()

        crossfadeTailPlayer.stop()
        crossfadeTailPlayer.setMediaItem(buildMediaItem(outgoingTrack))
        crossfadeTailPlayer.playbackParameters = PlaybackParameters(speed, pitch)
        crossfadeTailPlayer.seekTo(outgoingPosMs)
        crossfadeTailPlayer.volume = 1f
        crossfadeTailPlayer.prepare()
        crossfadeTailPlayer.play()

        primaryPlayer.setMediaItem(incomingItem)
        primaryPlayer.playbackParameters = PlaybackParameters(speed, pitch)
        primaryPlayer.volume = 0.02f
        primaryPlayer.prepare()
        primaryPlayer.play()

        AuraPlaybackController.setCrossfading(true)
        crossfadeJob = serviceScope.launch {
            val steps = (crossfadeSec * 20).coerceIn(20, 240)
            val stepDelay = (crossfadeSec * 1000L) / steps
            for (s in 1..steps) {
                val progress = s.toFloat() / steps
                val fadeInVol = kotlin.math.sqrt(progress).coerceIn(0f, 1f)
                val fadeOutVol = kotlin.math.sqrt(1f - progress).coerceIn(0f, 1f)
                primaryPlayer.volume = fadeInVol
                crossfadeTailPlayer.volume = fadeOutVol
                delay(stepDelay)
            }
            primaryPlayer.volume = 1f
            crossfadeTailPlayer.stop()
            AuraPlaybackController.setCrossfading(false)
        }
    }

    fun togglePlayPause() {
        sleepFadeJob?.cancel()
        if (primaryPlayer.isPlaying) {
            primaryPlayer.pause()
            if (crossfadeTailPlayer.isPlaying) crossfadeTailPlayer.pause()
        } else {
            primaryPlayer.volume = 1f
            primaryPlayer.play()
        }
        syncState()
        updateHomeWidget()
    }

    fun pauseWithSmoothFadeOut(fadeMs: Long = 2200L) {
        sleepFadeJob?.cancel()
        sleepFadeJob = serviceScope.launch {
            val steps = 22
            val stepDelay = fadeMs / steps
            for (i in steps downTo 0) {
                primaryPlayer.volume = i.toFloat() / steps
                delay(stepDelay)
            }
            primaryPlayer.pause()
            primaryPlayer.volume = 1f
            syncState()
            updateHomeWidget()
        }
    }

    fun seekTo(positionMs: Long) {
        if (currentTrack?.isStream == true) return
        primaryPlayer.seekTo(positionMs.coerceAtLeast(0L))
        syncState()
    }

    @OptIn(UnstableApi::class)
    fun applyAudioPro(state: AudioProState): AudioProState {
        lastAudioProState = state
        stereoProcessor.stereoBalance = state.stereoBalance
        stereoProcessor.monoDownmix = state.monoDownmix
        primaryPlayer.skipSilenceEnabled = state.skipSilence

        if (currentTrack?.isStream != true) {
            primaryPlayer.playbackParameters = PlaybackParameters(
                state.speed.coerceIn(0.5f, 2.0f),
                state.pitch.coerceIn(0.7f, 1.5f)
            )
        }
        return if (primaryPlayer.audioSessionId > 0) {
            effectsEngine.attachToSession(primaryPlayer.audioSessionId, state, fftPermissionGranted).also {
                lastAudioProState = it
            }
        } else {
            state
        }
    }

    fun checkAutoCrossfade(crossfadeSec: Int, allowAdvance: Boolean, onAutoAdvance: () -> Unit) {
        if (!allowAdvance || crossfadeSec <= 0 || !primaryPlayer.isPlaying) return
        val track = currentTrack ?: return
        if (track.isStream) return
        if (crossfadeTriggeredForTrackId == track.id) return
        val dur = primaryPlayer.duration
        val pos = primaryPlayer.currentPosition
        if (dur > (crossfadeSec * 1000L + 2000L) && pos > 1000L) {
            val remaining = dur - pos
            if (remaining in 400L..(crossfadeSec * 1000L)) {
                crossfadeTriggeredForTrackId = track.id
                onAutoAdvance()
            }
        }
    }

    private fun buildMediaItem(track: Track): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(track.uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun startPositionPoller() {
        positionPollerJob?.cancel()
        positionPollerJob = serviceScope.launch {
            while (true) {
                syncState()
                delay(120L)
            }
        }
    }

    private fun syncState() {
        val dur = primaryPlayer.duration.takeIf { it > 0 } ?: (currentTrack?.durationMs ?: 0L)
        AuraPlaybackController.updatePlaybackState(
            isPlaying = primaryPlayer.isPlaying,
            mediaId = currentTrack?.id,
            positionMs = primaryPlayer.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            sessionId = primaryPlayer.audioSessionId
        )
    }

    private fun updateHomeWidget() {
        val t = currentTrack ?: return
        AuraAppWidgetProvider.updateAllWidgets(
            context = this,
            title = t.title,
            artist = t.artist,
            isPlaying = primaryPlayer.isPlaying
        )
    }
}
