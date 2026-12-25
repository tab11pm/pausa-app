package com.tabek.mindfulpause.ui.motion

import org.junit.Assert.*
import org.junit.Test

class ErosionFieldTest {
    @Test fun shortLoadHoldsForOnlyTheRemainderOfTheFirstSecond() {
        assertEquals(1000L, remainingAppLoadTime(0))
        assertEquals(849L, remainingAppLoadTime(151))
        assertEquals(1L, remainingAppLoadTime(999))
        assertEquals(0L, remainingAppLoadTime(1000))
        assertEquals(0L, remainingAppLoadTime(2396))
    }

    @Test fun loopClosesWithTheSameDepthAndLight() {
        for (simple in listOf(false, true)) {
            val field = ErosionField(simple)
            field.project(0f, 100f)
            val first = field.points.mapIndexed { i, batch -> batch.copyOf(field.used[i]) }
            field.project(1f, 100f)
            first.forEachIndexed { i, batch ->
                assertArrayEquals(batch, field.points[i].copyOf(field.used[i]), .001f)
            }
        }
    }

    @Test fun shellAndLightRemainVisibleInBothDensities() {
        val full = ErosionField(false)
        val light = ErosionField(true)
        val buffers = full.points.copyOf()
        for (frame in 0 until 133) {
            for (field in listOf(full, light)) {
                field.project(frame / 133f, .388f)
                assertTrue(field.used.take(4).sum() > 0)
                assertTrue(field.used.takeLast(4).sum() > 0)
                for (i in field.used.indices) {
                    assertEquals(0, field.used[i] % 2)
                    for (j in 0 until field.used[i]) {
                        assertTrue(field.points[i][j] in -0.5f..0.5f)
                    }
                }
            }
            assertTrue(light.used.sum() < full.used.sum())
        }
        buffers.forEachIndexed { i, batch -> assertSame(batch, full.points[i]) }
    }
}
