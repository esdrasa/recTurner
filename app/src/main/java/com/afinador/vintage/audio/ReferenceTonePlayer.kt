package com.afinador.vintage.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Gera um tom de referência acústico quente (estilo corda de violão/diapasão)
 * para auxiliar a afinação de ouvido.
 */
class ReferenceTonePlayer {
    private val sampleRate = 44100
    private var playJob: Job? = null

    fun playNote(scope: CoroutineScope, frequencyHz: Double, durationSeconds: Double = 2.0) {
        stop()
        playJob = scope.launch(Dispatchers.Default) {
            val totalSamples = (sampleRate * durationSeconds).toInt()
            val pcm = ShortArray(totalSamples)

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                // Envelope suave: ataque rápido + decaimento natural de corda
                val attack = (t / 0.015).coerceIn(0.0, 1.0)
                val decay = exp(-2.2 * t)
                val release = if (t > durationSeconds - 0.15) {
                    ((durationSeconds - t) / 0.15).coerceIn(0.0, 1.0)
                } else {
                    1.0
                }
                val env = attack * decay * release

                // Síntese aditiva com harmônicos quentes de corda dedilhada
                val w = 2.0 * PI * frequencyHz * t
                val wave = 0.62 * sin(w) +
                    0.24 * sin(2.0 * w) * exp(-1.0 * t) +
                    0.10 * sin(3.0 * w) * exp(-2.0 * t) +
                    0.04 * sin(4.0 * w) * exp(-3.5 * t)

                val sample = (wave * env * 0.75 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                pcm[i] = sample.toShort()
            }

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pcm.size * 2)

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
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                val endTime = System.currentTimeMillis() + (durationSeconds * 1000).toLong()
                while (isActive && System.currentTimeMillis() < endTime) {
                    Thread.sleep(50)
                }
            } finally {
                try {
                    track.stop()
                } catch (_: IllegalStateException) {
                }
                track.release()
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
    }
}
