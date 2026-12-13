package com.aura.musicplayer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.musicplayer.model.NowPlayingStage
import com.aura.musicplayer.model.RepeatMode
import com.aura.musicplayer.model.formatDuration
import com.aura.musicplayer.ui.components.AuroraDynamicBackdrop
import com.aura.musicplayer.ui.components.FormatQualityPill
import com.aura.musicplayer.ui.components.GlassCard
import com.aura.musicplayer.ui.components.InteractiveWaveformSeekbar
import com.aura.musicplayer.ui.components.LiveAuroraVisualizerCanvas
import com.aura.musicplayer.ui.theme.AuraColors
import com.aura.musicplayer.viewmodel.AuraUiState
import kotlinx.coroutines.delay

@Composable
fun NowPlayingSheet(
    state: AuraUiState,
    onCollapse: () -> Unit,
    onSelectStage: (NowPlayingStage) -> Unit,
    onCycleVisualizerStyle: () -> Unit,
    onRequestFftPermission: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onAddBookmark: () -> Unit,
    onOpenTrimClip: () -> Unit,
    onOpenMetadataEditor: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenAudioPro: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack ?: return
    val palette = state.currentPalette
    val duration = state.durationMs.coerceAtLeast(1L)
    val progress = if (track.isStream) 0.5f else (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val isFavorite = track.id in state.favorites

    var gestureBadge by remember { mutableStateOf<String?>(null) }
    var horizontalDrag by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(gestureBadge) {
        if (gestureBadge != null) {
            delay(850L)
            gestureBadge = null
        }
    }

    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "artScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AuraColors.PureOledBlack)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 34f) onCollapse()
                }
            }
    ) {
        AuroraDynamicBackdrop(
            palette = palette,
            isPlaying = state.isPlaying,
            intensity = 1.42f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
            )
            Spacer(Modifier.height(8.dp))

            // Top Bar: Collapse | Stage Switcher | Drive Mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimizar", tint = AuraColors.TextPrimary)
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StagePill("Portada", state.nowPlayingStage == NowPlayingStage.ARTWORK, palette.primary) {
                        onSelectStage(NowPlayingStage.ARTWORK)
                    }
                    StagePill("Espectro", state.nowPlayingStage == NowPlayingStage.VISUALIZER, palette.primary) {
                        onSelectStage(NowPlayingStage.VISUALIZER)
                    }
                    StagePill("Letras", state.nowPlayingStage == NowPlayingStage.LYRICS, palette.primary) {
                        onSelectStage(NowPlayingStage.LYRICS)
                    }
                }

                IconButton(
                    onClick = onOpenDriveMode,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.primary.copy(alpha = 0.16f))
                ) {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = "Modo Coche", tint = palette.primary, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

            // Center Interactive Stage (Gesture Artwork | Real FFT Visualizer | Synced Lyrics)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                when (state.nowPlayingStage) {
                    NowPlayingStage.ARTWORK -> {
                        val bmp = state.currentArtwork
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .aspectRatio(1f)
                                .scale(artScale)
                                .shadow(28.dp, RoundedCornerShape(32.dp), ambientColor = palette.primary, spotColor = palette.primary)
                                .clip(RoundedCornerShape(32.dp))
                                .border(
                                    1.2.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            palette.primary.copy(alpha = 0.7f),
                                            Color.White.copy(alpha = 0.12f),
                                            palette.tertiary.copy(alpha = 0.55f)
                                        )
                                    ),
                                    RoundedCornerShape(32.dp)
                                )
                                .background(Color(0xFF0E101D))
                                // Pro Gestures: Double-tap left/right = -10s / +10s; Swipe horizontal = Prev / Next!
                                .pointerInput(track.id) {
                                    detectTapGestures(
                                        onDoubleTap = { offset ->
                                            if (!track.isStream) {
                                                if (offset.x < size.width / 2f) {
                                                    onSeekRelative(-10_000L)
                                                    gestureBadge = "↺ -10 s"
                                                } else {
                                                    onSeekRelative(10_000L)
                                                    gestureBadge = "+10 s ↻"
                                                }
                                            }
                                        }
                                    )
                                }
                                .pointerInput(track.id) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { horizontalDrag = 0f },
                                        onHorizontalDrag = { _, drag -> horizontalDrag += drag },
                                        onDragEnd = {
                                            if (horizontalDrag < -80f) {
                                                onSkipNext()
                                                gestureBadge = "Siguiente →"
                                            } else if (horizontalDrag > 80f) {
                                                onSkipPrev()
                                                gestureBadge = "← Anterior"
                                            }
                                            horizontalDrag = 0f
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (state.isCrossfading) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.68f))
                                        .border(0.8.dp, palette.primary, CircleShape)
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "CROSSFADE ACTIVO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = palette.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = gestureBadge != null,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                gestureBadge?.let { txt ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.78f))
                                            .border(1.dp, palette.primary, CircleShape)
                                            .padding(horizontal = 18.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = txt,
                                            style = MaterialTheme.typography.titleMedium.copy(color = Color.White)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    NowPlayingStage.VISUALIZER -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.94f)
                                .aspectRatio(1f)
                                .clickable(onClick = onCycleVisualizerStyle),
                            contentAlignment = Alignment.Center
                        ) {
                            LiveAuroraVisualizerCanvas(
                                palette = palette,
                                isPlaying = state.isPlaying,
                                progress = progress,
                                waveform = state.currentWaveform,
                                speed = state.audioPro.speed,
                                fftBands = state.fftBands,
                                isRealFftActive = state.isRealFftActive,
                                style = state.visualizerStyle
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FormatQualityPill(
                                        label = "${state.visualizerStyle.label} (Toca)",
                                        accentColor = palette.primary
                                    )
                                    FormatQualityPill(
                                        label = if (state.isRealFftActive) "FFT REAL" else "ACTIVAR FFT",
                                        accentColor = palette.tertiary,
                                        modifier = Modifier.clickable(onClick = onRequestFftPermission)
                                    )
                                }
                            }
                        }
                    }

                    NowPlayingStage.LYRICS -> {
                        SyncedLyricsView(
                            lyrics = state.currentLyrics,
                            positionMs = state.positionMs,
                            accent = palette.primary,
                            onTapLineTime = onSeekTo,
                            onEditLyrics = onOpenMetadataEditor,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Track Metadata + Quality Pill + Favorite Heart
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FormatQualityPill(label = track.qualityLabel, accentColor = palette.primary)
                        if (state.audioPro.speed != 1.0f || state.audioPro.reverbSpace.name != "OFF") {
                            FormatQualityPill(
                                label = "${String.format("%.2fx", state.audioPro.speed)}",
                                accentColor = palette.tertiary
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineMedium.copy(color = AuraColors.TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} • ${track.album}",
                        style = MaterialTheme.typography.bodyLarge.copy(color = AuraColors.TextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (isFavorite) palette.tertiary.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f)
                        )
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorito",
                        tint = if (isFavorite) palette.tertiary else AuraColors.TextPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Interactive Waveform Seekbar + Timestamps
            val abStartFrac = state.audioPro.abLoopStartMs?.let { (it.toFloat() / duration).coerceIn(0f, 1f) }
            val abEndFrac = state.audioPro.abLoopEndMs?.let { (it.toFloat() / duration).coerceIn(0f, 1f) }

            InteractiveWaveformSeekbar(
                waveform = state.currentWaveform,
                progress = progress,
                palette = palette,
                isPlaying = state.isPlaying,
                abLoopStartFrac = abStartFrac,
                abLoopEndFrac = abEndFrac,
                onSeekFraction = { frac -> if (!track.isStream) onSeekTo((frac * duration).toLong()) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (track.isStream) "EN DIRECTO" else formatDuration(state.positionMs),
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.primary)
                )
                Text(
                    text = if (track.isStream) "STREAM HI-FI" else "-${formatDuration((duration - state.positionMs).coerceAtLeast(0L))}",
                    style = MaterialTheme.typography.labelMedium.copy(color = AuraColors.TextSecondary)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Aleatorio",
                        tint = if (state.shuffleEnabled) palette.primary else AuraColors.TextMuted,
                        modifier = Modifier.size(23.dp)
                    )
                }

                IconButton(onClick = onSkipPrev, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = AuraColors.TextPrimary, modifier = Modifier.size(34.dp))
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .shadow(22.dp, CircleShape, ambientColor = palette.primary, spotColor = palette.primary)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.primary, palette.secondary, palette.tertiary)))
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play / Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(38.dp)
                    )
                }

                IconButton(onClick = onSkipNext, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente", tint = AuraColors.TextPrimary, modifier = Modifier.size(34.dp))
                }

                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repetir",
                        tint = if (state.repeatMode != RepeatMode.OFF) palette.primary else AuraColors.TextMuted,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Pro Ultra Action Dock (scrollable glass rail with ALL flagship tools!)
            GlassCard(
                cornerRadius = 22.dp,
                backgroundAlpha = 0.08f,
                modifier = Modifier.fillMaxWidth()
            ) {
                val abLabel = when {
                    state.audioPro.abLoopEndMs != null -> "A↔B"
                    state.audioPro.abLoopStartMs != null -> "A→?"
                    else -> "Bucle A-B"
                }
                val sleepLabel = when {
                    state.audioPro.sleepTimerTracksLeft != null -> "${state.audioPro.sleepTimerTracksLeft} pistas"
                    state.audioPro.sleepTimerEndOfTrack -> "Fin pista"
                    state.audioPro.sleepTimerRemainingMs != null -> formatDuration(state.audioPro.sleepTimerRemainingMs)
                    else -> "Sleep"
                }

                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        ProUtilityAction(Icons.Rounded.Equalizer, "Audio Pro", state.audioPro.eqEnabled, palette.primary, onOpenAudioPro)
                    }
                    item {
                        ProUtilityAction(Icons.Rounded.Loop, abLabel, state.audioPro.abLoopStartMs != null, palette.tertiary, onToggleAbLoop)
                    }
                    if (!track.isStream) {
                        item {
                            ProUtilityAction(Icons.Rounded.BookmarkAdd, "Marcador", false, palette.secondary, onAddBookmark)
                        }
                        item {
                            ProUtilityAction(Icons.Rounded.ContentCut, "Recortar", false, palette.primary, onOpenTrimClip)
                        }
                        item {
                            ProUtilityAction(Icons.Rounded.Edit, "Editar", false, palette.tertiary, onOpenMetadataEditor)
                        }
                    }
                    item {
                        ProUtilityAction(
                            Icons.Rounded.Bedtime,
                            sleepLabel,
                            state.audioPro.sleepTimerRemainingMs != null || state.audioPro.sleepTimerEndOfTrack || state.audioPro.sleepTimerTracksLeft != null,
                            palette.secondary,
                            onOpenSleepTimer
                        )
                    }
                    item {
                        ProUtilityAction(Icons.AutoMirrored.Rounded.QueueMusic, "Cola (${state.queue.size})", false, palette.primary, onOpenQueue)
                    }
                }
            }
        }
    }
}

