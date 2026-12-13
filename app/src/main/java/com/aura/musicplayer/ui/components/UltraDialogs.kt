package com.aura.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aura.musicplayer.model.AuroraPalette
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.model.formatDuration
import com.aura.musicplayer.ui.theme.AuraColors

/**
 * Full Metadata, Custom Cover Art & Synced .LRC Lyrics Editor Dialog.
 */
@Composable
fun MetadataEditorDialog(
    track: Track,
    palette: AuroraPalette,
    pickedCoverUri: String?,
    pickedLrcText: String?,
    onPickCoverImage: () -> Unit,
    onPickLrcFile: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (title: String, artist: String, album: String, genre: String, coverUri: String?, lyrics: String?) -> Unit
) {
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var genre by remember(track.id) { mutableStateOf(track.genre) }
    var lyrics by remember(track.id, pickedLrcText) {
        mutableStateOf(pickedLrcText ?: track.embeddedLyrics.orEmpty())
    }
    val coverUri = pickedCoverUri ?: track.albumArtUri

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
        focusedTextColor = AuraColors.TextPrimary,
        unfocusedTextColor = AuraColors.TextPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF121320),
        title = { Text("Editor de Metadatos y Letras", color = AuraColors.TextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Título", color = AuraColors.TextSecondary) },
                    singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = artist, onValueChange = { artist = it },
                    label = { Text("Artista", color = AuraColors.TextSecondary) },
                    singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = album, onValueChange = { album = it },
                    label = { Text("Álbum", color = AuraColors.TextSecondary) },
                    singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = genre, onValueChange = { genre = it },
                    label = { Text("Género", color = AuraColors.TextSecondary) },
                    singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth()
                )

                // Cover Art & .LRC Pickers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.primary.copy(alpha = 0.16f))
                            .border(0.8.dp, palette.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onPickCoverImage)
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (pickedCoverUri != null) "Carátula lista" else "Cambiar portada",
                                style = MaterialTheme.typography.labelSmall.copy(color = palette.primary)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.secondary.copy(alpha = 0.16f))
                            .border(0.8.dp, palette.secondary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onPickLrcFile)
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Importar .LRC",
                                style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = lyrics,
                    onValueChange = { lyrics = it },
                    label = { Text("Letras (admite formato [mm:ss.xx] .LRC)", color = AuraColors.TextSecondary) },
                    minLines = 3,
                    maxLines = 6,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(title, artist, album, genre, coverUri, lyrics)
            }) {
                Text("Guardar", color = palette.primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = AuraColors.TextSecondary)
            }
        }
    )
}

/**
 * Ringtone / A-B Clip Trimmer Dialog exporting a clean stereo WAV file to Music/AURA Clips/.
 */
@Composable
fun ClipTrimmerDialog(
    track: Track,
    durationMs: Long,
    initialStartMs: Long?,
    initialEndMs: Long?,
    palette: AuroraPalette,
    isExporting: Boolean,
    onDismiss: () -> Unit,
    onExport: (startMs: Long, endMs: Long) -> Unit
) {
    val safeDur = durationMs.coerceAtLeast(3000L).toFloat()
    var range by remember(track.id, initialStartMs, initialEndMs) {
        val s = (initialStartMs ?: 0L).toFloat().coerceIn(0f, safeDur - 1500f)
        val e = (initialEndMs ?: (s + 15_000f).toLong()).toFloat().coerceIn(s + 1000f, safeDur)
        mutableStateOf(s..e)
    }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        containerColor = Color(0xFF121320),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = palette.primary)
                Spacer(Modifier.width(8.dp))
                Text("Recortador de Tono / Clip WAV", color = AuraColors.TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Selecciona el fragmento A → B de \"${track.title}\" para exportarlo como WAV en Music/AURA Clips/.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextSecondary)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FormatQualityPill("Inicio A: ${formatDuration(range.start.toLong())}", palette.primary)
                    FormatQualityPill("Fin B: ${formatDuration(range.endInclusive.toLong())}", palette.tertiary)
                }

                RangeSlider(
                    value = range,
                    onValueChange = { newRange ->
                        if (newRange.endInclusive - newRange.start >= 1000f) {
                            range = newRange
                        }
                    },
                    valueRange = 0f..safeDur,
                    enabled = !isExporting,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primary,
                        activeTrackColor = palette.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    )
                )

                Text(
                    text = "Duración del clip: ${formatDuration((range.endInclusive - range.start).toLong())}",
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.primary)
                )

                if (isExporting) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = palette.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Decodificando y exportando WAV...", color = AuraColors.TextPrimary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isExporting,
                onClick = { onExport(range.start.toLong(), range.endInclusive.toLong()) }
            ) {
                Text("Exportar Clip", color = palette.primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !isExporting, onClick = onDismiss) {
                Text("Cancelar", color = AuraColors.TextSecondary)
            }
        }
    )
}
