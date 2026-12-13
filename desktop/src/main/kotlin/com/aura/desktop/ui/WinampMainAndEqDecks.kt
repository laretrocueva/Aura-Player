package com.aura.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.desktop.audio.StudioDspChain
import com.aura.desktop.model.ClassicWinampPresets
import com.aura.desktop.model.RepeatMode
import com.aura.desktop.model.ReverbPreset
import com.aura.desktop.model.Winamp10BandLabels
import com.aura.desktop.model.WinampSkinColors
import com.aura.desktop.model.formatTime
import com.aura.desktop.state.DesktopUiState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Iconic Winamp Titlebar with metallic ribs, Skin button, Always-on-Top pin, WindowShade toggle, Minimize & Close.
 */
@Composable
fun WinampTitleBar(
    state: DesktopUiState,
    skin: WinampSkinColors,
    onCycleSkin: () -> Unit,
    onToggleAlwaysOnTop: () -> Unit,
    onToggleWindowShade: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(skin.titleBarActive, skin.chassisTop, skin.titleBarActive)
                )
            )
            .border(0.5.dp, skin.bevelLight.copy(alpha = 0.5f))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (state.isPlaying) skin.accentPrimary else skin.accentSecondary)
            )
            Text(
                text = "AURA WINAMP ULTRA v2.1",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = skin.textPrimary
            )
            Text(
                text = "[${state.skin.label}]",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = skin.accentPrimary,
                modifier = Modifier.clickable(onClick = onCycleSkin)
            )
        }

        // Classic Winamp titlebar metallic grooves
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
                .height(8.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawLine(skin.bevelLight.copy(alpha = 0.45f), Offset(0f, 1f), Offset(size.width, 1f), 1f)
                drawLine(skin.bevelDark.copy(alpha = 0.7f), Offset(0f, 4f), Offset(size.width, 4f), 1f)
                drawLine(skin.bevelLight.copy(alpha = 0.45f), Offset(0f, 7f), Offset(size.width, 7f), 1f)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            TitleIconButton(
                icon = Icons.Rounded.PushPin,
                tint = if (state.alwaysOnTop) skin.accentPrimary else skin.textSecondary,
                onClick = onToggleAlwaysOnTop
            )
            TitleIconButton(
                icon = if (state.windowShadeMode) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                tint = skin.textPrimary,
                onClick = onToggleWindowShade
            )
            TitleIconButton(icon = Icons.Rounded.Minimize, tint = skin.textPrimary, onClick = onMinimize)
            TitleIconButton(icon = Icons.Rounded.Close, tint = skin.accentHot, onClick = onClose)
        }
    }
}

@Composable
private fun TitleIconButton(icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(19.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
    }
}

/**
 * Compact Winamp WindowShade Mini-Bar Mode (double-click or click collapse icon!).
 */
