package com.aura.musicplayer.data

import android.content.Context
import android.net.Uri
import com.aura.musicplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Generates lush, genuinely musical stereo 16-bit 44.1kHz WAV demo tracks on first launch
 * so the user can immediately test Aurora OLED colors, Waveform scrubbing, EQ, Bass Boost,
 * 3D Virtualizer, Speed/Pitch, Synced Lyrics, and Crossfade without needing local MP3s first.
 */
object DemoTrackGenerator {

    private const val SAMPLE_RATE = 44100
    private const val DEMO_VERSION = 2

    private data class DemoSpec(
        val id: String,
        val fileName: String,
        val title: String,
        val artist: String,
        val album: String,
        val durationSec: Int,
        val paletteSeed: Int,
        val style: Int,
        val lyrics: String
    )

    private val specs = listOf(
        DemoSpec(
            id = "demo_neon_horizon",
            fileName = "aura_demo_v${DEMO_VERSION}_neon_horizon.wav",
            title = "Neon Horizon",
            artist = "Aurora Synth Collective",
            album = "OLED Dreams",
            durationSec = 32,
            paletteSeed = 0,
            style = 0,
            lyrics = """
                [00:00.50]Luces de neón cruzan el cristal
                [00:04.20]Frecuencias vivas en negro total
                [00:08.00]Siente el pulso del horizonte azul
                [00:12.00]Cada acorde respira con tu luz
                [00:16.00]Flotando suave sobre la ciudad
                [00:20.00]Graves profundos, pura claridad
                [00:24.00]Sube el ecualizador y déjate llevar
                [00:28.00]AURA suena más allá del mar
            """.trimIndent()
        ),
        DemoSpec(
            id = "demo_midnight_velvet",
            fileName = "aura_demo_v${DEMO_VERSION}_midnight_velvet.wav",
            title = "Midnight Velvet",
            artist = "Kaito & Glass Echoes",
            album = "Nocturne Sessions",
            durationSec = 32,
            paletteSeed = 1,
            style = 1,
            lyrics = """
                [00:00.80]Medianoche cálida en la habitación
                [00:04.50]Acordes suaves marcan la estación
                [00:08.50]Lluvia en el vidrio, ritmo lento y fiel
                [00:12.50]Terciopelo eléctrico sobre la piel
                [00:16.50]Prueba bajar la velocidad a 0.85x
                [00:20.50]Vibra slowed & reverb en tu auricular
                [00:24.50]Entre sombras cálidas vuelve a brillar
                [00:28.50]El eco infinito de este lugar
            """.trimIndent()
        ),
        DemoSpec(
            id = "demo_solaris_drift",
            fileName = "aura_demo_v${DEMO_VERSION}_solaris_drift.wav",
            title = "Solaris Drift",
            artist = "Vespera",
            album = "Atmospheres Vol. I",
            durationSec = 32,
            paletteSeed = 2,
            style = 2,
            lyrics = """
                [00:00.50]Órbita serena en el silencio estelar
                [00:05.00]Brisa esmeralda que empieza a girar
                [00:10.00]Activa el Virtualizer 3D para sentir el espacio
                [00:15.00]Ondas binaurales fluyen despacio
                [00:20.00]Cruza el crossfade hacia otra dimensión
                [00:25.00]Luz líquida envuelve cada vibración
                [00:29.00]Solaris despierta en tu interior
            """.trimIndent()
        ),
        DemoSpec(
            id = "demo_prism_pulse",
            fileName = "aura_demo_v${DEMO_VERSION}_prism_pulse.wav",
            title = "Prism Pulse (Hi-Fi Test)",
            artist = "Nova Audio Lab",
            album = "Reference Mastering",
            durationSec = 32,
            paletteSeed = 3,
            style = 3,
            lyrics = """
                [00:00.40]Pista de referencia Hi-Fi — Rango completo
                [00:04.00]Subgraves definidos en 60 Hz
                [00:08.00]Medios nítidos y arpegios en estéreo
                [00:12.00]Agudos cristalinos hasta 14 kHz
                [00:16.00]Ajusta el Ecualizador Pro en tiempo real
                [00:20.00]Prueba Bass Boost y Loudness Enhancer
                [00:24.00]Marca un bucle A-B en tu compás favorito
                [00:28.00]Alta fidelidad directa en tu bolsillo
            """.trimIndent()
        )
    )

