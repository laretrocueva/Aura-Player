package com.aura.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.desktop.audio.StudioDspChain
import com.aura.desktop.data.DesktopLibraryManager
import com.aura.desktop.model.DesktopBookmark
import com.aura.desktop.model.DesktopTrack
import com.aura.desktop.model.RadioStation
import com.aura.desktop.model.VisualizerMode
import com.aura.desktop.model.WinampSkinColors
import com.aura.desktop.model.WinampSkinId
import com.aura.desktop.model.formatTime
import com.aura.desktop.state.DesktopUiState
import com.aura.desktop.state.RightDrawerTab

/**
 * Iconic Winamp Modular Bottom Deck featuring 4 switchable tabs:
 * - PLAYLIST (Winamp classic monospace tracklist with reorder, sort, search, M3U8, Drag-and-Drop)
 * - LETRAS (Interactive Synced .LRC Lyrics viewer & editor)
 * - RADIO (Live Hi-Fi Internet Radio + Custom URL Streams)
 * - ULTRA (AURA Wrapped Stats, Bookmarks, Duplicates, Sleep Timer, Skins, Backup JSON & Winamp Hotkeys)
 */
@Composable
fun WinampPlaylistAndUltraDeck(
    state: DesktopUiState,
    skin: WinampSkinColors,
    onSelectTab: (RightDrawerTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onPlayTrack: (DesktopTrack) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onEditMetadata: (DesktopTrack) -> Unit,
    onSortByTitle: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenFolder: () -> Unit,
    onExportM3u8: () -> Unit,
    onImportM3u8: () -> Unit,
    onToggleDemoTracks: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayRadio: (RadioStation) -> Unit,
    onAddRadio: (String, String, String) -> Unit,
    onDeleteRadio: (String) -> Unit,
    onAddBookmark: () -> Unit,
    onJumpBookmark: (DesktopBookmark) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onSetSleepMinutes: (Int?) -> Unit,
    onSetSleepTracks: (Int) -> Unit,
    onSelectSkin: (WinampSkinId) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    WinampBevelBox(
        skin = skin,
        bgColor = skin.chassisBg,
        modifier = modifier.fillMaxWidth().padding(6.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Top Tab Bar + Quick Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RightDrawerTab.entries.forEach { tab ->
                        WinampSmallButton(
                            text = tab.label,
                            skin = skin,
                            active = state.activeDrawerTab == tab,
                            onClick = { onSelectTab(tab) }
                        )
                    }
                }

                val totalDur = state.tracks.sumOf { it.durationMs }
                Text(
                    text = "${state.tracks.size} PISTAS • ${formatTime(totalDur)} • ARRASTRA MP3/FLAC/WAV/OGG",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    color = skin.textSecondary
                )
            }

            // Tab Body
            when (state.activeDrawerTab) {
                RightDrawerTab.PLAYLIST -> PlaylistTabBody(
                    state = state,
                    skin = skin,
                    onSearchChange = onSearchChange,
                    onPlayTrack = onPlayTrack,
                    onMoveTrack = onMoveTrack,
                    onRemoveTrack = onRemoveTrack,
                    onToggleFavorite = onToggleFavorite,
                    onEditMetadata = onEditMetadata,
                    onSortByTitle = onSortByTitle,
                    onOpenFiles = onOpenFiles,
                    onOpenFolder = onOpenFolder,
                    onExportM3u8 = onExportM3u8,
                    onImportM3u8 = onImportM3u8,
                    onToggleDemoTracks = onToggleDemoTracks,
                    modifier = Modifier.weight(1f)
                )

                RightDrawerTab.LYRICS -> LyricsTabBody(
                    state = state,
                    skin = skin,
                    onSeekTo = onSeekTo,
                    onEditCurrent = { state.currentTrack?.let(onEditMetadata) },
                    modifier = Modifier.weight(1f)
                )

                RightDrawerTab.RADIO -> RadioTabBody(
                    state = state,
                    skin = skin,
                    onPlayRadio = onPlayRadio,
                    onAddRadio = onAddRadio,
                    onDeleteRadio = onDeleteRadio,
                    modifier = Modifier.weight(1f)
                )

                RightDrawerTab.ULTRA -> UltraTabBody(
                    state = state,
                    skin = skin,
                    onAddBookmark = onAddBookmark,
                    onJumpBookmark = onJumpBookmark,
                    onDeleteBookmark = onDeleteBookmark,
                    onSetSleepMinutes = onSetSleepMinutes,
                    onSetSleepTracks = onSetSleepTracks,
                    onSelectSkin = onSelectSkin,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onPlayTrack = onPlayTrack,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PlaylistTabBody(
    state: DesktopUiState,
    skin: WinampSkinColors,
    onSearchChange: (String) -> Unit,
    onPlayTrack: (DesktopTrack) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onEditMetadata: (DesktopTrack) -> Unit,
    onSortByTitle: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenFolder: () -> Unit,
    onExportM3u8: () -> Unit,
    onImportM3u8: () -> Unit,
    onToggleDemoTracks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(state.tracks, state.searchQuery) {
        val q = state.searchQuery.trim()
        if (q.isEmpty()) state.tracks.mapIndexed { i, t -> i to t }
        else state.tracks.mapIndexedNotNull { i, t ->
            if (t.title.contains(q, true) || t.artist.contains(q, true) || t.formatBadge.contains(q, true)) i to t else null
        }
    }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Search Input + Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WinampBevelBox(skin = skin, recessed = true, modifier = Modifier.weight(1f).height(24.dp)) {
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                    if (state.searchQuery.isEmpty()) {
                        Text(
                            "Filtrar playlist (o pulsa J para Jump to File)...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = skin.textSecondary.copy(alpha = 0.65f)
                        )
                    }
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        cursorBrush = SolidColor(skin.accentPrimary),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = skin.ledText),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            WinampSmallButton("+ ARCHIVO", skin, false, onOpenFiles)
            WinampSmallButton("+ CARPETA", skin, false, onOpenFolder)
            WinampSmallButton("A-Z", skin, false, onSortByTitle)
            WinampSmallButton("IMP M3U8", skin, false, onImportM3u8)
            WinampSmallButton("EXP M3U8", skin, false, onExportM3u8)
            WinampSmallButton("DEMOS", skin, state.showDemoTracks, onToggleDemoTracks)
        }

        // Classic Dark Recessed Winamp Tracklist
        WinampBevelBox(skin = skin, recessed = true, modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                itemsIndexed(filtered, key = { _, pair -> pair.second.id }) { _, (origIdx, track) ->
                    val isCur = state.currentTrack?.id == track.id
                    val isFav = track.id in state.favorites
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isCur) skin.playlistSelectedBg else Color.Transparent)
                            .clickable { onPlayTrack(track) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${origIdx + 1}.",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = if (isCur) Color.White else skin.textSecondary,
                            modifier = Modifier.width(26.dp)
                        )
                        Text(
                            text = track.displayTitle,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.sp,
                            color = if (isCur) Color.White else skin.ledText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "[${track.formatBadge}]",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = if (track.formatBadge in setOf("FLAC", "WAV")) skin.accentPrimary else skin.textSecondary
                        )
                        Text(
                            text = formatTime(track.durationMs),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = if (isCur) Color.White else skin.ledText,
                            modifier = Modifier.width(42.dp)
                        )
                        // Mini row tools: Fav, Edit ID3, Move Up/Down, Remove
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Fav",
                            tint = if (isFav) skin.accentHot else skin.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(14.dp).clickable { onToggleFavorite(track.id) }
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Editar ID3",
                            tint = skin.textSecondary,
                            modifier = Modifier.size(14.dp).clickable { onEditMetadata(track) }
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Subir",
                            tint = skin.textSecondary,
                            modifier = Modifier.size(14.dp).clickable { onMoveTrack(origIdx, origIdx - 1) }
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Bajar",
                            tint = skin.textSecondary,
                            modifier = Modifier.size(14.dp).clickable { onMoveTrack(origIdx, origIdx + 1) }
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Quitar",
                            tint = skin.accentHot.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp).clickable { onRemoveTrack(origIdx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsTabBody(
    state: DesktopUiState,
    skin: WinampSkinColors,
    onSeekTo: (Long) -> Unit,
    onEditCurrent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lyrics = state.currentLyrics
    val activeIdx = lyrics.indexOfLast { it.timeMs <= state.positionMs + 200L }.coerceAtLeast(0)
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx) {
        if (lyrics.isNotEmpty()) listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
    }

    WinampBevelBox(skin = skin, recessed = true, modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LETRAS SINCRONIZADAS (.LRC) — Toca cualquier verso para saltar",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = skin.textSecondary
                )
                WinampSmallButton("EDITAR LETRAS / ID3", skin, false, onEditCurrent)
            }
            Spacer(Modifier.height(8.dp))
            if (lyrics.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Sin letras .lrc para esta pista — usa 'EDITAR LETRAS' o prueba las pistas Studio Demo.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = skin.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lyrics) { idx, line ->
                        val active = idx == activeIdx
                        Text(
                            text = "[${formatTime(line.timeMs)}]  ${line.text}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Normal,
                            fontSize = if (active) 14.sp else 11.sp,
                            color = if (active) skin.ledText else skin.textSecondary.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeekTo(line.timeMs) }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioTabBody(
    state: DesktopUiState,
    skin: WinampSkinColors,
    onPlayRadio: (RadioStation) -> Unit,
    onAddRadio: (String, String, String) -> Unit,
    onDeleteRadio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var rName by remember { mutableStateOf("") }
    var rUrl by remember { mutableStateOf("https://") }
    var rGenre by remember { mutableStateOf("Chill / MP3") }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Add custom radio URL row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WinampInputBox(rName, { rName = it }, "Nombre emisora...", skin, Modifier.weight(0.9f))
            WinampInputBox(rUrl, { rUrl = it }, "https://stream-url.mp3", skin, Modifier.weight(1.4f))
            WinampInputBox(rGenre, { rGenre = it }, "Género", skin, Modifier.weight(0.6f))
            WinampSmallButton("+ AÑADIR", skin, active = true, onClick = {
                onAddRadio(rName, rUrl, rGenre)
                rName = ""; rUrl = "https://"
            })
        }

        WinampBevelBox(skin = skin, recessed = true, modifier = Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                itemsIndexed(state.allRadios) { _, st ->
                    val playing = state.currentTrack?.id == st.id && state.isPlaying
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (playing) skin.playlistSelectedBg else skin.panelBg.copy(alpha = 0.6f))
                            .clickable { onPlayRadio(st) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Radio else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = skin.accentPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = st.name,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (playing) Color.White else skin.ledText,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${st.genre} • ${st.subtitle}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = skin.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (st.isCustom) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Borrar",
                                tint = skin.accentHot,
                                modifier = Modifier.size(15.dp).clickable { onDeleteRadio(st.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UltraTabBody(
    state: DesktopUiState,
    skin: WinampSkinColors,
    onAddBookmark: () -> Unit,
    onJumpBookmark: (DesktopBookmark) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onSetSleepMinutes: (Int?) -> Unit,
    onSetSleepTracks: (Int) -> Unit,
    onSelectSkin: (WinampSkinId) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onPlayTrack: (DesktopTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    val duplicates = remember(state.tracks) { DesktopLibraryManager.findDuplicateGroups(state.tracks) }
    val totalPlays = state.playCounts.values.sum()
    val losslessCount = state.tracks.count { it.formatBadge in setOf("FLAC", "WAV") }
    val topTrack = state.tracks.maxByOrNull { state.playCounts[it.id] ?: 0 }?.takeIf { (state.playCounts[it.id] ?: 0) > 0 }

    WinampBevelBox(skin = skin, recessed = true, modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Skins Switcher
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SKINS:", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = skin.textSecondary)
                WinampSkinId.entries.forEach { sid ->
                    WinampSmallButton(sid.label, skin, active = state.skin == sid, onClick = { onSelectSkin(sid) })
                }
            }

            // 2. AURA Wrapped Local Stats
            Row(
                modifier = Modifier.fillMaxWidth().background(skin.panelBg).padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AURA WRAPPED: ${state.totalListenSeconds / 60} min escuchados • $totalPlays plays • $losslessCount/${state.tracks.size} Lossless" +
                        (topTrack?.let { " • Top: ${it.title}" } ?: ""),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = skin.ledText
                )
            }

            // 3. Sleep Timer Ultra
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val sleepTxt = when {
                    state.sleepTimerTracksLeft != null -> "SLEEP (${state.sleepTimerTracksLeft} pistas):"
                    state.sleepTimerSecLeft != null -> "SLEEP (${formatTime(state.sleepTimerSecLeft * 1000L)}):"
                    else -> "SLEEP TIMER:"
                }
                Text(sleepTxt, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = skin.accentSecondary)
                WinampSmallButton("OFF", skin, false, onClick = { onSetSleepMinutes(null) })
                listOf(10, 20, 30, 60).forEach { m -> WinampSmallButton("${m}m", skin, false, onClick = { onSetSleepMinutes(m) }) }
                listOf(1, 3, 5).forEach { n -> WinampSmallButton("Tras $n", skin, state.sleepTimerTracksLeft == n, onClick = { onSetSleepTracks(n) }) }
            }

            // 4. Bookmarks + Backup + Duplicates
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WinampSmallButton("+ GUARDAR MARCADOR", skin, active = true, onClick = onAddBookmark)
                WinampSmallButton("EXPORTAR BACKUP JSON", skin, false, onExportBackup)
                WinampSmallButton("RESTAURAR JSON", skin, false, onImportBackup)
                Text(
                    text = "Duplicados: ${duplicates.size} grupos",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = if (duplicates.isNotEmpty()) skin.accentHot else skin.textSecondary
                )
            }

            if (state.bookmarks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    state.bookmarks.take(5).forEach { bm ->
                        Row(
                            modifier = Modifier.fillMaxWidth().background(skin.panelBg).clickable { onJumpBookmark(bm) }.padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = skin.accentPrimary, modifier = Modifier.size(14.dp))
                            Text(
                                text = "[${formatTime(bm.positionMs)}] ${bm.trackTitle} — ${bm.label}",
                                fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = skin.ledText,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = skin.accentHot, modifier = Modifier.size(14.dp).clickable { onDeleteBookmark(bm.id) })
                        }
                    }
                }
            }

            if (duplicates.isNotEmpty()) {
                duplicates.take(3).forEach { grp ->
                    Text(
                        text = "⚠ Duplicado: ${grp.first().title} (${grp.joinToString(" | ") { "${it.formatBadge} ${it.bitrateKbps}k" }})",
                        fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = skin.accentSecondary,
                        modifier = Modifier.clickable { onPlayTrack(grp.first()) }
                    )
                }
            }

            // 5. Classic Winamp Hotkeys Cheatsheet
            Text(
                text = "ATAJOS WINAMP:  Z=Anterior | X=Play | C=Pausa | V=Stop | B=Siguiente | Space=Play/Pausa | J=Jump to File | M=Milkdrop | S=Shuffle | R=Repeat | ↑↓=Vol | ←→=±5s",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = skin.textSecondary
            )
        }
    }
}

@Composable
fun WinampInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    skin: WinampSkinColors,
    modifier: Modifier = Modifier
) {
    WinampBevelBox(skin = skin, recessed = true, modifier = modifier.height(24.dp)) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = skin.textSecondary.copy(alpha = 0.6f))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(skin.accentPrimary),
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = skin.ledText),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Iconic Winamp "J" Jump-to-File Instant Fuzzy Search Overlay!
 */
@Composable
fun JumpToFileOverlay(
    tracks: List<DesktopTrack>,
    skin: WinampSkinColors,
    onSelect: (DesktopTrack) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(tracks, query) {
        if (query.isBlank()) tracks else tracks.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        WinampBevelBox(
            skin = skin,
            bgColor = skin.chassisBg,
            modifier = Modifier.width(480.dp).height(330.dp).clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("JUMP TO FILE (ATAJO J)", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = skin.accentPrimary)
                    WinampSmallButton("ESC", skin, false, onDismiss)
                }
                WinampInputBox(query, { query = it }, "Escribe título, artista o álbum...", skin, Modifier.fillMaxWidth())
                WinampBevelBox(skin = skin, recessed = true, modifier = Modifier.fillMaxWidth().weight(1f)) {
                    LazyColumn(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        itemsIndexed(matches) { idx, t ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onSelect(t) }.padding(horizontal = 6.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${idx + 1}. ${t.displayTitle}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = skin.ledText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(formatTime(t.durationMs), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = skin.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Large Milkdrop / Visualizer Showcase Overlay (Shortcut: M or MILK button!).
 */
@Composable
fun MilkdropShowcaseOverlay(
    state: DesktopUiState,
    dsp: StudioDspChain,
    skin: WinampSkinColors,
    onSelectMode: (VisualizerMode) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.88f)).padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    VisualizerMode.entries.forEach { m ->
                        WinampSmallButton(m.label, skin, active = state.visualizerMode == m, onClick = { onSelectMode(m) })
                    }
                }
                WinampSmallButton("CERRAR (ESC)", skin, active = true, onClick = onDismiss)
            }
            WinampLiveVisualizer(
                dsp = dsp,
                mode = state.visualizerMode,
                skin = skin,
                isPlaying = state.isPlaying,
                onClick = {
                    val all = VisualizerMode.entries
                    onSelectMode(all[(all.indexOf(state.visualizerMode) + 1) % all.size])
                },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Text(
                text = "♫ ${state.currentTrack?.displayTitle ?: "AURA Winamp Ultra"}  •  ${formatTime(state.positionMs)} / ${formatTime(state.durationMs)}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = skin.ledText
            )
        }
    }
}

/**
 * Real ID3 / FLAC / OGG Metadata & .LRC Lyrics Editor Modal!
 */
@Composable
fun DesktopMetadataEditorOverlay(
    track: DesktopTrack,
    skin: WinampSkinColors,
    onDismiss: () -> Unit,
    onSave: (title: String, artist: String, album: String, genre: String, lyrics: String) -> Unit
) {
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var genre by remember(track.id) { mutableStateOf(track.genre) }
    var lyrics by remember(track.id) { mutableStateOf(track.lyricsRaw.orEmpty()) }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        WinampBevelBox(
            skin = skin,
            bgColor = skin.chassisBg,
            modifier = Modifier.width(500.dp).clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("EDITOR REAL ID3 / FLAC / OGG + LETRAS .LRC", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = skin.accentPrimary)
                WinampInputBox(title, { title = it }, "Título", skin, Modifier.fillMaxWidth())
                WinampInputBox(artist, { artist = it }, "Artista", skin, Modifier.fillMaxWidth())
                WinampInputBox(album, { album = it }, "Álbum", skin, Modifier.fillMaxWidth())
                WinampInputBox(genre, { genre = it }, "Género", skin, Modifier.fillMaxWidth())
                WinampBevelBox(skin = skin, recessed = true, modifier = Modifier.fillMaxWidth().height(110.dp)) {
                    BasicTextField(
                        value = lyrics,
                        onValueChange = { lyrics = it },
                        cursorBrush = SolidColor(skin.accentPrimary),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = skin.ledText),
                        modifier = Modifier.fillMaxSize().padding(8.dp)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    WinampSmallButton("CANCELAR", skin, false, onDismiss)
                    Spacer(Modifier.width(8.dp))
                    WinampSmallButton("GUARDAR EN DISCO", skin, true, onClick = {
                        onSave(title, artist, album, genre, lyrics)
                    })
                }
            }
        }
    }
}
