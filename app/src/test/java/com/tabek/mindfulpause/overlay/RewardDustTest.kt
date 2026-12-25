package com.tabek.mindfulpause.overlay

import org.junit.Assert.*
import org.junit.Test

class RewardDustTest {
    @Test fun quickTapAndFullPressBothMeetTheMovingLight() {
        for (pressure in listOf(0f, .52f, 1f)) {
            val dust = RewardDust(100)
            val buffers = dust.points.copyOf()
            var amount = gatherProgress(pressure, 0f)
            assertEquals(.46f * pressure, amount, .001f)
            for (step in 0..50) {
                val t = step / 100f
                val next = gatherProgress(pressure, t)
                assertTrue(next >= amount && next <= 1f)
                amount = next
                val lift = 50f + 150f * t
                val x = 38f * t
                dust.collect(338f, 88f, lift, amount, x)
                dust.points.forEachIndexed { index, points ->
                    assertSame(buffers[index], points)
                    for (i in points.indices step 2) {
                        assertTrue(points[i].isFinite() && points[i + 1].isFinite())
                        if (t >= .25f) {
                            assertEquals(x, points[i], .001f)
                            assertEquals(-lift, points[i + 1], .001f)
                        }
                    }
                }
            }
        }
    }

    @Test fun butterflyOpensNearTheButtonAndFliesClearOfTheTop() {
        for ((w, h) in listOf(720f to 1450f, 1440f to 720f, 1200f to 1200f)) {
            val path = ButterflyFlight(w, h, h * .7f, 2.5f)
            assertEquals(0f, path.x(0f), .01f)
            assertEquals(0f, path.y(0f), .01f)
            assertTrue(path.span(.2f) > path.span(0f) * 5f)
            assertTrue(path.originY + path.y(1f) + path.span(1f) < 0f)
        }
    }

    @Test fun wingsFlapInPerspectiveWithoutMovingTheHinge() {
        assertTrue(fold(.22f) < .05f && fold(.43f) > .96f && fold(.56f) < .05f)
        for (simple in listOf(false, true)) {
            val mesh = WingMesh(simple)
            val positions = mesh.vertices
            for (step in 0..100) {
                val t = step / 100f
                for (side in listOf(-1f, 1f)) {
                    mesh.project(t, side, 160f)
                    assertSame(positions, mesh.vertices)
                    assertTrue(positions.all { it.isFinite() })
                    for (row in 0..mesh.rows) {
                        assertEquals(0f, positions[2 * row * (mesh.columns + 1)], .001f)
                    }
                }
            }
        }
    }
}
