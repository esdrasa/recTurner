package com.afinador.vintage

import com.afinador.vintage.audio.ScratchResampler
import com.afinador.vintage.model.AudioBitrate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScratchAndRecorderTest {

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
