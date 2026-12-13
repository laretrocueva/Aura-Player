package com.aura.musicplayer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import com.aura.musicplayer.model.AuroraPalette
import com.aura.musicplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object ArtworkAndColorExtractor {

    private val bitmapCache = object : LruCache<String, Bitmap>(32) {}
    private val paletteCache = mutableMapOf<String, AuroraPalette>()

    private val demoPalettes = listOf(
        AuroraPalette(
            primary = Color(0xFF00F0FF),
            secondary = Color(0xFF8B5CF6),
            tertiary = Color(0xFFFF2E93),
            glow = Color(0xFF141133)
        ),
        AuroraPalette(
            primary = Color(0xFFFF7A59),
            secondary = Color(0xFFEC4899),
            tertiary = Color(0xFF6366F1),
            glow = Color(0xFF2B1028)
        ),
        AuroraPalette(
            primary = Color(0xFF10F5A8),
            secondary = Color(0xFF0EA5E9),
            tertiary = Color(0xFF7C3AED),
            glow = Color(0xFF082428)
        ),
        AuroraPalette(
            primary = Color(0xFFF59E0B),
            secondary = Color(0xFFFF3D7F),
            tertiary = Color(0xFF06B6D4),
            glow = Color(0xFF281322)
        )
    )

    fun invalidateCache(trackId: String) {
        bitmapCache.remove(trackId)
        paletteCache.remove(trackId)
    }

    suspend fun loadArtwork(context: Context, track: Track): Bitmap = withContext(Dispatchers.IO) {
        bitmapCache.get(track.id)?.let { return@withContext it }

        val loaded: Bitmap? = loadAlbumUriArtwork(context, track.albumArtUri)
            ?: if (!track.isDemo && !track.isStream) extractEmbeddedArtwork(context, track) else null

        val finalBitmap = loaded ?: generateProceduralAuroraArt(track)
        bitmapCache.put(track.id, finalBitmap)
        finalBitmap
    }

    suspend fun extractPalette(context: Context, track: Track): AuroraPalette = withContext(Dispatchers.IO) {
        paletteCache[track.id]?.let { return@withContext it }

        if ((track.isDemo || track.isStream) && track.albumArtUri.isNullOrBlank()) {
            val p = demoPalettes[abs(track.demoPaletteSeed) % demoPalettes.size]
            paletteCache[track.id] = p
            return@withContext p
        }

        val bmp = loadArtwork(context, track)
        val extracted = analyzeBitmapPalette(bmp, track.id.hashCode())
        paletteCache[track.id] = extracted
        extracted
    }

    private fun extractEmbeddedArtwork(context: Context, track: Track): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(track.uri))
            val bytes = retriever.embeddedPicture ?: return null
            decodeScaledBitmap(bytes, 512)
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun loadAlbumUriArtwork(context: Context, albumArtUri: String?): Bitmap? {
        if (albumArtUri.isNullOrBlank()) return null
        return try {
            context.contentResolver.openInputStream(Uri.parse(albumArtUri))?.use { stream ->
                val bytes = stream.readBytes()
                decodeScaledBitmap(bytes, 512)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeScaledBitmap(bytes: ByteArray, maxSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxSize || bounds.outHeight / sampleSize > maxSize) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun analyzeBitmapPalette(bitmap: Bitmap, fallbackSeed: Int): AuroraPalette {
        val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val hsv = FloatArray(3)
        val bucketScores = FloatArray(12)
        val bucketBestColor = IntArray(12)
        val bucketBestScore = FloatArray(12)

        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                val pixel = scaled.getPixel(x, y)
                android.graphics.Color.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val value = hsv[2]
                // Favor vibrant, visible colors for OLED aurora glow
                if (sat > 0.22f && value > 0.20f) {
                    val bucket = ((hue / 30f).toInt()).coerceIn(0, 11)
                    val score = sat * 1.4f + value * 0.8f - abs(value - 0.72f)
                    bucketScores[bucket] += score
                    if (score > bucketBestScore[bucket]) {
                        bucketBestScore[bucket] = score
                        // Boost vibrancy gently for Aurora OLED aesthetic
                        val boostedHsv = floatArrayOf(hue, sat.coerceIn(0.55f, 0.96f), value.coerceIn(0.65f, 0.98f))
                        bucketBestColor[bucket] = android.graphics.Color.HSVToColor(boostedHsv)
                    }
                }
            }
        }

        val rankedBuckets = (0 until 12)
            .filter { bucketScores[it] > 0.5f }
            .sortedByDescending { bucketScores[it] }

        if (rankedBuckets.isEmpty()) {
            return demoPalettes[abs(fallbackSeed) % demoPalettes.size]
        }

        val primaryInt = bucketBestColor[rankedBuckets[0]]
        val secondaryBucket = rankedBuckets.drop(1).firstOrNull { b ->
            val diff = abs(b - rankedBuckets[0])
            diff >= 2 && diff <= 10
        } ?: rankedBuckets.getOrNull(1)
        val tertiaryBucket = rankedBuckets.drop(1).firstOrNull { b ->
            b != secondaryBucket
        }

        val primary = Color(primaryInt)
        val secondary = if (secondaryBucket != null) {
            Color(bucketBestColor[secondaryBucket])
        } else {
            shiftHue(primaryInt, 55f)
        }
        val tertiary = if (tertiaryBucket != null) {
            Color(bucketBestColor[tertiaryBucket])
        } else {
            shiftHue(primaryInt, -65f)
        }

        val glowHsv = FloatArray(3)
        android.graphics.Color.colorToHSV(primaryInt, glowHsv)
        glowHsv[1] = (glowHsv[1] * 0.85f).coerceIn(0.35f, 0.9f)
        glowHsv[2] = 0.22f
        val glow = Color(android.graphics.Color.HSVToColor(glowHsv))

        return AuroraPalette(primary, secondary, tertiary, glow)
    }

    private fun shiftHue(argb: Int, deltaDeg: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, hsv)
        hsv[0] = (hsv[0] + deltaDeg + 360f) % 360f
        hsv[1] = hsv[1].coerceIn(0.60f, 0.95f)
        hsv[2] = hsv[2].coerceIn(0.65f, 0.98f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    fun generateProceduralAuroraArt(track: Track, size: Int = 512): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val seed = if (track.isDemo) track.demoPaletteSeed else abs(track.title.hashCode() + track.artist.hashCode())
        val palette = demoPalettes[abs(seed) % demoPalettes.size]

        val c1 = colorToInt(palette.primary)
        val c2 = colorToInt(palette.secondary)
        val c3 = colorToInt(palette.tertiary)
        val darkBg = android.graphics.Color.rgb(8, 8, 18)

        // Base deep gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(darkBg, colorWithAlpha(c2, 170), darkBg),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // Glowing Aurora Orbs
        val orb1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.26f, size * 0.28f, size * 0.62f,
                intArrayOf(colorWithAlpha(c1, 220), colorWithAlpha(c1, 45), 0),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(size * 0.26f, size * 0.28f, size * 0.62f, orb1Paint)

        val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.78f, size * 0.72f, size * 0.65f,
                intArrayOf(colorWithAlpha(c3, 215), colorWithAlpha(c2, 60), 0),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(size * 0.78f, size * 0.72f, size * 0.65f, orb2Paint)

        // Glass geometric rings
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.008f
            color = android.graphics.Color.argb(65, 255, 255, 255)
        }
        val cx = size * 0.5f
        val cy = size * 0.5f
        canvas.drawCircle(cx, cy, size * 0.30f, ringPaint)

        ringPaint.color = colorWithAlpha(c1, 130)
        ringPaint.strokeWidth = size * 0.005f
        canvas.drawCircle(cx, cy, size * 0.21f, ringPaint)

        // Harmonic radial wave motif
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = size * 0.015f
        }
        val bars = 24
        for (i in 0 until bars) {
            val angle = (i.toFloat() / bars) * (Math.PI * 2.0) + (seed * 0.4)
            val amp = 0.06f + 0.09f * abs(sin(i * 1.15 + seed)).toFloat()
            val rInner = size * 0.14f
            val rOuter = size * (0.14f + amp)
            wavePaint.color = if (i % 2 == 0) colorWithAlpha(c1, 220) else colorWithAlpha(c3, 210)
            canvas.drawLine(
                (cx + cos(angle) * rInner).toFloat(),
                (cy + sin(angle) * rInner).toFloat(),
                (cx + cos(angle) * rOuter).toFloat(),
                (cy + sin(angle) * rOuter).toFloat(),
                wavePaint
            )
        }

        // Center glowing dot
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, size * 0.09f,
                intArrayOf(android.graphics.Color.WHITE, colorWithAlpha(c1, 190), 0),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, size * 0.09f, centerPaint)

        return bmp
    }

    private fun colorToInt(c: Color): Int = android.graphics.Color.argb(
        (c.alpha * 255).toInt(),
        (c.red * 255).toInt(),
        (c.green * 255).toInt(),
        (c.blue * 255).toInt()
    )

    private fun colorWithAlpha(argb: Int, alpha: Int): Int {
        return android.graphics.Color.argb(
            alpha.coerceIn(0, 255),
            android.graphics.Color.red(argb),
            android.graphics.Color.green(argb),
            android.graphics.Color.blue(argb)
        )
    }
}
