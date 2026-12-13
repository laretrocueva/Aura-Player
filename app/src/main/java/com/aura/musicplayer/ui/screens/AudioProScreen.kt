package com.aura.musicplayer.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.musicplayer.model.AudioProState
import com.aura.musicplayer.model.AuroraPalette
import com.aura.musicplayer.model.DefaultEqPresets
import com.aura.musicplayer.model.OutputDeviceType
import com.aura.musicplayer.model.ReverbSpace
import com.aura.musicplayer.model.formatDuration
import com.aura.musicplayer.ui.components.GlassCard
import com.aura.musicplayer.ui.theme.AuraColors
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AudioProScreen(
    audioPro: AudioProState,
    palette: AuroraPalette,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSetBandLevel: (Int, Int) -> Unit,
    onSetBassBoost: (Float) -> Unit,
    onSetVirtualizer: (Float) -> Unit,
    onSetLoudness: (Int) -> Unit,
    onSetReverb: (ReverbSpace) -> Unit,
    onActivateSlowedReverb: () -> Unit,
    onSetStereoBalance: (Float) -> Unit,
    onSetMono: (Boolean) -> Unit,
    onSetSmartNorm: (Boolean) -> Unit,
    onSetSkipSilence: (Boolean) -> Unit,
    onSetAutoEqPerDevice: (Boolean) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onResetSpeedPitch: () -> Unit,
    onSetCrossfade: (Int) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetSleepTimerTracks: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val outputIcon = when (audioPro.currentOutputDevice) {
        OutputDeviceType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
        OutputDeviceType.WIRED -> Icons.Rounded.Headphones
        OutputDeviceType.SPEAKER -> Icons.Rounded.Speaker
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Master DSP Switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "MOTOR DSP HARDWARE ULTRA",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = palette.primary,
                            letterSpacing = 1.5.sp
                        )
                    )
                    Text(
                        text = "Audio Pro Studio",
                        style = MaterialTheme.typography.displaySmall.copy(color = AuraColors.TextPrimary)
                    )
                }
                Switch(
                    checked = audioPro.eqEnabled,
                    onCheckedChange = onToggleEq,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = palette.primary
                    )
                )
            }
        }

        // Auto-EQ Per Output Device Banner
        item {
            GlassCard(
                cornerRadius = 20.dp,
                accentBorder = if (audioPro.autoEqPerDevice) palette.primary.copy(alpha = 0.5f) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(outputIcon, contentDescription = null, tint = palette.primary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Auto-EQ: ${audioPro.currentOutputDevice.label}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 14.sp,
                                    color = AuraColors.TextPrimary
                                )
                            )
                            Text(
                                text = "Recuerda perfil separado para Bluetooth, Cable y Altavoz",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 11.sp,
                                    color = AuraColors.TextSecondary
                                )
                            )
                        }
                    }
                    Switch(
                        checked = audioPro.autoEqPerDevice,
                        onCheckedChange = onSetAutoEqPerDevice,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = palette.primary
                        )
                    )
                }
            }
        }

        // EQ Presets Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel(Icons.Rounded.Equalizer, "Ecualizador Multibanda", palette.primary)
                    Text(
                        text = audioPro.activePreset,
                        style = MaterialTheme.typography.labelMedium.copy(color = palette.primary)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DefaultEqPresets) { preset ->
                        val active = audioPro.activePreset == preset.name && audioPro.eqEnabled
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) {
                                        Brush.horizontalGradient(listOf(palette.primary, palette.secondary))
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.04f))
                                        )
                                    }
                                )
                                .border(
                                    0.7.dp,
                                    if (active) Color.Transparent else Color.White.copy(alpha = 0.14f),
                                    CircleShape
                                )
                                .clickable { onSelectPreset(preset.name) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.Black else AuraColors.TextPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // Interactive EQ Curve + Vertical Sliders Card
        item {
            GlassCard(
                cornerRadius = 26.dp,
                accentBorder = if (audioPro.eqEnabled) palette.primary.copy(alpha = 0.7f) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EqFrequencyCurveCanvas(
                        levelsMb = audioPro.bandLevelsMb,
                        minMb = audioPro.minLevelMb,
                        maxMb = audioPro.maxLevelMb,
                        palette = palette,
                        enabled = audioPro.eqEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp)
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bandCount = audioPro.bandFreqLabels.size
                        for (i in 0 until bandCount) {
                            val levelMb = audioPro.bandLevelsMb.getOrElse(i) { 0 }
                            val db = levelMb / 100f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (db >= 0f) String.format("+%.0f", db) else String.format("%.0f", db),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (audioPro.eqEnabled) palette.primary else AuraColors.TextMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(Modifier.height(4.dp))
                                VerticalEqSlider(
                                    value = levelMb.toFloat(),
                                    valueRange = audioPro.minLevelMb.toFloat()..audioPro.maxLevelMb.toFloat(),
                                    enabled = audioPro.eqEnabled,
                                    activeColor = palette.primary,
                                    onValueChange = { onSetBandLevel(i, it.roundToInt()) },
                                    modifier = Modifier.height(140.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = audioPro.bandFreqLabels.getOrElse(i) { "" },
                                    style = MaterialTheme.typography.labelSmall.copy(color = AuraColors.TextSecondary)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Spatial, Bass, Loudness & Studio Reverb Card
        item {
            GlassCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionLabel(Icons.Rounded.SpatialAudio, "Graves, Espacial 3D y Reverb", palette.secondary)

                    ProSliderRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Bass Boost (Subgraves)",
                        valueLabel = "${(audioPro.bassBoostStrength * 100).roundToInt()}%",
                        value = audioPro.bassBoostStrength,
                        range = 0f..1f,
                        accent = palette.primary,
                        enabled = audioPro.eqEnabled,
                        onValueChange = onSetBassBoost
                    )

                    ProSliderRow(
                        icon = Icons.Rounded.SpatialAudio,
                        title = "Virtualizer 3D (Escena Amplia)",
                        valueLabel = "${(audioPro.virtualizerStrength * 100).roundToInt()}%",
                        value = audioPro.virtualizerStrength,
                        range = 0f..1f,
                        accent = palette.secondary,
                        enabled = audioPro.eqEnabled,
                        onValueChange = onSetVirtualizer
                    )

                    ProSliderRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Loudness Enhancer (Ganancia)",
                        valueLabel = "+${String.format("%.1f", audioPro.loudnessGainMb / 100f)} dB",
                        value = audioPro.loudnessGainMb.toFloat(),
                        range = 0f..1000f,
                        accent = palette.tertiary,
                        enabled = audioPro.eqEnabled,
                        onValueChange = { onSetLoudness(it.roundToInt()) }
                    )

                    // Studio Acoustic Reverb Spaces
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reverb de Estudio (Entornos Acústicos)",
                                style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextPrimary)
                            )
                            Text(
                                text = audioPro.reverbSpace.label,
                                style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReverbSpace.entries) { space ->
                                val active = audioPro.reverbSpace == space && audioPro.eqEnabled
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (active) palette.secondary.copy(alpha = 0.28f)
                                            else Color.White.copy(alpha = 0.06f)
                                        )
                                        .border(
                                            0.8.dp,
                                            if (active) palette.secondary else Color.White.copy(alpha = 0.12f),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSetReverb(space) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = space.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (active) palette.secondary else AuraColors.TextPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 1-Tap Slowed + Reverb Magic Pill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        palette.secondary.copy(alpha = 0.25f),
                                        palette.tertiary.copy(alpha = 0.25f)
                                    )
                                )
                            )
                            .border(0.9.dp, palette.tertiary.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .clickable(onClick = onActivateSlowedReverb)
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.tertiary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Activar Slowed + Reverb en Vivo (0.85x + Sala)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = AuraColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Audiophile Mastering: Stereo Balance L/R, Mono, Normalization, Skip Silence
        item {
            GlassCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionLabel(Icons.Rounded.Tune, "Mastering Audiófilo", palette.primary)

                    val balLabel = when {
                        abs(audioPro.stereoBalance) < 0.05f -> "Centro (0%)"
                        audioPro.stereoBalance < 0f -> "Izquierda ${(-audioPro.stereoBalance * 100).roundToInt()}%"
                        else -> "Derecha ${(audioPro.stereoBalance * 100).roundToInt()}%"
                    }
                    ProSliderRow(
                        icon = Icons.Rounded.Hearing,
                        title = "Balance Estéreo (L / R)",
                        valueLabel = balLabel,
                        value = audioPro.stereoBalance,
                        range = -1f..1f,
                        accent = palette.primary,
                        enabled = true,
                        onValueChange = { raw ->
                            onSetStereoBalance(if (abs(raw) < 0.06f) 0f else raw)
                        }
                    )

                    ProToggleRow(
                        icon = Icons.Rounded.Headphones,
                        title = "Modo Mono (Mezcla L+R)",
                        subtitle = "Ideal al usar un solo auricular",
                        checked = audioPro.monoDownmix,
                        accent = palette.primary,
                        onCheckedChange = onSetMono
                    )

                    ProToggleRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Normalización Inteligente + Limitador",
                        subtitle = "Iguala volumen entre MP3 y FLAC sin saturar",
                        checked = audioPro.smartNormalization,
                        accent = palette.secondary,
                        onCheckedChange = onSetSmartNorm
                    )

                    ProToggleRow(
                        icon = Icons.Rounded.FastForward,
                        title = "Salto de Silencios (Skip Silence)",
                        subtitle = "Acelera automáticamente pausas en podcasts o pistas",
                        checked = audioPro.skipSilence,
                        accent = palette.tertiary,
                        onCheckedChange = onSetSkipSilence
                    )
                }
            }
        }

        // Dual-Player Crossfade Card
        item {
            GlassCard(
                cornerRadius = 24.dp,
                accentBorder = if (audioPro.crossfadeSeconds > 0) palette.primary.copy(alpha = 0.45f) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel(Icons.AutoMirrored.Rounded.CompareArrows, "Crossfade Dual-Player", palette.primary)
                        Text(
                            text = if (audioPro.crossfadeSeconds == 0) "Gapless (0s)" else "${audioPro.crossfadeSeconds} seg",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = palette.primary,
                                fontSize = 14.sp
                            )
                        )
                    }

                    CrossfadeCurvePreview(
                        crossfadeSec = audioPro.crossfadeSeconds,
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    )

                    Slider(
                        value = audioPro.crossfadeSeconds.toFloat(),
                        onValueChange = { onSetCrossfade(it.roundToInt()) },
                        valueRange = 0f..12f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )
                }
            }
        }

        // Speed & Pitch Studio Card
        item {
            GlassCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel(Icons.Rounded.Speed, "Velocidad y Tono (Pitch)", palette.tertiary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onResetSpeedPitch)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset", tint = AuraColors.TextPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("1.0x", style = MaterialTheme.typography.labelSmall.copy(color = AuraColors.TextPrimary))
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val quickModes = listOf(
                            Triple("Slowed 0.85x", 0.85f, 0.90f),
                            Triple("Normal", 1.0f, 1.0f),
                            Triple("Nightcore", 1.22f, 1.18f),
                            Triple("Estudio 1.5x", 1.5f, 1.0f)
                        )
                        items(quickModes) { (label, spd, ptc) ->
                            val isSelected = abs(audioPro.speed - spd) < 0.03f && abs(audioPro.pitch - ptc) < 0.03f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) palette.tertiary.copy(alpha = 0.25f)
                                        else Color.White.copy(alpha = 0.07f)
                                    )
                                    .border(
                                        0.7.dp,
                                        if (isSelected) palette.tertiary else Color.White.copy(alpha = 0.12f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        onSetSpeed(spd)
                                        onSetPitch(ptc)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (isSelected) palette.tertiary else AuraColors.TextPrimary
                                    )
                                )
                            }
                        }
                    }

                    ProSliderRow(
                        icon = Icons.Rounded.Speed,
                        title = "Velocidad de reproducción",
                        valueLabel = String.format("%.2fx", audioPro.speed),
                        value = audioPro.speed,
                        range = 0.5f..2.0f,
                        accent = palette.primary,
                        enabled = true,
                        onValueChange = onSetSpeed
                    )

                    ProSliderRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Tono / Pitch independiente",
                        valueLabel = String.format("%.2fx", audioPro.pitch),
                        value = audioPro.pitch,
                        range = 0.7f..1.5f,
                        accent = palette.tertiary,
                        enabled = true,
                        onValueChange = onSetPitch
                    )
                }
            }
        }

        // Sleep Timer Ultra Card (Minutes + Track Count + End of Track)
        item {
            GlassCard(
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel(Icons.Rounded.Bedtime, "Temporizador Ultra", palette.secondary)
                        val timerStatus = when {
                            audioPro.sleepTimerTracksLeft != null -> "Tras ${audioPro.sleepTimerTracksLeft} pistas"
                            audioPro.sleepTimerEndOfTrack -> "Fin de pista"
                            audioPro.sleepTimerRemainingMs != null -> formatDuration(audioPro.sleepTimerRemainingMs)
                            else -> "Desactivado"
                        }
                        Text(
                            text = timerStatus,
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.primary)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val options = listOf(
                            "Off" to null,
                            "5m" to 5,
                            "15m" to 15,
                            "30m" to 30,
                            "45m" to 45,
                            "60m" to 60,
                            "Fin pista" to -1
                        )
                        items(options) { (label, mins) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                    .clickable { onSetSleepTimer(mins) }
                                    .padding(horizontal = 13.dp, vertical = 8.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium.copy(color = AuraColors.TextPrimary))
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(1, 2, 3, 5)) { count ->
                            val active = audioPro.sleepTimerTracksLeft == count
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (active) palette.secondary.copy(alpha = 0.28f)
                                        else Color.White.copy(alpha = 0.06f)
                                    )
                                    .border(
                                        0.7.dp,
                                        if (active) palette.secondary else Color.White.copy(alpha = 0.12f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSetSleepTimerTracks(count) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Tras $count ${if (count == 1) "canción" else "canciones"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (active) palette.secondary else AuraColors.TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(icon: ImageVector, title: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(color = AuraColors.TextPrimary)
        )
    }
}

@Composable
private fun ProToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextPrimary))
                Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = AuraColors.TextSecondary))
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accent
            )
        )
    }
}

