package com.aura.desktop.data

import com.aura.desktop.model.DesktopTrack
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

object DesktopDemoGenerator {
    private const val SR = 44100
    private const val VER = 2

    private data class Spec(
        val id: String,
        val file: String,
        val title: String,
        val artist: String,
        val album: String,
        val durationSec: Int,
        val style: Int,
        val lyrics: String
    )

    private val specs = listOf(
        Spec(
            id = "demo_neon_horizon",
            file = "aura_desk_v${VER}_neon_horizon.wav",
            title = "Neon Horizon (Studio Mix)",
            artist = "Aurora Synth Collective",
            album = "OLED Sessions",
            durationSec = 32,
            style = 0,
            lyrics = """
                [00:00.50]Luces de neón en el chasis Aura
                [00:04.20]Diez bandas de EQ vibrando en tiempo real
                [00:08.00]Siente el pulso del espectro LED verde
                [00:12.00]Cambia de skin o abre Plasma Vortex ahora
                [00:16.00]Pulsa J para saltar a cualquier pista
                [00:20.00]Graves profundos, pura claridad Hi-Fi
                [00:24.00]Prueba el efecto Slowed + Reverb en vivo
                [00:28.00]AURA Desktop — El espíritu clásico renace
            """.trimIndent()
        ),
        Spec(
            id = "demo_midnight_velvet",
            file = "aura_desk_v${VER}_midnight_velvet.wav",
            title = "Midnight Velvet",
            artist = "Kaito & Glass Echoes",
            album = "Nocturne Tape",
            durationSec = 32,
            style = 1,
            lyrics = """
                [00:00.80]Medianoche cálida frente al monitor
                [00:04.50]Acordes suaves marcan el compás
                [00:08.50]Lluvia en el vidrio, ritmo lento y fiel
                [00:12.50]Terciopelo eléctrico en estéreo real
                [00:16.50]Activa Tape-Stop al pausar para efecto vinilo
                [00:20.50]Arrastra tus MP3, FLAC u OGG a esta ventana
                [00:24.50]Entre sombras cálidas vuelve a brillar
                [00:28.50]El eco infinito de este lugar
            """.trimIndent()
        ),
        Spec(
            id = "demo_solaris_drift",
            file = "aura_desk_v${VER}_solaris_drift.wav",
            title = "Solaris Drift",
            artist = "Vespera",
            album = "Atmospheres Vol. I",
            durationSec = 32,
            style = 2,
            lyrics = """
                [00:00.50]Órbita serena en el silencio estelar
                [00:05.00]Sube el 3D Widener y Reverb de Concierto
                [00:10.00]Ondas binaurales fluyen despacio
                [00:15.00]Cruza el crossfade hacia otra dimensión
                [00:20.00]Luz líquida envuelve cada vibración
                [00:25.00]Solaris despierta en tu escritorio
            """.trimIndent()
        ),
        Spec(
            id = "demo_prism_pulse",
            file = "aura_desk_v${VER}_prism_pulse.wav",
            title = "Prism Pulse (Hi-Fi Studio Test)",
            artist = "Nova Audio Lab",
            album = "Reference Mastering",
            durationSec = 32,
            style = 3,
            lyrics = """
                [00:00.40]Pista de referencia Hi-Fi — Rango completo
                [00:04.00]Subgraves definidos en 31 Hz y 62 Hz
                [00:08.00]Medios nítidos y arpegios en estéreo
                [00:12.00]Agudos cristalinos hasta 16 kHz
                [00:16.00]Ajusta el Ecualizador de 10 bandas en vivo
                [00:20.00]Marca un bucle A-B y recórtalo en WAV
                [00:24.00]Alta fidelidad directa en Windows, Mac y Linux
            """.trimIndent()
        )
    )

    fun ensureDemoTracks(baseDir: File): List<DesktopTrack> {
        val dir = File(baseDir, "demos").apply { mkdirs() }
        return specs.map { spec ->
            val f = File(dir, spec.file)
            if (!f.exists() || f.length() < 44100L) {
                synthesize(f, spec.durationSec, spec.style)
            }
            DesktopTrack(
                id = spec.id,
                pathOrUrl = f.absolutePath,
                title = spec.title,
                artist = spec.artist,
                album = spec.album,
                genre = "Demo Hi-Fi",
                durationMs = spec.durationSec * 1000L,
                formatBadge = "WAV",
                bitrateKbps = 1411,
                sampleRateHz = SR,
                folderName = "Pistas Studio Demo",
                isDemo = true,
                lyricsRaw = spec.lyrics,
                paletteSeed = spec.style
            )
        }
    }

