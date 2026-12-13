package com.aura.musicplayer.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.ui.components.FormatQualityPill
import com.aura.musicplayer.ui.components.GlassCard
import com.aura.musicplayer.ui.components.TrackArtworkThumb
import com.aura.musicplayer.ui.components.TrackRowItem
import com.aura.musicplayer.ui.theme.AuraColors
import com.aura.musicplayer.viewmodel.AuraUiState
import java.util.Calendar

@Composable
fun HomeScreen(
    state: AuraUiState,
    onRequestPermission: () -> Unit,
    onImportFile: () -> Unit,
    onRescan: () -> Unit,
    onToggleDemoTracks: (Boolean) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenAudioPro: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEditMetadata: (Track) -> Unit,
    onActivateSlowedMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 6..12 -> "Buenos días"
            in 13..20 -> "Buenas tardes"
            else -> "Buenas noches"
        }
    }

    val allTracks = state.allTracks
    val favoriteTracks = remember(allTracks, state.favorites) {
        allTracks.filter { it.id in state.favorites }
    }
    val recentTracks = remember(allTracks, state.recentIds) {
        val byId = allTracks.associateBy { it.id }
        state.recentIds.mapNotNull { byId[it] }
    }
    val losslessTracks = remember(allTracks) {
        allTracks.filter { it.formatBadge == "FLAC" || it.formatBadge == "WAV" }
    }
    val topTracks = remember(allTracks, state.playCounts) {
        allTracks.sortedByDescending { state.playCounts[it.id] ?: 0 }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row: Greeting + AURA Wordmark + Quick Import/Scan
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(state.currentPalette.primary, state.currentPalette.tertiary)
                                    )
                                )
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "AURA • HI-FI OLED",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = state.currentPalette.primary,
                                letterSpacing = 1.6.sp
                            )
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.displaySmall.copy(color = AuraColors.TextPrimary)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconAction(
                        icon = Icons.Rounded.FolderOpen,
                        contentDescription = "Importar audio",
                        tint = state.currentPalette.primary,
                        onClick = onImportFile
                    )
                    GlassIconAction(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Escanear biblioteca",
                        tint = AuraColors.TextPrimary,
                        onClick = if (state.hasAudioPermission) onRescan else onRequestPermission
                    )
                }
            }
        }

        // Permission Prompt Card (if local storage permission hasn't been granted yet)
        if (!state.hasAudioPermission) {
            item {
                GlassCard(
                    accentBorder = state.currentPalette.primary,
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(state.currentPalette.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = state.currentPalette.primary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Escanea tu música local",
                                style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                            )
                            Text(
                                text = "Toca para cargar tus MP3, FLAC, WAV, OGG y M4A. Mientras tanto puedes probar las pistas demo Hi-Fi.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
                            )
                        }
                    }
                }
            }
        }

        // Hero Now Playing / Quick Audio Pro Card
        state.currentTrack?.let { current ->
            item {
                GlassCard(
                    cornerRadius = 28.dp,
                    accentBorder = state.currentPalette.primary,
                    backgroundAlpha = 0.14f,
                    onClick = onOpenNowPlaying,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TrackArtworkThumb(
                                track = current,
                                size = 76.dp,
                                cornerRadius = 20.dp,
                                highlightColor = state.currentPalette.primary
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FormatQualityPill(
                                        label = current.formatBadge,
                                        accentColor = state.currentPalette.primary
                                    )
                                    if (current.isDemo) {
                                        FormatQualityPill(
                                            label = "DEMO STUDIO",
                                            accentColor = state.currentPalette.tertiary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = current.title,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 19.sp,
                                        color = AuraColors.TextPrimary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${current.artist} • ${current.album}",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(state.currentPalette.primary, state.currentPalette.secondary)
                                        )
                                    )
                                    .clickable(onClick = onTogglePlayPause),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Reproducir / Pausar",
                                    tint = Color.Black,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        // Audio Pro Live Telemetry Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.35f))
                                .border(0.7.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenAudioPro)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Equalizer,
                                    contentDescription = null,
                                    tint = state.currentPalette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (state.audioPro.eqEnabled) {
                                        "EQ: ${state.audioPro.activePreset}"
                                    } else {
                                        "EQ desactivado"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(color = AuraColors.TextPrimary)
                                )
                            }
                            Text(
                                text = "Crossfade ${state.audioPro.crossfadeSeconds}s • ${String.format("%.2fx", state.audioPro.speed)}",
                                style = MaterialTheme.typography.labelMedium.copy(color = state.currentPalette.primary)
                            )
                        }
                    }
                }
            }
        }

        // Smart Mixes Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mezclas Inteligentes",
                    style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        SmartMixCard(
                            title = "Aleatorio Total",
                            subtitle = "${allTracks.size} pistas",
                            icon = Icons.Rounded.Shuffle,
                            accent = state.currentPalette.primary,
                            onClick = {
                                if (allTracks.isNotEmpty()) {
                                    val shuffled = allTracks.shuffled()
                                    onPlayTrack(shuffled.first(), shuffled)
                                }
                            }
                        )
                    }
                    item {
                        SmartMixCard(
                            title = "Favoritos",
                            subtitle = "${favoriteTracks.size} guardadas",
                            icon = Icons.Rounded.Favorite,
                            accent = state.currentPalette.tertiary,
                            onClick = {
                                if (favoriteTracks.isNotEmpty()) {
                                    onPlayTrack(favoriteTracks.first(), favoriteTracks)
                                }
                            }
                        )
                    }
                    item {
                        SmartMixCard(
                            title = "Hi-Res / Lossless",
                            subtitle = "${losslessTracks.size} FLAC/WAV",
                            icon = Icons.Rounded.HighQuality,
                            accent = Color(0xFF10F5A8),
                            onClick = {
                                if (losslessTracks.isNotEmpty()) {
                                    onPlayTrack(losslessTracks.first(), losslessTracks)
                                }
                            }
                        )
                    }
                    item {
                        SmartMixCard(
                            title = "Slowed & Chill",
                            subtitle = "0.85x + Spatial",
                            icon = Icons.Rounded.Speed,
                            accent = state.currentPalette.secondary,
                            onClick = onActivateSlowedMode
                        )
                    }
                    if (recentTracks.isNotEmpty()) {
                        item {
                            SmartMixCard(
                                title = "Recientes",
                                subtitle = "${recentTracks.size} pistas",
                                icon = Icons.Rounded.History,
                                accent = Color(0xFFF59E0B),
                                onClick = {
                                    onPlayTrack(recentTracks.first(), recentTracks)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Featured Visual Cards Carousel
        if (allTracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.localTracks.isNotEmpty()) "Tu Colección Destacada" else "Pistas Studio Demo",
                            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Demos",
                                style = MaterialTheme.typography.labelMedium.copy(color = AuraColors.TextSecondary)
                            )
                            Spacer(Modifier.width(6.dp))
                            Switch(
                                checked = state.showDemoTracks,
                                onCheckedChange = onToggleDemoTracks,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.Black,
                                    checkedTrackColor = state.currentPalette.primary
                                )
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(allTracks.take(10), key = { "card_${it.id}" }) { track ->
                            val isCurrent = state.currentTrack?.id == track.id
                            GlassCard(
                                cornerRadius = 22.dp,
                                accentBorder = if (isCurrent) state.currentPalette.primary else null,
                                onClick = { onPlayTrack(track, allTracks) },
                                modifier = Modifier.width(152.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Box {
                                        TrackArtworkThumb(
                                            track = track,
                                            size = 132.dp,
                                            cornerRadius = 16.dp,
                                            highlightColor = if (isCurrent) state.currentPalette.primary else null
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                        ) {
                                            FormatQualityPill(
                                                label = track.formatBadge,
                                                accentColor = state.currentPalette.primary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(9.dp))
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 14.sp,
                                            color = if (isCurrent) state.currentPalette.primary else AuraColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 12.sp,
                                            color = AuraColors.TextSecondary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Play List
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = state.currentPalette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Listas para escuchar",
                        style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                    )
                }
                Text(
                    text = "${allTracks.size} pistas",
                    style = MaterialTheme.typography.labelMedium.copy(color = AuraColors.TextMuted)
                )
            }
        }

        items(topTracks.take(15), key = { "home_row_${it.id}" }) { track ->
            TrackRowItem(
                track = track,
                isCurrent = state.currentTrack?.id == track.id,
                isPlaying = state.isPlaying,
                isFavorite = track.id in state.favorites,
                palette = state.currentPalette,
                onClick = { onPlayTrack(track, topTracks) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onEditMetadata = { onEditMetadata(track) }
            )
        }
    }
}

@Composable
private fun GlassIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SmartMixCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    GlassCard(
        cornerRadius = 20.dp,
        accentBorder = accent.copy(alpha = 0.5f),
        onClick = onClick,
        modifier = Modifier.width(138.dp)
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    color = AuraColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 11.sp,
                    color = AuraColors.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