@Composable
fun WinampWindowShadeBar(
    state: DesktopUiState,
    dsp: StudioDspChain,
    skin: WinampSkinColors,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onCycleViz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(skin.chassisBg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WinampLiveVisualizer(
            dsp = dsp,
            mode = state.visualizerMode,
            skin = skin,
            isPlaying = state.isPlaying,
            onClick = onCycleViz,
            modifier = Modifier.width(86.dp).height(26.dp)
        )
        Text(
            text = formatTime(state.positionMs),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = skin.ledText
        )
        WinampMarqueeBanner(
            text = track?.displayTitle ?: "AURA Winamp Ultra — Arrastra tus MP3/FLAC aquí",
            skin = skin,
            modifier = Modifier.weight(1f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            TransportBevelButton(Icons.Rounded.SkipPrevious, skin, false, onPrev, size = 26)
            TransportBevelButton(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, skin, state.isPlaying, onPlayPause, size = 26)
            TransportBevelButton(Icons.Rounded.Stop, skin, false, onStop, size = 26)
            TransportBevelButton(Icons.Rounded.SkipNext, skin, false, onNext, size = 26)
        }
    }
}

/**
 * Iconic Main Winamp Deck: LED Clock + Live Spectrum + Scrolling Marquee + Volume/Balance + Waveform Seekbar + Transport Bar!
 */
@Composable
fun WinampMainDeck(
    state: DesktopUiState,
    dsp: StudioDspChain,
    skin: WinampSkinColors,
    onToggleTimeMode: () -> Unit,
    onCycleVisualizer: () -> Unit,
    onOpenMilkdrop: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onPrev: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenFolder: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleEqRack: () -> Unit,
    onTogglePlaylistDeck: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onExportClip: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenJumpToFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack
    val dur = state.durationMs.coerceAtLeast(1L)
    val progress = if (track?.isStream == true) 1f else (state.positionMs.toFloat() / dur).coerceIn(0f, 1f)
    val isFav = track != null && track.id in state.favorites

    WinampBevelBox(
        skin = skin,
        bgColor = skin.chassisBg,
        modifier = modifier.fillMaxWidth().padding(6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Split: Left LED + Spectrum LCD  |  Right Marquee + Tech Specs + Volume/Balance + Panel Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT LCD BAY (Clock + 60fps Live Visualizer)
                WinampBevelBox(
                    skin = skin,
                    recessed = true,
                    modifier = Modifier.width(214.dp).height(94.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Play/Pause/Stop LED status glyph
                            Text(
                                text = when {
                                    state.isCrossfading -> "XFADE"
                                    state.isPlaying -> "▶ PLAY"
                                    state.isPaused -> "❚❚ PAUSE"
                                    else -> "■ STOP"
                                },
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (state.isPlaying) skin.accentPrimary else skin.accentSecondary
                            )

                            val clockText = if (track?.isStream == true) {
                                "LIVE"
                            } else if (state.showTimeRemaining) {
                                formatTime((state.durationMs - state.positionMs).coerceAtLeast(0L), showNegative = true)
                            } else {
                                formatTime(state.positionMs)
                            }
                            Text(
                                text = clockText,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 23.sp,
                                color = skin.ledText,
                                modifier = Modifier.clickable(onClick = onToggleTimeMode)
                            )
                        }

                        // Real 60fps FFT Spectrum / Oscilloscope / Milkdrop / VU Canvas
                        WinampLiveVisualizer(
                            dsp = dsp,
                            mode = state.visualizerMode,
                            skin = skin,
                            isPlaying = state.isPlaying,
                            onClick = onCycleVisualizer,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        )
                    }
                }

                // RIGHT LCD BAY (Scrolling Marquee, kbps/kHz/STEREO, Vol & Bal sliders, EQ/PL/MILK toggles)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val idxPrefix = if (state.currentIndex >= 0) "${state.currentIndex + 1}. " else ""
                    val durSuffix = if (track != null && !track.isStream) " (${formatTime(track.durationMs)})" else " (LIVE)"
                    WinampMarqueeBanner(
                        text = if (track != null) "$idxPrefix${track.displayTitle}$durSuffix"
                        else "AURA Winamp Ultra — Arrastra tus MP3, FLAC, WAV u OGG",
                        skin = skin,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Technical LCD chips: kbps | kHz | FORMAT | STEREO/MONO | VIZ MODE
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LcdMiniChip("${track?.bitrateKbps ?: 0}", "kbps", skin, true)
                        LcdMiniChip("${(track?.sampleRateHz ?: 44100) / 1000}", "kHz", skin, true)
                        LcdMiniChip(track?.formatBadge ?: "---", "", skin, true)
                        LcdMiniChip(
                            if (state.dsp.monoDownmix) "MONO" else "STEREO",
                            "",
                            skin,
                            !state.dsp.monoDownmix
                        )
                        Spacer(Modifier.weight(1f))
                        WinampSmallButton("EQ", skin, active = state.showEqRack, onClick = onToggleEqRack)
                        WinampSmallButton("PL", skin, active = state.showPlaylistDeck, onClick = onTogglePlaylistDeck)
                        WinampSmallButton("MILK", skin, active = state.showMilkdropModal, onClick = onOpenMilkdrop)
                    }

                    // Classic Winamp Volume + Stereo Balance Sliders
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1.3f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "VOL ${(state.dsp.volume * 100).roundToInt()}%",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = skin.textSecondary,
                                modifier = Modifier.width(50.dp)
                            )
                            WinampHorizontalSlider(
                                value = state.dsp.volume,
                                skin = skin,
                                isCentered = false,
                                onValueChange = onVolumeChange,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val bLabel = when {
                                abs(state.dsp.stereoBalance) < 0.06f -> "BAL C"
                                state.dsp.stereoBalance < 0f -> "L ${(-state.dsp.stereoBalance * 100).roundToInt()}"
                                else -> "R ${(state.dsp.stereoBalance * 100).roundToInt()}"
                            }
                            Text(
                                text = bLabel,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                color = skin.textSecondary,
                                modifier = Modifier.width(38.dp)
                            )
                            WinampHorizontalSlider(
                                value = (state.dsp.stereoBalance + 1f) / 2f,
                                skin = skin,
                                isCentered = true,
                                onValueChange = { raw ->
                                    val bal = raw * 2f - 1f
                                    onBalanceChange(if (abs(bal) < 0.07f) 0f else bal)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Full-width Interactive Waveform + Winamp Position Seekbar
            val abStart = state.abLoopStartMs?.let { (it.toFloat() / dur).coerceIn(0f, 1f) }
            val abEnd = state.abLoopEndMs?.let { (it.toFloat() / dur).coerceIn(0f, 1f) }
            WinampWaveformSeekbar(
                waveform = state.waveform,
                progress = progress,
                skin = skin,
                abStartFrac = abStart,
                abEndFrac = abEnd,
                onSeekFraction = { frac -> if (track?.isStream != true) onSeekTo((frac * dur).toLong()) }
            )

            // Iconic Winamp Transport Controls Row (Z X C V B + Open + Shuffle/Repeat + Pro Actions)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TransportBevelButton(Icons.Rounded.SkipPrevious, skin, false, onPrev)
                    TransportBevelButton(Icons.Rounded.PlayArrow, skin, state.isPlaying, onPlay)
                    TransportBevelButton(Icons.Rounded.Pause, skin, state.isPaused, onPause)
                    TransportBevelButton(Icons.Rounded.Stop, skin, !state.isPlaying && !state.isPaused, onStop)
                    TransportBevelButton(Icons.Rounded.SkipNext, skin, false, onNext)
                    Spacer(Modifier.width(4.dp))
                    TransportBevelButton(Icons.Rounded.Eject, skin, false, onOpenFiles)
                    TransportBevelButton(Icons.Rounded.FolderOpen, skin, false, onOpenFolder)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    WinampSmallButton(
                        text = if (state.shuffle) "SHUF ON" else "SHUFFLE",
                        skin = skin,
                        active = state.shuffle,
                        onClick = onToggleShuffle
                    )
                    WinampSmallButton(
                        text = when (state.repeatMode) {
                            RepeatMode.OFF -> "REP OFF"
                            RepeatMode.ALL -> "REP ALL"
                            RepeatMode.ONE -> "REP 1"
                        },
                        skin = skin,
                        active = state.repeatMode != RepeatMode.OFF,
                        onClick = onCycleRepeat
                    )
                    WinampSmallButton(
                        text = when {
                            state.abLoopEndMs != null -> "A↔B"
                            state.abLoopStartMs != null -> "A→?"
                            else -> "A-B"
                        },
                        skin = skin,
                        active = state.abLoopStartMs != null,
                        onClick = onToggleAbLoop
                    )
                    TransportBevelButton(Icons.Rounded.ContentCut, skin, false, onExportClip, size = 26)
                    TransportBevelButton(
                        icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        skin = skin,
                        active = isFav,
                        onClick = onToggleFavorite,
                        size = 26
                    )
                    WinampSmallButton("J JUMP", skin, active = state.showJumpToFile, onClick = onOpenJumpToFile)
                }
            }
        }
    }
}

