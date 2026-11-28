package com.afinador.vintage.audio

import com.afinador.vintage.model.AudioEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Processador DSP em tempo real para filtros de voz e áudio sobre blocos PCM 16-bit mono.
 * Suporta: Voz de Robô, DJ Mixer (filtro ressonante + echo), Lo-Fi Vinil e Autotune básico.
 */
class AudioEffectProcessor(
    private val random: Random = Random(1337)
) {
    @Volatile
    private var activeEffect: AudioEffect = AudioEffect.NONE

    @Volatile
    private var pendingReset: Boolean = false

    private var lastSampleRate: Int = 44100

    // --- Estado: Voz de Robô (ring modulation + comb filter metálico) ---
    private var robotPhase: Double = 0.0
    private var robotCombBuffer = FloatArray(1024)
    private var robotCombIndex = 0

    // --- Estado: DJ FX (filtro passa-baixa ressonante com LFO + echo dub) ---
    private var djLfoPhase: Double = 0.0
    private var djBiquadX1 = 0f
    private var djBiquadX2 = 0f
    private var djBiquadY1 = 0f
    private var djBiquadY2 = 0f
    private var djEchoBuffer = FloatArray(24000)
    private var djEchoIndex = 0
    private var djEchoLpState = 0f

    // --- Estado: Lo-Fi Vinil (passa-banda + saturação + chiado + estalos) ---
    private var vinylHpPrevIn = 0f
    private var vinylHpPrevOut = 0f
    private var vinylLpState = 0f
    private var vinylHissState = 0f
    private var vinylCrackleEnv = 0f

    // --- Estado: Autotune Básico (YIN + pitch shifter granular overlap-add) ---
    private var yinDetector = YinPitchDetector(
        sampleRate = 44100,
        threshold = 0.20f,
        rmsThreshold = 0.015f,
        minFrequencyHz = 75.0,
        maxFrequencyHz = 900.0
    )
    private val analysisWindow = FloatArray(2048)
    private val pitchDelaySize = 4096
    private val pitchDelayMask = pitchDelaySize - 1
    private val pitchDelayBuffer = FloatArray(pitchDelaySize)
    private var pitchWritePos = 0
    private var grainPhase = 0.0
    private var currentPitchRatio = 1.0

    val currentEffect: AudioEffect
        get() = activeEffect

    fun setEffect(effect: AudioEffect) {
        if (activeEffect != effect) {
            activeEffect = effect
            pendingReset = true
        }
    }

    fun requestReset() {
        pendingReset = true
    }

    fun reset() {
        robotPhase = 0.0
        robotCombBuffer.fill(0f)
        robotCombIndex = 0

        djLfoPhase = 0.0
        djBiquadX1 = 0f
        djBiquadX2 = 0f
        djBiquadY1 = 0f
        djBiquadY2 = 0f
        djEchoBuffer.fill(0f)
        djEchoIndex = 0
        djEchoLpState = 0f

        vinylHpPrevIn = 0f
        vinylHpPrevOut = 0f
        vinylLpState = 0f
        vinylHissState = 0f
        vinylCrackleEnv = 0f

        analysisWindow.fill(0f)
        pitchDelayBuffer.fill(0f)
        pitchWritePos = 0
        grainPhase = 0.0
        currentPitchRatio = 1.0
    }

    /**
     * Processa o buffer PCM 16-bit in-place aplicando o efeito ativo.
     */
    fun process(buffer: ShortArray, sampleRate: Int) {
        if (pendingReset) {
            pendingReset = false
            reset()
        }
        val effect = activeEffect
        if (effect == AudioEffect.NONE || buffer.isEmpty()) return

        val sr = sampleRate.coerceAtLeast(8000)
        if (sr != lastSampleRate) {
            lastSampleRate = sr
            yinDetector = YinPitchDetector(
                sampleRate = sr,
                threshold = 0.20f,
                rmsThreshold = 0.015f,
                minFrequencyHz = 75.0,
                maxFrequencyHz = 900.0
            )
            val neededEcho = (sr * 0.28).toInt().coerceAtLeast(512)
            if (djEchoBuffer.size < neededEcho) {
                djEchoBuffer = FloatArray(neededEcho)
                djEchoIndex = 0
            }
            val neededComb = (sr * 0.02).toInt().coerceAtLeast(256)
            if (robotCombBuffer.size < neededComb) {
                robotCombBuffer = FloatArray(neededComb)
                robotCombIndex = 0
            }
        }

        when (effect) {
            AudioEffect.NONE -> Unit
            AudioEffect.ROBOT -> processRobot(buffer, sr)
            AudioEffect.DJ -> processDj(buffer, sr)
            AudioEffect.LOFI_VINYL -> processLofiVinyl(buffer, sr)
            AudioEffect.AUTOTUNE -> processAutotune(buffer, sr)
        }
    }

    private fun processRobot(buffer: ShortArray, sampleRate: Int) {
        val carrierFreqHz = 65.0
        val phaseInc = 2.0 * PI * carrierFreqHz / sampleRate
        val combDelay = (sampleRate * 0.0085).toInt().coerceIn(32, robotCombBuffer.size - 1)

        for (i in buffer.indices) {
            val x = buffer[i] / 32768f

            // Ring modulation para timbre robótico
            val mod = sin(robotPhase).toFloat()
            robotPhase += phaseInc
            if (robotPhase >= 2.0 * PI) robotPhase -= 2.0 * PI

            val ringMod = x * mod

            // Comb filter metálico curto
            val readIdx = (robotCombIndex - combDelay + robotCombBuffer.size) % robotCombBuffer.size
            val delayed = robotCombBuffer[readIdx]
            val combOut = ringMod + delayed * 0.56f
            robotCombBuffer[robotCombIndex] = combOut.coerceIn(-1.5f, 1.5f)
            robotCombIndex = (robotCombIndex + 1) % robotCombBuffer.size

            val mixed = combOut * 0.78f + x * 0.22f
            val clipped = tanh((mixed * 1.4f).toDouble()).toFloat()
            buffer[i] = floatToShort(clipped)
        }
    }

    private fun processDj(buffer: ShortArray, sampleRate: Int) {
        // LFO suave varrendo corte do filtro passa-baixa (estilo knob de mixer DJ)
        val lfoFreqHz = 0.35
        djLfoPhase = (djLfoPhase + 2.0 * PI * lfoFreqHz * buffer.size / sampleRate) % (2.0 * PI)
        val lfoNorm = (0.5 + 0.5 * sin(djLfoPhase)).toFloat() // 0..1
        // Varredura exponencial entre 600 Hz e 5200 Hz
        val cutoffHz = (600.0 * (5200.0 / 600.0).pow(lfoNorm.toDouble()))
            .coerceIn(200.0, sampleRate * 0.42)
        val q = 2.4

        val omega = 2.0 * PI * cutoffHz / sampleRate
        val cosW = cos(omega)
        val alpha = sin(omega) / (2.0 * q)
        val a0 = 1.0 + alpha
        val b0 = ((1.0 - cosW) / 2.0 / a0).toFloat()
        val b1 = ((1.0 - cosW) / a0).toFloat()
        val b2 = b0
        val a1 = ((-2.0 * cosW) / a0).toFloat()
        val a2 = ((1.0 - alpha) / a0).toFloat()

        val echoDelay = (sampleRate * 0.26).toInt().coerceIn(256, djEchoBuffer.size - 1)

        for (i in buffer.indices) {
            val x = buffer[i] / 32768f

            // Filtro biquad passa-baixa ressonante
            val filtered = b0 * x + b1 * djBiquadX1 + b2 * djBiquadX2 -
                a1 * djBiquadY1 - a2 * djBiquadY2
            djBiquadX2 = djBiquadX1
            djBiquadX1 = x
            djBiquadY2 = djBiquadY1
            djBiquadY1 = filtered.coerceIn(-2f, 2f)

            // Echo dub com leve amortecimento de agudos no feedback
            val readIdx = (djEchoIndex - echoDelay + djEchoBuffer.size) % djEchoBuffer.size
            val echoSample = djEchoBuffer[readIdx]
            djEchoLpState += 0.35f * (echoSample - djEchoLpState)
            djEchoBuffer[djEchoIndex] = (filtered + djEchoLpState * 0.40f).coerceIn(-1.5f, 1.5f)
            djEchoIndex = (djEchoIndex + 1) % djEchoBuffer.size

            val out = filtered * 0.78f + echoSample * 0.36f
            buffer[i] = floatToShort(tanh((out * 1.15f).toDouble()).toFloat())
        }
    }

    private fun processLofiVinyl(buffer: ShortArray, sampleRate: Int) {
        // Passa-alta ~160 Hz (remove subgraves) e passa-baixa ~2600 Hz (calor vintage)
        val hpRc = 1.0f / (2.0f * PI.toFloat() * 160f)
        val dt = 1.0f / sampleRate
        val hpAlpha = hpRc / (hpRc + dt)

        val lpRc = 1.0f / (2.0f * PI.toFloat() * 2600f)
        val lpAlpha = dt / (lpRc + dt)

        for (i in buffer.indices) {
            val x = buffer[i] / 32768f

            // High-pass 1-pole
            val hp = hpAlpha * (vinylHpPrevOut + x - vinylHpPrevIn)
            vinylHpPrevIn = x
            vinylHpPrevOut = hp

            // Low-pass 1-pole
            vinylLpState += lpAlpha * (hp - vinylLpState)

            // Saturação quente de fita/vinil
            val warm = tanh((vinylLpState * 1.5f).toDouble()).toFloat() * 0.92f

            // Chiado suave de superfície de vinil (ruído filtrado)
            val white = (random.nextFloat() * 2f - 1f)
            vinylHissState = vinylHissState * 0.82f + white * 0.18f
            val hiss = vinylHissState * 0.014f

            // Estalos ocasionais (crackle/pop de poeira no disco)
            if (random.nextFloat() < 0.00045f) {
                vinylCrackleEnv = (0.14f + random.nextFloat() * 0.22f) * if (random.nextBoolean()) 1f else -1f
            }
            val crackle = vinylCrackleEnv
            vinylCrackleEnv *= 0.62f

            buffer[i] = floatToShort(warm + hiss + crackle)
        }
    }

    private fun processAutotune(buffer: ShortArray, sampleRate: Int) {
        val chunkLen = buffer.size
        // Atualiza janela deslizante de análise YIN (2048 amostras)
        if (chunkLen >= analysisWindow.size) {
            val offset = chunkLen - analysisWindow.size
            for (i in analysisWindow.indices) {
                analysisWindow[i] = buffer[offset + i] / 32768f
            }
        } else {
            val keep = analysisWindow.size - chunkLen
            System.arraycopy(analysisWindow, chunkLen, analysisWindow, 0, keep)
            for (i in 0 until chunkLen) {
                analysisWindow[keep + i] = buffer[i] / 32768f
            }
        }

        val detected = yinDetector.detect(analysisWindow)
        val targetRatio = if (detected != null && detected.confidence >= 0.55f) {
            val targetHz = nearestChromaticFrequencyHz(detected.frequencyHz)
            (targetHz / detected.frequencyHz).coerceIn(0.75, 1.35)
        } else {
            1.0
        }

        // Convergência rápida para efeito autotune característico sem cliques
        currentPitchRatio = currentPitchRatio * 0.45 + targetRatio * 0.55

        // Pitch shifter granular com duas janelas de Hann em quadratura (soma constante = 1.0)
        val windowSamples = (sampleRate * 0.024).toInt().coerceIn(256, 1536)
        val phaseDelta = (1.0 - currentPitchRatio) / windowSamples

        for (i in buffer.indices) {
            val x = buffer[i] / 32768f
            pitchDelayBuffer[pitchWritePos] = x

            val p1 = grainPhase
            val p2 = (grainPhase + 0.5).let { if (it >= 1.0) it - 1.0 else it }

            val w1 = (0.5 * (1.0 - cos(2.0 * PI * p1))).toFloat()
            val w2 = (0.5 * (1.0 - cos(2.0 * PI * p2))).toFloat()

            val s1 = readDelayLinear(p1 * windowSamples)
            val s2 = readDelayLinear(p2 * windowSamples)

            val shifted = s1 * w1 + s2 * w2
            val out = shifted * 0.88f + x * 0.12f
            buffer[i] = floatToShort(out)

            pitchWritePos = (pitchWritePos + 1) and pitchDelayMask
            grainPhase += phaseDelta
            if (grainPhase >= 1.0) grainPhase -= 1.0
            else if (grainPhase < 0.0) grainPhase += 1.0
        }
    }

    private fun readDelayLinear(delaySamples: Double): Float {
        val pos = pitchWritePos - delaySamples
        val idx0 = kotlin.math.floor(pos).toInt()
        val frac = (pos - idx0).toFloat()
        val i0 = idx0 and pitchDelayMask
        val i1 = (idx0 + 1) and pitchDelayMask
        val v0 = pitchDelayBuffer[i0]
        val v1 = pitchDelayBuffer[i1]
        return v0 + (v1 - v0) * frac
    }

    private fun floatToShort(sample: Float): Short {
        return (sample.coerceIn(-1f, 1f) * 32767f).roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            .toShort()
    }

    companion object {
        /**
         * Calcula a frequência da nota cromática (A4 = 440 Hz) mais próxima de [frequencyHz].
         */
        fun nearestChromaticFrequencyHz(frequencyHz: Double, a4Hz: Double = 440.0): Double {
            if (frequencyHz <= 0.0) return a4Hz
            val exactMidi = 69.0 + 12.0 * (ln(frequencyHz / a4Hz) / ln(2.0))
            val nearestMidi = exactMidi.roundToInt()
            return a4Hz * 2.0.pow((nearestMidi - 69) / 12.0)
        }
    }
}
