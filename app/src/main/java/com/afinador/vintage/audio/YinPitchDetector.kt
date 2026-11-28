package com.afinador.vintage.audio

import kotlin.math.sqrt

data class DetectedPitch(
    val frequencyHz: Double,
    val confidence: Float,
    val rms: Float
)

/**
 * Detector de frequência fundamental baseado no algoritmo YIN
 * (de Cheveigné & Kawahara, 2002), otimizado para instrumentos de corda.
 */
class YinPitchDetector(
    private val sampleRate: Int = 44100,
    private val threshold: Float = 0.15f,
    private val rmsThreshold: Float = 0.012f,
    private val minFrequencyHz: Double = 55.0,
    private val maxFrequencyHz: Double = 1200.0
) {
    fun detect(samples: FloatArray): DetectedPitch? {
        if (samples.size < 512) return null

        val rms = computeRms(samples)
        if (rms < rmsThreshold) return null

        val halfSize = samples.size / 2
        val minTau = (sampleRate / maxFrequencyHz).toInt().coerceAtLeast(2)
        val maxTau = (sampleRate / minFrequencyHz).toInt().coerceAtMost(halfSize - 2)
        if (minTau >= maxTau) return null

        val yinBuffer = FloatArray(maxTau + 1)

        // Passo 1: Função de diferença d(tau)
        for (tau in 1..maxTau) {
            var sum = 0f
            for (i in 0 until halfSize) {
                val delta = samples[i] - samples[i + tau]
                sum += delta * delta
            }
            yinBuffer[tau] = sum
        }

        // Passo 2: Normalização pela média cumulativa (CMNDF)
        yinBuffer[0] = 1f
        var runningSum = 0f
        for (tau in 1..maxTau) {
            runningSum += yinBuffer[tau]
            yinBuffer[tau] = if (runningSum > 0f) {
                yinBuffer[tau] * tau / runningSum
            } else {
                1f
            }
        }

        // Passo 3: Busca pelo primeiro mínimo local abaixo do threshold
        var tauEstimate = -1
        var tau = minTau
        while (tau <= maxTau) {
            if (yinBuffer[tau] < threshold) {
                while (tau + 1 <= maxTau && yinBuffer[tau + 1] < yinBuffer[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        if (tauEstimate == -1) return null

        // Passo 4: Interpolação parabólica para precisão sub-sample
        val refinedTau = parabolicInterpolation(yinBuffer, tauEstimate, maxTau)
        val frequency = sampleRate.toDouble() / refinedTau
        if (frequency < minFrequencyHz || frequency > maxFrequencyHz) return null

        val confidence = (1f - yinBuffer[tauEstimate]).coerceIn(0f, 1f)
        return DetectedPitch(
            frequencyHz = frequency,
            confidence = confidence,
            rms = rms
        )
    }

    private fun computeRms(samples: FloatArray): Float {
        var sumSq = 0.0
        for (s in samples) {
            sumSq += s * s
        }
        return sqrt(sumSq / samples.size).toFloat()
    }

    private fun parabolicInterpolation(buffer: FloatArray, tau: Int, maxTau: Int): Double {
        if (tau <= 1 || tau >= maxTau) return tau.toDouble()
        val s0 = buffer[tau - 1].toDouble()
        val s1 = buffer[tau].toDouble()
        val s2 = buffer[tau + 1].toDouble()
        val denominator = 2.0 * (2.0 * s1 - s2 - s0)
        if (denominator == 0.0) return tau.toDouble()
        val delta = (s2 - s0) / denominator
        return tau + delta.coerceIn(-1.0, 1.0)
    }
}
