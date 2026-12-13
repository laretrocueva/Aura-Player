package com.aura.musicplayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.musicplayer.data.LocalMusicRepository
import com.aura.musicplayer.model.MainTab
import com.aura.musicplayer.model.Playlist
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.ui.components.AuroraDynamicBackdrop
import com.aura.musicplayer.ui.components.ClipTrimmerDialog
import com.aura.musicplayer.ui.components.GlassCard
import com.aura.musicplayer.ui.components.MetadataEditorDialog
import com.aura.musicplayer.ui.components.MiniPlayingBars
import com.aura.musicplayer.ui.components.TrackArtworkThumb
import com.aura.musicplayer.ui.screens.AudioProScreen
import com.aura.musicplayer.ui.screens.DriveModeScreen
import com.aura.musicplayer.ui.screens.HomeScreen
import com.aura.musicplayer.ui.screens.LibraryScreen
import com.aura.musicplayer.ui.screens.NowPlayingSheet
import com.aura.musicplayer.ui.screens.UltraHubScreen
import com.aura.musicplayer.ui.theme.AuraColors
import com.aura.musicplayer.ui.theme.AuraTheme
import com.aura.musicplayer.viewmodel.AuraUiState
import com.aura.musicplayer.viewmodel.AuraViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: AuraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        handleExternalAudioIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val scope = rememberCoroutineScope()

            var pendingM3uExportPlaylist by remember { mutableStateOf<Playlist?>(null) }
            var pickedEditorCoverUri by remember { mutableStateOf<String?>(null) }
            var pickedEditorLrcText by remember { mutableStateOf<String?>(null) }

            val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            val permissionsToRequest = remember {
                buildList {
                    add(audioPermission)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val audioGranted = results[audioPermission] == true ||
                    ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED
                viewModel.onPermissionResult(audioGranted)
            }

            val fftPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                viewModel.onFftPermissionResult(granted)
            }

            val filePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) viewModel.importAudioFile(uri, playImmediately = true)
            }

            val folderTreeLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { treeUri ->
                if (treeUri != null) viewModel.importFolderTree(treeUri)
            }

            val m3uExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
            ) { uri ->
                val pl = pendingM3uExportPlaylist
                if (uri != null && pl != null) viewModel.exportPlaylistM3u8(pl, uri)
                pendingM3uExportPlaylist = null
            }

            val m3uImportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) viewModel.importPlaylistM3u8(uri)
            }

            val backupExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) viewModel.exportJsonBackup(uri)
            }

            val backupImportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) viewModel.importJsonBackup(uri)
            }

            val coverImagePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    try {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Throwable) {}
                    pickedEditorCoverUri = uri.toString()
                }
            }

            val lrcFilePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        pickedEditorLrcText = LocalMusicRepository.readTextFromUri(context, uri)
                    }
                }
            }

            LaunchedEffect(Unit) {
                val audioGranted = ContextCompat.checkSelfPermission(
                    this@MainActivity, audioPermission
                ) == PackageManager.PERMISSION_GRANTED
                if (audioGranted) {
                    viewModel.onPermissionResult(true)
                } else {
                    permissionLauncher.launch(permissionsToRequest)
                }

                val fftGranted = ContextCompat.checkSelfPermission(
                    this@MainActivity, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (fftGranted) viewModel.onFftPermissionResult(true)
            }

            AuraTheme(palette = state.currentPalette) {
                AuraAppRoot(
                    state = state,
                    viewModel = viewModel,
                    pickedEditorCoverUri = pickedEditorCoverUri,
                    pickedEditorLrcText = pickedEditorLrcText,
                    onResetEditorPicks = {
                        pickedEditorCoverUri = null
                        pickedEditorLrcText = null
                    },
                    onRequestPermission = { permissionLauncher.launch(permissionsToRequest) },
                    onRequestFftPermission = { fftPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onImportFile = { filePickerLauncher.launch(arrayOf("audio/*", "application/ogg", "application/x-flac")) },
                    onImportFolder = { folderTreeLauncher.launch(null) },
                    onExportM3u8 = { pl ->
                        pendingM3uExportPlaylist = pl
                        m3uExportLauncher.launch("${pl.name.replace(" ", "_")}.m3u8")
                    },
                    onImportM3u8 = { m3uImportLauncher.launch(arrayOf("*/*")) },
                    onExportBackupJson = { backupExportLauncher.launch("AURA_Ultra_Backup.json") },
                    onImportBackupJson = { backupImportLauncher.launch(arrayOf("application/json", "*/*")) },
                    onPickCoverImage = { coverImagePicker.launch(arrayOf("image/*")) },
                    onPickLrcFile = { lrcFilePicker.launch(arrayOf("*/*")) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExternalAudioIntent(intent)
    }

    private fun handleExternalAudioIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.importAudioFile(uri, playImmediately = true)
                viewModel.setNowPlayingExpanded(true)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuraAppRoot(
    state: AuraUiState,
    viewModel: AuraViewModel,
    pickedEditorCoverUri: String?,
    pickedEditorLrcText: String?,
    onResetEditorPicks: () -> Unit,
    onRequestPermission: () -> Unit,
    onRequestFftPermission: () -> Unit,
    onImportFile: () -> Unit,
    onImportFolder: () -> Unit,
    onExportM3u8: (Playlist) -> Unit,
    onImportM3u8: () -> Unit,
    onExportBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onPickCoverImage: () -> Unit,
    onPickLrcFile: () -> Unit
) {
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    BackHandler(enabled = state.driveModeActive || state.nowPlayingExpanded) {
        if (state.driveModeActive) {
            viewModel.setDriveModeActive(false)
        } else {
            viewModel.setNowPlayingExpanded(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AuraColors.PureOledBlack)
    ) {
        AuroraDynamicBackdrop(
            palette = state.currentPalette,
            isPlaying = state.isPlaying,
            intensity = 1.0f
        )

        // Main Tab Screens
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            when (state.selectedTab) {
                MainTab.HOME -> HomeScreen(
                    state = state,
                    onRequestPermission = onRequestPermission,
                    onImportFile = onImportFile,
                    onRescan = { viewModel.scanLocalLibrary() },
                    onToggleDemoTracks = { viewModel.setShowDemoTracks(it) },
                    onPlayTrack = { track, list -> viewModel.playTrack(track, list) },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onOpenNowPlaying = { viewModel.setNowPlayingExpanded(true) },
                    onOpenAudioPro = { viewModel.selectTab(MainTab.AUDIO_PRO) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onPlayNext = { viewModel.addToQueueNext(it) },
                    onAddToQueue = { viewModel.addToQueueEnd(it) },
                    onAddToPlaylist = { playlistPickerTrack = it },
                    onEditMetadata = {
                        onResetEditorPicks()
                        viewModel.openMetadataEditor(it)
                    },
                    onActivateSlowedMode = { viewModel.activateSlowedReverbMode() }
                )

                MainTab.LIBRARY -> LibraryScreen(
                    state = state,
                    onSelectCategory = { viewModel.selectLibraryCategory(it) },
                    onSetSortOrder = { viewModel.setSortOrder(it) },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSelectFolder = { viewModel.selectFolder(it) },
                    onSelectAlbum = { viewModel.selectAlbum(it) },
                    onSelectArtist = { viewModel.selectArtist(it) },
                    onSelectPlaylist = { viewModel.selectPlaylist(it) },
                    onCreatePlaylist = { viewModel.createPlaylist(it) },
                    onDeletePlaylist = { viewModel.deletePlaylist(it) },
                    onImportFile = onImportFile,
                    onPlayTrack = { track, list -> viewModel.playTrack(track, list) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onPlayNext = { viewModel.addToQueueNext(it) },
                    onAddToQueue = { viewModel.addToQueueEnd(it) },
                    onAddToPlaylist = { playlistPickerTrack = it },
                    onEditMetadata = {
                        onResetEditorPicks()
                        viewModel.openMetadataEditor(it)
                    }
                )

                MainTab.AUDIO_PRO -> AudioProScreen(
                    audioPro = state.audioPro,
                    palette = state.currentPalette,
                    onToggleEq = { viewModel.setEqEnabled(it) },
                    onSelectPreset = { viewModel.selectEqPreset(it) },
                    onSetBandLevel = { idx, lvl -> viewModel.setEqBandLevel(idx, lvl) },
                    onSetBassBoost = { viewModel.setBassBoost(it) },
                    onSetVirtualizer = { viewModel.setVirtualizer(it) },
                    onSetLoudness = { viewModel.setLoudnessGain(it) },
                    onSetReverb = { viewModel.setReverbSpace(it) },
                    onActivateSlowedReverb = { viewModel.activateSlowedReverbMode() },
                    onSetStereoBalance = { viewModel.setStereoBalance(it) },
                    onSetMono = { viewModel.setMonoDownmix(it) },
                    onSetSmartNorm = { viewModel.setSmartNormalization(it) },
                    onSetSkipSilence = { viewModel.setSkipSilence(it) },
                    onSetAutoEqPerDevice = { viewModel.setAutoEqPerDevice(it) },
                    onSetSpeed = { viewModel.setSpeed(it) },
                    onSetPitch = { viewModel.setPitch(it) },
                    onResetSpeedPitch = { viewModel.resetSpeedPitch() },
                    onSetCrossfade = { viewModel.setCrossfadeSeconds(it) },
                    onSetSleepTimer = { viewModel.setSleepTimerMinutes(it) },
                    onSetSleepTimerTracks = { viewModel.setSleepTimerTracks(it) }
                )

                MainTab.ULTRA -> UltraHubScreen(
                    state = state,
                    onPlayRadio = { viewModel.playRadioStation(it) },
                    onAddRadio = { n, u, g -> viewModel.addCustomRadioStation(n, u, g) },
                    onDeleteRadio = { viewModel.deleteCustomRadioStation(it) },
                    onPlayBookmark = { viewModel.playBookmark(it) },
                    onDeleteBookmark = { viewModel.deleteBookmark(it) },
                    onToggleBlacklistFolder = { viewModel.toggleFolderBlacklist(it) },
                    onPlayTrack = { t, l -> viewModel.playTrack(t, l) },
                    onImportFolder = onImportFolder,
                    onExportM3u8 = onExportM3u8,
                    onImportM3u8 = onImportM3u8,
                    onExportBackupJson = onExportBackupJson,
                    onImportBackupJson = onImportBackupJson,
                    onSetShake = { en, sens -> viewModel.setShakeToSkip(en, sens) },
                    onRequestFftPermission = onRequestFftPermission,
                    onEnterDriveMode = { viewModel.setDriveModeActive(true) }
                )
            }
        }

        // Bottom Floating Mini-Player + 4-Tab Aurora Glass Pill Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.currentTrack?.let { current ->
                FloatingMiniPlayer(
                    track = current,
                    state = state,
                    onExpand = { viewModel.setNowPlayingExpanded(true) },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSkipNext = { viewModel.skipNext() }
                )
            }

            FloatingAuroraDock(
                selectedTab = state.selectedTab,
                accentColor = state.currentPalette.primary,
                onSelectTab = { viewModel.selectTab(it) }
            )
        }

        // Full-Screen Now Playing Sheet Overlay
        AnimatedVisibility(
            visible = state.nowPlayingExpanded && state.currentTrack != null && !state.driveModeActive,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            NowPlayingSheet(
                state = state,
                onCollapse = { viewModel.setNowPlayingExpanded(false) },
                onSelectStage = { viewModel.setNowPlayingStage(it) },
                onCycleVisualizerStyle = { viewModel.cycleVisualizerStyle() },
                onRequestFftPermission = onRequestFftPermission,
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSeekTo = { viewModel.seekTo(it) },
                onSeekRelative = { viewModel.seekRelative(it) },
                onSkipNext = { viewModel.skipNext() },
                onSkipPrev = { viewModel.skipPrevious() },
                onToggleShuffle = { viewModel.toggleShuffle() },
                onCycleRepeat = { viewModel.cycleRepeatMode() },
                onToggleFavorite = { state.currentTrack?.let { viewModel.toggleFavorite(it.id) } },
                onToggleAbLoop = { viewModel.toggleAbLoopPoint() },
                onAddBookmark = { viewModel.addCurrentBookmark() },
                onOpenTrimClip = { viewModel.setShowTrimClipDialog(true) },
                onOpenMetadataEditor = {
                    state.currentTrack?.let {
                        onResetEditorPicks()
                        viewModel.openMetadataEditor(it)
                    }
                },
                onOpenDriveMode = { viewModel.setDriveModeActive(true) },
                onOpenAudioPro = {
                    viewModel.setNowPlayingExpanded(false)
                    viewModel.selectTab(MainTab.AUDIO_PRO)
                },
                onOpenSleepTimer = { viewModel.setShowSleepTimerSheet(true) },
                onOpenQueue = { viewModel.setShowQueueSheet(true) }
            )
        }

        // Full-Screen OLED Drive Mode Overlay
        AnimatedVisibility(
            visible = state.driveModeActive && state.currentTrack != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            DriveModeScreen(
                state = state,
                onExit = { viewModel.setDriveModeActive(false) },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSkipNext = { viewModel.skipNext() },
                onSkipPrev = { viewModel.skipPrevious() },
                onToggleFavorite = { state.currentTrack?.let { viewModel.toggleFavorite(it.id) } }
            )
        }

        // Floating Status Toast Banner
        AnimatedVisibility(
            visible = state.statusBanner != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 20.dp, end = 20.dp)
        ) {
            state.statusBanner?.let { msg ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xEE141626))
                        .border(1.dp, state.currentPalette.primary.copy(alpha = 0.65f), CircleShape)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = AuraColors.TextPrimary,
                            fontSize = 12.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    // Metadata, Cover & .LRC Editor Dialog
    state.editingTrack?.let { target ->
        MetadataEditorDialog(
            track = target,
            palette = state.currentPalette,
            pickedCoverUri = pickedEditorCoverUri,
            pickedLrcText = pickedEditorLrcText,
            onPickCoverImage = onPickCoverImage,
            onPickLrcFile = onPickLrcFile,
            onDismiss = {
                onResetEditorPicks()
                viewModel.closeMetadataEditor()
            },
            onSave = { title, artist, album, genre, coverUri, lyrics ->
                viewModel.saveTrackMetadata(target.id, title, artist, album, genre, coverUri, lyrics)
                onResetEditorPicks()
            }
        )
    }

    // A-B Ringtone / Clip WAV Trimmer Dialog
    if (state.showTrimClipDialog && state.currentTrack != null) {
        ClipTrimmerDialog(
            track = state.currentTrack,
            durationMs = state.durationMs,
            initialStartMs = state.audioPro.abLoopStartMs,
            initialEndMs = state.audioPro.abLoopEndMs,
            palette = state.currentPalette,
            isExporting = state.isExportingClip,
            onDismiss = { viewModel.setShowTrimClipDialog(false) },
            onExport = { s, e -> viewModel.exportAbClip(s, e) }
        )
    }

    // Editable Queue Modal Sheet
    if (state.showQueueSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var saveQueueDialog by remember { mutableStateOf(false) }
        var queuePlName by remember { mutableStateOf("Mi Cola AURA") }

        ModalBottomSheet(
            onDismissRequest = { viewModel.setShowQueueSheet(false) },
            sheetState = sheetState,
            containerColor = Color(0xFF0C0D18)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Cola de Reproducción",
                            style = MaterialTheme.typography.titleLarge.copy(color = AuraColors.TextPrimary)
                        )
                        Text(
                            text = "${state.queue.size} pistas • Reordena o guarda como playlist",
                            style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
                        )
                    }
                    IconButton(onClick = { saveQueueDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Guardar cola como playlist",
                            tint = state.currentPalette.primary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(state.queue, key = { idx, t -> "q_${idx}_${t.id}" }) { idx, track ->
                        val isCur = idx == state.currentQueueIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isCur) state.currentPalette.primary.copy(alpha = 0.16f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .clickable { viewModel.playTrack(track, state.queue) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtworkThumb(track = track, size = 44.dp, cornerRadius = 11.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        color = if (isCur) state.currentPalette.primary else AuraColors.TextPrimary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = AuraColors.TextSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { viewModel.moveQueueItem(idx, idx - 1) }, enabled = idx > 0, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Subir", tint = if (idx > 0) AuraColors.TextSecondary else AuraColors.TextMuted.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.moveQueueItem(idx, idx + 1) }, enabled = idx < state.queue.lastIndex, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Bajar", tint = if (idx < state.queue.lastIndex) AuraColors.TextSecondary else AuraColors.TextMuted.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.removeQueueItem(idx) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar", tint = AuraColors.TextMuted, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }

        if (saveQueueDialog) {
            AlertDialog(
                onDismissRequest = { saveQueueDialog = false },
                containerColor = Color(0xFF141624),
                title = { Text("Guardar cola como Playlist", color = AuraColors.TextPrimary) },
                text = {
                    OutlinedTextField(
                        value = queuePlName,
                        onValueChange = { queuePlName = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = state.currentPalette.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = AuraColors.TextPrimary,
                            unfocusedTextColor = AuraColors.TextPrimary
                        )
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.createPlaylist(queuePlName, state.queue.map { it.id })
                        saveQueueDialog = false
                    }) { Text("Guardar", color = state.currentPalette.primary) }
                },
                dismissButton = {
                    TextButton(onClick = { saveQueueDialog = false }) { Text("Cancelar", color = AuraColors.TextSecondary) }
                }
            )
        }
    }

    // Sleep Timer Ultra Modal Sheet (Minutes + Track Count + End of Track)
    if (state.showSleepTimerSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setShowSleepTimerSheet(false) },
            containerColor = Color(0xFF0C0D18)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = state.currentPalette.secondary)
                    Spacer(Modifier.width(10.dp))
                    Text("Temporizador Ultra", style = MaterialTheme.typography.titleLarge.copy(color = AuraColors.TextPrimary))
                }
                Text("Baja el volumen suavemente antes de pausarse.", style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary))

                // By track count row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(1, 2, 3, 5)) { n ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(state.currentPalette.secondary.copy(alpha = 0.18f))
                                .clickable { viewModel.setSleepTimerTracks(n) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("Tras $n ${if (n == 1) "canción" else "canciones"}", style = MaterialTheme.typography.labelMedium.copy(color = AuraColors.TextPrimary))
                        }
                    }
                }

                val choices = listOf(
                    "Desactivar" to null,
                    "5 minutos" to 5,
                    "15 minutos" to 15,
                    "30 minutos" to 30,
                    "45 minutos" to 45,
                    "60 minutos" to 60,
                    "Al finalizar esta canción" to -1
                )
                choices.forEach { (label, mins) ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable { viewModel.setSleepTimerMinutes(mins) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, color = AuraColors.TextPrimary))
                    }
                }
            }
        }
    }

    // Add-to-Playlist Picker Dialog
    playlistPickerTrack?.let { targetTrack ->
        var quickName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { playlistPickerTrack = null },
            containerColor = Color(0xFF141624),
            title = {
                Text("Añadir \"${targetTrack.title}\"", color = AuraColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.playlists.forEach { pl ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    viewModel.addTrackToPlaylist(pl.id, targetTrack.id)
                                    playlistPickerTrack = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text("${pl.name} (${pl.trackIds.size})", color = AuraColors.TextPrimary)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = quickName,
                        onValueChange = { quickName = it },
                        placeholder = { Text("O crear nueva playlist...", color = AuraColors.TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = state.currentPalette.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = AuraColors.TextPrimary,
                            unfocusedTextColor = AuraColors.TextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (quickName.isNotBlank()) viewModel.createPlaylist(quickName, listOf(targetTrack.id))
                    playlistPickerTrack = null
                }) { Text("Crear y añadir", color = state.currentPalette.primary) }
            },
            dismissButton = {
                TextButton(onClick = { playlistPickerTrack = null }) { Text("Cerrar", color = AuraColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun FloatingMiniPlayer(
    track: Track,
    state: AuraUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val palette = state.currentPalette
    val progress = if (track.isStream) 1f else (state.positionMs.toFloat() / state.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)

    GlassCard(
        cornerRadius = 22.dp,
        accentBorder = palette.primary.copy(alpha = 0.65f),
        backgroundAlpha = 0.16f,
        onClick = onExpand,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(22.dp), ambientColor = palette.primary, spotColor = palette.primary)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtworkThumb(track = track, size = 44.dp, cornerRadius = 12.dp, highlightColor = palette.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state.isPlaying) {
                            MiniPlayingBars(color = palette.primary, isPlaying = true)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, color = AuraColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${track.artist} • ${track.formatBadge}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = AuraColors.TextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.primary, palette.secondary)))
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play / Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(onClick = onSkipNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente", tint = AuraColors.TextPrimary, modifier = Modifier.size(23.dp))
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = palette.primary,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }
    }
}

@Composable
private fun FloatingAuroraDock(
    selectedTab: MainTab,
    accentColor: Color,
    onSelectTab: (MainTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color(0xE80B0C16))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockTabItem(Icons.Rounded.Home, MainTab.HOME.label, selectedTab == MainTab.HOME, accentColor) {
            onSelectTab(MainTab.HOME)
        }
        DockTabItem(Icons.Rounded.LibraryMusic, MainTab.LIBRARY.label, selectedTab == MainTab.LIBRARY, accentColor) {
            onSelectTab(MainTab.LIBRARY)
        }
        DockTabItem(Icons.Rounded.Equalizer, MainTab.AUDIO_PRO.label, selectedTab == MainTab.AUDIO_PRO, accentColor) {
            onSelectTab(MainTab.AUDIO_PRO)
        }
        DockTabItem(Icons.Rounded.AutoAwesome, MainTab.ULTRA.label, selectedTab == MainTab.ULTRA, accentColor) {
            onSelectTab(MainTab.ULTRA)
        }
    }
}

@Composable
private fun DockTabItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) accent.copy(alpha = 0.20f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) accent else AuraColors.TextMuted,
            modifier = Modifier.size(19.dp)
        )
        if (selected) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
        }
    }
}
