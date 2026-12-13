package com.aura.desktop.state

import com.aura.desktop.audio.DesktopAudioEngine
import com.aura.desktop.data.DesktopDemoGenerator
import com.aura.desktop.data.DesktopLibraryManager
import com.aura.desktop.data.DesktopPersistedConfig
import com.aura.desktop.model.ClassicWinampPresets
import com.aura.desktop.model.DefaultDesktopRadios
import com.aura.desktop.model.DesktopBookmark
import com.aura.desktop.model.DesktopPlaylist
import com.aura.desktop.model.DesktopTrack
import com.aura.desktop.model.DspParams
import com.aura.desktop.model.LrcParser
import com.aura.desktop.model.LyricLine
import com.aura.desktop.model.RadioStation
import com.aura.desktop.model.RepeatMode
import com.aura.desktop.model.ReverbPreset
import com.aura.desktop.model.VisualizerMode
import com.aura.desktop.model.WinampSkinId
import com.aura.desktop.model.formatTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class RightDrawerTab(val label: String) {
    PLAYLIST("PLAYLIST"),
    LYRICS("LETRAS"),
    RADIO("RADIO"),
    ULTRA("ULTRA")
}

data class DesktopUiState(
    val skin: WinampSkinId = WinampSkinId.WINAMP_CLASSIC,
    val visualizerMode: VisualizerMode = VisualizerMode.WINAMP_BARS,
    val windowShadeMode: Boolean = false,
    val alwaysOnTop: Boolean = false,
    val showEqRack: Boolean = true,
    val showPlaylistDeck: Boolean = true,
    val showMilkdropModal: Boolean = false,
    val showJumpToFile: Boolean = false,
    val showTimeRemaining: Boolean = false,
    val activeDrawerTab: RightDrawerTab = RightDrawerTab.PLAYLIST,
    val showDemoTracks: Boolean = true,
    val tracks: List<DesktopTrack> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: DesktopTrack? = null,
    val currentLyrics: List<LyricLine> = emptyList(),
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isCrossfading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val waveform: List<Float> = emptyList(),
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val dsp: DspParams = DspParams(),
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val sleepTimerSecLeft: Int? = null,
    val sleepTimerTracksLeft: Int? = null,
    val favorites: Set<String> = emptySet(),
    val playlists: List<DesktopPlaylist> = emptyList(),
    val bookmarks: List<DesktopBookmark> = emptyList(),
    val customRadios: List<RadioStation> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    val totalListenSeconds: Long = 0L,
    val searchQuery: String = "",
    val editingTrack: DesktopTrack? = null,
    val statusToast: String? = null
) {
    val allRadios: List<RadioStation> get() = customRadios + DefaultDesktopRadios
}

