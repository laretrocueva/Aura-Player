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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.musicplayer.model.AudioBookmark
import com.aura.musicplayer.model.Playlist
import com.aura.musicplayer.model.RadioStation
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.model.formatDuration
import com.aura.musicplayer.ui.components.FormatQualityPill
import com.aura.musicplayer.ui.components.GlassCard
import com.aura.musicplayer.ui.theme.AuraColors
import com.aura.musicplayer.viewmodel.AuraUiState
import kotlin.math.roundToInt

/**
 * AURA Ultra Hub (Tab 4):
 * - AURA Wrapped (Private On-Device Listening Stats)
 * - Online Hi-Fi Radio / Custom URL Streams
 * - Audio Bookmarks
 * - Duplicate Track Detector & Folder Blacklist
 * - Import Folder Tree, M3U8 Export/Import, JSON Backup/Restore
 * - Shake-to-Skip, Real FFT Visualizer permission & Drive Mode shortcut
 */
@Composable
fun UltraHubScreen(
    state: AuraUiState,
    onPlayRadio: (RadioStation) -> Unit,
    onAddRadio: (String, String, String) -> Unit,
    onDeleteRadio: (String) -> Unit,
    onPlayBookmark: (AudioBookmark) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onToggleBlacklistFolder: (String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onImportFolder: () -> Unit,
    onExportM3u8: (Playlist) -> Unit,
    onImportM3u8: () -> Unit,
    onExportBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onSetShake: (Boolean, Float) -> Unit,
    onRequestFftPermission: () -> Unit,
    onEnterDriveMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = state.currentPalette
    var showAddRadioDialog by remember { mutableStateOf(false) }
    var showBlacklistDialog by remember { mutableStateOf(false) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }
    var showM3uExportPicker by remember { mutableStateOf(false) }

    val totalMinutes = (state.totalListenSeconds / 60L)
    val totalPlays = state.playCounts.values.sum()
    val allTracks = state.allTracks
    val losslessCount = allTracks.count { it.formatBadge == "FLAC" || it.formatBadge == "WAV" }
    val losslessRatio = if (allTracks.isNotEmpty()) losslessCount.toFloat() / allTracks.size else 0f

    val topTrack = remember(allTracks, state.playCounts) {
        allTracks.maxByOrNull { state.playCounts[it.id] ?: 0 }
            ?.takeIf { (state.playCounts[it.id] ?: 0) > 0 }
    }
    val topArtist = remember(allTracks, state.playCounts) {
        allTracks.groupBy { it.artist }
            .mapValues { (_, list) -> list.sumOf { state.playCounts[it.id] ?: 0 } }
            .maxByOrNull { it.value }
            ?.takeIf { it.value > 0 }
    }
    val peakHour = remember(state.hourlyListenSeconds) {
        state.hourlyListenSeconds.maxByOrNull { it.value }?.key
    }
    val duplicates = remember(allTracks) { state.duplicateGroups }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "AURA v2.0 • FLAGSHIP",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.primary,
                            letterSpacing = 1.6.sp
                        )
                    )
                    Text(
                        text = "Centro Ultra",
                        style = MaterialTheme.typography.displaySmall.copy(color = AuraColors.TextPrimary)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(listOf(palette.primary, palette.secondary))
                        )
                        .clickable(onClick = onEnterDriveMode)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = "Modo Conducción",
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Coche",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        // 1. AURA WRAPPED (100% Private Local Stats)
        item {
            GlassCard(
                cornerRadius = 26.dp,
                accentBorder = palette.primary.copy(alpha = 0.65f),
                backgroundAlpha = 0.14f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Insights, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "AURA Wrapped • Privado Local",
                            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            value = "${totalMinutes}m",
                            label = "Escuchados",
                            accent = palette.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            value = "$totalPlays",
                            label = "Reproducciones",
                            accent = palette.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            value = if (peakHour != null) "${peakHour}:00" else "--:--",
                            label = "Hora Pico",
                            accent = palette.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (topTrack != null || topArtist != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.35f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            topTrack?.let { t ->
                                Text(
                                    text = "Top Canción: ${t.title} (${state.playCounts[t.id]}x)",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            topArtist?.let { (art, count) ->
                                Text(
                                    text = "Top Artista: $art ($count reproducciones)",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.primary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Calidad Biblioteca: ${(losslessRatio * 100).roundToInt()}% Lossless (FLAC/WAV)",
                                style = MaterialTheme.typography.labelSmall.copy(color = AuraColors.TextSecondary)
                            )
                            Text(
                                text = "$losslessCount / ${allTracks.size}",
                                style = MaterialTheme.typography.labelSmall.copy(color = palette.primary)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { losslessRatio.coerceIn(0f, 1f) },
                            color = palette.primary,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }

        // 2. ONLINE RADIO & HI-FI STREAMS
        item {
            GlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Radio, contentDescription = null, tint = palette.tertiary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Radio Online & Streams URL",
                                style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.tertiary.copy(alpha = 0.2f))
                                .clickable { showAddRadioDialog = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.tertiary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("URL", style = MaterialTheme.typography.labelSmall.copy(color = palette.tertiary))
                            }
                        }
                    }

                    state.allRadioStations.forEach { st ->
                        val isPlayingThis = state.currentTrack?.id == st.id && state.isPlaying
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isPlayingThis) palette.tertiary.copy(alpha = 0.18f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .clickable { onPlayRadio(st) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.tertiary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlayingThis) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = palette.tertiary
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = st.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        color = AuraColors.TextPrimary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${st.genre} • ${st.subtitle}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp,
                                        color = AuraColors.TextSecondary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (st.isCustom) {
                                IconButton(
                                    onClick = { onDeleteRadio(st.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Borrar", tint = AuraColors.TextMuted, modifier = Modifier.size(18.dp))
                                }
                            } else {
                                FormatQualityPill(label = "LIVE", accentColor = palette.tertiary)
                            }
                        }
                    }
                }
            }
        }

        // 3. BOOKMARKS (PODCASTS / DJ SETS / FAVORITE MOMENTS)
        item {
            GlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = palette.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Marcadores Guardados (${state.bookmarks.size})",
                            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                        )
                    }
                    if (state.bookmarks.isEmpty()) {
                        Text(
                            text = "Toca el icono de Marcador en la pantalla Now Playing para guardar el minuto exacto de cualquier canción, podcast o sesión.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
                        )
                    } else {
                        state.bookmarks.take(8).forEach { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .clickable { onPlayBookmark(bm) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FormatQualityPill(label = formatDuration(bm.positionMs), accentColor = palette.secondary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bm.trackTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, color = AuraColors.TextPrimary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bm.label} • ${bm.trackArtist}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = AuraColors.TextSecondary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onDeleteBookmark(bm.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Borrar", tint = AuraColors.TextMuted, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. SENSORS & REAL FFT VISUALIZER
        item {
            GlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Sensores y Visualizador FFT Real",
                            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                        )
                    }

                    // Real FFT Audio Tap toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .clickable(onClick = onRequestFftPermission)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Espectro FFT Real (Android Visualizer)",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, color = AuraColors.TextPrimary)
                            )
                            Text(
                                text = if (state.isRealFftActive) "Activo — reaccionando al audio real" else "Toca para activar captura FFT en vivo",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = AuraColors.TextSecondary)
                            )
                        }
                        FormatQualityPill(
                            label = if (state.isRealFftActive) "FFT ON" else "ACTIVAR",
                            accentColor = palette.primary
                        )
                    }

                    // Shake-to-Skip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Vibration, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Agitar para cambiar canción",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, color = AuraColors.TextPrimary)
                                )
                                Text(
                                    text = "Ideal corriendo o en el gimnasio",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = AuraColors.TextSecondary)
                                )
                            }
                        }
                        Switch(
                            checked = state.shakeToSkipEnabled,
                            onCheckedChange = { onSetShake(it, state.shakeSensitivity) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = palette.primary
                            )
                        )
                    }

                    if (state.shakeToSkipEnabled) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Sensibilidad de agitado", style = MaterialTheme.typography.labelMedium.copy(color = AuraColors.TextSecondary))
                                Text("${(state.shakeSensitivity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium.copy(color = palette.primary))
                            }
                            Slider(
                                value = state.shakeSensitivity,
                                onValueChange = { onSetShake(true, it) },
                                valueRange = 0.1f..1f,
                                colors = SliderDefaults.colors(thumbColor = palette.primary, activeTrackColor = palette.primary)
                            )
                        }
                    }
                }
            }
        }

        // 5. LIBRARY PRO TOOLS (Folder Tree, Blacklist, Duplicates, M3U8, JSON Backup)
        item {
            GlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Herramientas Biblioteca Pro y Backup",
                        style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
                    )

                    UltraToolRow(
                        icon = Icons.Rounded.CreateNewFolder,
                        title = "Importar Carpeta Completa",
                        subtitle = "Añade todos los MP3/FLAC/WAV de una carpeta SD o Descargas",
                        accent = palette.primary,
                        onClick = onImportFolder
                    )
                    UltraToolRow(
                        icon = Icons.Rounded.FolderOff,
                        title = "Lista Negra de Carpetas (${state.blacklistedFolders.size} ocultas)",
                        subtitle = "Oculta notas de voz de WhatsApp, grabaciones o tonos",
                        accent = palette.secondary,
                        onClick = { showBlacklistDialog = true }
                    )
                    UltraToolRow(
                        icon = Icons.Rounded.ContentCopy,
                        title = "Detector de Duplicados (${duplicates.size} grupos)",
                        subtitle = "Localiza canciones repetidas y compara sus bitrates",
                        accent = palette.tertiary,
                        onClick = { showDuplicatesDialog = true }
                    )
                    UltraToolRow(
                        icon = Icons.Rounded.FileUpload,
                        title = "Exportar Playlist a .M3U8",
                        subtitle = "Compatible con VLC, Poweramp y reproductores de PC",
                        accent = palette.primary,
                        onClick = { showM3uExportPicker = true }
                    )
                    UltraToolRow(
                        icon = Icons.Rounded.FileDownload,
                        title = "Importar Playlist .M3U / .M3U8",
                        subtitle = "Empareja automáticamente tus archivos locales",
                        accent = palette.primary,
                        onClick = onImportM3u8
                    )
                    UltraToolRow(
                        icon = Icons.Rounded.Backup,
                        title = "Exportar Backup Completo (.JSON)",
                        subtitle = "Respalda playlists, favoritos, estadísticas, radios y EQ",
                        accent = Color(0xFF10F5A8),
                        onClick = onExportBackupJson
                    )
                    UltraToolRow(
                        icon = Icons.Rounded.Restore,
                        title = "Restaurar Backup (.JSON)",
                        subtitle = "Recupera toda tu configuración AURA en un toque",
                        accent = Color(0xFFF59E0B),
                        onClick = onImportBackupJson
                    )
                }
            }
        }
    }

    // Add Custom Radio Dialog
    if (showAddRadioDialog) {
        var rName by remember { mutableStateOf("") }
        var rUrl by remember { mutableStateOf("https://") }
        var rGenre by remember { mutableStateOf("Lo-Fi / Online") }
        AlertDialog(
            onDismissRequest = { showAddRadioDialog = false },
            containerColor = Color(0xFF141624),
            title = { Text("Añadir Emisora / Stream URL", color = AuraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rName, onValueChange = { rName = it },
                        label = { Text("Nombre", color = AuraColors.TextSecondary) },
                        singleLine = true,
                        colors = ultraFieldColors(palette.primary)
                    )
                    OutlinedTextField(
                        value = rUrl, onValueChange = { rUrl = it },
                        label = { Text("URL Stream (MP3/AAC/HLS)", color = AuraColors.TextSecondary) },
                        singleLine = true,
                        colors = ultraFieldColors(palette.primary)
                    )
                    OutlinedTextField(
                        value = rGenre, onValueChange = { rGenre = it },
                        label = { Text("Género", color = AuraColors.TextSecondary) },
                        singleLine = true,
                        colors = ultraFieldColors(palette.primary)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddRadio(rName, rUrl, rGenre)
                    showAddRadioDialog = false
                }) { Text("Guardar", color = palette.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showAddRadioDialog = false }) { Text("Cancelar", color = AuraColors.TextSecondary) }
            }
        )
    }

    // Folder Blacklist Dialog
    if (showBlacklistDialog) {
        AlertDialog(
            onDismissRequest = { showBlacklistDialog = false },
            containerColor = Color(0xFF141624),
            title = { Text("Lista Negra de Carpetas", color = AuraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Activa las carpetas que quieras ocultar de tu biblioteca:",
                        style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
                    )
                    state.allFolderNames.forEach { folder ->
                        val hidden = folder in state.blacklistedFolders
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .clickable { onToggleBlacklistFolder(folder) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(folder, color = if (hidden) AuraColors.TextMuted else AuraColors.TextPrimary, modifier = Modifier.weight(1f))
                            Text(
                                text = if (hidden) "OCULTA" else "VISIBLE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (hidden) palette.tertiary else palette.primary
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlacklistDialog = false }) { Text("Listo", color = palette.primary) }
            }
        )
    }

    // Duplicate Finder Dialog
    if (showDuplicatesDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicatesDialog = false },
            containerColor = Color(0xFF141624),
            title = { Text("Detector de Duplicados", color = AuraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (duplicates.isEmpty()) {
                        Text(
                            "¡Tu biblioteca está impecable! No se detectaron pistas duplicadas.",
                            color = AuraColors.TextSecondary
                        )
                    } else {
                        duplicates.take(6).forEach { grp ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${grp.tracks.first().title} (${grp.tracks.size} copias)",
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                grp.tracks.forEach { copy ->
                                    Text(
                                        text = "• ${copy.formatBadge} ${copy.bitrateKbps} kbps — ${copy.folderName}",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary),
                                        modifier = Modifier.clickable {
                                            onPlayTrack(copy, grp.tracks)
                                            showDuplicatesDialog = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDuplicatesDialog = false }) { Text("Cerrar", color = palette.primary) }
            }
        )
    }

    // M3U8 Export Playlist Picker Dialog
    if (showM3uExportPicker) {
        AlertDialog(
            onDismissRequest = { showM3uExportPicker = false },
            containerColor = Color(0xFF141624),
            title = { Text("Elige playlist para exportar (.m3u8)", color = AuraColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.playlists.isEmpty()) {
                        Text("Primero crea una playlist en Biblioteca → Playlists.", color = AuraColors.TextSecondary)
                    } else {
                        state.playlists.forEach { pl ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable {
                                        showM3uExportPicker = false
                                        onExportM3u8(pl)
                                    }
                                    .padding(12.dp)
                            ) {
                                Text("${pl.name} (${pl.trackIds.size} pistas)", color = AuraColors.TextPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showM3uExportPicker = false }) { Text("Cerrar", color = AuraColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun StatTile(value: String, label: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(0.7.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                color = accent,
                fontWeight = FontWeight.ExtraBold
            ),
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = AuraColors.TextSecondary),
            maxLines = 1
        )
    }
}

@Composable
private fun UltraToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, color = AuraColors.TextPrimary)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = AuraColors.TextSecondary)
            )
        }
    }
}

@Composable
private fun ultraFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
    focusedTextColor = AuraColors.TextPrimary,
    unfocusedTextColor = AuraColors.TextPrimary
)
