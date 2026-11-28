package com.afinador.vintage.audio

import com.afinador.vintage.model.GuitarString
import com.afinador.vintage.model.MusicalNote
import com.afinador.vintage.model.TunerReading
import com.afinador.vintage.model.TuningPreset
import com.afinador.vintage.model.TuningStatus
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

object NoteMatcher {
    private const val IN_TUNE_CENTS_TOLERANCE = 3.5

    fun centsBetween(detectedHz: Double, targetHz: Double): Double {
        if (detectedHz <= 0.0 || targetHz <= 0.0) return 0.0
        return 1200.0 * (ln(detectedHz / targetHz) / ln(2.0))
    }

    fun match(
        detectedHz: Double,
        confidence: Float,
        signalLevel: Float,
        preset: TuningPreset,
        a4ReferenceHz: Double = 440.0,
        lockedStringIndex: Int? = null
    ): TunerReading {
        if (detectedHz <= 0.0) {
            return TunerReading(isActive = false, signalLevel = signalLevel)
        }

        val targetNote: MusicalNote
        val targetStringNumber: Int?

        if (preset.isChromatic || preset.strings.isEmpty()) {
            val exactMidi = 69.0 + 12.0 * (ln(detectedHz / a4ReferenceHz) / ln(2.0))
            targetNote = MusicalNote.fromMidi(exactMidi.roundToInt())
            targetStringNumber = null
        } else if (lockedStringIndex != null && lockedStringIndex in preset.strings.indices) {
            val selected = preset.strings[lockedStringIndex]
            targetNote = selected.note
            targetStringNumber = selected.stringNumber
        } else {
            val closest: GuitarString = preset.strings.minBy { gs ->
                abs(centsBetween(detectedHz, gs.note.frequencyHz(a4ReferenceHz)))
            }
            targetNote = closest.note
            targetStringNumber = closest.stringNumber
        }

        val targetFreq = targetNote.frequencyHz(a4ReferenceHz)
        val cents = centsBetween(detectedHz, targetFreq)
        val clampedCents = cents.toFloat().coerceIn(-50f, 50f)

        val status = when {
            abs(cents) <= IN_TUNE_CENTS_TOLERANCE -> TuningStatus.IN_TUNE
            cents < 0.0 -> TuningStatus.FLAT
            else -> TuningStatus.SHARP
        }

        return TunerReading(
            isActive = true,
            detectedFrequencyHz = detectedHz,
            targetNote = targetNote,
            targetStringNumber = targetStringNumber,
            targetFrequencyHz = targetFreq,
            cents = cents,
            clampedCents = clampedCents,
            status = status,
            confidence = confidence,
            signalLevel = signalLevel
        )
    }
}
