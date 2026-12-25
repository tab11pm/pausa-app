package com.tabek.mindfulpause.overlay

import com.tabek.mindfulpause.ui.motion.Motion
import org.junit.Assert.*
import org.junit.Test

class PauseVoiceTest {
    @Test fun jawClearsTheNearRimBeforeSpeechAndSettlesAtRest() {
        // The chin of the resting portrait sits 0.38 image widths below its centre.
        fun PortalPose.clearance() = gateY + ry - (y + .38f * zoom)
        val inside = PortalPose(.37f)
        assertTrue(inside.behindRim && inside.clearance() < 0f)
        val crossing = (0..1000).map { PortalPose(it / 1000f) }.first { !it.behindRim }
        assertTrue(crossing.clearance() > .04f)
        val speaking = PortalPose(VOICE_CUE + 300f / Motion.EMERGENCE)
        assertFalse(speaking.behindRim)
        assertTrue(speaking.zoom > 1f)
        val end = PortalPose(1f)
        assertEquals(1f, end.zoom, .001f)
        assertEquals(0f, end.y, .001f)
        assertEquals(0f, end.ry, .001f)
    }

    @Test fun strongestAccentMatchesOpenJawAndSettlesBeforeExitGleam() {
        assertEquals(0f, speechImpulse(-1), 0f)
        assertTrue(speechImpulse(450) < 0f)
        val peak = (0..1650).maxBy(::speechImpulse)
        assertEquals(650, peak)
        assertEquals(3, pauseMouthAt(peak))
        assertTrue(speechImpulse(1080) in .4f.. .5f)
        assertEquals(0f, speechImpulse(1350), 0f)
    }

    @Test fun startsWithSilenceThenRoundsLipsAndOpensJaw() {
        assertEquals(0, pauseMouthAt(349))
        assertEquals(1, pauseMouthAt(350))
        assertEquals(2, pauseMouthAt(440))
        assertEquals(3, pauseMouthAt(650))
        assertEquals(0, pauseMouthAt(1300))
    }

    @Test fun usesOnlyValidPosesAndRestsAtCompletion() {
        assertEquals(0, pauseMouthAt(0))
        assertEquals(setOf(0, 1, 2, 3), (0 until 1650 step 50).map(::pauseMouthAt).toSet())
        assertEquals(0, pauseMouthAt(1650))
        assertEquals(0, pauseMouthAt(Int.MAX_VALUE))
    }
}