@Composable
private fun LcdMiniChip(value: String, unit: String, skin: WinampSkinColors, lit: Boolean) {
    WinampBevelBox(
        skin = skin,
        recessed = true,
        corner = 2.dp,
        modifier = Modifier.height(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (lit) skin.ledText else skin.textSecondary
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    color = skin.textSecondary
                )
            }
        }
    }
}

@Composable
private fun TransportBevelButton(
    icon: ImageVector,
    skin: WinampSkinColors,
    active: Boolean,
    onClick: () -> Unit,
    size: Int = 30
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(shape)
            .background(
                if (active) Brush.verticalGradient(listOf(skin.accentPrimary.copy(alpha = 0.30f), skin.panelBg))
                else Brush.verticalGradient(listOf(skin.chassisTop, skin.panelBg))
            )
            .border(1.dp, if (active) skin.accentPrimary else skin.bevelLight.copy(alpha = 0.75f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) skin.accentPrimary else skin.textPrimary,
            modifier = Modifier.size((size * 0.62f).dp)
        )
    }
}

/**
 * Iconic Collapsible 10-Band Winamp Graphic Equalizer + Live Studio Mastering DSP Rack!
 */
@Composable
fun WinampEqualizerAndDspRack(
    state: DesktopUiState,
    skin: WinampSkinColors,
    onToggleEq: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onSetPreamp: (Float) -> Unit,
    onSetBand: (Int, Float) -> Unit,
    onSetBassBoost: (Float) -> Unit,
    onSetWidener: (Float) -> Unit,
    onSetReverb: (ReverbPreset) -> Unit,
    onActivateSlowedReverb: () -> Unit,
    onSetCrossfade: (Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onToggleMono: () -> Unit,
    onToggleNormalizer: () -> Unit,
    onToggleSkipSilence: () -> Unit,
    onToggleTapeStop: () -> Unit,
    onResetSpeedPitch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dsp = state.dsp

    WinampBevelBox(
        skin = skin,
        bgColor = skin.chassisBg,
        modifier = modifier.fillMaxWidth().padding(horizontal = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // EQ Header Bar + Presets Strip + Slowed+Reverb 1-tap button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WinampSmallButton(
                    text = if (dsp.eqEnabled) "EQ ON" else "EQ OFF",
                    skin = skin,
                    active = dsp.eqEnabled,
                    onClick = onToggleEq
                )

                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(ClassicWinampPresets) { preset ->
                        WinampSmallButton(
                            text = preset.name,
                            skin = skin,
                            active = dsp.activePreset == preset.name && dsp.eqEnabled,
                            onClick = { onSelectPreset(preset.name) }
                        )
                    }
                }

                WinampSmallButton(
                    text = "✦ SLOWED+REVERB",
                    skin = skin,
                    active = dsp.reverb != ReverbPreset.OFF && dsp.speed < 0.95f,
                    onClick = onActivateSlowedReverb
                )
            }

            // Live Frequency Response Spline + Preamp + 10 Vertical Classic Winamp EQ Sliders
            Row(
                modifier = Modifier.fillMaxWidth().height(126.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Preamp Fader
                WinampVerticalFader(
                    label = "PRE",
                    dbValue = dsp.preampDb,
                    enabled = dsp.eqEnabled,
                    skin = skin,
                    onDbChange = onSetPreamp,
                    modifier = Modifier.width(34.dp).fillMaxHeight()
                )

                // Classic Winamp Spline Graph + 10 Bands
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    WinampBevelBox(
                        skin = skin,
                        recessed = true,
                        modifier = Modifier.fillMaxWidth().height(26.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 3.dp)) {
                            val w = size.width
                            val h = size.height
                            drawLine(skin.textSecondary.copy(alpha = 0.25f), Offset(0f, h / 2f), Offset(w, h / 2f), 1f)
                            val pts = dsp.bandsDb.mapIndexed { idx, db ->
                                val x = (idx.toFloat() / 9f) * w
                                val norm = ((db + 12f) / 24f).coerceIn(0f, 1f)
                                Offset(x, h * (1f - norm))
                            }
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 0 until pts.size - 1) {
                                        val midX = (pts[i].x + pts[i + 1].x) / 2f
                                        cubicTo(midX, pts[i].y, midX, pts[i + 1].y, pts[i + 1].x, pts[i + 1].y)
                                    }
                                }
                                drawPath(
                                    path,
                                    if (dsp.eqEnabled) skin.accentPrimary else skin.textSecondary.copy(alpha = 0.35f),
                                    style = Stroke(2.2f, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (i in 0 until 10) {
                            WinampVerticalFader(
                                label = Winamp10BandLabels[i],
                                dbValue = dsp.bandsDb.getOrElse(i) { 0f },
                                enabled = dsp.eqEnabled,
                                skin = skin,
                                onDbChange = { onSetBand(i, it) },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
            }

            // Studio Mastering DSP Strip: Reverb, Bass, 3D Widener, Crossfade, Speed/Pitch & Pro Toggles
            WinampBevelBox(
                skin = skin,
                recessed = true,
                bgColor = skin.panelBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Row 1: Reverb presets + Mastering Toggle LEDs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("REVERB:", fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = skin.textSecondary)
                            ReverbPreset.entries.forEach { rp ->
                                WinampSmallButton(
                                    text = rp.label,
                                    skin = skin,
                                    active = dsp.reverb == rp && rp != ReverbPreset.OFF,
                                    onClick = { onSetReverb(rp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            WinampSmallButton("MONO", skin, dsp.monoDownmix, onToggleMono)
                            WinampSmallButton("NORM", skin, dsp.smartNormalizer, onToggleNormalizer)
                            WinampSmallButton("SKIP SIL", skin, dsp.skipSilence, onToggleSkipSilence)
                            WinampSmallButton("TAPE-STOP", skin, dsp.tapeStopEffect, onToggleTapeStop)
                        }
                    }

                    // Row 2: Bass Boost | 3D Widener | Crossfade | Speed | Pitch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactKnobSlider("BASS ${(dsp.bassBoost * 100).roundToInt()}%", dsp.bassBoost, 0f..1f, skin, onSetBassBoost, Modifier.weight(1f))
                        CompactKnobSlider("3D ${(dsp.stereoWidener * 100).roundToInt()}%", dsp.stereoWidener, 0f..1f, skin, onSetWidener, Modifier.weight(1f))
                        CompactKnobSlider("XFADE ${dsp.crossfadeSeconds}s", dsp.crossfadeSeconds.toFloat(), 0f..12f, skin, { onSetCrossfade(it.roundToInt()) }, Modifier.weight(1f))
                        CompactKnobSlider("SPD ${String.format("%.2fx", dsp.speed)}", dsp.speed, 0.5f..2.0f, skin, onSetSpeed, Modifier.weight(1f))
                        CompactKnobSlider("PCH ${String.format("%.2fx", dsp.pitch)}", dsp.pitch, 0.7f..1.5f, skin, onSetPitch, Modifier.weight(1f))
                        WinampSmallButton("1.0x", skin, active = false, onClick = onResetSpeedPitch)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactKnobSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    skin: WinampSkinColors,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = skin.accentPrimary,
            maxLines = 1
        )
        val norm = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        WinampHorizontalSlider(
            value = norm,
            skin = skin,
            onValueChange = { n -> onChange(range.start + n * (range.endInclusive - range.start)) },
            modifier = Modifier.fillMaxWidth().height(13.dp)
        )
    }
}

/**
 * Authentic Vertical Winamp Graphic EQ Fader with Green/Yellow/Red track coloring and drag-to-adjust.
 */
@Composable
private fun WinampVerticalFader(
    label: String,
    dbValue: Float,
    enabled: Boolean,
    skin: WinampSkinColors,
    onDbChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val norm = ((dbValue + 12f) / 24f).coerceIn(0f, 1f)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (dbValue >= 0f) "+${dbValue.roundToInt()}" else "${dbValue.roundToInt()}",
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            color = if (enabled) skin.ledText else skin.textSecondary
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .width(18.dp)
                .padding(vertical = 2.dp)
                .pointerInput(enabled) {
                    detectTapGestures { off ->
                        val frac = 1f - (off.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onDbChange(frac * 24f - 12f)
                    }
                }
                .pointerInput(enabled) {
                    detectVerticalDragGestures { ch, _ ->
                        ch.consume()
                        val frac = 1f - (ch.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onDbChange(frac * 24f - 12f)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val h = size.height
                // Recessed vertical slot
                drawRoundRect(
                    color = skin.lcdBg,
                    topLeft = Offset(cx - 4f, 0f),
                    size = Size(8f, h),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                // Active meter bar from 0 dB center
                val midY = h / 2f
                val thumbY = h * (1f - norm)
                val barCol = when {
                    !enabled -> skin.textSecondary.copy(alpha = 0.3f)
                    abs(dbValue) > 8f -> skin.accentHot
                    abs(dbValue) > 4f -> skin.accentSecondary
                    else -> skin.accentPrimary
                }
                drawRect(
                    color = barCol,
                    topLeft = Offset(cx - 2.5f, minOf(midY, thumbY)),
                    size = Size(5f, abs(thumbY - midY))
                )
                // Metallic Winamp fader cap
                val cy = thumbY.coerceIn(5f, h - 5f)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(skin.bevelLight, skin.chassisTop, skin.bevelDark)),
                    topLeft = Offset(1f, cy - 4.5f),
                    size = Size(size.width - 2f, 9f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                drawLine(
                    if (enabled) skin.accentPrimary else skin.textSecondary,
                    Offset(3f, cy),
                    Offset(size.width - 3f, cy),
                    1.5f
                )
            }
        }
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = skin.textSecondary
        )
    }
}
