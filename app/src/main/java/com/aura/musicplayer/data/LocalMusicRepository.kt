package com.aura.musicplayer.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.aura.musicplayer.model.DuplicateGroup
import com.aura.musicplayer.model.Playlist
import com.aura.musicplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

object LocalMusicRepository {

    private val supportedExtensions = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus", "wma", "alac")
    private val waveformCache = mutableMapOf<String, List<Float>>()

    suspend fun scanDeviceAudio(context: Context): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("3000")
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(displayNameCol) ?: ""
                    val mime = cursor.getString(mimeCol) ?: ""
                    val ext = displayName.substringAfterLast('.', "").lowercase()

                    if (ext.isNotEmpty() && ext !in supportedExtensions && !mime.startsWith("audio/")) {
                        continue
                    }

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val albumId = cursor.getLong(albumIdCol)
                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.').ifBlank { "Pista sin título" }
                    val rawArtist = cursor.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Artista desconocido"
                    val rawAlbum = cursor.getString(albumCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Álbum desconocido"
                    val rawGenre = if (genreCol >= 0) {
                        cursor.getString(genreCol)?.takeIf { it.isNotBlank() } ?: "Audio Local"
                    } else "Audio Local"
                    val duration = cursor.getLong(durationCol).coerceAtLeast(1000L)
                    val dateAdded = cursor.getLong(dateCol)

                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                    val folderPath = relPath.ifBlank {
                        dataPath.substringBeforeLast('/', "")
                    }.trimEnd('/')
                    val folderName = folderPath.substringAfterLast('/', "").ifBlank { "Almacenamiento" }

                    val rawBitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                    val bitrateKbps = if (rawBitrate > 1000) rawBitrate / 1000 else when (ext) {
                        "flac" -> 980
                        "wav" -> 1411
                        "opus" -> 160
                        else -> 320
                    }

                    val formatBadge = resolveFormatBadge(ext, mime)
                    val sidecarLyrics = readSidecarLrc(dataPath)

                    tracks += Track(
                        id = "local_$id",
                        uri = contentUri.toString(),
                        title = rawTitle,
                        artist = rawArtist,
                        album = rawAlbum,
                        genre = rawGenre,
                        durationMs = duration,
                        folderName = folderName,
                        folderPath = folderPath,
                        formatBadge = formatBadge,
                        bitrateKbps = bitrateKbps,
                        sampleRateHz = if (formatBadge == "FLAC") 48000 else 44100,
                        albumArtUri = albumArtUri,
                        isDemo = false,
                        dateAddedSec = dateAdded,
                        embeddedLyrics = sidecarLyrics
                    )
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }

        tracks
    }

    suspend fun importAudioUri(context: Context, uri: Uri, folderLabel: String = "Importados"): Track? =
        withContext(Dispatchers.IO) {
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                val displayName = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "Audio importado"
                val ext = displayName.substringAfterLast('.', "").lowercase()
                val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.')
                val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() } ?: "Artista desconocido"
                val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() } ?: folderLabel
                val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.takeIf { it.isNotBlank() } ?: "Audio Importado"
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 30_000L
                val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()?.let { it / 1000 } ?: 320
                val mime = context.contentResolver.getType(uri) ?: ""
                retriever.release()

                Track(
                    id = "import_${uri.toString().hashCode()}",
                    uri = uri.toString(),
                    title = title,
                    artist = artist,
                    album = album,
                    genre = genre,
                    durationMs = duration,
                    folderName = folderLabel,
                    folderPath = folderLabel,
                    formatBadge = resolveFormatBadge(ext, mime),
                    bitrateKbps = bitrate.coerceAtLeast(64),
                    sampleRateHz = 44100,
                    albumArtUri = null,
                    isDemo = false,
                    dateAddedSec = System.currentTimeMillis() / 1000L
                )
            } catch (_: Throwable) {
                null
            }
        }

    /**
     * Imports all supported audio files recursively from a SAF folder picked via OpenDocumentTree.
     */
    suspend fun importFolderTree(context: Context, treeUri: Uri): List<Track> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val folderName = root.name?.ifBlank { "Carpeta Importada" } ?: "Carpeta Importada"
        val results = mutableListOf<Track>()

        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 4) return
            dir.listFiles().forEach { doc ->
                if (doc.isDirectory) {
                    walk(doc, depth + 1)
                } else if (doc.isFile) {
                    val name = doc.name ?: return@forEach
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val mime = doc.type ?: ""
                    if (ext in supportedExtensions || mime.startsWith("audio/")) {
                        results.add(
                            Track(
                                id = "import_${doc.uri.toString().hashCode()}",
                                uri = doc.uri.toString(),
                                title = name.substringBeforeLast('.'),
                                artist = "Carpeta: $folderName",
                                album = folderName,
                                durationMs = 180_000L,
                                folderName = folderName,
                                folderPath = folderName,
                                formatBadge = resolveFormatBadge(ext, mime),
                                bitrateKbps = 320,
                                sampleRateHz = 44100,
                                dateAddedSec = System.currentTimeMillis() / 1000L
                            )
                        )
                    }
                }
            }
        }

        walk(root, 0)
        // Enrich metadata for up to 60 imported tracks cleanly
        results.take(60).mapNotNull { stub ->
            importAudioUri(context, Uri.parse(stub.uri), folderName) ?: stub
        }
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(content)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Generates standard M3U8 playlist file compatible with VLC, Poweramp, Foobar2000 & PC players.
     */
    fun generateM3u8(playlist: Playlist, allTracks: List<Track>): String {
        val byId = allTracks.associateBy { it.id }
        val sb = StringBuilder("#EXTM3U\n#PLAYLIST:${playlist.name}\n")
        playlist.trackIds.forEach { id ->
            val t = byId[id] ?: return@forEach
            val sec = (t.durationMs / 1000L).coerceAtLeast(0L)
            sb.append("#EXTINF:$sec,${t.artist} - ${t.title}\n")
            sb.append("${t.uri}\n")
        }
        return sb.toString()
    }

    /**
     * Parses an imported .m3u / .m3u8 file and matches entries against the user's tracks by URI or Title/Artist.
     */
    fun parseM3u8ToTrackIds(m3uContent: String, allTracks: List<Track>): Pair<String, List<String>> {
        var playlistName = "Playlist Importada M3U8"
        val matchedIds = mutableListOf<String>()
        val byUri = allTracks.associateBy { it.uri }

        var pendingTitleHint: String? = null
        m3uContent.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            when {
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    val name = line.substringAfter(":").trim()
                    if (name.isNotEmpty()) playlistName = name
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingTitleHint = line.substringAfter(",", "").trim()
                }
                !line.startsWith("#") -> {
                    val exact = byUri[line]
                    if (exact != null) {
                        matchedIds += exact.id
                    } else {
                        val fileStem = line.substringAfterLast('/').substringAfterLast('\\')
                            .substringBeforeLast('.').lowercase()
                        val hint = pendingTitleHint?.lowercase()
                        val fuzzy = allTracks.firstOrNull { t ->
                            t.title.lowercase() == fileStem ||
                                (hint != null && (hint.contains(t.title.lowercase()) || t.title.lowercase().contains(hint)))
                        }
                        if (fuzzy != null) matchedIds += fuzzy.id
                    }
                    pendingTitleHint = null
                }
            }
        }
        return playlistName to matchedIds.distinct()
    }

    /**
     * Detects duplicate tracks by normalized (title + artist) or near-identical title + duration.
     */
    fun findDuplicates(tracks: List<Track>): List<DuplicateGroup> {
        val grouped = tracks
            .filterNot { it.isStream }
            .groupBy { t ->
                val cleanTitle = t.title.lowercase().replace(Regex("[^a-z0-9]"), "")
                val cleanArtist = t.artist.lowercase().replace(Regex("[^a-z0-9]"), "")
                "${cleanTitle}__${cleanArtist}"
            }
        return grouped
            .filter { (key, list) -> key.length > 3 && list.size > 1 }
            .map { (sig, list) -> DuplicateGroup(sig, list.sortedByDescending { it.bitrateKbps }) }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readSidecarLrc(audioPath: String): String? {
        if (audioPath.isBlank()) return null
        return try {
            val lrcFile = File(audioPath.substringBeforeLast('.') + ".lrc")
            if (lrcFile.exists() && lrcFile.canRead() && lrcFile.length() < 256_000L) {
                lrcFile.readText(Charsets.UTF_8)
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveFormatBadge(ext: String, mime: String): String {
        return when {
            ext == "flac" || mime.contains("flac", true) -> "FLAC"
            ext == "wav" || mime.contains("wav", true) -> "WAV"
            ext == "opus" || mime.contains("opus", true) -> "OPUS"
            ext == "ogg" || mime.contains("ogg", true) -> "OGG"
            ext == "m4a" || ext == "aac" || mime.contains("mp4", true) || mime.contains("aac", true) -> "M4A"
            else -> "MP3"
        }
    }

    suspend fun getWaveformBars(context: Context, track: Track, barCount: Int = 56): List<Float> =
        withContext(Dispatchers.IO) {
            waveformCache[track.id]?.let { return@withContext it }

            val bars = try {
                if (track.isStream) {
                    generateSmoothFallbackWaveform(track.id, barCount)
                } else if (track.formatBadge == "WAV" && track.uri.startsWith("file://")) {
                    computeWavWaveform(File(Uri.parse(track.uri).path!!), barCount)
                } else {
                    computeStreamEnvelope(context, track, barCount)
                }
            } catch (_: Throwable) {
                generateSmoothFallbackWaveform(track.id, barCount)
            }

            waveformCache[track.id] = bars
            bars
        }

    private fun computeWavWaveform(file: File, barCount: Int): List<Float> {
        if (!file.exists() || file.length() <= 44L) return generateSmoothFallbackWaveform(file.name, barCount)
        val dataSize = (file.length() - 44L).coerceAtLeast(1L)
        val chunkSize = (dataSize / barCount).coerceAtLeast(64L)
        val raw = FloatArray(barCount)

        file.inputStream().use { input ->
            input.skip(44L)
            val sampleBuf = ByteArray(1024)
            for (b in 0 until barCount) {
                val read = input.read(sampleBuf, 0, sampleBuf.size.coerceAtMost(chunkSize.toInt()))
                var sum = 0.0
                var count = 0
                var idx = 0
                while (idx + 1 < read) {
                    val sample = (sampleBuf[idx].toInt() and 0xFF) or (sampleBuf[idx + 1].toInt() shl 8)
                    val signed = sample.toShort().toInt()
                    sum += abs(signed)
                    count++
                    idx += 2
                }
                raw[b] = if (count > 0) (sum / count).toFloat() else 1000f
                val remainingSkip = chunkSize - read
                if (remainingSkip > 0) input.skip(remainingSkip)
            }
        }
        val maxVal = raw.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        return raw.map { (0.20f + 0.80f * (it / maxVal)).coerceIn(0.18f, 1.0f) }
    }

    private fun computeStreamEnvelope(context: Context, track: Track, barCount: Int): List<Float> {
        val uri = Uri.parse(track.uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = ByteArray(24_576)
            val read = stream.read(buf)
            if (read > 512) buf.copyOf(read) else null
        } ?: return generateSmoothFallbackWaveform(track.id, barCount)

        val step = (bytes.size / barCount).coerceAtLeast(1)
        val seed = abs(track.id.hashCode())
        val raw = FloatArray(barCount) { b ->
            val start = (b * step).coerceAtMost(bytes.size - 1)
            val end = ((b + 1) * step).coerceAtMost(bytes.size)
            var energy = 0f
            for (i in start until end) energy += abs(bytes[i].toInt())
            val avg = energy / (end - start).coerceAtLeast(1)
            val musicalShape = 0.55f + 0.45f * abs(sin(b * 0.28f + seed * 0.13f)).toFloat()
            avg * musicalShape
        }
        val maxVal = raw.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        return raw.map { (0.18f + 0.82f * (it / maxVal)).coerceIn(0.18f, 1.0f) }
    }

    private fun generateSmoothFallbackWaveform(seedKey: String, barCount: Int): List<Float> {
        val seed = abs(seedKey.hashCode()) % 1000
        return List(barCount) { i ->
            val x = i.toFloat() / barCount
            val env = sin(x * Math.PI).toFloat().coerceIn(0.25f, 1f)
            val wave = 0.45f + 0.35f * abs(sin(i * 0.47f + seed)).toFloat() +
                0.20f * abs(sin(i * 1.13f + seed * 0.5f)).toFloat()
            (0.18f + 0.82f * wave * env).coerceIn(0.18f, 1.0f)
        }
    }
}
