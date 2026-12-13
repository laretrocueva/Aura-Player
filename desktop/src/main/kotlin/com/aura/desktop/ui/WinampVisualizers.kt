package com.aura.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.desktop.audio.StudioDspChain
import com.aura.desktop.model.VisualizerMode
import com.aura.desktop.model.WinampSkinColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Classic 3D beveled metallic Winamp container panel.
 */
@Composable
fun WinampBevelBox(
    skin: WinampSkinColors,
    recessed: Boolean = false,
    bgColor: Color = if (recessed) skin.lcdBg else skin.panelBg,
    corner: Dp = 4.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val topLeft = if (recessed) skin.bevelDark else skin.bevelLight
    val bottomRight = if (recessed) skin.bevelLight else skin.bevelDark
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(topLeft, bottomRight)),
                shape = shape
            ),
        content = content
    )
}

@Composable
fun WinampSmallButton(
    text: String,
    skin: WinampSkinColors,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (active) {
                    Brush.verticalGradient(listOf(skin.accentPrimary.copy(alpha = 0.32f), skin.panelBg))
                } else {
                    Brush.verticalGradient(listOf(skin.chassisTop, skin.panelBg))
                }
            )
            .border(
                1.dp,
                if (active) skin.accentPrimary else skin.bevelLight.copy(alpha = 0.7f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (active) skin.accentPrimary else skin.textPrimary
        )
    }
}

/**
 * Real 60 FPS Audio Visualizer Canvas driven directly by StudioDspChain's live Radix-2 FFT & VU meters.
 * Supports 5 modes: Classic Winamp LED Bars, CRT Oscilloscope, Milkdrop Vortex, Aurora Halo, and Analog Dual VU!
 */
