package com.aura.desktop.data

import com.aura.desktop.audio.DesktopAudioEngine
import com.aura.desktop.model.DesktopBookmark
import com.aura.desktop.model.DesktopPlaylist
import com.aura.desktop.model.DesktopTrack
import com.aura.desktop.model.DspParams
import com.aura.desktop.model.RadioStation
import com.aura.desktop.model.ReverbPreset
import com.aura.desktop.model.VisualizerMode
import com.aura.desktop.model.WinampSkinId
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.logging.Level
import java.util.logging.Logger

data class DesktopPersistedConfig(
    val skin: WinampSkinId = WinampSkinId.WINAMP_CLASSIC,
    val visualizerMode: VisualizerMode = VisualizerMode.WINAMP_BARS,
    val dsp: DspParams = DspParams(),
    val showDemoTracks: Boolean = true,
    val alwaysOnTop: Boolean = false,
    val libraryPaths: List<String> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val playlists: List<DesktopPlaylist> = emptyList(),
    val bookmarks: List<DesktopBookmark> = emptyList(),
    val customRadios: List<RadioStation> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    val totalListenSeconds: Long = 0L
)

object DesktopLibraryManager {

    private val supportedExt = setOf("mp3", "wav", "flac", "ogg", "aiff", "au")

    val appDataDir: File = File(System.getProperty("user.home"), ".aura-winamp").apply { mkdirs() }
    private val configFile: File = File(appDataDir, "aura_config.json")

    init {
        // Silence jaudiotagger verbose stderr logging across all sub-loggers
        listOf("org.jaudiotagger", "org.jaudiotagger.tag", "org.jaudiotagger.audio").forEach { name ->
            Logger.getLogger(name).apply {
                level = Level.OFF
                useParentHandlers = false
            }
        }
    }