    private fun synthesize(file: File, durationSec: Int, style: Int) {
        val totalSamples = SR * durationSec
        val dataBytes = totalSamples * 4
        val tmp = File(file.parentFile, "${file.name}.tmp")

        val progressions: Array<Array<DoubleArray>> = arrayOf(
            arrayOf(
                doubleArrayOf(146.83, 220.00, 261.63, 329.63, 349.23),
                doubleArrayOf(116.54, 174.61, 220.00, 293.66, 349.23),
                doubleArrayOf(174.61, 220.00, 261.63, 329.63, 440.00),
                doubleArrayOf(130.81, 196.00, 261.63, 329.63, 392.00)
            ),
            arrayOf(
                doubleArrayOf(164.81, 246.94, 293.66, 369.99, 392.00),
                doubleArrayOf(130.81, 196.00, 246.94, 329.63, 392.00),
                doubleArrayOf(110.00, 164.81, 246.94, 261.63, 329.63),
                doubleArrayOf(123.47, 185.00, 220.00, 311.13, 369.99)
            ),
            arrayOf(
                doubleArrayOf(185.00, 220.00, 277.18, 329.63, 440.00),
                doubleArrayOf(146.83, 220.00, 277.18, 369.99, 440.00),
                doubleArrayOf(110.00, 164.81, 246.94, 277.18, 329.63),
                doubleArrayOf(164.81, 207.65, 246.94, 329.63, 415.30)
            ),
            arrayOf(
                doubleArrayOf(130.81, 196.00, 233.08, 293.66, 311.13),
                doubleArrayOf(103.83, 155.56, 196.00, 261.63, 311.13),
                doubleArrayOf(174.61, 207.65, 261.63, 311.13, 392.00),
                doubleArrayOf(196.00, 261.63, 293.66, 349.23, 392.00)
            )
        )

        val chords = progressions[style % progressions.size]
        val bpm = when (style) { 0 -> 108.0; 1 -> 84.0; 2 -> 92.0; else -> 120.0 }
        val beatSec = 60.0 / bpm
        val barSec = beatSec * 4.0
        val twoPi = 2.0 * PI
        val invSr = 1.0 / SR

        BufferedOutputStream(FileOutputStream(tmp), 65536).use { out ->
            writeWavHeader(out, dataBytes, SR, 2, 16)
            val buf = ByteArray(4096)
            var idx = 0
            for (i in 0 until totalSamples) {
                val t = i * invSr
                val barIndex = (t / barSec).toInt()
                val chord = chords[barIndex % chords.size]
                val beatPos = (t % beatSec) / beatSec
                val s16Pos = (t % (beatSec / 4.0)) / (beatSec / 4.0)
                val step16 = ((t / (beatSec / 4.0)).toInt()) % 16

                val env = when {
                    t < 0.7 -> t / 0.7
                    t > durationSec - 1.4 -> ((durationSec - t) / 1.4).coerceAtLeast(0.0)
                    else -> 1.0
                }

                var padL = 0.0; var padR = 0.0
                val lfo = 0.82 + 0.18 * sin(twoPi * 0.25 * t)
                for (n in chord.indices) {
                    val f = chord[n]
                    val det = 1.0 + (n - 2) * 0.0018
                    padL += sin(twoPi * f * det * t) * 0.14 + sin(twoPi * f * det * 2.0 * t) * 0.035
                    padR += sin(twoPi * f * (2.0 - det) * t + 0.35) * 0.14 + sin(twoPi * f * (2.0 - det) * 2.0 * t) * 0.035
                }
                padL *= lfo; padR *= lfo

                val bassFreq = chord[0] * 0.5
                val sc = if (style == 0 || style == 3) 0.35 + 0.65 * (1.0 - exp(-beatPos * 6.5)) else 0.85
                val bass = (sin(twoPi * bassFreq * t) * 0.32 + sin(twoPi * bassFreq * 2.0 * t) * 0.10) * sc

                val arpNote = chord[(step16 + barIndex) % chord.size] * if (step16 % 4 == 3) 2.0 else 1.0
                val arpEnv = exp(-s16Pos * if (style == 1) 4.5 else 6.5)
                val arp = (sin(twoPi * arpNote * t) + 0.28 * sin(twoPi * arpNote * 2.0 * t)) * arpEnv * 0.22
                val pan = 0.5 + 0.42 * sin(twoPi * 0.35 * t + step16 * 0.5)
                val arpL = arp * (1.0 - pan * 0.65)
                val arpR = arp * (0.35 + pan * 0.65)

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

                val hatEnv = if (step16 % 2 == 1) exp(-s16Pos * 22.0) else exp(-s16Pos * 35.0) * 0.35
                val sparkle = (sin(twoPi * 6200.0 * t) * sin(twoPi * 3917.0 * t) +
                    sin(twoPi * 9431.0 * t) * 0.5) * hatEnv * (if (style == 2) 0.04 else 0.085)

                val mL = tanh((padL + bass + arpL + kick + sparkle * 0.9) * 1.05) * env * 0.88
                val mR = tanh((padR + bass + arpR + kick + sparkle * 1.1) * 1.05) * env * 0.88

                val sL = (mL * 32767.0).toInt().coerceIn(-32768, 32767)
                val sR = (mR * 32767.0).toInt().coerceIn(-32768, 32767)
                buf[idx++] = (sL and 0xFF).toByte()
                buf[idx++] = ((sL shr 8) and 0xFF).toByte()
                buf[idx++] = (sR and 0xFF).toByte()
                buf[idx++] = ((sR shr 8) and 0xFF).toByte()
                if (idx >= buf.size) {
                    out.write(buf, 0, idx)
                    idx = 0
                }
            }
            if (idx > 0) out.write(buf, 0, idx)
        }
        if (file.exists()) file.delete()
        tmp.renameTo(file)
    }

    fun writeWavHeader(out: java.io.OutputStream, dataLength: Int, sr: Int, ch: Int, bits: Int) {
        val byteRate = sr * ch * bits / 8
        val align = ch * bits / 8
        fun wStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun wInt(v: Int) {
            out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
        }
        fun wShort(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
        wStr("RIFF"); wInt(36 + dataLength); wStr("WAVE")
        wStr("fmt "); wInt(16); wShort(1); wShort(ch); wInt(sr); wInt(byteRate); wShort(align); wShort(bits)
        wStr("data"); wInt(dataLength)
    }
}
