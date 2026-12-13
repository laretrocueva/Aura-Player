package com.aura.musicplayer.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.musicplayer.data.ArtworkAndColorExtractor
import com.aura.musicplayer.model.AuroraPalette
import com.aura.musicplayer.model.Track
import com.aura.musicplayer.model.VisualizerStyle
import com.aura.musicplayer.model.formatDuration
import com.aura.musicplayer.ui.theme.AuraColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated OLED-safe Aurora fluid mesh backdrop driven by the current track's extracted cover colors.
 */
@Composable
fun AuroraDynamicBackdrop(
    palette: AuroraPalette,
    isPlaying: Boolean,
    intensity: Float = 1f,
    modifier: Modifier = Modifier
) {
    val primary by animateColorAsState(palette.primary, tween(900), label = "auroraPrimary")
    val secondary by animateColorAsState(palette.secondary, tween(900), label = "auroraSecondary")
    val tertiary by animateColorAsState(palette.tertiary, tween(900), label = "auroraTertiary")

    val infinite = rememberInfiniteTransition(label = "auroraMotion")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 14000 else 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 3600 else 6500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auroraPulse"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(AuraColors.PureOledBlack)
    ) {
        val w = size.width
        val h = size.height
        val baseAlpha = (if (isPlaying) 0.28f else 0.18f) * intensity

        // Top-left fluid primary orb
        val orb1Center = Offset(
            x = w * (0.22f + 0.14f * cos(phase)),
            y = h * (0.14f + 0.06f * sin(phase * 1.2f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = baseAlpha * 1.15f),
                    primary.copy(alpha = baseAlpha * 0.28f),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = w * 0.82f * pulse
            ),
            radius = w * 0.82f * pulse,
            center = orb1Center
        )

        // Mid-right fluid secondary orb
        val orb2Center = Offset(
            x = w * (0.82f + 0.12f * sin(phase * 0.9f)),
            y = h * (0.34f + 0.10f * cos(phase * 0.7f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondary.copy(alpha = baseAlpha * 1.05f),
                    secondary.copy(alpha = baseAlpha * 0.22f),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = orb2Center
        )

        // Lower accent tertiary aura
        val orb3Center = Offset(
            x = w * (0.45f + 0.18f * cos(phase * 0.6f + 1.8f)),
            y = h * (0.82f + 0.06f * sin(phase))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiary.copy(alpha = baseAlpha * 0.82f),
                    tertiary.copy(alpha = baseAlpha * 0.16f),
                    Color.Transparent
                ),
                center = orb3Center,
                radius = w * 0.72f * pulse
            ),
            radius = w * 0.72f * pulse,
            center = orb3Center
        )

        // Deep OLED vignette to guarantee crisp readability and pure black contrast
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0x38000000),
                    Color(0x66000000),
                    Color(0xCC000000)
                )
            )
        )
    }
}

/**
 * Reusable Aurora Frosted Glass surface container with specular 1dp highlight border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentBorder: Color? = null,
    backgroundAlpha: Float = 0.10f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = backgroundAlpha + 0.05f),
            Color(0xFF0C0D18).copy(alpha = 0.76f),
            Color(0xFF05060C).copy(alpha = 0.86f)
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            (accentBorder ?: Color.White).copy(alpha = if (accentBorder != null) 0.55f else 0.24f),
            Color.White.copy(alpha = 0.06f),
            (accentBorder ?: Color.White).copy(alpha = if (accentBorder != null) 0.22f else 0.10f)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

@Composable
fun TrackArtworkThumb(
    track: Track,
    size: Dp,
    cornerRadius: Dp = 14.dp,
    highlightColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(track.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(track.id) {
        bitmap = ArtworkAndColorExtractor.loadArtwork(context, track)
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF141524))
            .then(
                if (highlightColor != null) {
                    Modifier.border(1.5.dp, highlightColor.copy(alpha = 0.85f), shape)
                } else {
                    Modifier.border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}

/**
 * Interactive 56-bar Waveform Seekbar supporting tap & horizontal drag scrubbing + A-B loop region markers.
 */
