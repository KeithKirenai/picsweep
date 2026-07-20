package com.example.galleryswiper.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object SoundSynthesizer {
    private const val SAMPLE_RATE = 22050

    private fun playBufferStatic(buffer: ShortArray) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(Math.max(minBuf, buffer.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                
                track.write(buffer, 0, buffer.size)
                track.play()
                val playDurationMs = (buffer.size * 1000L / SAMPLE_RATE) + 100
                kotlinx.coroutines.delay(playDurationMs)
                track.stop()
                track.release()
            } catch (e: Exception) {}
        }
    }

    // 1. Select: short high-pitched rising pop/click
    fun playSelect() {
        val durationMs = 60
        val totalSamples = SAMPLE_RATE * durationMs / 1000
        val buffer = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val freq = 700f + t * 600f
            val angle = 2.0 * Math.PI * freq * i / SAMPLE_RATE
            val sine = Math.sin(angle).toFloat()
            val envelope = Math.exp(-6.0 * t).toFloat()
            val sample = sine * envelope * 0.15f
            buffer[i] = (sample * 32767).toInt().toShort()
        }
        playBufferStatic(buffer)
    }

    // 2. Unselect: short low-pitched falling pop/click
    fun playUnselect() {
        val durationMs = 70
        val totalSamples = SAMPLE_RATE * durationMs / 1000
        val buffer = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val freq = 900f - t * 500f
            val angle = 2.0 * Math.PI * freq * i / SAMPLE_RATE
            val sine = Math.sin(angle).toFloat()
            val envelope = Math.exp(-6.0 * t).toFloat()
            val sample = sine * envelope * 0.15f
            buffer[i] = (sample * 32767).toInt().toShort()
        }
        playBufferStatic(buffer)
    }

    // 3. Confirm (Keep): Resolution tone – tonic C
    fun playConfirm() {
        val durationMs = 160
        val totalSamples = SAMPLE_RATE * durationMs / 1000
        val buffer = ShortArray(totalSamples)
        val freq = 523.25f // C5
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val env = Math.exp(-4.0 * t).toFloat()
            val sample = Math.sin(2.0 * Math.PI * freq * i / SAMPLE_RATE).toFloat()
            buffer[i] = (sample * env * 0.12f * 32767).toInt().toShort()
        }
        playBufferStatic(buffer)
    }

    // 4. Deny (Delete): Friction swoosh / noise decay
    fun playDeny() {
        val durationMs = 140
        val totalSamples = SAMPLE_RATE * durationMs / 1000
        val buffer = ShortArray(totalSamples)
        val freq = 493.88f // B4 (leading tone)
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / totalSamples
            val env = Math.exp(-6.0 * t).toFloat()
            val sample = Math.sin(2.0 * Math.PI * freq * i / SAMPLE_RATE).toFloat()
            buffer[i] = (sample * env * 0.14f * 32767).toInt().toShort()
        }
        playBufferStatic(buffer)
    }
}