@Composable
private fun StagePill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected) accent else AuraColors.TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}

@Composable
private fun ProUtilityAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else AuraColors.TextSecondary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) accent else AuraColors.TextSecondary,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}

@Composable
private fun SyncedLyricsView(
    lyrics: List<com.aura.musicplayer.model.LyricLine>,
    positionMs: Long,
    accent: Color,
    onTapLineTime: (Long) -> Unit,
    onEditLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (lyrics.isEmpty()) {
        GlassCard(cornerRadius = 26.dp, modifier = modifier.padding(6.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = accent, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Sin archivo .lrc sincronizado",
                    style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Puedes importar un archivo .lrc o pegar letras directamente desde el editor de metadatos.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .clickable(onClick = onEditLyrics)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("Añadir / Importar .LRC", style = MaterialTheme.typography.labelMedium.copy(color = accent))
                }
            }
        }
        return
    }

    val activeIndex = lyrics.indexOfLast { it.timeMs <= positionMs + 250L }.coerceAtLeast(0)
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
    }

    GlassCard(cornerRadius = 26.dp, modifier = modifier.padding(vertical = 4.dp)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(lyrics) { idx, line ->
                val isCurrent = idx == activeIndex
                Text(
                    text = line.text,
                    style = if (isCurrent) {
                        MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 21.sp,
                            color = AuraColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            color = AuraColors.TextMuted
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onTapLineTime(line.timeMs) }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}