@Composable
private fun ProSliderRow(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else AuraColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(color = AuraColors.TextPrimary))
            }
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (enabled) accent else AuraColors.TextMuted,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}

@Composable
private fun EqFrequencyCurveCanvas(
    levelsMb: List<Int>,
    minMb: Int,
    maxMb: Int,
    palette: AuroraPalette,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.5f
        )

        if (levelsMb.isEmpty()) return@Canvas
        val span = (maxMb - minMb).coerceAtLeast(1).toFloat()
        val points = levelsMb.mapIndexed { idx, lvl ->
            val x = if (levelsMb.size == 1) w / 2f else (idx.toFloat() / (levelsMb.size - 1)) * w
            val norm = ((lvl - minMb) / span).coerceIn(0f, 1f)
            val y = h * (0.90f - norm * 0.80f)
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        val curveAlpha = if (enabled) 1f else 0.30f
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    palette.primary.copy(alpha = 0.30f * curveAlpha),
                    palette.secondary.copy(alpha = 0.06f * curveAlpha),
                    Color.Transparent
                )
            )
        )
        drawPath(
            path = strokePath,
            brush = Brush.horizontalGradient(
                listOf(
                    palette.primary.copy(alpha = curveAlpha),
                    palette.secondary.copy(alpha = curveAlpha),
                    palette.tertiary.copy(alpha = curveAlpha)
                )
            ),
            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(color = palette.primary.copy(alpha = 0.35f * curveAlpha), radius = 9f, center = pt)
            drawCircle(color = Color.White.copy(alpha = curveAlpha), radius = 4f, center = pt)
        }
    }
}

