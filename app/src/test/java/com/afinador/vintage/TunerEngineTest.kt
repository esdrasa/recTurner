package com.afinador.vintage

import com.afinador.vintage.audio.NoteMatcher
import com.afinador.vintage.audio.YinPitchDetector
import com.afinador.vintage.model.MusicalNote
import com.afinador.vintage.model.TuningPresets
import com.afinador.vintage.model.TuningStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class TunerEngineTest {

    private fun generateSineWave(freqHz: Double, sampleRate: Int = 44100, size: Int = 4096): FloatArray {
        return FloatArray(size) { i ->
            (0.6 * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }
    }

    @Test
    fun yinDetector_detectsStandardGuitarStringsAccurately() {
        val detector = YinPitchDetector(sampleRate = 44100)
        val expectedFrequencies = listOf(82.41, 110.0, 146.83, 196.0, 246.94, 329.63)

        for (targetHz in expectedFrequencies) {
            val wave = generateSineWave(targetHz)
            val result = detector.detect(wave)
            assertNotNull("Deveria detectar $targetHz Hz", result)
            assertTrue(
                "Erro excessivo para $targetHz Hz: detectou ${result!!.frequencyHz}",
                abs(result.frequencyHz - targetHz) < 0.6
            )
            assertTrue("Confiança baixa para $targetHz Hz", result.confidence > 0.9f)
        }
    }

    @Test
    fun yinDetector_ignoresSilence() {
        val detector = YinPitchDetector(sampleRate = 44100)
        val silence = FloatArray(4096) { 0f }
        assertNull(detector.detect(silence))
    }

    @Test
    fun noteMatcher_matchesOpenDStringsCorrectly() {
        // Open D: D2 A2 D3 F#3 A3 D4
        val fSharp3Hz = MusicalNote.of("F#", 3).frequencyHz(440.0)
        val reading = NoteMatcher.match(
            detectedHz = fSharp3Hz,
            confidence = 0.98f,
            signalLevel = 0.5f,
            preset = TuningPresets.OpenD
        )

        assertTrue(reading.isActive)
        assertEquals("F#", reading.targetNote?.name)
        assertEquals(3, reading.targetNote?.octave)
        assertEquals(3, reading.targetStringNumber)
        assertEquals(TuningStatus.IN_TUNE, reading.status)
        assertTrue(abs(reading.cents) < 0.5)
    }

    @Test
    fun noteMatcher_detectsFlatAndSharpDirection() {
        val a2Target = MusicalNote.of("A", 2).frequencyHz(440.0) // 110 Hz
        val flatReading = NoteMatcher.match(
            detectedHz = a2Target * 0.985, // ~ -26 cents
            confidence = 0.95f,
            signalLevel = 0.5f,
            preset = TuningPresets.Standard
        )
        assertEquals(TuningStatus.FLAT, flatReading.status)
        assertTrue(flatReading.cents < -10.0)

        val sharpReading = NoteMatcher.match(
            detectedHz = a2Target * 1.015, // ~ +26 cents
            confidence = 0.95f,
            signalLevel = 0.5f,
            preset = TuningPresets.Standard
        )
        assertEquals(TuningStatus.SHARP, sharpReading.status)
        assertTrue(sharpReading.cents > 10.0)
    }

    @Test
    fun noteMatcher_respectsA4CalibrationAndChromaticMode() {
        val reading432 = NoteMatcher.match(
            detectedHz = 432.0,
            confidence = 0.99f,
            signalLevel = 0.6f,
            preset = TuningPresets.Chromatic,
            a4ReferenceHz = 432.0
        )

        assertEquals("A", reading432.targetNote?.name)
        assertEquals(4, reading432.targetNote?.octave)
        assertEquals(TuningStatus.IN_TUNE, reading432.status)
        assertTrue(abs(reading432.cents) < 0.1)
    }

    @Test
    fun tuningPresets_includesStandardOpenDAndPopularTunings() {
        val ids = TuningPresets.all.map { it.id }.toSet()
        assertTrue(ids.contains("standard"))
        assertTrue(ids.contains("open_d"))
        assertTrue(ids.contains("open_g"))
        assertTrue(ids.contains("dadgad"))
        assertTrue(ids.contains("drop_d"))
        assertTrue(ids.contains("chromatic"))
    }
}