class DesktopPlayerController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val engine = DesktopAudioEngine()

    private val _uiState = MutableStateFlow(DesktopUiState())
    val uiState: StateFlow<DesktopUiState> = _uiState.asStateFlow()

    private var toastJob: Job? = null
    private var sleepJob: Job? = null
    private var demoTracks: List<DesktopTrack> = emptyList()
    private var localTracks: List<DesktopTrack> = emptyList()

    init {
        val cfg = DesktopLibraryManager.loadConfig()
        engine.updateDsp(cfg.dsp)
        _uiState.update {
            it.copy(
                skin = cfg.skin,
                visualizerMode = cfg.visualizerMode,
                dsp = cfg.dsp,
                showDemoTracks = cfg.showDemoTracks,
                alwaysOnTop = cfg.alwaysOnTop,
                favorites = cfg.favorites,
                playlists = cfg.playlists,
                bookmarks = cfg.bookmarks,
                customRadios = cfg.customRadios,
                playCounts = cfg.playCounts,
                totalListenSeconds = cfg.totalListenSeconds
            )
        }

        engine.onTrackFinished = { scope.launch { handleTrackFinished() } }
        engine.onAutoCrossfadeTrigger = { scope.launch { nextTrack(useCrossfade = true) } }

        observeEngine()
        loadInitialTracks(cfg)
        startStatsTicker()
    }

    private fun observeEngine() {
        scope.launch { engine.isPlaying.collect { v -> _uiState.update { it.copy(isPlaying = v) } } }
        scope.launch { engine.isPaused.collect { v -> _uiState.update { it.copy(isPaused = v) } } }
        scope.launch { engine.isCrossfading.collect { v -> _uiState.update { it.copy(isCrossfading = v) } } }
        scope.launch { engine.positionMs.collect { v -> _uiState.update { it.copy(positionMs = v) } } }
        scope.launch { engine.durationMs.collect { v -> _uiState.update { it.copy(durationMs = v) } } }
        scope.launch { engine.waveformEnvelope.collect { w -> _uiState.update { it.copy(waveform = w) } } }
        scope.launch {
            engine.statusMessage.collect { msg ->
                if (msg != null) showToast(msg)
            }
        }
    }

    private fun loadInitialTracks(cfg: DesktopPersistedConfig) {
        scope.launch(Dispatchers.IO) {
            demoTracks = DesktopDemoGenerator.ensureDemoTracks(DesktopLibraryManager.appDataDir)
            localTracks = cfg.libraryPaths.map { File(it) }.filter { it.exists() }
                .let { DesktopLibraryManager.scanFilesAndFolders(it) }
            rebuildTrackList(selectFirstIfEmpty = true)
        }
    }

    private fun startStatsTicker() {
        scope.launch {
            var acc = 0L
            while (true) {
                delay(1000L)
                if (_uiState.value.isPlaying) {
                    acc++
                    if (acc >= 5L) {
                        _uiState.update { it.copy(totalListenSeconds = it.totalListenSeconds + acc) }
                        acc = 0L
                        persistConfig()
                    }
                }
            }
        }
    }

    private fun rebuildTrackList(selectFirstIfEmpty: Boolean = false) {
        val state = _uiState.value
        val combined = buildList {
            addAll(localTracks)
            if (state.showDemoTracks) addAll(demoTracks)
        }.distinctBy { it.pathOrUrl }

        _uiState.update { cur ->
            val curId = cur.currentTrack?.id
            val newIdx = combined.indexOfFirst { it.id == curId }
            if (selectFirstIfEmpty && cur.currentTrack == null && combined.isNotEmpty()) {
                val first = combined.first()
                cur.copy(
                    tracks = combined,
                    currentIndex = 0,
                    currentTrack = first,
                    durationMs = first.durationMs,
                    currentLyrics = LrcParser.parse(first.lyricsRaw)
                )
            } else {
                cur.copy(tracks = combined, currentIndex = newIdx)
            }
        }
    }

    fun addFilesOrFolders(files: List<File>, autoPlayFirst: Boolean = true) {
        if (files.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val scanned = DesktopLibraryManager.scanFilesAndFolders(files)
            if (scanned.isEmpty()) {
                showToast("No se encontraron archivos MP3/FLAC/WAV/OGG")
                return@launch
            }
            localTracks = (scanned + localTracks).distinctBy { it.pathOrUrl }
            rebuildTrackList()
            persistConfig()
            showToast("${scanned.size} pistas añadidas a la playlist")
            if (autoPlayFirst) {
                playTrack(scanned.first())
            }
        }
    }

    fun playTrack(track: DesktopTrack, useCrossfade: Boolean = false, startPosMs: Long = 0L) {
        val idx = _uiState.value.tracks.indexOfFirst { it.id == track.id }
        val updatedCounts = _uiState.value.playCounts.toMutableMap().apply {
            if (!track.isStream) this[track.id] = (this[track.id] ?: 0) + 1
        }
        engine.setAbLoop(null, null)
        _uiState.update {
            it.copy(
                currentIndex = idx,
                currentTrack = track,
                currentLyrics = LrcParser.parse(track.lyricsRaw),
                abLoopStartMs = null,
                abLoopEndMs = null,
                playCounts = updatedCounts
            )
        }
        engine.loadAndPlay(track, useCrossfade = useCrossfade, startPositionMs = startPosMs)
        persistConfig()
    }

    fun playRadio(station: RadioStation) {
        val streamTrack = DesktopTrack(
            id = station.id,
            pathOrUrl = station.streamUrl,
            title = station.name,
            artist = station.subtitle,
            album = "Radio Online • ${station.genre}",
            genre = station.genre,
            durationMs = 0L,
            formatBadge = "LIVE",
            bitrateKbps = 128,
            sampleRateHz = 44100,
            isStream = true
        )
        playTrack(streamTrack, useCrossfade = false)
        showToast("Sintonizando ${station.name}...")
    }

    fun playOrResume() {
        val st = _uiState.value
        if (st.isPlaying) return
        if (st.isPaused) {
            engine.togglePlayPause()
        } else {
            val target = st.currentTrack ?: st.tracks.firstOrNull() ?: return
            playTrack(target)
        }
    }

    fun togglePlayPause() {
        val st = _uiState.value
        if (!st.isPlaying && !st.isPaused && st.currentTrack != null && engine.durationMs.value == 0L && !st.currentTrack.isStream) {
            playTrack(st.currentTrack)
        } else {
            engine.togglePlayPause()
        }
    }

    fun stop() = engine.stop()

    fun seekTo(ms: Long) = engine.seekTo(ms)

    fun seekRelative(deltaMs: Long) = engine.seekTo(_uiState.value.positionMs + deltaMs)

    fun nextTrack(useCrossfade: Boolean = _uiState.value.dsp.crossfadeSeconds > 0) {
        val st = _uiState.value
        if (st.tracks.isEmpty()) return
        val nextIdx = if (st.shuffle && st.tracks.size > 1) {
            st.tracks.indices.filter { it != st.currentIndex }.random()
        } else {
            val cand = st.currentIndex + 1
            if (cand in st.tracks.indices) cand
            else if (st.repeatMode == RepeatMode.ALL) 0
            else return
        }
        playTrack(st.tracks[nextIdx], useCrossfade = useCrossfade)
    }

    fun prevTrack() {
        val st = _uiState.value
        if (st.tracks.isEmpty()) return
        if (st.positionMs > 3000L && st.currentTrack?.isStream != true) {
            seekTo(0L)
            return
        }
        val prevIdx = if (st.currentIndex > 0) st.currentIndex - 1
        else if (st.repeatMode == RepeatMode.ALL) st.tracks.lastIndex
        else 0
        playTrack(st.tracks[prevIdx], useCrossfade = false)
    }

    private fun handleTrackFinished() {
        val st = _uiState.value
        val left = st.sleepTimerTracksLeft
        if (left != null) {
            if (left <= 1) {
                _uiState.update { it.copy(sleepTimerTracksLeft = null) }
                showToast("Sleep Timer: reproducción detenida")
                return
            } else {
                _uiState.update { it.copy(sleepTimerTracksLeft = left - 1) }
            }
        }
        when (st.repeatMode) {
            RepeatMode.ONE -> st.currentTrack?.let { playTrack(it, useCrossfade = false) }
            RepeatMode.ALL, RepeatMode.OFF -> {
                if (st.shuffle || st.currentIndex < st.tracks.lastIndex || st.repeatMode == RepeatMode.ALL) {
                    nextTrack(useCrossfade = false)
                }
            }
        }
    }

    // --- Playlist Operations ---
    fun moveTrack(from: Int, to: Int) {
        val st = _uiState.value
        if (from !in st.tracks.indices || to !in st.tracks.indices) return
        val m = st.tracks.toMutableList()
        val item = m.removeAt(from)
        m.add(to, item)
        val newCur = m.indexOfFirst { it.id == st.currentTrack?.id }
        _uiState.update { it.copy(tracks = m, currentIndex = newCur) }
    }

    fun removeTrack(index: Int) {
        val st = _uiState.value
        if (index !in st.tracks.indices) return
        val removed = st.tracks[index]
        localTracks = localTracks.filterNot { it.id == removed.id }
        val m = st.tracks.toMutableList().apply { removeAt(index) }
        val newCur = m.indexOfFirst { it.id == st.currentTrack?.id }
        _uiState.update { it.copy(tracks = m, currentIndex = newCur) }
        persistConfig()
    }

    fun sortTracksByTitle() {
        val sorted = _uiState.value.tracks.sortedBy { it.title.lowercase() }
        val newCur = sorted.indexOfFirst { it.id == _uiState.value.currentTrack?.id }
        _uiState.update { it.copy(tracks = sorted, currentIndex = newCur) }
        showToast("Playlist ordenada por título")
    }

    fun toggleFavorite(trackId: String) {
        _uiState.update {
            val s = it.favorites.toMutableSet()
            if (!s.add(trackId)) s.remove(trackId)
            it.copy(favorites = s)
        }
        persistConfig()
    }

    // --- DSP & 10-Band EQ ---
    fun updateDsp(transform: (DspParams) -> DspParams) {
        val next = transform(_uiState.value.dsp)
        engine.updateDsp(next)
        _uiState.update { it.copy(dsp = next) }
        persistConfig()
    }

    fun selectEqPreset(name: String) {
        val p = ClassicWinampPresets.firstOrNull { it.name == name } ?: return
        updateDsp { it.copy(eqEnabled = true, activePreset = p.name, preampDb = p.preampDb, bandsDb = p.bandsDb) }
    }

    fun setEqBand(bandIdx: Int, db: Float) {
        updateDsp { cur ->
            val list = cur.bandsDb.toMutableList()
            if (bandIdx in list.indices) list[bandIdx] = db.coerceIn(-12f, 12f)
            cur.copy(eqEnabled = true, activePreset = "Custom", bandsDb = list)
        }
    }

    fun activateSlowedReverb() {
        updateDsp {
            it.copy(
                eqEnabled = true,
                speed = 0.85f,
                pitch = 0.92f,
                reverb = ReverbPreset.CONCERT,
                stereoWidener = 0.70f,
                bassBoost = 0.42f
            )
        }
        showToast("Slowed + Reverb activado en vivo (0.85x + Sala Concierto)")
        if (!_uiState.value.isPlaying) playOrResume()
    }

    fun adjustVolume(delta: Float) {
        updateDsp { it.copy(volume = (it.volume + delta).coerceIn(0f, 1f)) }
    }

    // --- A-B Loop & WAV Clip Exporter ---
    fun toggleAbLoop() {
        val st = _uiState.value
        val pos = st.positionMs
        when {
            st.abLoopStartMs == null -> {
                _uiState.update { it.copy(abLoopStartMs = pos, abLoopEndMs = null) }
                showToast("Punto A fijado en ${formatTime(pos)} — pulsa otra vez para B")
            }
            st.abLoopEndMs == null -> {
                if (pos > st.abLoopStartMs + 600L) {
                    engine.setAbLoop(st.abLoopStartMs, pos)
                    _uiState.update { it.copy(abLoopEndMs = pos) }
                    engine.seekTo(st.abLoopStartMs)
                    showToast("Bucle A-B activo (${formatTime(st.abLoopStartMs)} ↔ ${formatTime(pos)})")
                } else {
                    showToast("El punto B debe estar después de A")
                }
            }
            else -> {
                engine.setAbLoop(null, null)
                _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
                showToast("Bucle A-B desactivado")
            }
        }
    }

    fun exportAbClip() {
        val st = _uiState.value
        val track = st.currentTrack ?: return
        if (track.isStream) { showToast("No se pueden recortar radios en vivo"); return }
        val start = st.abLoopStartMs ?: 0L
        val end = st.abLoopEndMs ?: (start + 15_000L).coerceAtMost(st.durationMs.coerceAtLeast(2000L))
        scope.launch(Dispatchers.IO) {
            val pcm = engine.getCurrentPcmSnapshot()
            val out = DesktopLibraryManager.exportAbClipWav(track, pcm, start, end)
            if (out != null) {
                showToast("Clip WAV guardado: ${out.name}")
            } else {
                showToast("Reproduce primero la pista para recortarla")
            }
        }
    }

    // --- Bookmarks, Radios, Metadata, Sleep Timer, M3U8, Backup ---
    fun addBookmark() {
        val st = _uiState.value
        val t = st.currentTrack ?: return
        if (t.isStream) return
        val bm = DesktopBookmark(
            id = "bm_${UUID.randomUUID().toString().take(8)}",
            trackId = t.id,
            trackTitle = t.title,
            positionMs = st.positionMs,
            label = "Marcador ${formatTime(st.positionMs)}"
        )
        _uiState.update { it.copy(bookmarks = listOf(bm) + it.bookmarks) }
        persistConfig()
        showToast("Marcador guardado en ${formatTime(st.positionMs)}")
    }

    fun jumpToBookmark(bm: DesktopBookmark) {
        val target = _uiState.value.tracks.firstOrNull { it.id == bm.trackId } ?: return
        playTrack(target, startPosMs = bm.positionMs)
    }

    fun deleteBookmark(id: String) {
        _uiState.update { it.copy(bookmarks = it.bookmarks.filterNot { b -> b.id == id }) }
        persistConfig()
    }

    fun addCustomRadio(name: String, url: String, genre: String) {
        if (name.isBlank() || !url.startsWith("http")) {
            showToast("Introduce un nombre y URL http/https válida")
            return
        }
        val st = RadioStation("rad_${UUID.randomUUID().toString().take(6)}", name.trim(), genre.ifBlank { "Online" }, url.trim(), genre.ifBlank { "Online" }, isCustom = true)
        _uiState.update { it.copy(customRadios = listOf(st) + it.customRadios) }
        persistConfig()
        showToast("Radio \"$name\" añadida")
    }

    fun deleteCustomRadio(id: String) {
        _uiState.update { it.copy(customRadios = it.customRadios.filterNot { r -> r.id == id }) }
        persistConfig()
    }

    fun saveEditedMetadata(track: DesktopTrack, title: String, artist: String, album: String, genre: String, lyrics: String) {
        scope.launch(Dispatchers.IO) {
            DesktopLibraryManager.writeMetadataToFile(track, title, artist, album, genre, lyrics)
            val updated = track.copy(title = title, artist = artist, album = album, genre = genre, lyricsRaw = lyrics)
            localTracks = localTracks.map { if (it.id == track.id) updated else it }
            demoTracks = demoTracks.map { if (it.id == track.id) updated else it }
            _uiState.update { cur ->
                cur.copy(
                    tracks = cur.tracks.map { if (it.id == track.id) updated else it },
                    currentTrack = if (cur.currentTrack?.id == track.id) updated else cur.currentTrack,
                    currentLyrics = if (cur.currentTrack?.id == track.id) LrcParser.parse(lyrics) else cur.currentLyrics,
                    editingTrack = null
                )
            }
            showToast("Etiquetas ID3 y letras guardadas")
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepJob?.cancel()
        if (minutes == null) {
            _uiState.update { it.copy(sleepTimerSecLeft = null, sleepTimerTracksLeft = null) }
            showToast("Sleep Timer desactivado")
            return
        }
        var secs = minutes * 60
        _uiState.update { it.copy(sleepTimerSecLeft = secs, sleepTimerTracksLeft = null) }
        showToast("Sleep Timer activo: $minutes min")
        sleepJob = scope.launch {
            while (secs > 0) {
                delay(1000L)
                secs--
                _uiState.update { it.copy(sleepTimerSecLeft = secs) }
            }
            engine.stop()
            _uiState.update { it.copy(sleepTimerSecLeft = null) }
            showToast("Buenas noches — AURA pausado")
        }
    }

    fun setSleepTimerTracks(count: Int) {
        sleepJob?.cancel()
        _uiState.update { it.copy(sleepTimerSecLeft = null, sleepTimerTracksLeft = count) }
        showToast("Se detendrá tras $count canciones")
    }

    fun exportM3u8(file: File) {
        DesktopLibraryManager.exportM3u8(file, _uiState.value.tracks, "AURA Winamp Playlist")
        showToast("Playlist M3U8 exportada: ${file.name}")
    }

    fun importM3u8(file: File) {
        scope.launch(Dispatchers.IO) {
            val loaded = DesktopLibraryManager.importM3u8(file)
            if (loaded.isNotEmpty()) {
                localTracks = (loaded + localTracks).distinctBy { it.pathOrUrl }
                rebuildTrackList()
                persistConfig()
                showToast("${loaded.size} pistas importadas desde M3U8")
            } else {
                showToast("No se encontraron pistas válidas en la lista M3U8")
            }
        }
    }

    fun exportBackupJson(file: File) {
        file.writeText(DesktopLibraryManager.encodeConfigJson(buildConfigSnapshot()), Charsets.UTF_8)
        showToast("Backup JSON exportado: ${file.name}")
    }

    fun importBackupJson(file: File) {
        runCatching {
            val cfg = DesktopLibraryManager.decodeConfigJson(file.readText(Charsets.UTF_8))
            engine.updateDsp(cfg.dsp)
            _uiState.update {
                it.copy(
                    skin = cfg.skin,
                    visualizerMode = cfg.visualizerMode,
                    dsp = cfg.dsp,
                    showDemoTracks = cfg.showDemoTracks,
                    favorites = cfg.favorites,
                    playlists = cfg.playlists,
                    bookmarks = cfg.bookmarks,
                    customRadios = cfg.customRadios,
                    playCounts = cfg.playCounts,
                    totalListenSeconds = cfg.totalListenSeconds
                )
            }
            persistConfig()
            showToast("Backup restaurado correctamente")
        }.onFailure { showToast("Archivo de backup inválido") }
    }

    // --- UI Toggles ---
    fun setSkin(skin: WinampSkinId) { _uiState.update { it.copy(skin = skin) }; persistConfig() }
    fun cycleSkin() {
        val all = WinampSkinId.entries
        val next = all[(all.indexOf(_uiState.value.skin) + 1) % all.size]
        setSkin(next)
        showToast("Skin: ${next.label}")
    }
    fun cycleVisualizer() {
        val all = VisualizerMode.entries
        val next = all[(all.indexOf(_uiState.value.visualizerMode) + 1) % all.size]
        _uiState.update { it.copy(visualizerMode = next) }
        persistConfig()
        showToast("Visualizador: ${next.label}")
    }
    fun setVisualizerMode(m: VisualizerMode) { _uiState.update { it.copy(visualizerMode = m) }; persistConfig() }
    fun toggleWindowShade() = _uiState.update { it.copy(windowShadeMode = !it.windowShadeMode) }
    fun toggleAlwaysOnTop() { _uiState.update { it.copy(alwaysOnTop = !it.alwaysOnTop) }; persistConfig() }
    fun toggleEqRack() = _uiState.update { it.copy(showEqRack = !it.showEqRack) }
    fun togglePlaylistDeck() = _uiState.update { it.copy(showPlaylistDeck = !it.showPlaylistDeck) }
    fun setShowMilkdrop(show: Boolean) = _uiState.update { it.copy(showMilkdropModal = show) }
    fun setShowJumpToFile(show: Boolean) = _uiState.update { it.copy(showJumpToFile = show) }
    fun toggleTimeRemaining() = _uiState.update { it.copy(showTimeRemaining = !it.showTimeRemaining) }
    fun selectDrawerTab(tab: RightDrawerTab) = _uiState.update { it.copy(activeDrawerTab = tab) }
    fun toggleShuffle() = _uiState.update { it.copy(shuffle = !it.shuffle) }
    fun cycleRepeat() = _uiState.update {
        val next = when (it.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        it.copy(repeatMode = next)
    }
    fun setShowDemoTracks(show: Boolean) {
        _uiState.update { it.copy(showDemoTracks = show) }
        rebuildTrackList()
        persistConfig()
    }
    fun setSearchQuery(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun setEditingTrack(t: DesktopTrack?) = _uiState.update { it.copy(editingTrack = t) }

    fun showToast(msg: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(statusToast = msg) }
        toastJob = scope.launch {
            delay(2800L)
            _uiState.update { it.copy(statusToast = null) }
        }
    }

    private fun buildConfigSnapshot(): DesktopPersistedConfig {
        val st = _uiState.value
        return DesktopPersistedConfig(
            skin = st.skin,
            visualizerMode = st.visualizerMode,
            dsp = st.dsp,
            showDemoTracks = st.showDemoTracks,
            alwaysOnTop = st.alwaysOnTop,
            libraryPaths = localTracks.map { it.pathOrUrl }.distinct(),
            favorites = st.favorites,
            playlists = st.playlists,
            bookmarks = st.bookmarks,
            customRadios = st.customRadios,
            playCounts = st.playCounts,
            totalListenSeconds = st.totalListenSeconds
        )
    }

    private fun persistConfig() {
        val snap = buildConfigSnapshot()
        scope.launch(Dispatchers.IO) { DesktopLibraryManager.saveConfig(snap) }
    }

    fun shutdown() {
        persistConfig()
        engine.release()
    }
}
