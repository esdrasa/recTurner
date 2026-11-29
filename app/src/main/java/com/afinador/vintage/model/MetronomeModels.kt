package com.afinador.vintage.model

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class TimeSignature(val beatsPerBar: Int, val label: String) {
    FREE(1, "1/4"),
    TWO_FOUR(2, "2/4"),
    THREE_FOUR(3, "3/4"),
    FOUR_FOUR(4, "4/4"),
    FIVE_FOUR(5, "5/4"),
    SIX_EIGHT(6, "6/8"),
    SEVEN_EIGHT(7, "7/8")
}

enum class MetronomeFeedbackMode(val label: String, val shortLabel: String) {
    AUDIO_ONLY("Som", "AUDIO"),
    AUDIO_AND_VIBRATION("Som + Vibração", "SOM+VIB"),
    POCKET_VIBRATION("Modo Bolso (Só Vibração)", "BOLSO")
}

data class MetronomeState(
    val bpm: Int = 100,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val feedbackMode: MetronomeFeedbackMode = MetronomeFeedbackMode.AUDIO_ONLY,
    val isRunning: Boolean = false,
    val currentBeat: Int = 0, // 1..beatsPerBar (0 = parado)
    val pendulumAngleDegrees: Float = 0f,
    val headphonesConnected: Boolean = false,
    val mutedForMicSafety: Boolean = false
)

/**
 * Funções puras de física e escala do metrônomo analógico vintage (40..208 BPM).
 * No metrônomo mecânico real: peso no TOPO (0.0) = lento (40 BPM),
 * peso na BASE (1.0) = rápido (208 BPM), seguindo progressão logarítmica.
 */
object MetronomePhysics {
    const val MIN_BPM = 40
    const val MAX_BPM = 208
    const val MAX_SWING_DEGREES = 34f

    fun clampBpm(bpm: Int): Int = bpm.coerceIn(MIN_BPM, MAX_BPM)

    /**
     * Converte BPM (40..208) para posição normalizada do peso deslizante na haste:
     * 0f = topo (40 BPM), 1f = base (208 BPM).
     */
    fun bpmToWeightPosition(bpm: Int): Float {
        val clamped = clampBpm(bpm).toDouble()
        val ratio = ln(clamped / MIN_BPM) / ln(MAX_BPM.toDouble() / MIN_BPM)
        return ratio.toFloat().coerceIn(0f, 1f)
    }

    /**
     * Converte posição normalizada do peso deslizante (0f topo .. 1f base) para BPM (40..208).
     */
    fun weightPositionToBpm(position: Float): Int {
        val p = position.coerceIn(0f, 1f).toDouble()
        val bpm = MIN_BPM * (MAX_BPM.toDouble() / MIN_BPM).pow(p)
        return clampBpm(bpm.roundToInt())
    }

    /**
     * Calcula o ângulo instantâneo do pêndulo (em graus) dado o progresso de fase contínua
     * (onde cada unidade inteira de [beatPhase] corresponde a 1 batida: alternando esquerda <-> direita).
     */
    fun pendulumAngleForBeatPhase(beatPhase: Double, maxSwingDeg: Float = MAX_SWING_DEGREES): Float {
        // cos(pi * beatPhase): em beatPhase=0 -> +max, em beatPhase=1 -> -max, em beatPhase=2 -> +max
        return (kotlin.math.cos(Math.PI * beatPhase) * maxSwingDeg).toFloat()
    }

    fun tempoMarking(bpm: Int): String = when {
        bpm < 45 -> "GRAVE"
        bpm < 60 -> "LARGO"
        bpm < 66 -> "LARGHETTO"
        bpm < 76 -> "ADAGIO"
        bpm < 108 -> "ANDANTE"
        bpm < 120 -> "MODERATO"
        bpm < 156 -> "ALLEGRO"
        bpm < 176 -> "VIVACE"
        bpm < 200 -> "PRESTO"
        else -> "PRESTISSIMO"
    }
}