@Composable
fun InteractiveWaveformSeekbar(
    waveform: List<Float>,
    progress: Float,
    palette: AuroraPalette,
    isPlaying: Boolean,
    abLoopStartFrac: Float? = null,
    abLoopEndFrac: Float? = null,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val bars = remember(waveform) {
        if (waveform.size >= 16) waveform
        else List(52) { i -> 0.25f + 0.55f * abs(sin(i * 0.42f)).toFloat() }
    }

    val infinite = rememberInfiniteTransition(label = "wavePulse")
    val shimmer by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveShimmer"
    )

    var scrubbingFrac by remember { mutableStateOf<Float?>(null) }
    val displayProgress = (scrubbingFrac ?: progress).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        scrubbingFrac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        scrubbingFrac = frac
                    },
                    onDragEnd = {
                        scrubbingFrac?.let(onSeekFraction)
                        scrubbingFrac = null
                    },
                    onDragCancel = {
                        scrubbingFrac = null
                    }
                )
            }
    ) {
        val count = bars.size
        val slotW = size.width / count
        val barW = (slotW * 0.58f).coerceIn(2.5f, 9f)
        val centerY = size.height / 2f
        val maxH = size.height * 0.88f

        // Optional A-B Loop highlight band
        if (abLoopStartFrac != null) {
            val startX = abLoopStartFrac.coerceIn(0f, 1f) * size.width
            val endX = (abLoopEndFrac ?: abLoopStartFrac).coerceIn(0f, 1f) * size.width
            if (abLoopEndFrac != null && endX > startX) {
                drawRoundRect(
                    color = palette.primary.copy(alpha = 0.18f),
                    topLeft = Offset(startX, 2f),
                    size = Size(endX - startX, size.height - 4f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
            drawLine(
                color = palette.primary,
                start = Offset(startX, 0f),
                end = Offset(startX, size.height),
                strokeWidth = 3f
            )
            if (abLoopEndFrac != null) {
                drawLine(
                    color = palette.tertiary,
                    start = Offset(endX, 0f),
                    end = Offset(endX, size.height),
                    strokeWidth = 3f
                )
            }
        }

        val activeGradient = Brush.horizontalGradient(
            colors = listOf(palette.primary, palette.secondary, palette.tertiary)
        )

        val playheadIndex = (displayProgress * count).toInt().coerceIn(0, count - 1)

        for (i in 0 until count) {
            val frac = i.toFloat() / count
            val isPlayed = frac <= displayProgress
            val isHead = i == playheadIndex
            val liveBoost = if (isPlaying && isHead) {
                1.0f + 0.16f * sin(shimmer).toFloat()
            } else if (isPlaying && abs(i - playheadIndex) <= 2) {
                1.0f + 0.08f * sin(shimmer + i).toFloat()
            } else 1.0f

            val barH = (bars[i] * maxH * liveBoost).coerceIn(6f, maxH)
            val x = i * slotW + (slotW - barW) / 2f
            val y = centerY - barH / 2f

            if (isPlayed) {
                drawRoundRect(
                    brush = activeGradient,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            } else {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }

        // Glowing scrub cursor dot
        val cursorX = displayProgress * size.width
        drawCircle(
            color = palette.primary.copy(alpha = 0.35f),
            radius = 12f,
            center = Offset(cursorX, centerY)
        )
        drawCircle(
            color = Color.White,
            radius = 5.5f,
            center = Offset(cursorX, centerY)
        )
    }
}

/**
 * Multi-mode Real-Time FFT Visualizer supporting 3 flagship styles:
 * - AURORA_HALO: Radial glowing frequency spectrum halo
 * - NEON_BARS: Symmetric vertical neon spectrum bars with glow caps
 * - LIQUID_WAVE: Smooth layered aurora frequency wave ribbons
 * Automatically uses live Android Visualizer FFT magnitudes when active, with smooth waveform harmonic fallback.
 */
@Composable
fun LiveAuroraVisualizerCanvas(
    palette: AuroraPalette,
    isPlaying: Boolean,
    progress: Float,
    waveform: List<Float>,
    speed: Float,
    fftBands: List<Float> = emptyList(),
    isRealFftActive: Boolean = false,
    style: VisualizerStyle = VisualizerStyle.AURORA_HALO,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "visualizerAnim")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (2600f / speed.coerceIn(0.5f, 2f)).toInt().coerceIn(900, 5000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "vizPhase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val barCount = 48
        val energyIdx = (progress * waveform.size.coerceAtLeast(1)).toInt()
            .coerceIn(0, (waveform.size - 1).coerceAtLeast(0))
        val trackEnergy = waveform.getOrElse(energyIdx) { 0.55f }
        val activeScale = if (isPlaying) (0.78f + trackEnergy * 0.45f) else 0.18f

        fun bandValue(i: Int): Float {
            if (isRealFftActive && isPlaying && fftBands.size >= barCount) {
                return fftBands[i].coerceIn(0.05f, 1.0f)
            }
            val waveSeed = waveform.getOrElse((i + energyIdx) % waveform.size.coerceAtLeast(1)) { 0.5f }
            return if (isPlaying) {
                ((0.30f + 0.70f * abs(sin(animPhase * 2.1 + i * 0.48)).toFloat()) * waveSeed * activeScale)
                    .coerceIn(0.08f, 1.0f)
            } else {
                0.12f + 0.08f * abs(sin(i * 0.6)).toFloat()
            }
        }

        when (style) {
            VisualizerStyle.AURORA_HALO -> {
                val baseRadius = size.minDimension * 0.26f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.primary.copy(alpha = 0.42f * activeScale),
                            palette.secondary.copy(alpha = 0.20f * activeScale),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = baseRadius * 2.15f
                    ),
                    radius = baseRadius * 2.15f,
                    center = Offset(cx, cy)
                )

                for (i in 0 until barCount) {
                    val angle = (i.toFloat() / barCount) * 2.0 * PI + animPhase * 0.15
                    val amp = bandValue(i)
                    val barLen = size.minDimension * (0.04f + 0.20f * amp)
                    val start = Offset(
                        x = cx + (cos(angle) * baseRadius).toFloat(),
                        y = cy + (sin(angle) * baseRadius).toFloat()
                    )
                    val end = Offset(
                        x = cx + (cos(angle) * (baseRadius + barLen)).toFloat(),
                        y = cy + (sin(angle) * (baseRadius + barLen)).toFloat()
                    )
                    val color = when {
                        i % 3 == 0 -> palette.primary
                        i % 3 == 1 -> palette.secondary
                        else -> palette.tertiary
                    }
                    drawLine(
                        color = color.copy(alpha = 0.92f),
                        start = start,
                        end = end,
                        strokeWidth = 6.5f,
                        cap = StrokeCap.Round
                    )
                }

                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(palette.primary, palette.secondary, palette.tertiary, palette.primary)
                    ),
                    radius = baseRadius * 0.92f,
                    center = Offset(cx, cy),
                    alpha = 0.35f
                )
                drawCircle(
                    color = Color(0xCC060710),
                    radius = baseRadius * 0.84f,
                    center = Offset(cx, cy)
                )
            }

            VisualizerStyle.NEON_BARS -> {
                val cols = 32
                val slotW = w / cols
                val barW = (slotW * 0.58f).coerceIn(4f, 16f)
                val maxBarH = h * 0.78f
                val grad = Brush.verticalGradient(
                    colors = listOf(palette.tertiary, palette.secondary, palette.primary)
                )

                for (i in 0 until cols) {
                    val idx = ((i.toFloat() / cols) * barCount).toInt().coerceIn(0, barCount - 1)
                    val amp = bandValue(idx)
                    val barH = (amp * maxBarH).coerceAtLeast(10f)
                    val x = i * slotW + (slotW - barW) / 2f
                    val yTop = cy - barH / 2f

                    drawRoundRect(
                        brush = grad,
                        topLeft = Offset(x, yTop),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = barW * 0.35f,
                        center = Offset(x + barW / 2f, yTop)
                    )
                }
            }

            VisualizerStyle.LIQUID_WAVE -> {
                val layers = listOf(
                    Triple(palette.primary, 1.0f, 0f),
                    Triple(palette.secondary, 0.78f, 1.2f),
                    Triple(palette.tertiary, 0.58f, 2.4f)
                )
                layers.forEach { (color, scale, phaseOffset) ->
                    val path = Path()
                    val steps = 40
                    for (s in 0..steps) {
                        val frac = s.toFloat() / steps
                        val x = frac * w
                        val bin = (frac * (barCount - 1)).toInt().coerceIn(0, barCount - 1)
                        val amp = bandValue(bin)
                        val env = sin(frac * PI).toFloat()
                        val y = cy + sin(frac * PI * 3.0 + animPhase * 1.4 + phaseOffset).toFloat() *
                            (h * 0.34f * amp * scale * env)
                        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = color.copy(alpha = 0.90f),
                        style = Stroke(width = 6f * scale, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

/**
 * Animated mini equalizer indicator shown on the currently playing track row.
 */
@Composable
fun MiniPlayingBars(color: Color, isPlaying: Boolean, modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "miniBars")
    val p1 by infinite.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1"
    )
    val p2 by infinite.animateFloat(
        initialValue = 0.85f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "b2"
    )
    val p3 by infinite.animateFloat(
        initialValue = 0.35f, targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(370), RepeatMode.Reverse), label = "b3"
    )

    Canvas(modifier = modifier.size(16.dp)) {
        val heights = if (isPlaying) listOf(p1, p2, p3) else listOf(0.35f, 0.55f, 0.30f)
        val bw = size.width / 5f
        heights.forEachIndexed { idx, h ->
            val barH = size.height * h
            drawRoundRect(
                color = color,
                topLeft = Offset(idx * bw * 1.6f + bw * 0.4f, size.height - barH),
                size = Size(bw, barH),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f)
            )
        }
    }
}

@Composable
fun FormatQualityPill(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isLossless = label.contains("FLAC") || label.contains("WAV")
    val tint = if (isLossless) accentColor else Color.White.copy(alpha = 0.78f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(0.7.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = tint
            )
        )
    }
}

@Composable
fun TrackRowItem(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    palette: AuroraPalette,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditMetadata: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val rowModifier = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(
            if (isCurrent) {
                Brush.horizontalGradient(
                    listOf(
                        palette.primary.copy(alpha = 0.18f),
                        palette.secondary.copy(alpha = 0.10f)
                    )
                )
            } else {
                Brush.horizontalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.04f),
                        Color.White.copy(alpha = 0.02f)
                    )
                )
            }
        )
        .border(
            width = if (isCurrent) 1.dp else 0.5.dp,
            color = if (isCurrent) palette.primary.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
            shape = RoundedCornerShape(18.dp)
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 9.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            TrackArtworkThumb(
                track = track,
                size = 50.dp,
                cornerRadius = 13.dp,
                highlightColor = if (isCurrent) palette.primary else null
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    MiniPlayingBars(color = palette.primary, isPlaying = isPlaying)
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    color = if (isCurrent) palette.primary else AuraColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FormatQualityPill(label = track.formatBadge, accentColor = palette.primary)
                Text(
                    text = "${track.artist} • ${formatDuration(track.durationMs)}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp,
                        color = AuraColors.TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorito",
                tint = if (isFavorite) palette.tertiary else AuraColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Opciones",
                    tint = AuraColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(Color(0xFF141624))
            ) {
                DropdownMenuItem(
                    text = { Text("Reproducir siguiente", color = AuraColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Añadir a la cola", color = AuraColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onAddToQueue()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Añadir a playlist", color = AuraColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                if (onEditMetadata != null) {
                    DropdownMenuItem(
                        text = { Text("Editar metadatos / letras", color = palette.primary) },
                        onClick = {
                            menuExpanded = false
                            onEditMetadata()
                        }
                    )
                }
            }
        }
    }
}
