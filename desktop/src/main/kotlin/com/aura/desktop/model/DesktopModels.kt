package com.aura.desktop.model

import androidx.compose.ui.graphics.Color
import java.io.File

data class DesktopTrack(
    val id: String,
    val pathOrUrl: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "Hi-Fi Audio",
    val durationMs: Long,
    val formatBadge: String = "MP3",
    val bitrateKbps: Int = 320,
    val sampleRateHz: Int = 44100,
    val folderName: String = "Local",
    val isDemo: Boolean = false,
    val isStream: Boolean = false,
    val lyricsRaw: String? = null,
    val coverBytes: ByteArray? = null,
    val paletteSeed: Int = 0
) {
    val displayTitle: String get() = "$artist - $title"
    val fileOrNull: File? get() = if (isStream) null else File(pathOrUrl).takeIf { it.exists() }
}

data class DesktopPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String>
)

data class DesktopBookmark(
    val id: String,
    val trackId: String,
    val trackTitle: String,
    val positionMs: Long,
    val label: String
)

data class RadioStation(
    val id: String,
    val name: String,
    val subtitle: String,
    val streamUrl: String,
    val genre: String,
    val isCustom: Boolean = false
)

val DefaultDesktopRadios = listOf(
    RadioStation("rad_groove", "Groove Salad (SomaFM)", "Ambient & Downtempo Beats", "https://ice1.somafm.com/groovesalad-128-mp3", "Chillout"),
    RadioStation("rad_vapor", "Vaporwaves (SomaFM)", "Synthwave & Retro Winamp Vibes", "https://ice1.somafm.com/vaporwaves-128-mp3", "Synthwave"),
    RadioStation("rad_defcon", "DEF CON Radio", "Electronic & Coding Focus", "https://ice1.somafm.com/defcon-128-mp3", "Electronic"),
    RadioStation("rad_lush", "Lush Vocal Chill", "Mellow Electronica & Vocals", "https://ice1.somafm.com/lush-128-mp3", "Ambient")
)

data class LyricLine(val timeMs: Long, val text: String)

object LrcParser {
    private val rx = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")
    fun parse(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val synced = mutableListOf<LyricLine>()
        val plain = mutableListOf<String>()
        raw.lines().forEach { line ->
            val t = line.trim()
            if (t.isEmpty()) return@forEach
            val matches = rx.findAll(t).toList()
            if (matches.isNotEmpty()) {
                val txt = t.replace(Regex("""\[\d{1,2}:\d{2}(?:\.\d{1,3})?]"""), "").trim()
                if (txt.isNotEmpty()) {
                    matches.forEach { m ->
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val frac = m.groupValues[3]
                        val ms = when (frac.length) {
                            1 -> (frac.toLongOrNull() ?: 0L) * 100L
                            2 -> (frac.toLongOrNull() ?: 0L) * 10L
                            3 -> frac.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        synced += LyricLine(min * 60_000L + sec * 1_000L + ms, txt)
                    }
                }
            } else if (!t.startsWith("[")) {
                plain += t
            }
        }
        return if (synced.isNotEmpty()) synced.sortedBy { it.timeMs }
        else plain.mapIndexed { idx, s -> LyricLine(idx * 4000L, s) }
    }
}

enum class RepeatMode { OFF, ALL, ONE }

enum class VisualizerMode(val label: String) {
    WINAMP_BARS("Winamp LED"),
    OSCILLOSCOPE("Osciloscopio"),
    MILKDROP_VORTEX("Milkdrop"),
    AURORA_HALO("Aurora Halo"),
    ANALOG_VU("VU Analógico")
}

enum class ReverbPreset(val label: String, val wetMix: Float, val roomSize: Float) {
    OFF("Off", 0f, 0f),
    ROOM("Habitación", 0.22f, 0.45f),
    HALL("Sala", 0.36f, 0.72f),
    CONCERT("Concierto", 0.48f, 0.86f),
    CATHEDRAL("Catedral", 0.62f, 0.94f)
}

enum class WinampSkinId(val label: String) {
    WINAMP_CLASSIC("Winamp 2.91 Classic"),
    AURORA_GLASS("Aurora Glass OLED"),
    CYBER_AMBER("Hi-Fi Amber VFD"),
    STEALTH_STUDIO("Stealth Studio")
}

data class WinampSkinColors(
    val chassisBg: Color,
    val chassisTop: Color,
    val panelBg: Color,
    val lcdBg: Color,
    val bevelLight: Color,
    val bevelDark: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentHot: Color,
    val ledText: Color,
    val titleBarActive: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val playlistSelectedBg: Color
)

fun skinColorsFor(id: WinampSkinId): WinampSkinColors = when (id) {
    WinampSkinId.WINAMP_CLASSIC -> WinampSkinColors(
        chassisBg = Color(0xFF1F2230),
        chassisTop = Color(0xFF2D3247),
        panelBg = Color(0xFF171A26),
        lcdBg = Color(0xFF06080D),
        bevelLight = Color(0xFF4F5776),
        bevelDark = Color(0xFF0B0D14),
        accentPrimary = Color(0xFF00E676),    // Iconic Winamp matrix green
        accentSecondary = Color(0xFFFFD600),  // Classic yellow peak
        accentHot = Color(0xFFFF3D00),        // Classic red clip cap
        ledText = Color(0xFF22FF66),
        titleBarActive = Color(0xFF2A3B6A),
        textPrimary = Color(0xFFE5EAF5),
        textSecondary = Color(0xFF8C97B8),
        playlistSelectedBg = Color(0xFF0B3B8C)
    )
    WinampSkinId.AURORA_GLASS -> WinampSkinColors(
        chassisBg = Color(0xFF06070F),
        chassisTop = Color(0xFF12152A),
        panelBg = Color(0xFF0B0D1A),
        lcdBg = Color(0xFF020308),
        bevelLight = Color(0xFF2E3C66),
        bevelDark = Color(0xFF020206),
        accentPrimary = Color(0xFF00F0FF),
        accentSecondary = Color(0xFFA855F7),
        accentHot = Color(0xFFFF2E93),
        ledText = Color(0xFF00F0FF),
        titleBarActive = Color(0xFF1A1642),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8),
        playlistSelectedBg = Color(0xFF1F2958)
    )
    WinampSkinId.CYBER_AMBER -> WinampSkinColors(
        chassisBg = Color(0xFF1B1714),
        chassisTop = Color(0xFF2B241E),
        panelBg = Color(0xFF13100D),
        lcdBg = Color(0xFF080502),
        bevelLight = Color(0xFF5A4939),
        bevelDark = Color(0xFF0A0806),
        accentPrimary = Color(0xFFFFB000),
        accentSecondary = Color(0xFFFF6D00),
        accentHot = Color(0xFFFF2A2A),
        ledText = Color(0xFFFFC133),
        titleBarActive = Color(0xFF4A2F12),
        textPrimary = Color(0xFFF5EBDC),
        textSecondary = Color(0xFFA99680),
        playlistSelectedBg = Color(0xFF4D2E0A)
    )
    WinampSkinId.STEALTH_STUDIO -> WinampSkinColors(
        chassisBg = Color(0xFF0D0E12),
        chassisTop = Color(0xFF181A22),
        panelBg = Color(0xFF090A0E),
        lcdBg = Color(0xFF030305),
        bevelLight = Color(0xFF313647),
        bevelDark = Color(0xFF040406),
        accentPrimary = Color(0xFF38BDF8),
        accentSecondary = Color(0xFF818CF8),
        accentHot = Color(0xFFF43F5E),
        ledText = Color(0xFF7DD3FC),
        titleBarActive = Color(0xFF1C2333),
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = Color(0xFF8892A6),
        playlistSelectedBg = Color(0xFF1E293B)
    )
}

