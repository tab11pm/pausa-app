package com.tabek.mindfulpause.overlay

import com.tabek.mindfulpause.ui.motion.Motion
import com.tabek.mindfulpause.ui.motion.WindowDecision
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class OrbitFieldTest {
    @Test fun projectionKeepsTheRipplesOnTheSphereUntilTheBurst() {
        for (lowRam in listOf(true, false)) {
            val field = OrbitField(lowRam)
            val rings = field.rings
            for (ms in 0..Motion.ORBIT_BURST step 7) {
                field.update(ms.toFloat())
                assertEquals(0f, field.burst, 0f)
                for (ring in rings) {
                    assertTrue(ring.minor in 0f..ring.major)
                    assertTrue(ring.alpha in 0f..1f)
                    // The initial spring overshoots by 6.5%.
                    assertTrue(hypot(ring.x, ring.y) + ring.minor <= 1.066f)
                }
            }
            assertSame(rings, field.rings)
            assertEquals(1f, field.lift, 0f)
            assertTrue(rings.any { it.minor < it.major * .1f })
            assertTrue(rings.any { it.minor > it.major * .9f })
        }
    }

    @Test fun burstStartsFromTheCompressedRingsAndEndsTransparentEvenWhenFramesDrop() {
        val field = OrbitField(false)
        field.update(Motion.ORBIT_BURST.toFloat())
        assertEquals(1f, field.squeeze, 0f)
        val start = field.rings.map { hypot(it.x, it.y) }
        field.update(Motion.ORBIT_BURST + 140f)
        for ((i, ring) in field.rings.withIndex()) assertTrue(hypot(ring.x, ring.y) > start[i])
        field.update((Motion.ORBIT_BURST + Motion.ORBIT_TAIL).toFloat())
        assertTrue(field.rings.all { it.alpha == 0f })
    }

    @Test fun onlyTheAcceptedExitMayOpenHomeOnce() {
        val exit = WindowDecision()
        assertTrue(exit.accept(active = true, waitForBurst = true))
        assertFalse(exit.accept(active = true))
        assertFalse(exit.takeExit(active = false))
        assertTrue(exit.takeExit(active = true))
        assertFalse(exit.takeExit(active = true))
        val immediate = WindowDecision()
        assertTrue(immediate.accept(active = true))
        assertFalse(immediate.takeExit(active = true))
    }
}