    fun readTrackFromFile(file: File): DesktopTrack? {
        if (!file.exists() || !file.isFile) return null
        val ext = file.extension.lowercase()
        if (ext !in supportedExt) return null

        var title = file.nameWithoutExtension
        var artist = "Artista desconocido"
        var album = file.parentFile?.name ?: "Local"
        var genre = "Audio Local"
        var durationMs = 180_000L
        var bitrateKbps = if (ext == "flac") 980 else if (ext == "wav") 1411 else 320
        var sampleRate = 44100
        var coverBytes: ByteArray? = null

        try {
            val af = AudioFileIO.read(file)
            val hdr = af.audioHeader
            if (hdr != null) {
                if (hdr.trackLength > 0) durationMs = hdr.trackLength * 1000L
                val br = hdr.bitRateAsNumber.toInt()
                if (br > 0) bitrateKbps = br
                val sr = hdr.sampleRateAsNumber
                if (sr > 0) sampleRate = sr
            }
            val tag = af.tag
            if (tag != null) {
                tag.getFirst(FieldKey.TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                tag.getFirst(FieldKey.ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                tag.getFirst(FieldKey.ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                tag.getFirst(FieldKey.GENRE)?.takeIf { it.isNotBlank() }?.let { genre = it }
                coverBytes = tag.firstArtwork?.binaryData
            }
        } catch (_: Throwable) {
            if (ext == "wav" && file.length() > 44L) {
                durationMs = ((file.length() - 44L) * 1000L) / (44100L * 4L)
            }
        }

        val sidecarLrc = File(file.parentFile, "${file.nameWithoutExtension}.lrc")
            .takeIf { it.exists() && it.length() < 256_000L }
            ?.runCatching { readText(Charsets.UTF_8) }?.getOrNull()

        return DesktopTrack(
            id = "file_${file.absolutePath.hashCode()}",
            pathOrUrl = file.absolutePath,
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            durationMs = durationMs.coerceAtLeast(1000L),
            formatBadge = ext.uppercase(),
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRate,
            folderName = file.parentFile?.name ?: "Local",
            isDemo = false,
            isStream = false,
            lyricsRaw = sidecarLrc,
            coverBytes = coverBytes,
            paletteSeed = kotlin.math.abs(file.name.hashCode())
        )
    }

    fun scanFilesAndFolders(inputs: List<File>): List<DesktopTrack> {
        val found = mutableListOf<DesktopTrack>()
        fun walk(f: File, depth: Int) {
            if (depth > 5 || !f.exists()) return
            if (f.isDirectory) {
                f.listFiles()?.sortedBy { it.name.lowercase() }?.forEach { walk(it, depth + 1) }
            } else if (f.extension.lowercase() in supportedExt) {
                readTrackFromFile(f)?.let { found += it }
            }
        }
        inputs.forEach { walk(it, 0) }
        return found.distinctBy { it.pathOrUrl }
    }

    /**
     * Writes updated ID3 / FLAC / OGG metadata directly to the audio file on disk + sidecar .lrc lyrics!
     */
    fun writeMetadataToFile(
        track: DesktopTrack,
        title: String,
        artist: String,
        album: String,
        genre: String,
        lyrics: String
    ): Boolean {
        val file = track.fileOrNull ?: return false
        var ok = true
        if (file.extension.lowercase() in setOf("mp3", "flac", "ogg")) {
            try {
                val af = AudioFileIO.read(file)
                val tag = af.tagOrCreateAndSetDefault
                tag.setField(FieldKey.TITLE, title)
                tag.setField(FieldKey.ARTIST, artist)
                tag.setField(FieldKey.ALBUM, album)
                tag.setField(FieldKey.GENRE, genre)
                af.commit()
            } catch (_: Throwable) {
                ok = false
            }
        }
        if (lyrics.isNotBlank()) {
            try {
                File(file.parentFile, "${file.nameWithoutExtension}.lrc").writeText(lyrics, Charsets.UTF_8)
            } catch (_: Throwable) {}
        }
        return ok
    }

    /**
     * Losslessly slices the A-B Loop region from the decoded stereo PCM buffer and saves as 16-bit WAV!
     */
    fun exportAbClipWav(
        track: DesktopTrack,
        pcmStereo44k: ShortArray,
        startMs: Long,
        endMs: Long
    ): File? {
        val totalFrames = pcmStereo44k.size / 2
        if (totalFrames <= 0) return null
        val startFrame = ((startMs * DesktopAudioEngine.SAMPLE_RATE) / 1000L).toInt().coerceIn(0, totalFrames - 1)
        val endFrame = ((endMs * DesktopAudioEngine.SAMPLE_RATE) / 1000L).toInt().coerceIn(startFrame + 1000, totalFrames)
        val frameCount = endFrame - startFrame
        val dataBytes = frameCount * 4

        val musicDir = File(System.getProperty("user.home"), "Music/AURA Clips").apply { mkdirs() }
        val cleanName = track.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(32)
        val outFile = File(musicDir, "AURA_Clip_${cleanName}_${startMs / 1000}s_${endMs / 1000}s.wav")

        BufferedOutputStream(FileOutputStream(outFile), 65536).use { out ->
            DesktopDemoGenerator.writeWavHeader(out, dataBytes, DesktopAudioEngine.SAMPLE_RATE, 2, 16)
            for (f in startFrame until endFrame) {
                val sL = pcmStereo44k[f * 2].toInt()
                val sR = pcmStereo44k[f * 2 + 1].toInt()
                out.write(sL and 0xFF); out.write((sL shr 8) and 0xFF)
                out.write(sR and 0xFF); out.write((sR shr 8) and 0xFF)
            }
        }
        return outFile
    }

    fun exportM3u8(targetFile: File, tracks: List<DesktopTrack>, playlistName: String) {
        val sb = StringBuilder("#EXTM3U\n#PLAYLIST:$playlistName\n")
        tracks.forEach { t ->
            sb.append("#EXTINF:${t.durationMs / 1000},${t.artist} - ${t.title}\n")
            sb.append("${t.pathOrUrl}\n")
        }
        targetFile.writeText(sb.toString(), Charsets.UTF_8)
    }

    fun importM3u8(sourceFile: File): List<DesktopTrack> {
        val tracks = mutableListOf<DesktopTrack>()
        sourceFile.readLines(Charsets.UTF_8).forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val f = File(line).let { if (it.isAbsolute) it else File(sourceFile.parentFile, line) }
            readTrackFromFile(f)?.let { tracks += it }
        }
        return tracks
    }

    fun findDuplicateGroups(tracks: List<DesktopTrack>): List<List<DesktopTrack>> {
        return tracks.filterNot { it.isStream }
            .groupBy { "${it.title.lowercase().replace(Regex("[^a-z0-9]"), "")}_${it.artist.lowercase().replace(Regex("[^a-z0-9]"), "")}" }
            .values
            .filter { it.size > 1 }
            .toList()
    }

    fun loadConfig(): DesktopPersistedConfig {
        if (!configFile.exists()) return DesktopPersistedConfig()
        return runCatching { decodeConfigJson(configFile.readText(Charsets.UTF_8)) }
            .getOrDefault(DesktopPersistedConfig())
    }

    fun saveConfig(cfg: DesktopPersistedConfig) {
        runCatching { configFile.writeText(encodeConfigJson(cfg), Charsets.UTF_8) }
    }

    fun encodeConfigJson(cfg: DesktopPersistedConfig): String {
        val root = JSONObject().apply {
            put("app", "AURA_WINAMP_ULTRA")
            put("skin", cfg.skin.name)
            put("visualizerMode", cfg.visualizerMode.name)
            put("showDemoTracks", cfg.showDemoTracks)
            put("alwaysOnTop", cfg.alwaysOnTop)
            put("libraryPaths", JSONArray(cfg.libraryPaths))
            put("favorites", JSONArray(cfg.favorites.toList()))
            put("totalListenSeconds", cfg.totalListenSeconds)

            put("dsp", JSONObject().apply {
                put("eqEnabled", cfg.dsp.eqEnabled)
                put("activePreset", cfg.dsp.activePreset)
                put("preampDb", cfg.dsp.preampDb.toDouble())
                put("bandsDb", JSONArray(cfg.dsp.bandsDb.map { it.toDouble() }))
                put("volume", cfg.dsp.volume.toDouble())
                put("balance", cfg.dsp.stereoBalance.toDouble())
                put("mono", cfg.dsp.monoDownmix)
                put("bassBoost", cfg.dsp.bassBoost.toDouble())
                put("widener", cfg.dsp.stereoWidener.toDouble())
                put("reverb", cfg.dsp.reverb.name)
                put("normalizer", cfg.dsp.smartNormalizer)
                put("skipSilence", cfg.dsp.skipSilence)
                put("tapeStop", cfg.dsp.tapeStopEffect)
                put("speed", cfg.dsp.speed.toDouble())
                put("pitch", cfg.dsp.pitch.toDouble())
                put("crossfade", cfg.dsp.crossfadeSeconds)
            })

            put("playlists", JSONArray().apply {
                cfg.playlists.forEach { pl ->
                    put(JSONObject().apply {
                        put("id", pl.id); put("name", pl.name); put("tracks", JSONArray(pl.trackIds))
                    })
                }
            })

            put("bookmarks", JSONArray().apply {
                cfg.bookmarks.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id); put("trackId", b.trackId); put("trackTitle", b.trackTitle)
                        put("positionMs", b.positionMs); put("label", b.label)
                    })
                }
            })

