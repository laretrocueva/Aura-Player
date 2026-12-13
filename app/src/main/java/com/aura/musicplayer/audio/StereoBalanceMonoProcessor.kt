package com.aura.musicplayer.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs

/**
 * Real-time PCM AudioProcessor for Media3 ExoPlayer providing:
 * - Precision Left/Right Stereo Balance (-1.0f = Full Left, 0.0f = Center, +1.0f = Full Right)
 * - True Mono Downmix (combines L+R cleanly for single-earbud listening)
 */
@OptIn(UnstableApi::class)
class StereoBalanceMonoProcessor : BaseAudioProcessor() {

    @Volatile
    var stereoBalance: Float = 0f

    @Volatile
    var monoDownmix: Boolean = false

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val bal = stereoBalance.coerceIn(-1f, 1f)
        val mono = monoDownmix

        // Fast pass-through when untouched
        if (!mono && abs(bal) < 0.01f) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val leftGain = if (bal > 0f) (1f - bal) else 1f
        val rightGain = if (bal < 0f) (1f + bal) else 1f

        val out = replaceOutputBuffer(remaining)
        var pos = inputBuffer.position()
        val limit = inputBuffer.limit()

        while (pos + 3 < limit) {
            val lSample = inputBuffer.getShort(pos).toInt()
            val rSample = inputBuffer.getShort(pos + 2).toInt()

            val outL: Int
            val outR: Int
            if (mono) {
                val mixed = ((lSample + rSample) * 0.5f)
                outL = (mixed * leftGain).toInt().coerceIn(-32768, 32767)
                outR = (mixed * rightGain).toInt().coerceIn(-32768, 32767)
            } else {
                outL = (lSample * leftGain).toInt().coerceIn(-32768, 32767)
                outR = (rSample * rightGain).toInt().coerceIn(-32768, 32767)
            }

            out.putShort(outL.toShort())
            out.putShort(outR.toShort())
            pos += 4
        }
        inputBuffer.position(limit)
        out.flip()
    }
}
