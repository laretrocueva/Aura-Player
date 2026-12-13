package com.aura.musicplayer.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.aura.musicplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Exports any A-B loop selection from a local MP3/FLAC/WAV/OGG/M4A/Opus or Demo track
 * into a clean 16-bit PCM WAV clip / ringtone saved directly to Music/AURA Clips/.
 */
object AudioClipTrimmer {

    data class TrimResult(
        val success: Boolean,
        val displayPath: String,
        val errorMessage: String? = null
    )

    suspend fun exportClip(
        context: Context,
        track: Track,
        startMs: Long,
        endMs: Long
    ): TrimResult = withContext(Dispatchers.IO) {
        if (track.isStream) {
            return@withContext TrimResult(false, "", "No se pueden recortar emisoras en vivo")
        }
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = endMs.coerceAtLeast(safeStart + 1000L)
        val safeName = track.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(32)
        val fileName = "AURA_Clip_${safeName}_${safeStart / 1000}s_${safeEnd / 1000}s.wav"

        try {
            val pcmResult = decodeToPcm(context, Uri.parse(track.uri), safeStart, safeEnd)
                ?: return@withContext TrimResult(false, "", "No se pudo decodificar el audio seleccionado")

            val savedLocation = writeWavOutput(
                context = context,
                fileName = fileName,
                pcmBytes = pcmResult.pcmData,
                sampleRate = pcmResult.sampleRate,
                channels = pcmResult.channels
            )
            TrimResult(true, savedLocation)
        } catch (t: Throwable) {
            TrimResult(false, "", t.message ?: "Error al exportar clip")
        }
    }

    private data class DecodedPcm(
        val pcmData: ByteArray,
        val sampleRate: Int,
        val channels: Int
    )

    private fun decodeToPcm(context: Context, uri: Uri, startMs: Long, endMs: Long): DecodedPcm? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null

            extractor.selectTrack(audioTrackIndex)
            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            // Direct raw PCM pass-through (e.g., WAV files)
            if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                val out = ByteArrayOutputStream()
                val buf = java.nio.ByteBuffer.allocate(32_768)
                while (true) {
                    val sampleTime = extractor.sampleTime
                    if (sampleTime < 0 || sampleTime > endUs) break
                    val read = extractor.readSampleData(buf, 0)
                    if (read < 0) break
                    if (sampleTime >= startUs) {
                        val arr = ByteArray(read)
                        buf.position(0)
                        buf.get(arr)
                        out.write(arr)
                    }
                    extractor.advance()
                }
                return DecodedPcm(out.toByteArray(), sampleRate, channels)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val out = ByteArrayOutputStream()
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var outSampleRate = sampleRate
            var outChannels = channels

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val readSize = extractor.readSampleData(inBuf, 0)
                        val pts = extractor.sampleTime
                        if (readSize < 0 || pts > endUs + 250_000L) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, readSize, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 &&
                            bufferInfo.presentationTimeUs in startUs..endUs
                        ) {
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.position(bufferInfo.offset)
                            outBuf.get(chunk)
                            out.write(chunk)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            outSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            outChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                }
            }

            DecodedPcm(out.toByteArray(), outSampleRate, outChannels)
        } finally {
            try { codec?.stop(); codec?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
        }
    }

    private fun writeWavOutput(
        context: Context,
        fileName: String,
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/AURA Clips")
                put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    writeWavHeader(out, pcmBytes.size, sampleRate, channels)
                    out.write(pcmBytes)
                }
                return "Music/AURA Clips/$fileName"
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir, "AURA_Clips")
            .apply { mkdirs() }
        val file = File(fallbackDir, fileName)
        FileOutputStream(file).use { out ->
            writeWavHeader(out, pcmBytes.size, sampleRate, channels)
            out.write(pcmBytes)
        }
        return file.absolutePath
    }

    private fun writeWavHeader(out: OutputStream, dataLength: Int, sampleRate: Int, channels: Int) {
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val chunkSize = 36 + dataLength

        fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeStr("RIFF")
        writeIntLE(chunkSize)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLE(16)
        writeShortLE(1)
        writeShortLE(channels)
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(blockAlign)
        writeShortLE(bitsPerSample)
        writeStr("data")
        writeIntLE(dataLength)
    }
}