            put("customRadios", JSONArray().apply {
                cfg.customRadios.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id); put("name", r.name); put("subtitle", r.subtitle)
                        put("url", r.streamUrl); put("genre", r.genre)
                    })
                }
            })

            put("playCounts", JSONObject().apply {
                cfg.playCounts.forEach { (k, v) -> put(k, v) }
            })
        }
        return root.toString(2)
    }

    fun decodeConfigJson(raw: String): DesktopPersistedConfig {
        val o = JSONObject(raw)
        val dspObj = o.optJSONObject("dsp")
        val dsp = if (dspObj != null) {
            val bArr = dspObj.optJSONArray("bandsDb")
            val bands = if (bArr != null && bArr.length() == 10) {
                List(10) { bArr.getDouble(it).toFloat() }
            } else DspParams().bandsDb
            DspParams(
                eqEnabled = dspObj.optBoolean("eqEnabled", true),
                activePreset = dspObj.optString("activePreset", "Aurora Hi-Fi"),
                preampDb = dspObj.optDouble("preampDb", 0.0).toFloat(),
                bandsDb = bands,
                volume = dspObj.optDouble("volume", 0.85).toFloat(),
                stereoBalance = dspObj.optDouble("balance", 0.0).toFloat(),
                monoDownmix = dspObj.optBoolean("mono", false),
                bassBoost = dspObj.optDouble("bassBoost", 0.20).toFloat(),
                stereoWidener = dspObj.optDouble("widener", 0.25).toFloat(),
                reverb = runCatching { ReverbPreset.valueOf(dspObj.optString("reverb", "OFF")) }
                    .getOrDefault(ReverbPreset.OFF),
                smartNormalizer = dspObj.optBoolean("normalizer", true),
                skipSilence = dspObj.optBoolean("skipSilence", false),
                tapeStopEffect = dspObj.optBoolean("tapeStop", true),
                speed = dspObj.optDouble("speed", 1.0).toFloat(),
                pitch = dspObj.optDouble("pitch", 1.0).toFloat(),
                crossfadeSeconds = dspObj.optInt("crossfade", 3)
            )
        } else DspParams()

        val libArr = o.optJSONArray("libraryPaths") ?: JSONArray()
        val favArr = o.optJSONArray("favorites") ?: JSONArray()
        val plArr = o.optJSONArray("playlists") ?: JSONArray()
        val bmArr = o.optJSONArray("bookmarks") ?: JSONArray()
        val radArr = o.optJSONArray("customRadios") ?: JSONArray()
        val pcObj = o.optJSONObject("playCounts")

        return DesktopPersistedConfig(
            skin = runCatching { WinampSkinId.valueOf(o.optString("skin", "WINAMP_CLASSIC")) }
                .getOrDefault(WinampSkinId.WINAMP_CLASSIC),
            visualizerMode = runCatching { VisualizerMode.valueOf(o.optString("visualizerMode", "WINAMP_BARS")) }
                .getOrDefault(VisualizerMode.WINAMP_BARS),
            dsp = dsp,
            showDemoTracks = o.optBoolean("showDemoTracks", true),
            alwaysOnTop = o.optBoolean("alwaysOnTop", false),
            libraryPaths = List(libArr.length()) { libArr.getString(it) },
            favorites = (0 until favArr.length()).map { favArr.getString(it) }.toSet(),
            playlists = List(plArr.length()) { i ->
                val p = plArr.getJSONObject(i)
                val tArr = p.optJSONArray("tracks") ?: JSONArray()
                DesktopPlaylist(p.getString("id"), p.getString("name"), List(tArr.length()) { tArr.getString(it) })
            },
            bookmarks = List(bmArr.length()) { i ->
                val b = bmArr.getJSONObject(i)
                DesktopBookmark(
                    b.getString("id"), b.getString("trackId"),
                    b.optString("trackTitle", "Pista"), b.optLong("positionMs", 0L),
                    b.optString("label", "Marcador")
                )
            },
            customRadios = List(radArr.length()) { i ->
                val r = radArr.getJSONObject(i)
                RadioStation(
                    r.getString("id"), r.getString("name"),
                    r.optString("subtitle", "Stream"), r.getString("url"),
                    r.optString("genre", "Online"), isCustom = true
                )
            },
            playCounts = buildMap {
                pcObj?.keys()?.forEachRemaining { k -> put(k, pcObj.optInt(k, 0)) }
            },
            totalListenSeconds = o.optLong("totalListenSeconds", 0L)
        )
    }
}
