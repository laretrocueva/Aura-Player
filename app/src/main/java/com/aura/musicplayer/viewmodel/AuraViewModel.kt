package com.aura.musicplayer.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aura.musicplayer.audio.AudioClipTrimmer
import com.aura.musicplayer.audio.AuraPlaybackController
import com.aura.musicplayer.audio.AuraPlaybackService
import com.aura.musicplayer.audio.ShakeDetector
import com.aura.musicplayer.data.ArtworkAndColorExtractor
import com.aura.musicplayer.data.DemoTrackGenerator
import com.aura.musicplayer.data.LocalMusicRepository
import com.aura.musicplayer.data.PersistedSettings
import com.aura.musicplayer.data.PreferencesRepository
import com.aura.musicplayer.model.AudioBookmark
import com.aura.musicplayer.model.AudioProState
import com.aura.musicplayer.model.AuroraPalette
import com.aura.musicplayer.model.DefaultEqPresets
import com.aura.musicplayer.model.DefaultRadioStations
import com.aura.musicplayer.model.DuplicateGroup
import com.aura.musicplayer.model.LibraryCategory
import com.aura.musicplayer.model.LrcParser
import com.aura.musicplayer.model.LyricLine
import com.aura.musicplayer.model.MainTab
import com.aura.musicplayer.model.NowPlayingStage
import com.aura.musicplayer.model.OutputDeviceType
import com.aura.musicplayer.model.Playlist
import com.aura.musicplayer.model.RadioStation
import com.aura.musicplayer.model.RepeatMode
import com.aura.musicplayer.model.ReverbSpace
import com.aura.musicplayer.model.SavedDeviceEqProfile
import com.aura.musicplayer.model.SortOrder
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.model.TrackMetadataOverride
import com.aura.musicplayer.model.VisualizerStyle
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

data class AuraUiState(
    val isLoading: Boolean = true,
    val hasAudioPermission: Boolean = false,
    val hasFftPermission: Boolean = false,
    val selectedTab: MainTab = MainTab.HOME,
    val libraryCategory: LibraryCategory = LibraryCategory.SONGS,
    val sortOrder: SortOrder = SortOrder.TITLE,
    val searchQuery: String = "",
    val selectedFolder: String? = null,
    val selectedAlbum: String? = null,
    val selectedArtist: String? = null,
    val selectedPlaylistId: String? = null,
    val showDemoTracks: Boolean = true,
    val demoTracks: List<Track> = emptyList(),
    val localTracks: List<Track> = emptyList(),
    val importedTracks: List<Track> = emptyList(),
    val blacklistedFolders: Set<String> = emptySet(),
    val metadataOverrides: Map<String, TrackMetadataOverride> = emptyMap(),
    val queue: List<Track> = emptyList(),
    val currentQueueIndex: Int = -1,
    val currentTrack: Track? = null,
    val currentArtwork: Bitmap? = null,
    val currentPalette: AuroraPalette = AuroraPalette(),
    val currentWaveform: List<Float> = emptyList(),
    val currentLyrics: List<LyricLine> = emptyList(),
    val fftBands: List<Float> = List(48) { 0f },
    val isRealFftActive: Boolean = false,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.AURORA_HALO,
    val isPlaying: Boolean = false,
    val isCrossfading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val nowPlayingExpanded: Boolean = false,
    val driveModeActive: Boolean = false,
    val nowPlayingStage: NowPlayingStage = NowPlayingStage.ARTWORK,
    val showQueueSheet: Boolean = false,
    val showSleepTimerSheet: Boolean = false,
    val editingTrack: Track? = null,
    val showTrimClipDialog: Boolean = false,
    val isExportingClip: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    val recentIds: List<String> = emptyList(),
    val bookmarks: List<AudioBookmark> = emptyList(),
    val customRadioStations: List<RadioStation> = emptyList(),
    val deviceEqProfiles: Map<OutputDeviceType, SavedDeviceEqProfile> = emptyMap(),
    val totalListenSeconds: Long = 0L,
    val hourlyListenSeconds: Map<Int, Long> = emptyMap(),
    val shakeToSkipEnabled: Boolean = false,
    val shakeSensitivity: Float = 0.5f,
    val audioPro: AudioProState = AudioProState(),
    val statusBanner: String? = null
) {
    private fun applyOverride(t: Track): Track {
        val ov = metadataOverrides[t.id] ?: return t
        return t.copy(
            title = ov.title ?: t.title,
            artist = ov.artist ?: t.artist,
            album = ov.album ?: t.album,
            genre = ov.genre ?: t.genre,
            albumArtUri = ov.customCoverUri ?: t.albumArtUri,
            embeddedLyrics = ov.customLyrics ?: t.embeddedLyrics
        )
    }

    val allUnfilteredTracks: List<Track>
        get() = buildList {
            addAll(localTracks)
            addAll(importedTracks)
            if (showDemoTracks) addAll(demoTracks)
        }.distinctBy { it.id }.map(::applyOverride)

    val allTracks: List<Track>
        get() = allUnfilteredTracks.filterNot { it.folderName in blacklistedFolders }

    val allFolderNames: List<String>
        get() = allUnfilteredTracks.map { it.folderName }.distinct().sorted()

    val allRadioStations: List<RadioStation>
        get() = customRadioStations + DefaultRadioStations

    val duplicateGroups: List<DuplicateGroup>
        get() = LocalMusicRepository.findDuplicates(allTracks)
}

class AuraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefsRepo = PreferencesRepository(appContext)

    private val _uiState = MutableStateFlow(AuraUiState())
    val uiState: StateFlow<AuraUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var sleepTimerJob: Job? = null
    private var bannerJob: Job? = null
    private var listenStatsJob: Job? = null
    private var settingsInitialized = false

    private val shakeDetector = ShakeDetector(appContext) {
        if (_uiState.value.isPlaying) {
            skipNext()
            showBanner("Agitado detectado → Siguiente pista")
        }
    }

    init {
        connectPlaybackService()
        observePlaybackBridge()
        observePersistedSettings()
        initializeDemoTracks()
        startListeningStatsTracker()
    }

    private fun connectPlaybackService() {
        try {
            appContext.startService(Intent(appContext, AuraPlaybackService::class.java))
        } catch (_: Throwable) {
        }

        val sessionToken = SessionToken(appContext, ComponentName(appContext, AuraPlaybackService::class.java))
        controllerFuture = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture?.addListener({
            viewModelScope.launch { waitForServiceAndApplyAudioPro() }
        }, MoreExecutors.directExecutor())

        AuraPlaybackController.onTrackEndedCallback = { handleTrackFinished() }
        AuraPlaybackController.onWidgetNextRequested = { skipNext() }
        AuraPlaybackController.onWidgetPrevRequested = { skipPrevious() }
        AuraPlaybackController.onWidgetPlayPauseRequested = { togglePlayPause() }
    }

    private suspend fun waitForServiceAndApplyAudioPro() {
        repeat(30) {
            val svc = AuraPlaybackController.service
            if (svc != null) {
                svc.setFftPermissionGranted(_uiState.value.hasFftPermission)
                val updated = svc.applyAudioPro(_uiState.value.audioPro)
                _uiState.update { it.copy(audioPro = updated) }
                return
            }
            delay(100L)
        }
    }

    private fun observePlaybackBridge() {
        viewModelScope.launch {
            AuraPlaybackController.isPlaying.collect { playing ->
                _uiState.update { it.copy(isPlaying = playing) }
            }
        }
        viewModelScope.launch {
            AuraPlaybackController.isCrossfading.collect { cf ->
                _uiState.update { it.copy(isCrossfading = cf) }
            }
        }
        viewModelScope.launch {
            AuraPlaybackController.fftBands.collect { arr ->
                _uiState.update {
                    it.copy(
                        fftBands = arr.toList(),
                        isRealFftActive = AuraPlaybackController.isRealFftActive.value
                    )
                }
            }
        }
        viewModelScope.launch {
            AuraPlaybackController.outputDevice.collect { device ->
                handleOutputDeviceChanged(device)
            }
        }
        viewModelScope.launch {
            AuraPlaybackController.positionMs.collect { pos ->
                val state = _uiState.value
                _uiState.update { it.copy(positionMs = pos) }

                val loopA = state.audioPro.abLoopStartMs
                val loopB = state.audioPro.abLoopEndMs
                if (loopA != null && loopB != null && loopB > loopA + 500L && pos >= loopB) {
                    AuraPlaybackController.service?.seekTo(loopA)
                }

                val canAutoAdvance = state.repeatMode != RepeatMode.ONE &&
                    !state.audioPro.sleepTimerEndOfTrack &&
                    (state.audioPro.sleepTimerTracksLeft == null || state.audioPro.sleepTimerTracksLeft > 1) &&
                    hasNextTrack(state)
                AuraPlaybackController.service?.checkAutoCrossfade(
                    crossfadeSec = state.audioPro.crossfadeSeconds,
                    allowAdvance = canAutoAdvance
                ) {
                    skipNext(useCrossfade = true)
                }
            }
        }
        viewModelScope.launch {
            AuraPlaybackController.durationMs.collect { dur ->
                if (dur > 0L) _uiState.update { it.copy(durationMs = dur) }
            }
        }
        viewModelScope.launch {
            AuraPlaybackController.audioSessionId.collect { sessionId ->
                if (sessionId > 0) {
                    AuraPlaybackController.service?.let { svc ->
                        svc.setFftPermissionGranted(_uiState.value.hasFftPermission)
                        val updated = svc.applyAudioPro(_uiState.value.audioPro)
                        _uiState.update { it.copy(audioPro = updated) }
                    }
                }
            }
        }
    }

    private fun handleOutputDeviceChanged(newDevice: OutputDeviceType) {
        val state = _uiState.value
        val previous = state.audioPro.currentOutputDevice
        if (previous == newDevice) return

        _uiState.update { it.copy(audioPro = it.audioPro.copy(currentOutputDevice = newDevice)) }

        if (state.audioPro.autoEqPerDevice) {
            val saved = state.deviceEqProfiles[newDevice]
            if (saved != null) {
                updateAudioPro(persistDeviceProfile = false) { cur ->
                    cur.copy(
                        currentOutputDevice = newDevice,
                        activePreset = saved.presetName,
                        bandLevelsMb = if (saved.bandLevelsMb.size == cur.bandFreqLabels.size) {
                            saved.bandLevelsMb
                        } else cur.bandLevelsMb,
                        bassBoostStrength = saved.bassBoost,
                        virtualizerStrength = saved.virtualizer,
                        reverbSpace = saved.reverb
                    )
                }
                showBanner("Auto-EQ cargado para ${newDevice.label} (${saved.presetName})")
            } else {
                showBanner("Salida detectada: ${newDevice.label}")
            }
        }
    }

    private fun startListeningStatsTracker() {
        listenStatsJob?.cancel()
        listenStatsJob = viewModelScope.launch {
            var accumulatedSec = 0L
            while (true) {
                delay(1000L)
                if (_uiState.value.isPlaying) {
                    accumulatedSec++
                    if (accumulatedSec >= 10L) {
                        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                        prefsRepo.addListenSeconds(accumulatedSec, hour)
                        accumulatedSec = 0L
                    }
                }
            }
        }
    }

    private fun observePersistedSettings() {
        viewModelScope.launch {
            prefsRepo.settingsFlow.collect { saved ->
                if (!settingsInitialized) {
                    settingsInitialized = true
                    applyInitialPersistedSettings(saved)
                } else {
                    shakeDetector.sensitivity = saved.shakeSensitivity
                    shakeDetector.setEnabled(saved.shakeToSkipEnabled)
                    _uiState.update {
                        it.copy(
                            favorites = saved.favorites,
                            playlists = saved.playlists,
                            playCounts = saved.playCounts,
                            recentIds = saved.recentIds,
                            blacklistedFolders = saved.blacklistedFolders,
                            metadataOverrides = saved.metadataOverrides,
                            bookmarks = saved.bookmarks,
                            customRadioStations = saved.customRadioStations,
                            deviceEqProfiles = saved.deviceEqProfiles,
                            totalListenSeconds = saved.totalListenSeconds,
                            hourlyListenSeconds = saved.hourlyListenSeconds,
                            showDemoTracks = saved.showDemoTracks,
                            visualizerStyle = saved.visualizerStyle,
                            shakeToSkipEnabled = saved.shakeToSkipEnabled,
                            shakeSensitivity = saved.shakeSensitivity
                        )
                    }
                }
            }
        }
    }

    private suspend fun applyInitialPersistedSettings(saved: PersistedSettings) {
        val initialAudioPro = _uiState.value.audioPro.let { cur ->
            val bands = if (saved.customBandsMb.isNotEmpty()) {
                saved.customBandsMb
            } else {
                val preset = DefaultEqPresets.firstOrNull { it.name == saved.activePreset }
                    ?: DefaultEqPresets[3]
                preset.curve.map { (it * 1200f).toInt() }
            }
            cur.copy(
                eqEnabled = saved.eqEnabled,
                activePreset = saved.activePreset,
                bandLevelsMb = bands,
                bassBoostStrength = saved.bassBoost,
                virtualizerStrength = saved.virtualizer,
                loudnessGainMb = saved.loudnessMb,
                reverbSpace = saved.reverbSpace,
                stereoBalance = saved.stereoBalance,
                monoDownmix = saved.monoDownmix,
                smartNormalization = saved.smartNormalization,
                skipSilence = saved.skipSilence,
                autoEqPerDevice = saved.autoEqPerDevice,
                speed = saved.speed,
                pitch = saved.pitch,
                crossfadeSeconds = saved.crossfadeSeconds
            )
        }

        val restoredImported = saved.importedUris.mapNotNull { uriStr ->
            LocalMusicRepository.importAudioUri(appContext, Uri.parse(uriStr))
        }

        shakeDetector.sensitivity = saved.shakeSensitivity
        shakeDetector.setEnabled(saved.shakeToSkipEnabled)

        _uiState.update {
            it.copy(
                favorites = saved.favorites,
                playlists = saved.playlists,
                playCounts = saved.playCounts,
                recentIds = saved.recentIds,
                blacklistedFolders = saved.blacklistedFolders,
                metadataOverrides = saved.metadataOverrides,
                bookmarks = saved.bookmarks,
                customRadioStations = saved.customRadioStations,
                deviceEqProfiles = saved.deviceEqProfiles,
                totalListenSeconds = saved.totalListenSeconds,
                hourlyListenSeconds = saved.hourlyListenSeconds,
                showDemoTracks = saved.showDemoTracks,
                visualizerStyle = saved.visualizerStyle,
                shakeToSkipEnabled = saved.shakeToSkipEnabled,
                shakeSensitivity = saved.shakeSensitivity,
                importedTracks = restoredImported,
                audioPro = initialAudioPro
            )
        }
        waitForServiceAndApplyAudioPro()
    }

    private fun initializeDemoTracks() {
        viewModelScope.launch {
            val demos = DemoTrackGenerator.ensureDemoTracks(appContext)
            _uiState.update { state ->
                val newState = state.copy(demoTracks = demos, isLoading = false)
                if (newState.currentTrack == null && demos.isNotEmpty()) {
                    val first = demos.first()
                    loadTrackVisuals(first)
                    newState.copy(
                        queue = demos,
                        currentQueueIndex = 0,
                        currentTrack = first,
                        durationMs = first.durationMs
                    )
                } else {
                    newState
                }
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasAudioPermission = granted) }
        if (granted) scanLocalLibrary()
    }

    fun onFftPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasFftPermission = granted) }
        AuraPlaybackController.service?.setFftPermissionGranted(granted)
        if (granted) showBanner("Visualizador FFT en tiempo real activado")
    }

    fun scanLocalLibrary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val scanned = LocalMusicRepository.scanDeviceAudio(appContext)
            _uiState.update { state ->
                state.copy(localTracks = scanned, isLoading = false, hasAudioPermission = true)
            }
            if (scanned.isNotEmpty()) {
                showBanner("${scanned.size} pistas locales detectadas")
            }
        }
    }

    fun importAudioFile(uri: Uri, playImmediately: Boolean = true) {
        viewModelScope.launch {
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {}
            val track = LocalMusicRepository.importAudioUri(appContext, uri)
            if (track != null) {
                prefsRepo.addImportedUris(listOf(uri.toString()))
                _uiState.update { state ->
                    state.copy(importedTracks = (listOf(track) + state.importedTracks).distinctBy { it.id })
                }
                showBanner("Importado: ${track.title}")
                if (playImmediately) playTrack(track, _uiState.value.allTracks)
            } else {
                showBanner("No se pudo abrir el archivo de audio")
            }
        }
    }

    fun importFolderTree(treeUri: Uri) {
        viewModelScope.launch {
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {}
            showBanner("Importando carpeta...")
            val tracks = LocalMusicRepository.importFolderTree(appContext, treeUri)
            if (tracks.isNotEmpty()) {
                prefsRepo.addImportedUris(tracks.map { it.uri })
                _uiState.update { state ->
                    state.copy(importedTracks = (tracks + state.importedTracks).distinctBy { it.id })
                }
                showBanner("${tracks.size} pistas importadas de la carpeta")
            } else {
                showBanner("No se encontraron archivos de audio en esa carpeta")
            }
        }
    }

    fun playRadioStation(station: RadioStation) {
        val streamTrack = Track(
            id = station.id,
            uri = station.streamUrl,
            title = station.name,
            artist = station.subtitle,
            album = "Radio Online • ${station.genre}",
            genre = station.genre,
            durationMs = 0L,
            folderName = "Radio Online",
            formatBadge = "LIVE",
            bitrateKbps = 128,
            sampleRateHz = 44100,
            isStream = true,
            demoPaletteSeed = station.paletteSeed
        )
        playTrack(streamTrack, listOf(streamTrack), useCrossfade = false)
        showBanner("Conectando a ${station.name}...")
    }

    fun addCustomRadioStation(name: String, url: String, genre: String) {
        val cleanName = name.trim()
        val cleanUrl = url.trim()
        if (cleanName.isEmpty() || !cleanUrl.startsWith("http")) {
            showBanner("Introduce un nombre y una URL http/https válida")
            return
        }
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().customRadioStations
            val station = RadioStation(
                id = "radio_custom_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                subtitle = genre.ifBlank { "Stream Personalizado" },
                streamUrl = cleanUrl,
                genre = genre.ifBlank { "Online" },
                paletteSeed = current.size + 1,
                isCustom = true
            )
            prefsRepo.saveCustomRadioStations(listOf(station) + current)
            showBanner("Emisora \"$cleanName\" añadida")
        }
    }

    fun deleteCustomRadioStation(stationId: String) {
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().customRadioStations
            prefsRepo.saveCustomRadioStations(current.filterNot { it.id == stationId })
            showBanner("Emisora eliminada")
        }
    }

    fun playTrack(
        track: Track,
        contextQueue: List<Track>? = null,
        useCrossfade: Boolean = false,
        startPositionMs: Long = 0L
    ) {
        val baseQueue = contextQueue?.takeIf { it.isNotEmpty() }
            ?: _uiState.value.queue.takeIf { it.any { q -> q.id == track.id } }
            ?: _uiState.value.allTracks.ifEmpty { listOf(track) }

        val idx = baseQueue.indexOfFirst { it.id == track.id }.let { if (it >= 0) it else 0 }

        _uiState.update {
            it.copy(
                queue = baseQueue,
                currentQueueIndex = idx,
                currentTrack = track,
                positionMs = startPositionMs,
                durationMs = track.durationMs,
                audioPro = it.audioPro.copy(abLoopStartMs = null, abLoopEndMs = null)
            )
        }

        loadTrackVisuals(track)
        viewModelScope.launch {
            if (!track.isStream) prefsRepo.recordPlay(track.id)
            startPlaybackOnService(track, useCrossfade, startPositionMs)
        }
    }

    private suspend fun startPlaybackOnService(track: Track, useCrossfade: Boolean, startPositionMs: Long) {
        repeat(25) {
            val svc = AuraPlaybackController.service
            if (svc != null) {
                val ap = _uiState.value.audioPro
                svc.playTrack(
                    track = track,
                    useCrossfade = useCrossfade,
                    crossfadeSec = ap.crossfadeSeconds,
                    speed = ap.speed,
                    pitch = ap.pitch
                )
                if (startPositionMs > 0L && !track.isStream) {
                    delay(120L)
                    svc.seekTo(startPositionMs)
                }
                val syncedAp = svc.applyAudioPro(ap)
                _uiState.update { it.copy(audioPro = syncedAp) }
                return
            }
            delay(80L)
        }
    }

    private fun loadTrackVisuals(track: Track) {
        viewModelScope.launch {
            val lyrics = LrcParser.parse(track.embeddedLyrics)
            _uiState.update { it.copy(currentLyrics = lyrics) }

            val bmp = ArtworkAndColorExtractor.loadArtwork(appContext, track)
            val palette = ArtworkAndColorExtractor.extractPalette(appContext, track)
            val wave = LocalMusicRepository.getWaveformBars(appContext, track)

            if (_uiState.value.currentTrack?.id == track.id) {
                _uiState.update {
                    it.copy(
                        currentArtwork = bmp,
                        currentPalette = palette,
                        currentWaveform = wave
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        val svc = AuraPlaybackController.service
        val current = state.currentTrack
        if (current != null && AuraPlaybackController.currentMediaId.value != current.id) {
            playTrack(current, state.queue)
            return
        }
        if (svc != null) svc.togglePlayPause() else if (current != null) playTrack(current, state.queue)
    }

    fun seekTo(positionMs: Long) {
        val dur = _uiState.value.durationMs.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        _uiState.update { it.copy(positionMs = clamped) }
        AuraPlaybackController.service?.seekTo(clamped)
    }

    fun seekRelative(deltaMs: Long) {
        seekTo(_uiState.value.positionMs + deltaMs)
    }

    fun skipNext(useCrossfade: Boolean = _uiState.value.audioPro.crossfadeSeconds > 0) {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        val nextIdx = if (state.shuffleEnabled && state.queue.size > 1) {
            state.queue.indices.filter { it != state.currentQueueIndex }.random()
        } else {
            val candidate = state.currentQueueIndex + 1
            if (candidate < state.queue.size) candidate
            else if (state.repeatMode == RepeatMode.ALL) 0
            else return
        }
        playTrack(state.queue[nextIdx], state.queue, useCrossfade = useCrossfade)
    }

    fun skipPrevious() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        if (state.positionMs > 3500L && state.currentTrack?.isStream != true) {
            seekTo(0L)
            return
        }
        val prevIdx = if (state.currentQueueIndex > 0) {
            state.currentQueueIndex - 1
        } else if (state.repeatMode == RepeatMode.ALL) {
            state.queue.lastIndex
        } else 0
        playTrack(state.queue[prevIdx], state.queue, useCrossfade = false)
    }

    private fun handleTrackFinished() {
        val state = _uiState.value
        if (state.audioPro.sleepTimerEndOfTrack) {
            _uiState.update {
                it.copy(audioPro = it.audioPro.copy(sleepTimerEndOfTrack = false, sleepTimerRemainingMs = null))
            }
            showBanner("Temporizador completado al final de la pista")
            return
        }
        val tracksLeft = state.audioPro.sleepTimerTracksLeft
        if (tracksLeft != null) {
            val remaining = tracksLeft - 1
            if (remaining <= 0) {
                _uiState.update { it.copy(audioPro = it.audioPro.copy(sleepTimerTracksLeft = null)) }
                showBanner("Temporizador completado tras las canciones elegidas")
                return
            } else {
                _uiState.update { it.copy(audioPro = it.audioPro.copy(sleepTimerTracksLeft = remaining)) }
            }
        }

        when (state.repeatMode) {
            RepeatMode.ONE -> state.currentTrack?.let { playTrack(it, state.queue, useCrossfade = false) }
            RepeatMode.ALL, RepeatMode.OFF -> if (hasNextTrack(state)) skipNext(useCrossfade = false)
        }
    }

    private fun hasNextTrack(state: AuraUiState): Boolean {
        if (state.queue.isEmpty()) return false
        if (state.shuffleEnabled && state.queue.size > 1) return true
        return state.currentQueueIndex < state.queue.lastIndex || state.repeatMode == RepeatMode.ALL
    }

    fun toggleShuffle() = _uiState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }

    fun cycleRepeatMode() = _uiState.update { state ->
        val next = when (state.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        state.copy(repeatMode = next)
    }

    // --- Queue ---
    fun addToQueueNext(track: Track) {
        _uiState.update { state ->
            val mutable = state.queue.toMutableList()
            val insertAt = (state.currentQueueIndex + 1).coerceIn(0, mutable.size)
            mutable.add(insertAt, track)
            state.copy(queue = mutable)
        }
        showBanner("Siguiente en cola: ${track.title}")
    }

    fun addToQueueEnd(track: Track) {
        _uiState.update { it.copy(queue = it.queue + track) }
        showBanner("Añadido a la cola: ${track.title}")
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            if (fromIndex !in state.queue.indices || toIndex !in state.queue.indices) return@update state
            val mutable = state.queue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            val newCurIdx = mutable.indexOfFirst { it.id == state.currentTrack?.id }
            state.copy(queue = mutable, currentQueueIndex = newCurIdx)
        }
    }

    fun removeQueueItem(index: Int) {
        _uiState.update { state ->
            if (index !in state.queue.indices || state.queue.size <= 1) return@update state
            val mutable = state.queue.toMutableList()
            mutable.removeAt(index)
            val newCurIdx = mutable.indexOfFirst { it.id == state.currentTrack?.id }
            state.copy(queue = mutable, currentQueueIndex = newCurIdx)
        }
    }

    // --- Bookmarks ---
    fun addCurrentBookmark(customLabel: String = "") {
        val track = _uiState.value.currentTrack ?: return
        if (track.isStream) {
            showBanner("No se pueden crear marcadores en streams en vivo")
            return
        }
        val pos = _uiState.value.positionMs
        val bm = AudioBookmark(
            id = "bm_${UUID.randomUUID().toString().take(8)}",
            trackId = track.id,
            trackTitle = track.title,
            trackArtist = track.artist,
            positionMs = pos,
            label = customLabel.ifBlank { "Momento guardado" }
        )
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().bookmarks
            prefsRepo.saveBookmarks(listOf(bm) + current)
            showBanner("Marcador guardado en ${com.aura.musicplayer.model.formatDuration(pos)}")
        }
    }

    fun playBookmark(bookmark: AudioBookmark) {
        val target = _uiState.value.allUnfilteredTracks.firstOrNull { it.id == bookmark.trackId }
        if (target != null) {
            playTrack(target, _uiState.value.allTracks, startPositionMs = bookmark.positionMs)
            setNowPlayingExpanded(true)
        } else {
            showBanner("Pista del marcador no disponible")
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().bookmarks
            prefsRepo.saveBookmarks(current.filterNot { it.id == bookmarkId })
        }
    }

    // --- Metadata, Cover & Lyrics Editor ---
    fun openMetadataEditor(track: Track) = _uiState.update { it.copy(editingTrack = track) }
    fun closeMetadataEditor() = _uiState.update { it.copy(editingTrack = null) }

    fun saveTrackMetadata(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        customCoverUri: String?,
        customLyrics: String?
    ) {
        viewModelScope.launch {
            val ov = TrackMetadataOverride(
                title = title.trim().takeIf { it.isNotEmpty() },
                artist = artist.trim().takeIf { it.isNotEmpty() },
                album = album.trim().takeIf { it.isNotEmpty() },
                genre = genre.trim().takeIf { it.isNotEmpty() },
                customCoverUri = customCoverUri?.takeIf { it.isNotBlank() },
                customLyrics = customLyrics?.takeIf { it.isNotBlank() }
            )
            prefsRepo.saveMetadataOverride(trackId, ov)
            ArtworkAndColorExtractor.invalidateCache(trackId)

            val cur = _uiState.value.currentTrack
            if (cur?.id == trackId) {
                val updatedTrack = cur.copy(
                    title = ov.title ?: cur.title,
                    artist = ov.artist ?: cur.artist,
                    album = ov.album ?: cur.album,
                    genre = ov.genre ?: cur.genre,
                    albumArtUri = ov.customCoverUri ?: cur.albumArtUri,
                    embeddedLyrics = ov.customLyrics ?: cur.embeddedLyrics
                )
                _uiState.update { it.copy(currentTrack = updatedTrack, editingTrack = null) }
                loadTrackVisuals(updatedTrack)
            } else {
                _uiState.update { it.copy(editingTrack = null) }
            }
            showBanner("Metadatos actualizados")
        }
    }

    // --- Folder Blacklist, M3U8 & JSON Backup ---
    fun toggleFolderBlacklist(folderName: String) {
        viewModelScope.launch {
            prefsRepo.toggleFolderBlacklist(folderName)
        }
    }

    fun exportPlaylistM3u8(playlist: Playlist, targetUri: Uri) {
        viewModelScope.launch {
            val m3u = LocalMusicRepository.generateM3u8(playlist, _uiState.value.allUnfilteredTracks)
            val ok = LocalMusicRepository.writeTextToUri(appContext, targetUri, m3u)
            showBanner(if (ok) "Playlist exportada (.m3u8)" else "Error al exportar .m3u8")
        }
    }

    fun importPlaylistM3u8(sourceUri: Uri) {
        viewModelScope.launch {
            val text = LocalMusicRepository.readTextFromUri(appContext, sourceUri)
            if (text.isNullOrBlank()) {
                showBanner("No se pudo leer el archivo M3U8")
                return@launch
            }
            val (name, ids) = LocalMusicRepository.parseM3u8ToTrackIds(text, _uiState.value.allUnfilteredTracks)
            if (ids.isEmpty()) {
                showBanner("No coincidieron pistas locales con esa lista M3U8")
            } else {
                createPlaylist(name, ids)
                showBanner("Importada \"$name\" (${ids.size} pistas)")
            }
        }
    }

    fun exportJsonBackup(targetUri: Uri) {
        viewModelScope.launch {
            val json = prefsRepo.exportBackupJson()
            val ok = LocalMusicRepository.writeTextToUri(appContext, targetUri, json)
            showBanner(if (ok) "Backup JSON guardado con éxito" else "Error al guardar backup")
        }
    }

    fun importJsonBackup(sourceUri: Uri) {
        viewModelScope.launch {
            val text = LocalMusicRepository.readTextFromUri(appContext, sourceUri)
            val ok = !text.isNullOrBlank() && prefsRepo.importBackupJson(text)
            showBanner(if (ok) "Backup restaurado correctamente" else "Archivo de backup inválido")
        }
    }

    // --- A-B Clip / Ringtone Trimmer ---
    fun exportAbClip(startMs: Long, endMs: Long) {
        val track = _uiState.value.currentTrack ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingClip = true) }
            val result = AudioClipTrimmer.exportClip(appContext, track, startMs, endMs)
            _uiState.update { it.copy(isExportingClip = false, showTrimClipDialog = false) }
            if (result.success) {
                showBanner("Clip guardado en ${result.displayPath}")
            } else {
                showBanner(result.errorMessage ?: "Error al recortar audio")
            }
        }
    }

    // --- Favorites & Playlists ---
    fun toggleFavorite(trackId: String) {
        viewModelScope.launch { prefsRepo.toggleFavorite(trackId) }
    }

    fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList()) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().playlists
            val newPl = Playlist(
                id = "pl_${UUID.randomUUID().toString().take(8)}",
                name = clean,
                trackIds = initialTrackIds.distinct()
            )
            prefsRepo.savePlaylists(listOf(newPl) + current)
            showBanner("Playlist \"$clean\" creada")
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().playlists
            val updated = current.map { pl ->
                if (pl.id == playlistId) pl.copy(trackIds = (pl.trackIds + trackId).distinct()) else pl
            }
            prefsRepo.savePlaylists(updated)
            val targetName = current.firstOrNull { it.id == playlistId }?.name ?: "playlist"
            showBanner("Añadido a $targetName")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first().playlists
            prefsRepo.savePlaylists(current.filterNot { it.id == playlistId })
            _uiState.update { if (it.selectedPlaylistId == playlistId) it.copy(selectedPlaylistId = null) else it }
            showBanner("Playlist eliminada")
        }
    }

    // --- Audio Pro DSP Ultra Controls ---
    fun setEqEnabled(enabled: Boolean) = updateAudioPro { it.copy(eqEnabled = enabled) }

    fun selectEqPreset(presetName: String) {
        val preset = DefaultEqPresets.firstOrNull { it.name == presetName } ?: return
        val svc = AuraPlaybackController.service
        updateAudioPro { cur ->
            val mapped = svc?.effectsEngine?.mapPresetCurveToBands(
                preset.curve, cur.bandFreqLabels.size, cur.minLevelMb, cur.maxLevelMb
            ) ?: preset.curve.map { (it * (cur.maxLevelMb * 0.78f)).toInt() }
            cur.copy(eqEnabled = true, activePreset = preset.name, bandLevelsMb = mapped)
        }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) = updateAudioPro { cur ->
        val updatedBands = cur.bandLevelsMb.toMutableList()
        if (bandIndex in updatedBands.indices) {
            updatedBands[bandIndex] = levelMb.coerceIn(cur.minLevelMb, cur.maxLevelMb)
        }
        cur.copy(eqEnabled = true, activePreset = "Personalizado", bandLevelsMb = updatedBands)
    }

    fun setBassBoost(strength: Float) =
        updateAudioPro { it.copy(eqEnabled = true, bassBoostStrength = strength.coerceIn(0f, 1f)) }

    fun setVirtualizer(strength: Float) =
        updateAudioPro { it.copy(eqEnabled = true, virtualizerStrength = strength.coerceIn(0f, 1f)) }

    fun setLoudnessGain(gainMb: Int) =
        updateAudioPro { it.copy(eqEnabled = true, loudnessGainMb = gainMb.coerceIn(0, 1000)) }

    fun setReverbSpace(space: ReverbSpace) =
        updateAudioPro { it.copy(eqEnabled = true, reverbSpace = space) }

    fun activateSlowedReverbMode() {
        updateAudioPro {
            it.copy(
                eqEnabled = true,
                speed = 0.85f,
                pitch = 0.90f,
                reverbSpace = ReverbSpace.LARGE_HALL,
                virtualizerStrength = 0.65f,
                bassBoostStrength = 0.40f
            )
        }
        showBanner("Slowed + Reverb activado en vivo (0.85x + Sala Concierto)")
        if (!_uiState.value.isPlaying && _uiState.value.currentTrack != null) togglePlayPause()
    }

    fun setStereoBalance(balance: Float) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(stereoBalance = balance.coerceIn(-1f, 1f)) }

    fun setMonoDownmix(mono: Boolean) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(monoDownmix = mono) }

    fun setSmartNormalization(enabled: Boolean) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(smartNormalization = enabled) }

    fun setSkipSilence(enabled: Boolean) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(skipSilence = enabled) }

    fun setAutoEqPerDevice(enabled: Boolean) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(autoEqPerDevice = enabled) }

    fun setSpeed(speed: Float) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(speed = speed.coerceIn(0.5f, 2.0f)) }

    fun setPitch(pitch: Float) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(pitch = pitch.coerceIn(0.7f, 1.5f)) }

    fun resetSpeedPitch() =
        updateAudioPro(persistDeviceProfile = false) { it.copy(speed = 1.0f, pitch = 1.0f, reverbSpace = ReverbSpace.OFF) }

    fun setCrossfadeSeconds(sec: Int) =
        updateAudioPro(persistDeviceProfile = false) { it.copy(crossfadeSeconds = sec.coerceIn(0, 12)) }

    fun toggleAbLoopPoint() {
        val state = _uiState.value
        val pos = state.positionMs
        val a = state.audioPro.abLoopStartMs
        val b = state.audioPro.abLoopEndMs
        when {
            a == null -> {
                _uiState.update { it.copy(audioPro = it.audioPro.copy(abLoopStartMs = pos, abLoopEndMs = null)) }
                showBanner("Punto A fijado — pulsa de nuevo para marcar B")
            }
            b == null -> {
                if (pos > a + 800L) {
                    _uiState.update { it.copy(audioPro = it.audioPro.copy(abLoopEndMs = pos)) }
                    AuraPlaybackController.service?.seekTo(a)
                    showBanner("Bucle A-B activo (puedes exportarlo como clip WAV)")
                } else {
                    showBanner("El punto B debe estar después del punto A")
                }
            }
            else -> {
                _uiState.update { it.copy(audioPro = it.audioPro.copy(abLoopStartMs = null, abLoopEndMs = null)) }
                showBanner("Bucle A-B desactivado")
            }
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null) {
            _uiState.update {
                it.copy(
                    audioPro = it.audioPro.copy(
                        sleepTimerRemainingMs = null,
                        sleepTimerEndOfTrack = false,
                        sleepTimerTracksLeft = null
                    ),
                    showSleepTimerSheet = false
                )
            }
            showBanner("Temporizador desactivado")
            return
        }
        if (minutes == -1) {
            _uiState.update {
                it.copy(
                    audioPro = it.audioPro.copy(
                        sleepTimerRemainingMs = null,
                        sleepTimerEndOfTrack = true,
                        sleepTimerTracksLeft = null
                    ),
                    showSleepTimerSheet = false
                )
            }
            showBanner("Se pausará al terminar esta canción")
            return
        }

        val totalMs = minutes * 60_000L
        _uiState.update {
            it.copy(
                audioPro = it.audioPro.copy(
                    sleepTimerRemainingMs = totalMs,
                    sleepTimerEndOfTrack = false,
                    sleepTimerTracksLeft = null
                ),
                showSleepTimerSheet = false
            )
        }
        showBanner("Temporizador activo: $minutes min")

        sleepTimerJob = viewModelScope.launch {
            var remaining = totalMs
            while (remaining > 0L) {
                delay(1000L)
                remaining = (remaining - 1000L).coerceAtLeast(0L)
                _uiState.update { it.copy(audioPro = it.audioPro.copy(sleepTimerRemainingMs = remaining)) }
            }
            AuraPlaybackController.service?.pauseWithSmoothFadeOut(2400L)
            _uiState.update { it.copy(audioPro = it.audioPro.copy(sleepTimerRemainingMs = null)) }
            showBanner("Buenas noches — reproducción pausada suavemente")
        }
    }

    fun setSleepTimerTracks(trackCount: Int) {
        sleepTimerJob?.cancel()
        _uiState.update {
            it.copy(
                audioPro = it.audioPro.copy(
                    sleepTimerRemainingMs = null,
                    sleepTimerEndOfTrack = false,
                    sleepTimerTracksLeft = trackCount.coerceAtLeast(1)
                ),
                showSleepTimerSheet = false
            )
        }
        showBanner("Se pausará tras $trackCount canciones")
    }

    private fun updateAudioPro(
        persistDeviceProfile: Boolean = true,
        transform: (AudioProState) -> AudioProState
    ) {
        val next = transform(_uiState.value.audioPro)
        val synced = AuraPlaybackController.service?.applyAudioPro(next) ?: next
        _uiState.update { it.copy(audioPro = synced) }
        viewModelScope.launch {
            prefsRepo.saveAudioPro(
                eqEnabled = synced.eqEnabled,
                preset = synced.activePreset,
                bandsMb = synced.bandLevelsMb,
                bassBoost = synced.bassBoostStrength,
                virtualizer = synced.virtualizerStrength,
                loudnessMb = synced.loudnessGainMb,
                reverbSpace = synced.reverbSpace,
                stereoBalance = synced.stereoBalance,
                monoDownmix = synced.monoDownmix,
                smartNormalization = synced.smartNormalization,
                skipSilence = synced.skipSilence,
                autoEqPerDevice = synced.autoEqPerDevice,
                speed = synced.speed,
                pitch = synced.pitch,
                crossfadeSeconds = synced.crossfadeSeconds
            )
            if (persistDeviceProfile && synced.autoEqPerDevice) {
                prefsRepo.saveDeviceEqProfile(
                    synced.currentOutputDevice,
                    SavedDeviceEqProfile(
                        presetName = synced.activePreset,
                        bandLevelsMb = synced.bandLevelsMb,
                        bassBoost = synced.bassBoostStrength,
                        virtualizer = synced.virtualizerStrength,
                        reverb = synced.reverbSpace
                    )
                )
            }
        }
    }

    // --- Visualizers, Shake, Navigation ---
    fun cycleVisualizerStyle() {
        val entries = VisualizerStyle.entries
        val next = entries[(entries.indexOf(_uiState.value.visualizerStyle) + 1) % entries.size]
        _uiState.update { it.copy(visualizerStyle = next) }
        viewModelScope.launch { prefsRepo.setVisualizerStyle(next) }
        showBanner("Visualizador: ${next.label}")
    }

    fun setShakeToSkip(enabled: Boolean, sensitivity: Float = _uiState.value.shakeSensitivity) {
        shakeDetector.sensitivity = sensitivity
        shakeDetector.setEnabled(enabled)
        _uiState.update { it.copy(shakeToSkipEnabled = enabled, shakeSensitivity = sensitivity) }
        viewModelScope.launch { prefsRepo.setShakeSettings(enabled, sensitivity) }
    }

    fun selectTab(tab: MainTab) = _uiState.update { it.copy(selectedTab = tab) }
    fun selectLibraryCategory(cat: LibraryCategory) = _uiState.update {
        it.copy(
            libraryCategory = cat,
            selectedFolder = null,
            selectedAlbum = null,
            selectedArtist = null,
            selectedPlaylistId = null
        )
    }
    fun setSortOrder(order: SortOrder) = _uiState.update { it.copy(sortOrder = order) }
    fun setSearchQuery(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun selectFolder(folder: String?) = _uiState.update { it.copy(selectedFolder = folder) }
    fun selectAlbum(album: String?) = _uiState.update { it.copy(selectedAlbum = album) }
    fun selectArtist(artist: String?) = _uiState.update { it.copy(selectedArtist = artist) }
    fun selectPlaylist(playlistId: String?) = _uiState.update { it.copy(selectedPlaylistId = playlistId) }
    fun setNowPlayingExpanded(expanded: Boolean) = _uiState.update { it.copy(nowPlayingExpanded = expanded) }
    fun setDriveModeActive(active: Boolean) = _uiState.update { it.copy(driveModeActive = active) }
    fun setNowPlayingStage(stage: NowPlayingStage) = _uiState.update { it.copy(nowPlayingStage = stage) }
    fun setShowQueueSheet(show: Boolean) = _uiState.update { it.copy(showQueueSheet = show) }
    fun setShowSleepTimerSheet(show: Boolean) = _uiState.update { it.copy(showSleepTimerSheet = show) }
    fun setShowTrimClipDialog(show: Boolean) = _uiState.update { it.copy(showTrimClipDialog = show) }
    fun setShowDemoTracks(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowDemoTracks(show) }
    }

    fun showBanner(message: String) {
        bannerJob?.cancel()
        _uiState.update { it.copy(statusBanner = message) }
        bannerJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    override fun onCleared() {
        shakeDetector.release()
        listenStatsJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
