package com.afinador.vintage

import com.afinador.vintage.audio.RecordingFileUtils
import com.afinador.vintage.audio.RenameResult
import com.afinador.vintage.audio.ScratchResampler
import com.afinador.vintage.model.AudioBitrate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ScratchAndRecorderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun recordingFileUtils_sanitizesAndRenamesSafely() {
        val original = File(tempFolder.root, "REC_2026_192k.m4a").apply { writeText("audio") }
        val existing = File(tempFolder.root, "Solo Existente.m4a").apply { writeText("other") }

        assertEquals("Meu_Solo Open D", RecordingFileUtils.sanitizeFileName("  Meu/Solo   Open D.m4a  "))

        val duplicateResult = RecordingFileUtils.renameAudioFile(original, "Solo Existente")
        assertTrue(duplicateResult is RenameResult.Error)

        val emptyResult = RecordingFileUtils.renameAudioFile(original, "   ")
        assertTrue(emptyResult is RenameResult.Error)

        val success = RecordingFileUtils.renameAudioFile(original, "Riff Open D")
        assertTrue(success is RenameResult.Success)
        val renamedFile = (success as RenameResult.Success).updatedFile
        assertEquals("Riff Open D.m4a", renamedFile.name)
        assertTrue(renamedFile.exists())
        assertTrue(existing.exists())
    }

    @Test
    fun scratchResampler_forwardNormalSpeed() {
        val source = shortArrayOf(0, 100, 200, 300, 400, 500)
        val out = ShortArray(4)

        val newPos = ScratchResampler.renderChunk(
            source = source,
            startPosition = 0.0,
            playbackRate = 1.0,
            output = out
        )

        assertArrayEquals(shortArrayOf(0, 100, 200, 300), out)
        assertEquals(4.0, newPos, 0.001)
    }

    @Test
    fun scratchResampler_reverseScratchPlaysBackwards() {
        val source = shortArrayOf(0, 100, 200, 300, 400, 500)
        val out = ShortArray(4)

        val newPos = ScratchResampler.renderChunk(
            source = source,
            startPosition = 5.0,
            playbackRate = -1.0,
            output = out
        )

        assertArrayEquals(shortArrayOf(500, 400, 300, 200), out)
        assertEquals(1.0, newPos, 0.001)
    }

    @Test
    fun scratchResampler_halfSpeedInterpolatesSmoothly() {
        val source = shortArrayOf(0, 100, 200, 300)
        val out = ShortArray(4)

        val newPos = ScratchResampler.renderChunk(
            source = source,
            startPosition = 0.0,
            playbackRate = 0.5,
            output = out
        )

        assertArrayEquals(shortArrayOf(0, 50, 100, 150), out)
        assertEquals(2.0, newPos, 0.001)
    }

    @Test
    fun scratchResampler_fingerBrakeOutputsSilenceAndHoldsPosition() {
        val source = shortArrayOf(100, 200, 300, 400)
        val out = ShortArray(4) { 99 }

        val newPos = ScratchResampler.renderChunk(
            source = source,
            startPosition = 2.0,
            playbackRate = 0.0,
            output = out
        )

        assertArrayEquals(shortArrayOf(0, 0, 0, 0), out)
        assertEquals(2.0, newPos, 0.001)
    }

    @Test
    fun audioBitrate_optionsCoverExpectedRange() {
        val kbpsList = AudioBitrate.entries.map { it.kbps }
        assertTrue(kbpsList.containsAll(listOf(64, 128, 192, 256, 320)))
        assertEquals(192_000, AudioBitrate.KBPS_192.bps)
    }
}