@Composable
private fun CrossfadeCurvePreview(
    crossfadeSec: Int,
    palette: AuroraPalette,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padY = 6f
        val topY = padY
        val botY = h - padY

        if (crossfadeSec == 0) {
            drawLine(palette.primary, Offset(0f, topY), Offset(w * 0.48f, topY), strokeWidth = 4f)
            drawLine(palette.tertiary, Offset(w * 0.52f, topY), Offset(w, topY), strokeWidth = 4f)
            return@Canvas
        }

        val overlapFrac = (crossfadeSec / 12f).coerceIn(0.15f, 0.72f)
        val overlapW = w * overlapFrac
        val startX = (w - overlapW) / 2f
        val endX = startX + overlapW

        val outPath = Path().apply {
            moveTo(0f, topY)
            lineTo(startX, topY)
            cubicTo(startX + overlapW * 0.45f, topY, startX + overlapW * 0.55f, botY, endX, botY)
        }
        val inPath = Path().apply {
            moveTo(startX, botY)
            cubicTo(startX + overlapW * 0.45f, botY, startX + overlapW * 0.55f, topY, endX, topY)
            lineTo(w, topY)
        }

        drawPath(outPath, palette.primary, style = Stroke(width = 4f, cap = StrokeCap.Round))
        drawPath(inPath, palette.tertiary, style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}

@Composable
private fun VerticalEqSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    activeColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        valueRange = valueRange,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = activeColor,
            activeTrackColor = activeColor,
            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
        ),
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxHeight
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(-placeable.width, 0)
                }
            }
    )
}