    suspend fun ensureDemoTracks(context: Context): List<Track> = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "aura_demos").apply { mkdirs() }
        specs.map { spec ->
            val file = File(dir, spec.fileName)
            if (!file.exists() || file.length() < 44_100L) {
                synthesizeMusicalWav(file, spec.durationSec, spec.style)
            }
            Track(
                id = spec.id,
                uri = Uri.fromFile(file).toString(),
                title = spec.title,
                artist = spec.artist,
                album = spec.album,
                durationMs = spec.durationSec * 1000L,
                folderName = "Pistas Demo AURA",
                folderPath = dir.absolutePath,
                formatBadge = "WAV",
                bitrateKbps = 1411,
                sampleRateHz = SAMPLE_RATE,
                albumArtUri = null,
                isDemo = true,
                dateAddedSec = 1_760_000_000L + spec.style * 100L,
                embeddedLyrics = spec.lyrics,
                demoPaletteSeed = spec.paletteSeed
            )
        }
    }

    private fun synthesizeMusicalWav(file: File, durationSec: Int, style: Int) {
        val totalSamples = SAMPLE_RATE * durationSec
        val dataByteCount = totalSamples * 4 // stereo 16-bit
        val tmpFile = File(file.parentFile, "${file.name}.tmp")

        // Chord progressions (Hz)
        val progressions: Array<Array<DoubleArray>> = arrayOf(
            // Style 0: Synthwave Dm9 -> BbMaj7 -> Fmaj7 -> C6
            arrayOf(
                doubleArrayOf(146.83, 220.00, 261.63, 329.63, 349.23),
                doubleArrayOf(116.54, 174.61, 220.00, 293.66, 349.23),
                doubleArrayOf(174.61, 220.00, 261.63, 329.63, 440.00),
                doubleArrayOf(130.81, 196.00, 261.63, 329.63, 392.00)
            ),
            // Style 1: Lo-Fi Chillhop Em9 -> Cmaj7 -> Am9 -> B7
            arrayOf(
                doubleArrayOf(164.81, 246.94, 293.66, 369.99, 392.00),
                doubleArrayOf(130.81, 196.00, 246.94, 329.63, 392.00),
                doubleArrayOf(110.00, 164.81, 246.94, 261.63, 329.63),
                doubleArrayOf(123.47, 185.00, 220.00, 311.13, 369.99)
            ),
            // Style 2: Atmospheric Solaris F#m7 -> Dmaj7 -> Aadd9 -> E6
            arrayOf(
                doubleArrayOf(185.00, 220.00, 277.18, 329.63, 440.00),
                doubleArrayOf(146.83, 220.00, 277.18, 369.99, 440.00),
                doubleArrayOf(110.00, 164.81, 246.94, 277.18, 329.63),
                doubleArrayOf(164.81, 207.65, 246.94, 329.63, 415.30)
            ),
            // Style 3: Hi-Fi Groove Cm9 -> AbMaj7 -> Fm9 -> G7sus4
            arrayOf(
                doubleArrayOf(130.81, 196.00, 233.08, 293.66, 311.13),
                doubleArrayOf(103.83, 155.56, 196.00, 261.63, 311.13),
                doubleArrayOf(174.61, 207.65, 261.63, 311.13, 392.00),
                doubleArrayOf(196.00, 261.63, 293.66, 349.23, 392.00)
            )
        )

        val chords = progressions[style % progressions.size]
        val bpm = when (style) {
            0 -> 108.0
            1 -> 84.0
            2 -> 92.0
            else -> 120.0
        }
        val beatSec = 60.0 / bpm
        val barSec = beatSec * 4.0

        BufferedOutputStream(FileOutputStream(tmpFile), 65536).use { out ->
            writeWavHeader(out, dataByteCount, SAMPLE_RATE, 2, 16)
            val buffer = ByteArray(4096)
            var bufIdx = 0

            val twoPi = 2.0 * PI
            val invSr = 1.0 / SAMPLE_RATE

            for (i in 0 until totalSamples) {
                val t = i * invSr
                val barIndex = (t / barSec).toInt()
                val chord = chords[barIndex % chords.size]
                val beatPos = (t % beatSec) / beatSec
                val sixteenthPos = (t % (beatSec / 4.0)) / (beatSec / 4.0)
                val step16 = ((t / (beatSec / 4.0)).toInt()) % 16

                // Smooth fade in/out envelope for the whole track
                val masterEnv = when {
                    t < 0.8 -> t / 0.8
                    t > durationSec - 1.5 -> ((durationSec - t) / 1.5).coerceAtLeast(0.0)
                    else -> 1.0
                }

                // 1) Warm Stereo Lush Pad (detuned sine + soft triangle overtones)
                var padL = 0.0
                var padR = 0.0
                val lfo = 0.82 + 0.18 * sin(twoPi * 0.25 * t)
                for (n in chord.indices) {
                    val f = chord[n]
                    val detune = 1.0 + (n - 2) * 0.0018
                    val phaseL = twoPi * f * detune * t
                    val phaseR = twoPi * f * (2.0 - detune) * t + 0.35
                    padL += sin(phaseL) * 0.14 + sin(phaseL * 2.0) * 0.035
                    padR += sin(phaseR) * 0.14 + sin(phaseR * 2.0) * 0.035
                }
                padL *= lfo
                padR *= lfo

                // 2) Deep Sub Bass (octave below chord root, rhythmic pumping)
                val bassFreq = chord[0] * 0.5
                val sidechain = if (style == 0 || style == 3) {
                    (0.35 + 0.65 * (1.0 - exp(-beatPos * 6.5)))
                } else {
                    0.85
                }
                val bass = (sin(twoPi * bassFreq * t) * 0.32 + sin(twoPi * bassFreq * 2.0 * t) * 0.10) * sidechain

                // 3) Melodic Pluck / Arpeggio with stereo ping-pong pan
                val arpNote = chord[(step16 + barIndex) % chord.size] * if (step16 % 4 == 3) 2.0 else 1.0
                val arpEnv = exp(-sixteenthPos * if (style == 1) 4.5 else 6.5)
                val arpTone = (sin(twoPi * arpNote * t) + 0.28 * sin(twoPi * arpNote * 2.0 * t)) * arpEnv * 0.22
                val pan = 0.5 + 0.42 * sin(twoPi * 0.35 * t + step16 * 0.5)
                val arpL = arpTone * (1.0 - pan * 0.65)
                val arpR = arpTone * (0.35 + pan * 0.65)

                // 4) Soft Punchy Kick on beats 0 & 2 (or 4-on-the-floor for style 3)
                val beatInBar = ((t / beatSec).toInt()) % 4
                val hasKick = when (style) {
                    3 -> true
                    0 -> beatInBar == 0 || beatInBar == 2
                    1 -> beatInBar == 0 || (beatInBar == 2 && step16 % 2 == 0)
                    else -> beatInBar == 0
                }
                val kick = if (hasKick && beatPos < 0.32) {
                    val kFreq = 46.0 + 115.0 * exp(-beatPos * 28.0)
                    sin(twoPi * kFreq * (beatPos * beatSec)) * exp(-beatPos * 12.0) * 0.42
                } else 0.0

                // 5) Crisp High Sparkle / Hi-hat shimmer (deterministic harmonic noise)
                val hatEnv = if (step16 % 2 == 1) exp(-sixteenthPos * 22.0) else exp(-sixteenthPos * 35.0) * 0.35
                val sparkle = (sin(twoPi * 6200.0 * t) * sin(twoPi * 3917.0 * t) +
                    sin(twoPi * 9431.0 * t) * 0.5) * hatEnv * (if (style == 2) 0.04 else 0.085)

                val mixL = tanh((padL + bass + arpL + kick + sparkle * 0.9) * 1.05) * masterEnv * 0.88
                val mixR = tanh((padR + bass + arpR + kick + sparkle * 1.1) * 1.05) * masterEnv * 0.88

                val sampleL = (mixL * 32767.0).toInt().coerceIn(-32768, 32767)
                val sampleR = (mixR * 32767.0).toInt().coerceIn(-32768, 32767)

                buffer[bufIdx++] = (sampleL and 0xFF).toByte()
                buffer[bufIdx++] = ((sampleL shr 8) and 0xFF).toByte()
                buffer[bufIdx++] = (sampleR and 0xFF).toByte()
                buffer[bufIdx++] = ((sampleR shr 8) and 0xFF).toByte()

                if (bufIdx >= buffer.size) {
                    out.write(buffer, 0, bufIdx)
                    bufIdx = 0
                }
            }
            if (bufIdx > 0) {
                out.write(buffer, 0, bufIdx)
            }
        }

        if (file.exists()) file.delete()
        tmpFile.renameTo(file)
    }

    private fun writeWavHeader(
        out: BufferedOutputStream,
        dataLength: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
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
        writeShortLE(1) // PCM
        writeShortLE(channels)
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(blockAlign)
        writeShortLE(bitsPerSample)
        writeStr("data")
        writeIntLE(dataLength)
    }
}
