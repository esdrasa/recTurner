package com.afinador.vintage

import com.afinador.vintage.model.MetronomePhysics
import com.afinador.vintage.model.TimeSignature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MetronomeEngineTest {

    @Test
    fun metronomePhysics_weightPositionMapsLogarithmicallyBetween40And208() {
        assertEquals(0f, MetronomePhysics.bpmToWeightPosition(40), 0.001f)
        assertEquals(1f, MetronomePhysics.bpmToWeightPosition(208), 0.001f)

        // Ida e volta (round-trip) para qualquer BPM dentro da faixa
        for (bpm in listOf(40, 60, 88, 100, 120, 144, 184, 208)) {
            val pos = MetronomePhysics.bpmToWeightPosition(bpm)
            val restored = MetronomePhysics.weightPositionToBpm(pos)
            assertTrue("Erro no round-trip de $bpm BPM (obteve $restored)", abs(restored - bpm) <= 1)
        }
    }

    @Test
    fun metronomePhysics_pendulumAlternatesSidesEachBeat() {
        val rightMax = MetronomePhysics.pendulumAngleForBeatPhase(0.0)
        val center = MetronomePhysics.pendulumAngleForBeatPhase(0.5)
        val leftMax = MetronomePhysics.pendulumAngleForBeatPhase(1.0)

        assertEquals(MetronomePhysics.MAX_SWING_DEGREES, rightMax, 0.01f)
        assertEquals(0f, center, 0.01f)
        assertEquals(-MetronomePhysics.MAX_SWING_DEGREES, leftMax, 0.01f)
    }

    @Test
    fun metronomePhysics_tempoMarkingsAndClamping() {
        assertEquals(40, MetronomePhysics.clampBpm(10))
        assertEquals(208, MetronomePhysics.clampBpm(300))
        assertEquals("LARGO", MetronomePhysics.tempoMarking(50))
        assertEquals("ANDANTE", MetronomePhysics.tempoMarking(92))
        assertEquals("ALLEGRO", MetronomePhysics.tempoMarking(132))
        assertEquals("PRESTISSIMO", MetronomePhysics.tempoMarking(204))
        assertEquals(4, TimeSignature.FOUR_FOUR.beatsPerBar)
        assertEquals(6, TimeSignature.SIX_EIGHT.beatsPerBar)
    }
}