data class Eq10Preset(
    val name: String,
    val preampDb: Float,
    // 10 classic Winamp bands: 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz (-12..+12 dB)
    val bandsDb: List<Float>
)

val Winamp10BandFreqs = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
val Winamp10BandLabels = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

val ClassicWinampPresets = listOf(
    Eq10Preset("Flat", 0f, listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    Eq10Preset("Full Bass & Treble", 0f, listOf(5.5f, 4.5f, 1.5f, -3.0f, -2.0f, 1.0f, 4.5f, 6.0f, 6.5f, 6.5f)),
    Eq10Preset("Rock", 0f, listOf(4.5f, 3.0f, -2.5f, -4.0f, -1.5f, 2.5f, 5.0f, 6.5f, 6.5f, 6.5f)),
    Eq10Preset("Club / EDM", 0f, listOf(6.0f, 5.0f, 3.0f, 0.5f, -1.0f, 1.5f, 3.5f, 5.0f, 5.5f, 4.5f)),
    Eq10Preset("Aurora Hi-Fi", 0f, listOf(3.5f, 2.5f, 1.0f, -0.5f, -0.5f, 1.0f, 2.5f, 4.0f, 4.5f, 4.0f)),
    Eq10Preset("Vocal Clarity", 0f, listOf(-2.0f, -1.5f, 0.5f, 3.0f, 5.0f, 5.5f, 4.0f, 2.0f, 0.5f, -1.0f)),
    Eq10Preset("Bass Boost", -1.5f, listOf(8.5f, 7.0f, 4.5f, 1.5f, 0f, 0f, 0.5f, 1.5f, 2.0f, 2.0f)),
    Eq10Preset("Late Night", 0f, listOf(3.0f, 2.0f, 0.5f, -1.5f, -2.0f, -1.0f, -0.5f, -1.0f, -2.0f, -2.5f))
)

data class DspParams(
    val eqEnabled: Boolean = true,
    val activePreset: String = "Aurora Hi-Fi",
    val preampDb: Float = 0f,
    val bandsDb: List<Float> = ClassicWinampPresets[4].bandsDb,
    val volume: Float = 0.85f,         // 0..1
    val stereoBalance: Float = 0f,     // -1 (L) .. +1 (R)
    val monoDownmix: Boolean = false,
    val bassBoost: Float = 0.20f,      // 0..1
    val stereoWidener: Float = 0.25f,  // 0..1 (Mid/Side 3D)
    val reverb: ReverbPreset = ReverbPreset.OFF,
    val smartNormalizer: Boolean = true,
    val skipSilence: Boolean = false,
    val tapeStopEffect: Boolean = true,
    val speed: Float = 1.0f,           // 0.5..2.0
    val pitch: Float = 1.0f,           // 0.7..1.5
    val crossfadeSeconds: Int = 3      // 0..12
)

fun formatTime(ms: Long, showNegative: Boolean = false): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val sign = if (showNegative) "-" else ""
    return String.format("%s%02d:%02d", sign, mins, secs)
}
