package com.aura.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.aura.desktop.model.VisualizerMode
import com.aura.desktop.model.skinColorsFor
import com.aura.desktop.state.DesktopPlayerController
import com.aura.desktop.ui.DesktopMetadataEditorOverlay
import com.aura.desktop.ui.JumpToFileOverlay
import com.aura.desktop.ui.MilkdropShowcaseOverlay
import com.aura.desktop.ui.WinampEqualizerAndDspRack
import com.aura.desktop.ui.WinampMainDeck
import com.aura.desktop.ui.WinampPlaylistAndUltraDeck
import com.aura.desktop.ui.WinampTitleBar
import com.aura.desktop.ui.WinampWindowShadeBar
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import javax.swing.JFileChooser
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter

fun main() = application {
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }

    val controller = remember { DesktopPlayerController() }
    val state by controller.uiState.collectAsState()
    val skin = remember(state.skin) { skinColorsFor(state.skin) }

    val targetHeight = when {
        state.windowShadeMode -> 74.dp
        state.showEqRack && state.showPlaylistDeck -> 680.dp
        state.showEqRack -> 435.dp
        state.showPlaylistDeck -> 470.dp
        else -> 218.dp
    }

    val windowState = rememberWindowState(
        size = DpSize(790.dp, targetHeight),
        position = WindowPosition(Alignment.Center)
    )

    LaunchedEffect(targetHeight) {
        windowState.size = DpSize(windowState.size.width, targetHeight)
    }

    Window(
        onCloseRequest = {
            controller.shutdown()
            exitApplication()
        },
        state = windowState,
        title = "AURA Winamp Ultra",
        undecorated = true,
        resizable = true,
        alwaysOnTop = state.alwaysOnTop,
        onPreviewKeyEvent = { ev ->
            if (ev.type != KeyEventType.KeyDown) return@Window false
            // Don't hijack typing when search / editor dialogs are open
            if (state.editingTrack != null) {
                if (ev.key == Key.Escape) { controller.setEditingTrack(null); return@Window true }
                return@Window false
            }
            if (state.showJumpToFile) {
                if (ev.key == Key.Escape) { controller.setShowJumpToFile(false); return@Window true }
                return@Window false
            }
            if (state.showMilkdropModal && ev.key == Key.Escape) {
                controller.setShowMilkdrop(false)
                return@Window true
            }
            // Classic iconic Winamp Keyboard Shortcuts: Z X C V B Space J M S R Arrows!
            when (ev.key) {
                Key.Z -> { controller.prevTrack(); true }
                Key.X -> { controller.playOrResume(); true }
                Key.C -> { controller.togglePlayPause(); true }
                Key.V -> { controller.stop(); true }
                Key.B -> { controller.nextTrack(); true }
                Key.Spacebar -> { controller.togglePlayPause(); true }
                Key.J -> { controller.setShowJumpToFile(true); true }
                Key.M -> { controller.setShowMilkdrop(!state.showMilkdropModal); true }
                Key.S -> { controller.toggleShuffle(); true }
                Key.R -> { controller.cycleRepeat(); true }
                Key.DirectionUp -> { controller.adjustVolume(0.05f); true }
                Key.DirectionDown -> { controller.adjustVolume(-0.05f); true }
                Key.DirectionRight -> { controller.seekRelative(5000L); true }
                Key.DirectionLeft -> { controller.seekRelative(-5000L); true }
                else -> false
            }
        }
    ) {
        // Native OS Drag-and-Drop for MP3/FLAC/WAV/OGG files and folders straight onto the Winamp window!
        DisposableEffect(window) {
            val dt = DropTarget(window, object : DropTargetAdapter() {
                override fun drop(evt: DropTargetDropEvent) {
                    try {
                        evt.acceptDrop(DnDConstants.ACTION_COPY)
                        if (evt.transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                            @Suppress("UNCHECKED_CAST")
                            val files = evt.transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<File>
                            controller.addFilesOrFolders(files, autoPlayFirst = true)
                        }
                    } catch (_: Throwable) {
                    }
                }
            })
            window.dropTarget = dt
            onDispose { window.dropTarget = null }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(skin.bevelDark)
                .border(1.5.dp, skin.bevelLight.copy(alpha = 0.85f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable Iconic Winamp Titlebar
                WindowDraggableArea {
                    WinampTitleBar(
                        state = state,
                        skin = skin,
                        onCycleSkin = { controller.cycleSkin() },
                        onToggleAlwaysOnTop = { controller.toggleAlwaysOnTop() },
                        onToggleWindowShade = { controller.toggleWindowShade() },
                        onMinimize = { windowState.isMinimized = true },
                        onClose = {
                            controller.shutdown()
                            exitApplication()
                        }
                    )
                }

                if (state.windowShadeMode) {
                    WinampWindowShadeBar(
                        state = state,
                        dsp = controller.engine.dsp,
                        skin = skin,
                        onPrev = { controller.prevTrack() },
                        onPlayPause = { controller.togglePlayPause() },
                        onStop = { controller.stop() },
                        onNext = { controller.nextTrack() },
                        onCycleViz = { controller.cycleVisualizer() }
                    )
                } else {
                    WinampMainDeck(
                        state = state,
                        dsp = controller.engine.dsp,
                        skin = skin,
                        onToggleTimeMode = { controller.toggleTimeRemaining() },
                        onCycleVisualizer = { controller.cycleVisualizer() },
                        onOpenMilkdrop = {
                            controller.setVisualizerMode(VisualizerMode.MILKDROP_VORTEX)
                            controller.setShowMilkdrop(true)
                        },
                        onSeekTo = { controller.seekTo(it) },
                        onVolumeChange = { v -> controller.updateDsp { it.copy(volume = v) } },
                        onBalanceChange = { b -> controller.updateDsp { it.copy(stereoBalance = b) } },
                        onPrev = { controller.prevTrack() },
                        onPlay = { controller.playOrResume() },
                        onPause = { controller.togglePlayPause() },
                        onStop = { controller.stop() },
                        onNext = { controller.nextTrack() },
                        onOpenFiles = { pickAudioFiles()?.let { controller.addFilesOrFolders(it) } },
                        onOpenFolder = { pickFolder()?.let { controller.addFilesOrFolders(listOf(it)) } },
                        onToggleShuffle = { controller.toggleShuffle() },
                        onCycleRepeat = { controller.cycleRepeat() },
                        onToggleEqRack = { controller.toggleEqRack() },
                        onTogglePlaylistDeck = { controller.togglePlaylistDeck() },
                        onToggleAbLoop = { controller.toggleAbLoop() },
                        onExportClip = { controller.exportAbClip() },
                        onToggleFavorite = { state.currentTrack?.let { controller.toggleFavorite(it.id) } },
                        onOpenJumpToFile = { controller.setShowJumpToFile(true) }
                    )

                    if (state.showEqRack) {
                        WinampEqualizerAndDspRack(
                            state = state,
                            skin = skin,
                            onToggleEq = { controller.updateDsp { it.copy(eqEnabled = !it.eqEnabled) } },
                            onSelectPreset = { controller.selectEqPreset(it) },
                            onSetPreamp = { db -> controller.updateDsp { it.copy(preampDb = db) } },
                            onSetBand = { idx, db -> controller.setEqBand(idx, db) },
                            onSetBassBoost = { v -> controller.updateDsp { it.copy(bassBoost = v) } },
                            onSetWidener = { v -> controller.updateDsp { it.copy(stereoWidener = v) } },
                            onSetReverb = { r -> controller.updateDsp { it.copy(reverb = r) } },
                            onActivateSlowedReverb = { controller.activateSlowedReverb() },
                            onSetCrossfade = { s -> controller.updateDsp { it.copy(crossfadeSeconds = s) } },
                            onSetSpeed = { s -> controller.updateDsp { it.copy(speed = s) } },
                            onSetPitch = { p -> controller.updateDsp { it.copy(pitch = p) } },
                            onToggleMono = { controller.updateDsp { it.copy(monoDownmix = !it.monoDownmix) } },
                            onToggleNormalizer = { controller.updateDsp { it.copy(smartNormalizer = !it.smartNormalizer) } },
                            onToggleSkipSilence = { controller.updateDsp { it.copy(skipSilence = !it.skipSilence) } },
                            onToggleTapeStop = { controller.updateDsp { it.copy(tapeStopEffect = !it.tapeStopEffect) } },
                            onResetSpeedPitch = { controller.updateDsp { it.copy(speed = 1f, pitch = 1f) } }
                        )
                    }

                    if (state.showPlaylistDeck) {
                        WinampPlaylistAndUltraDeck(
                            state = state,
                            skin = skin,
                            onSelectTab = { controller.selectDrawerTab(it) },
                            onSearchChange = { controller.setSearchQuery(it) },
                            onPlayTrack = { controller.playTrack(it) },
                            onMoveTrack = { f, t -> controller.moveTrack(f, t) },
                            onRemoveTrack = { controller.removeTrack(it) },
                            onToggleFavorite = { controller.toggleFavorite(it) },
                            onEditMetadata = { controller.setEditingTrack(it) },
                            onSortByTitle = { controller.sortTracksByTitle() },
                            onOpenFiles = { pickAudioFiles()?.let { controller.addFilesOrFolders(it) } },
                            onOpenFolder = { pickFolder()?.let { controller.addFilesOrFolders(listOf(it)) } },
                            onExportM3u8 = { pickSaveFile("AURA_Playlist.m3u8")?.let { controller.exportM3u8(it) } },
                            onImportM3u8 = { pickSingleFile("Listas M3U8", "m3u", "m3u8")?.let { controller.importM3u8(it) } },
                            onToggleDemoTracks = { controller.setShowDemoTracks(!state.showDemoTracks) },
                            onSeekTo = { controller.seekTo(it) },
                            onPlayRadio = { controller.playRadio(it) },
                            onAddRadio = { n, u, g -> controller.addCustomRadio(n, u, g) },
                            onDeleteRadio = { controller.deleteCustomRadio(it) },
                            onAddBookmark = { controller.addBookmark() },
                            onJumpBookmark = { controller.jumpToBookmark(it) },
                            onDeleteBookmark = { controller.deleteBookmark(it) },
                            onSetSleepMinutes = { controller.setSleepTimerMinutes(it) },
                            onSetSleepTracks = { controller.setSleepTimerTracks(it) },
                            onSelectSkin = { controller.setSkin(it) },
                            onExportBackup = { pickSaveFile("AURA_Winamp_Backup.json")?.let { controller.exportBackupJson(it) } },
                            onImportBackup = { pickSingleFile("Backup JSON", "json")?.let { controller.importBackupJson(it) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Overlays: Jump-to-File (J), Milkdrop Showcase (M), ID3 Metadata Editor
            if (state.showJumpToFile) {
                JumpToFileOverlay(
                    tracks = state.tracks,
                    skin = skin,
                    onSelect = {
                        controller.playTrack(it)
                        controller.setShowJumpToFile(false)
                    },
                    onDismiss = { controller.setShowJumpToFile(false) }
                )
            }

            if (state.showMilkdropModal) {
                MilkdropShowcaseOverlay(
                    state = state,
                    dsp = controller.engine.dsp,
                    skin = skin,
                    onSelectMode = { controller.setVisualizerMode(it) },
                    onDismiss = { controller.setShowMilkdrop(false) }
                )
            }

            state.editingTrack?.let { target ->
                DesktopMetadataEditorOverlay(
                    track = target,
                    skin = skin,
                    onDismiss = { controller.setEditingTrack(null) },
                    onSave = { t, a, al, g, l -> controller.saveEditedMetadata(target, t, a, al, g, l) }
                )
            }

            // Sleek Floating Status Toast
            state.statusToast?.let { msg ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xEE080A12))
                        .border(1.dp, skin.accentPrimary, RoundedCornerShape(4.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = msg,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = skin.ledText
                    )
                }
            }
        }
    }
}

private fun pickAudioFiles(): List<File>? {
    val fc = JFileChooser().apply {
        dialogTitle = "Abrir archivos de audio (MP3, FLAC, WAV, OGG)"
        isMultiSelectionEnabled = true
        fileFilter = FileNameExtensionFilter("Audio (MP3, FLAC, WAV, OGG, AIFF)", "mp3", "flac", "wav", "ogg", "aiff", "au")
    }
    return if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) fc.selectedFiles.toList() else null
}

private fun pickFolder(): File? {
    val fc = JFileChooser().apply {
        dialogTitle = "Seleccionar carpeta de música"
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    }
    return if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) fc.selectedFile else null
}

private fun pickSingleFile(desc: String, vararg exts: String): File? {
    val fc = JFileChooser().apply {
        fileFilter = FileNameExtensionFilter(desc, *exts)
    }
    return if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) fc.selectedFile else null
}

private fun pickSaveFile(defaultName: String): File? {
    val fc = JFileChooser().apply {
        selectedFile = File(defaultName)
    }
    return if (fc.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) fc.selectedFile else null
}
