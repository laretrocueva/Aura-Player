package com.aura.musicplayer.model

import androidx.compose.ui.graphics.Color

data class Track(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "Hi-Fi Audio",
    val durationMs: Long,
    val folderName: String = "Música",
    val folderPath: String = "",
    val formatBadge: String = "MP3",
    val bitrateKbps: Int = 320,
    val sampleRateHz: Int = 44100,
    val albumArtUri: String? = null,
    val isDemo: Boolean = false,
    val isStream: Boolean = false,
    val dateAddedSec: Long = 0L,
    val embeddedLyrics: String? = null,
    val demoPaletteSeed: Int = 0
) {
    val qualityLabel: String
        get() {
            if (isStream) return "STREAM EN VIVO • $formatBadge"
            val srKhz = String.format("%.1f kHz", sampleRateHz / 1000f)
            return if (formatBadge == "FLAC" || formatBadge == "WAV") {
                "$formatBadge • Lossless • $srKhz"
            } else {
                "$formatBadge • ${bitrateKbps} kbps • $srKhz"
            }
        }
}

data class TrackMetadataOverride(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val customCoverUri: String? = null,
    val customLyrics: String? = null
)

data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val createdAt: Long = System.currentTimeMillis()
)

data class AudioBookmark(
    val id: String,
    val trackId: String,
    val trackTitle: String,
    val trackArtist: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class RadioStation(
    val id: String,
    val name: String,
    val subtitle: String,
    val streamUrl: String,
    val genre: String,
    val paletteSeed: Int = 0,
    val isCustom: Boolean = false
)

val DefaultRadioStations = listOf(
    RadioStation(
        id = "radio_somafm_groovesalad",
        name = "Groove Salad",
        subtitle = "Ambient & Downtempo Chillout",
        streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
        genre = "Chillout",
        paletteSeed = 0
    ),
    RadioStation(
        id = "radio_somafm_defcon",
        name = "DEF CON Radio",
        subtitle = "Cyberpunk & Electronic Focus",
        streamUrl = "https://ice1.somafm.com/defcon-128-mp3",
        genre = "Electronic",
        paletteSeed = 2
    ),
    RadioStation(
        id = "radio_somafm_vaporwaves",
        name = "Vaporwaves",
        subtitle = "Synthwave & Retro OLED Vibes",
        streamUrl = "https://ice1.somafm.com/vaporwaves-128-mp3",
        genre = "Synthwave",
        paletteSeed = 1
    ),
    RadioStation(
        id = "radio_somafm_lush",
        name = "Lush Vocal Chill",
        subtitle = "Sensual & Mellow Vocals",
        streamUrl = "https://ice1.somafm.com/lush-128-mp3",
        genre = "Vocal Ambient",
        paletteSeed = 3
    )
)

data class DuplicateGroup(
    val signature: String,
    val tracks: List<Track>
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

object LrcParser {
    private val lineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

    fun parse(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val synced = mutableListOf<LyricLine>()
        val plain = mutableListOf<String>()

        raw.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val matches = lineRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val text = trimmed.replace(Regex("""\[\d{1,2}:\d{2}(?:\.\d{1,3})?]"""), "").trim()
                if (text.isNotEmpty()) {
                    matches.forEach { m ->
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = m.groupValues[3]
                        val ms = when (fracStr.length) {
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fracStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        synced += LyricLine(min * 60_000L + sec * 1_000L + ms, text)
                    }
                }
            } else if (!trimmed.startsWith("[")) {
                plain += trimmed
            }
        }

        if (synced.isNotEmpty()) {
            return synced.sortedBy { it.timeMs }
        }
        return plain.mapIndexed { idx, line -> LyricLine(idx * 4000L, line) }
    }
}

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class SortOrder(val label: String) {
    TITLE("Título"),
    ARTIST("Artista"),
    DURATION("Duración"),
    RECENT("Recientes"),
    MOST_PLAYED("Más escuchadas")
}

enum class LibraryCategory(val label: String) {
    SONGS("Canciones"),
    ALBUMS("Álbumes"),
    ARTISTS("Artistas"),
    FOLDERS("Carpetas"),
    PLAYLISTS("Playlists")
}

enum class MainTab(val label: String) {
    HOME("Inicio"),
    LIBRARY("Biblioteca"),
    AUDIO_PRO("Audio Pro"),
    ULTRA("Ultra")
}

enum class NowPlayingStage {
    ARTWORK,
    VISUALIZER,
    LYRICS
}

enum class VisualizerStyle(val label: String) {
    AURORA_HALO("Halo Aurora"),
    NEON_BARS("Barras Neón"),
    LIQUID_WAVE("Onda Líquida")
}

enum class ReverbSpace(val label: String, val androidPreset: Short) {
    OFF("Off", 0),
    SMALL_ROOM("Habitación", 1),
    MEDIUM_HALL("Sala Media", 3),
    LARGE_HALL("Concierto", 5),
    PLATE_STUDIO("Estudio Plate", 6)
}

enum class OutputDeviceType(val label: String) {
    SPEAKER("Altavoz"),
    WIRED("Auriculares"),
    BLUETOOTH("Bluetooth")
}

data class SavedDeviceEqProfile(
    val presetName: String = "Studio Hi-Fi",
    val bandLevelsMb: List<Int> = emptyList(),
    val bassBoost: Float = 0.25f,
    val virtualizer: Float = 0.20f,
    val reverb: ReverbSpace = ReverbSpace.OFF
)

data class AuroraPalette(
    val primary: Color = Color(0xFF00E5FF),
    val secondary: Color = Color(0xFF9C4DFF),
    val tertiary: Color = Color(0xFFFF3D9A),
    val glow: Color = Color(0xFF1A1038)
)

data class EqPreset(
    val name: String,
    val description: String,
    val curve: List<Float>
)

val DefaultEqPresets = listOf(
    EqPreset("Plano", "Respuesta neutra de referencia", listOf(0f, 0f, 0f, 0f, 0f)),
    EqPreset("Bass Boost", "Subgraves profundos y pegada cálida", listOf(0.85f, 0.50f, 0.05f, 0.15f, 0.25f)),
    EqPreset("Aurora Vocal", "Voces cristalinas al frente", listOf(-0.15f, 0.10f, 0.65f, 0.55f, 0.20f)),
    EqPreset("Studio Hi-Fi", "Curva en V suave de alta definición", listOf(0.45f, 0.15f, -0.10f, 0.35f, 0.60f)),
    EqPreset("Club / EDM", "Energía electrónica y brillo", listOf(0.75f, 0.40f, -0.15f, 0.45f, 0.70f)),
    EqPreset("Acústico", "Calidez natural e instrumentos vivos", listOf(0.25f, 0.35f, 0.25f, 0.30f, 0.20f)),
    EqPreset("Noche OLED", "Escucha relajada a bajo volumen", listOf(0.35f, 0.15f, -0.25f, -0.10f, -0.20f))
)

data class AudioProState(
    val eqEnabled: Boolean = true,
    val eqAvailable: Boolean = true,
    val bandFreqLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val activePreset: String = "Studio Hi-Fi",
    val bassBoostStrength: Float = 0.25f,
    val virtualizerStrength: Float = 0.20f,
    val loudnessGainMb: Int = 0,
    val reverbSpace: ReverbSpace = ReverbSpace.OFF,
    val stereoBalance: Float = 0f, // -1f (Left) .. 0f (Center) .. +1f (Right)
    val monoDownmix: Boolean = false,
    val smartNormalization: Boolean = false,
    val skipSilence: Boolean = false,
    val autoEqPerDevice: Boolean = true,
    val currentOutputDevice: OutputDeviceType = OutputDeviceType.SPEAKER,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val crossfadeSeconds: Int = 4,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerEndOfTrack: Boolean = false,
    val sleepTimerTracksLeft: Int? = null
)

fun formatDuration(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