@Composable
fun WinampLiveVisualizer(
    dsp: StudioDspChain,
    mode: VisualizerMode,
    skin: WinampSkinColors,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            tick++
            delay(16L) // ~60 FPS
        }
    }

    WinampBevelBox(
        skin = skin,
        recessed = true,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val frameTick = tick // trigger redraw at 60fps
            val w = size.width
            val h = size.height
            val spec = dsp.latestSpectrum
            val caps = dsp.latestPeakCaps
            val wave = dsp.latestWaveform
            val vuL = dsp.latestVuLeft
            val vuR = dsp.latestVuRight

            when (mode) {
                VisualizerMode.WINAMP_BARS -> {
                    val count = 24
                    val slotW = w / count
                    val barW = (slotW - 2f).coerceAtLeast(2f)
                    val segCount = 14
                    val segH = (h / segCount) - 1.2f

                    for (i in 0 until count) {
                        val idx = (i * 32) / count
                        val v = if (isPlaying) spec.getOrElse(idx) { 0f } else 0.03f
                        val cap = if (isPlaying) caps.getOrElse(idx) { 0f } else 0.03f
                        val litSegs = (v * segCount).toInt().coerceIn(0, segCount)
                        val x = i * slotW + 1f

                        for (s in 0 until litSegs) {
                            val ratio = s.toFloat() / segCount
                            val color = when {
                                ratio > 0.80f -> skin.accentHot
                                ratio > 0.52f -> skin.accentSecondary
                                else -> skin.accentPrimary
                            }
                            val y = h - (s + 1) * (h / segCount)
                            drawRect(color = color, topLeft = Offset(x, y), size = Size(barW, segH.coerceAtLeast(1.5f)))
                        }

                        // Falling white/bright peak cap
                        val capSeg = (cap * segCount).toInt().coerceIn(0, segCount - 1)
                        if (cap > 0.04f) {
                            val capY = h - (capSeg + 1) * (h / segCount)
                            drawRect(
                                color = Color.White.copy(alpha = 0.92f),
                                topLeft = Offset(x, capY),
                                size = Size(barW, 2.2f)
                            )
                        }
                    }
                }

                VisualizerMode.OSCILLOSCOPE -> {
                    // Subtle CRT center crosshair
                    drawLine(skin.accentPrimary.copy(alpha = 0.16f), Offset(0f, h / 2f), Offset(w, h / 2f), 1f)
                    val path = Path()
                    val n = wave.size
                    for (i in 0 until n) {
                        val x = (i.toFloat() / (n - 1).coerceAtLeast(1)) * w
                        val sample = if (isPlaying) wave[i] else 0f
                        val y = (h / 2f) - sample * (h * 0.45f)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    // Outer phosphor glow + crisp core trace
                    drawPath(path, skin.accentPrimary.copy(alpha = 0.35f), style = Stroke(5f, cap = StrokeCap.Round))
                    drawPath(path, skin.ledText, style = Stroke(2f, cap = StrokeCap.Round))
                }

                VisualizerMode.MILKDROP_VORTEX -> {
                    val cx = w / 2f
                    val cy = h / 2f
                    val bass = if (isPlaying) (spec.take(5).average().toFloat()) else 0.12f
                    val mid = if (isPlaying) (spec.drop(6).take(10).average().toFloat()) else 0.10f
                    val high = if (isPlaying) (spec.drop(18).take(10).average().toFloat()) else 0.08f
                    val t = frameTick * 0.035f

                    // Beat-reactive glowing plasma backdrop
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                skin.accentHot.copy(alpha = 0.35f + bass * 0.45f),
                                skin.accentSecondary.copy(alpha = 0.25f + mid * 0.3f),
                                skin.accentPrimary.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = size.maxDimension * (0.42f + bass * 0.35f)
                        ),
                        radius = size.maxDimension * 0.7f,
                        center = Offset(cx, cy)
                    )

                    // Kaleidoscopic Milkdrop spiral ribbons
                    val petals = 8
                    val rings = 5
                    for (r in 1..rings) {
                        val radBase = (size.minDimension * 0.09f * r) * (0.85f + bass * 0.45f)
                        val p = Path()
                        val steps = 48
                        for (s in 0..steps) {
                            val a = (s.toFloat() / steps) * 2.0 * PI
                            val bin = (s % 32)
                            val e = if (isPlaying) spec.getOrElse(bin) { 0f } else 0.1f
                            val warp = sin(a * petals + t * (if (r % 2 == 0) 1.4f else -1.1f) + r).toFloat()
                            val rad = radBase + warp * (size.minDimension * 0.06f * (0.4f + mid + e))
                            val px = cx + (cos(a) * rad).toFloat()
                            val py = cy + (sin(a) * rad).toFloat()
                            if (s == 0) p.moveTo(px, py) else p.lineTo(px, py)
                        }
                        val col = when (r % 3) {
                            0 -> skin.accentPrimary
                            1 -> skin.accentSecondary
                            else -> skin.accentHot
                        }
                        drawPath(p, col.copy(alpha = (0.45f + high * 0.5f).coerceIn(0.3f, 0.95f)), style = Stroke(2.2f))
                    }
                }

                VisualizerMode.AURORA_HALO -> {
                    val cx = w / 2f
                    val cy = h / 2f
                    val baseR = size.minDimension * 0.24f
                    val bars = 32
                    for (i in 0 until bars) {
                        val ang = (i.toFloat() / bars) * 2.0 * PI + frameTick * 0.015
                        val v = if (isPlaying) spec.getOrElse(i) { 0f } else 0.08f
                        val len = size.minDimension * (0.04f + v * 0.24f)
                        val c = if (i % 2 == 0) skin.accentPrimary else skin.accentSecondary
                        drawLine(
                            color = c,
                            start = Offset(cx + (cos(ang) * baseR).toFloat(), cy + (sin(ang) * baseR).toFloat()),
                            end = Offset(cx + (cos(ang) * (baseR + len)).toFloat(), cy + (sin(ang) * (baseR + len)).toFloat()),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                VisualizerMode.ANALOG_VU -> {
                    val halfW = w / 2f
                    listOf(0f to vuL, halfW to vuR).forEach { (startX, level) ->
                        val cx = startX + halfW / 2f
                        val pivotY = h * 0.92f
                        val radius = minOf(halfW * 0.44f, h * 0.78f)
                        // Dial arc
                        drawArc(
                            color = skin.accentPrimary.copy(alpha = 0.55f),
                            startAngle = 210f,
                            sweepAngle = 86f,
                            useCenter = false,
                            topLeft = Offset(cx - radius, pivotY - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(2.5f)
                        )
                        // Red hot zone (+0 to +3 dB)
                        drawArc(
                            color = skin.accentHot,
                            startAngle = 296f,
                            sweepAngle = 34f,
                            useCenter = false,
                            topLeft = Offset(cx - radius, pivotY - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(3.2f)
                        )
                        // Needle
                        val needleDeg = 210.0 + (if (isPlaying) level.coerceIn(0f, 1f) else 0f) * 120.0
                        val rad = Math.toRadians(needleDeg)
                        drawLine(
                            color = skin.accentSecondary,
                            start = Offset(cx, pivotY),
                            end = Offset(cx + (cos(rad) * radius * 0.95).toFloat(), pivotY + (sin(rad) * radius * 0.95).toFloat()),
                            strokeWidth = 2.4f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(skin.textPrimary, radius = 3.5f, center = Offset(cx, pivotY))
                    }
                }
            }
        }
    }
}

/**
 * Interactive Hybrid Winamp + Waveform Seekbar with A-B Loop Brackets.
 */
@Composable
fun WinampWaveformSeekbar(
    waveform: List<Float>,
    progress: Float,
    skin: WinampSkinColors,
    abStartFrac: Float?,
    abEndFrac: Float?,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val shown = (dragFrac ?: progress).coerceIn(0f, 1f)
    val bars = remember(waveform) {
        if (waveform.size >= 16) waveform else List(64) { i -> 0.25f + 0.5f * kotlin.math.abs(sin(i * 0.35)).toFloat() }
    }

    WinampBevelBox(
        skin = skin,
        recessed = true,
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    onSeekFraction((off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off -> dragFrac = (off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    onHorizontalDrag = { ch, _ ->
                        ch.consume()
                        dragFrac = (ch.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onDragEnd = { dragFrac?.let(onSeekFraction); dragFrac = null },
                    onDragCancel = { dragFrac = null }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp)) {
            val w = size.width
            val h = size.height
            val cy = h / 2f

            // A-B Loop region
            if (abStartFrac != null) {
                val sx = abStartFrac.coerceIn(0f, 1f) * w
                val ex = (abEndFrac ?: abStartFrac).coerceIn(0f, 1f) * w
                if (abEndFrac != null && ex > sx) {
                    drawRect(skin.accentHot.copy(alpha = 0.22f), Offset(sx, 0f), Size(ex - sx, h))
                }
                drawLine(skin.accentPrimary, Offset(sx, 0f), Offset(sx, h), 2f)
                if (abEndFrac != null) drawLine(skin.accentHot, Offset(ex, 0f), Offset(ex, h), 2f)
            }

            val slotW = w / bars.size
            val bw = (slotW * 0.62f).coerceIn(2f, 6f)
            for (i in bars.indices) {
                val frac = i.toFloat() / bars.size
                val bh = (bars[i] * h * 0.92f).coerceAtLeast(3f)
                val x = i * slotW + (slotW - bw) / 2f
                drawRoundRect(
                    color = if (frac <= shown) skin.accentPrimary else skin.textSecondary.copy(alpha = 0.24f),
                    topLeft = Offset(x, cy - bh / 2f),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
            }

            // Classic Winamp metallic slider thumb
            val tx = (shown * w).coerceIn(6f, w - 6f)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(skin.bevelLight, skin.chassisTop, skin.bevelDark)),
                topLeft = Offset(tx - 6f, 0f),
                size = Size(12f, h),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawLine(skin.accentPrimary, Offset(tx, 3f), Offset(tx, h - 3f), 1.8f)
        }
    }
}

/**
 * Classic Winamp Horizontal Volume / Balance Slider with Green->Yellow->Red color fill!
 */
@Composable
fun WinampHorizontalSlider(
    value: Float, // 0f..1f
    skin: WinampSkinColors,
    isCentered: Boolean = false,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    WinampBevelBox(
        skin = skin,
        recessed = true,
        modifier = modifier
            .height(16.dp)
            .pointerInput(Unit) {
                detectTapGestures { off -> onValueChange((off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { ch, _ ->
                    ch.consume()
                    onValueChange((ch.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
            val w = size.width
            val h = size.height
            if (isCentered) {
                val mid = w / 2f
                val x = clamped * w
                drawRect(
                    color = skin.accentPrimary.copy(alpha = 0.55f),
                    topLeft = Offset(minOf(mid, x), 2f),
                    size = Size(kotlin.math.abs(x - mid), h - 4f)
                )
                drawLine(Color.White.copy(alpha = 0.4f), Offset(mid, 0f), Offset(mid, h), 1f)
            } else {
                val fillW = clamped * w
                drawRect(
                    brush = Brush.horizontalGradient(listOf(skin.accentPrimary, skin.accentSecondary, skin.accentHot)),
                    topLeft = Offset(0f, 2f),
                    size = Size(fillW, h - 4f)
                )
            }
            val tx = (clamped * w).coerceIn(5f, w - 5f)
            drawRoundRect(
                color = skin.textPrimary,
                topLeft = Offset(tx - 4.5f, 0f),
                size = Size(9f, h),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}

/**
 * Classic Scrolling LCD Winamp Marquee Banner.
 */
@Composable
fun WinampMarqueeBanner(
    text: String,
    skin: WinampSkinColors,
    modifier: Modifier = Modifier
) {
    var scrollOffset by remember(text) { mutableFloatStateOf(0f) }
    val displayText = if (text.length > 34) "   ***   $text   ***   $text   " else text

    LaunchedEffect(text) {
        scrollOffset = 0f
        if (text.length > 34) {
            while (true) {
                delay(180L)
                scrollOffset = (scrollOffset + 1f) % (text.length + 12)
            }
        }
    }

    val visibleSlice = if (text.length > 34) {
        val idx = scrollOffset.toInt() % displayText.length
        (displayText.substring(idx) + displayText.substring(0, idx)).take(42)
    } else text

    WinampBevelBox(
        skin = skin,
        recessed = true,
        modifier = modifier.height(24.dp).padding(0.dp)
    ) {
        Text(
            text = visibleSlice,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = skin.ledText,
            maxLines = 1,
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 7.dp)
        )
    }
}
