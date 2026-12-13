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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.musicplayer.model.LibraryCategory
import com.aura.musicplayer.model.SortOrder
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.ui.components.GlassCard
import com.aura.musicplayer.ui.components.TrackArtworkThumb
import com.aura.musicplayer.ui.components.TrackRowItem
import com.aura.musicplayer.ui.theme.AuraColors
import com.aura.musicplayer.viewmodel.AuraUiState

@Composable
fun LibraryScreen(
    state: AuraUiState,
    onSelectCategory: (LibraryCategory) -> Unit,
    onSetSortOrder: (SortOrder) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onSelectAlbum: (String?) -> Unit,
    onSelectArtist: (String?) -> Unit,
    onSelectPlaylist: (String?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onImportFile: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEditMetadata: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val filteredTracks = remember(state.allTracks, state.searchQuery, state.sortOrder, state.playCounts) {
        val q = state.searchQuery.trim()
        val matched = if (q.isEmpty()) {
            state.allTracks
        } else {
            state.allTracks.filter { t ->
                t.title.contains(q, true) ||
                    t.artist.contains(q, true) ||
                    t.album.contains(q, true) ||
                    t.folderName.contains(q, true) ||
                    t.formatBadge.contains(q, true)
            }
        }
        when (state.sortOrder) {
            SortOrder.TITLE -> matched.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> matched.sortedBy { it.artist.lowercase() }
            SortOrder.DURATION -> matched.sortedByDescending { it.durationMs }
            SortOrder.RECENT -> matched.sortedByDescending { it.dateAddedSec }
            SortOrder.MOST_PLAYED -> matched.sortedByDescending { state.playCounts[it.id] ?: 0 }
        }
    }

    val foldersMap = remember(filteredTracks) { filteredTracks.groupBy { it.folderName } }
    val albumsMap = remember(filteredTracks) { filteredTracks.groupBy { it.album } }
    val artistsMap = remember(filteredTracks) { filteredTracks.groupBy { it.artist } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Biblioteca",
                style = MaterialTheme.typography.displaySmall.copy(color = AuraColors.TextPrimary)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(state.currentPalette.primary.copy(alpha = 0.16f))
                        .border(0.8.dp, state.currentPalette.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onImportFile)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Importar",
                            tint = state.currentPalette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Importar",
                            style = MaterialTheme.typography.labelMedium.copy(color = state.currentPalette.primary)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Glass Search Field
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    "Buscar canciones, artistas, FLAC, carpetas...",
                    color = AuraColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = state.currentPalette.primary)
            },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = AuraColors.TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White.copy(alpha = 0.08f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                focusedBorderColor = state.currentPalette.primary.copy(alpha = 0.7f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                focusedTextColor = AuraColors.TextPrimary,
                unfocusedTextColor = AuraColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        // Category Pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LibraryCategory.entries) { cat ->
                val selected = state.libraryCategory == cat
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(
                                    listOf(state.currentPalette.primary, state.currentPalette.secondary)
                                )
                            } else {
                                Brush.horizontalGradient(
                                    listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.05f))
                                )
                            }
                        )
                        .border(
                            0.7.dp,
                            if (selected) Color.Transparent else Color.White.copy(alpha = 0.14f),
                            CircleShape
                        )
                        .clickable { onSelectCategory(cat) }
                        .padding(horizontal = 15.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.Black else AuraColors.TextPrimary
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Content List per Category
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 190.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state.libraryCategory) {
                LibraryCategory.SONGS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(SortOrder.entries) { order ->
                                    val active = state.sortOrder == order
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (active) state.currentPalette.primary.copy(alpha = 0.22f)
                                                else Color.White.copy(alpha = 0.05f)
                                            )
                                            .clickable { onSetSortOrder(order) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = order.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (active) state.currentPalette.primary else AuraColors.TextSecondary
                                            )
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(state.currentPalette.primary.copy(alpha = 0.18f))
                                    .clickable {
                                        if (filteredTracks.isNotEmpty()) {
                                            val shuf = filteredTracks.shuffled()
                                            onPlayTrack(shuf.first(), shuf)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Aleatorio",
                                    tint = state.currentPalette.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    items(filteredTracks, key = { "lib_song_${it.id}" }) { track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = state.currentTrack?.id == track.id,
                            isPlaying = state.isPlaying,
                            isFavorite = track.id in state.favorites,
                            palette = state.currentPalette,
                            onClick = { onPlayTrack(track, filteredTracks) },
                            onToggleFavorite = { onToggleFavorite(track.id) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onEditMetadata = { onEditMetadata(track) }
                        )
                    }
                }

                LibraryCategory.FOLDERS -> {
                    val activeFolder = state.selectedFolder
                    if (activeFolder == null) {
                        items(foldersMap.entries.toList().sortedBy { it.key.lowercase() }) { (folder, list) ->
                            GroupGlassRow(
                                title = folder,
                                subtitle = "${list.size} pistas • ${list.firstOrNull()?.folderPath?.ifBlank { "Local" } ?: ""}",
                                icon = Icons.Rounded.Folder,
                                accent = state.currentPalette.primary,
                                onClick = { onSelectFolder(folder) }
                            )
                        }
                    } else {
                        val tracks = foldersMap[activeFolder].orEmpty()
                        item {
                            DrillDownHeader(
                                title = activeFolder,
                                subtitle = "${tracks.size} archivos de audio",
                                accent = state.currentPalette.primary,
                                onBack = { onSelectFolder(null) },
                                onShufflePlay = {
                                    if (tracks.isNotEmpty()) onPlayTrack(tracks.first(), tracks)
                                }
                            )
                        }
                        items(tracks, key = { "folder_${it.id}" }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = state.currentTrack?.id == track.id,
                                isPlaying = state.isPlaying,
                                isFavorite = track.id in state.favorites,
                                palette = state.currentPalette,
                                onClick = { onPlayTrack(track, tracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }

                LibraryCategory.ALBUMS -> {
                    val activeAlbum = state.selectedAlbum
                    if (activeAlbum == null) {
                        items(albumsMap.entries.toList().sortedBy { it.key.lowercase() }) { (album, list) ->
                            val first = list.first()
                            GlassCard(
                                cornerRadius = 18.dp,
                                onClick = { onSelectAlbum(album) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtworkThumb(track = first, size = 54.dp, cornerRadius = 14.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = album,
                                            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${first.artist} • ${list.size} pistas",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = null,
                                        tint = state.currentPalette.secondary
                                    )
                                }
                            }
                        }
                    } else {
                        val tracks = albumsMap[activeAlbum].orEmpty()
                        item {
                            DrillDownHeader(
                                title = activeAlbum,
                                subtitle = "${tracks.size} pistas",
                                accent = state.currentPalette.secondary,
                                onBack = { onSelectAlbum(null) },
                                onShufflePlay = {
                                    if (tracks.isNotEmpty()) onPlayTrack(tracks.first(), tracks)
                                }
                            )
                        }
                        items(tracks, key = { "alb_${it.id}" }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = state.currentTrack?.id == track.id,
                                isPlaying = state.isPlaying,
                                isFavorite = track.id in state.favorites,
                                palette = state.currentPalette,
                                onClick = { onPlayTrack(track, tracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }

                LibraryCategory.ARTISTS -> {
                    val activeArtist = state.selectedArtist
                    if (activeArtist == null) {
                        items(artistsMap.entries.toList().sortedBy { it.key.lowercase() }) { (artist, list) ->
                            GroupGlassRow(
                                title = artist,
                                subtitle = "${list.size} pistas • ${list.map { it.album }.distinct().size} álbumes",
                                icon = Icons.Rounded.Person,
                                accent = state.currentPalette.tertiary,
                                onClick = { onSelectArtist(artist) }
                            )
                        }
                    } else {
                        val tracks = artistsMap[activeArtist].orEmpty()
                        item {
                            DrillDownHeader(
                                title = activeArtist,
                                subtitle = "${tracks.size} pistas",
                                accent = state.currentPalette.tertiary,
                                onBack = { onSelectArtist(null) },
                                onShufflePlay = {
                                    if (tracks.isNotEmpty()) onPlayTrack(tracks.first(), tracks)
                                }
                            )
                        }
                        items(tracks, key = { "art_${it.id}" }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = state.currentTrack?.id == track.id,
                                isPlaying = state.isPlaying,
                                isFavorite = track.id in state.favorites,
                                palette = state.currentPalette,
                                onClick = { onPlayTrack(track, tracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }

                LibraryCategory.PLAYLISTS -> {
                    val activePl = state.playlists.firstOrNull { it.id == state.selectedPlaylistId }
                    if (activePl == null) {
                        item {
                            GlassCard(
                                cornerRadius = 18.dp,
                                accentBorder = state.currentPalette.primary,
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(state.currentPalette.primary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Nueva playlist",
                                            tint = state.currentPalette.primary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Crear nueva playlist",
                                            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                                        )
                                        Text(
                                            text = "Organiza tus pistas por estado de ánimo o género",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
                                        )
                                    }
                                }
                            }
                        }

                        items(state.playlists, key = { it.id }) { pl ->
                            GlassCard(
                                cornerRadius = 18.dp,
                                onClick = { onSelectPlaylist(pl.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(state.currentPalette.secondary.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                            contentDescription = null,
                                            tint = state.currentPalette.secondary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pl.name,
                                            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                                        )
                                        Text(
                                            text = "${pl.trackIds.size} pistas",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
                                        )
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Eliminar playlist",
                                            tint = AuraColors.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val trackById = state.allTracks.associateBy { it.id }
                        val tracks = activePl.trackIds.mapNotNull { trackById[it] }
                        item {
                            DrillDownHeader(
                                title = activePl.name,
                                subtitle = "${tracks.size} pistas",
                                accent = state.currentPalette.primary,
                                onBack = { onSelectPlaylist(null) },
                                onShufflePlay = {
                                    if (tracks.isNotEmpty()) onPlayTrack(tracks.first(), tracks)
                                }
                            )
                        }
                        items(tracks, key = { "pl_${activePl.id}_${it.id}" }) { track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = state.currentTrack?.id == track.id,
                                isPlaying = state.isPlaying,
                                isFavorite = track.id in state.favorites,
                                palette = state.currentPalette,
                                onClick = { onPlayTrack(track, tracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = Color(0xFF121320),
            title = { Text("Nueva Playlist", color = AuraColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Ej: Synthwave Nocturno", color = AuraColors.TextMuted) },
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
                TextButton(
                    onClick = {
                        onCreatePlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreatePlaylistDialog = false
                    }
                ) {
                    Text("Crear", color = state.currentPalette.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancelar", color = AuraColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun GroupGlassRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    GlassCard(
        cornerRadius = 18.dp,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DrillDownHeader(
    title: String,
    subtitle: String,
    accent: Color,
    onBack: () -> Unit,
    onShufflePlay: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = AuraColors.TextPrimary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(color = AuraColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.22f))
                .clickable(onClick = onShufflePlay)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Reproducir",
                style = MaterialTheme.typography.labelMedium.copy(color = accent)
            )
        }
    }
}
