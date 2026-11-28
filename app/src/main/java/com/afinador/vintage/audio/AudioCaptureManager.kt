package com.afinador.vintage.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.math.abs

data class RawAudioSample(
    val pitch: DetectedPitch?,
    val signalLevel: Float
)

/**
 * Captura áudio do microfone via AudioRecord e emite leituras de pitch suavizadas.
 */
class AudioCaptureManager(
    private val sampleRate: Int = 44100,
    private val windowSize: Int = 4096,
    private val hopSize: Int = 1024
) {
    private val detector = YinPitchDetector(sampleRate = sampleRate)

    @SuppressLint("MissingPermission")
    fun pitchFlow(): Flow<RawAudioSample> = flow {
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(windowSize * 2)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@flow
        }

        val shortReadBuf = ShortArray(hopSize)
        val ringFloatBuf = FloatArray(windowSize)
        val medianHistory = ArrayDeque<Double>(3)
        var smoothedFreq = 0.0
        var silentFrames = 0

        try {
            recorder.startRecording()
            while (currentCoroutineContext().isActive) {
                val readCount = recorder.read(shortReadBuf, 0, hopSize)
                if (readCount <= 0) continue

                // Desloca o buffer deslizante e insere as novas amostras normalizadas [-1, 1]
                System.arraycopy(ringFloatBuf, readCount, ringFloatBuf, 0, windowSize - readCount)
                var peak = 0f
                val offset = windowSize - readCount
                for (i in 0 until readCount) {
                    val sample = shortReadBuf[i] / 32768f
                    ringFloatBuf[offset + i] = sample
                    val a = abs(sample)
                    if (a > peak) peak = a
                }

                val detected = detector.detect(ringFloatBuf)
                if (detected != null && detected.confidence >= 0.72f) {
                    silentFrames = 0
                    if (medianHistory.size == 3) medianHistory.removeFirst()
                    medianHistory.addLast(detected.frequencyHz)

                    val medianFreq = medianHistory.sorted()[medianHistory.size / 2]
                    smoothedFreq = if (smoothedFreq == 0.0 || abs(medianFreq - smoothedFreq) / smoothedFreq > 0.06) {
                        // Salto grande (mudou de corda): responde imediatamente
                        medianFreq
                    } else {
                        // Suavização exponencial para agulha analógica fluida
                        smoothedFreq * 0.65 + medianFreq * 0.35
                    }

                    emit(
                        RawAudioSample(
                            pitch = detected.copy(frequencyHz = smoothedFreq),
                            signalLevel = (peak * 2.5f).coerceIn(0f, 1f)
                        )
                    )
                } else {
                    silentFrames++
                    if (silentFrames > 14) {
                        medianHistory.clear()
                        smoothedFreq = 0.0
                        emit(RawAudioSample(pitch = null, signalLevel = (peak * 2.5f).coerceIn(0f, 1f)))
                    }
                }
            }
        } finally {
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            } catch (_: IllegalStateException) {
            }
            recorder.release()
        }
    }.flowOn(Dispatchers.Default)
}
