package com.tabek.mindfulpause.overlay

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class ParticleFieldTest {
    @Test fun fallingPrecedesTheOpeningAndEveryCornerIsUncovered() {
        for ((w, h) in listOf(720f to 1450f, 1450f to 720f, 960f to 960f)) {
            var previous = 0f
            for (step in 0..100) {
                val frame = DiveFrame(step / 100f, w, h)
                assertTrue(frame.aperture >= previous)
                if (frame.fall < 1f) assertEquals(0f, frame.aperture, 0f)
                if (frame.aperture > 0) assertEquals(h / 2, frame.horizon, .01f)
                previous = frame.aperture
            }
            val end = DiveFrame(1f, w, h)
            assertTrue(end.aperture * end.aspect > hypot(w, h) / 2f)
        }
    }

    @Test fun streaksFanOutWithoutCrossingTheCameraOrAllocatingNewBuffers() {
        val field = ParticleField(1000)
        val buffers = field.lines.copyOf()
        for (i in 33..96) {
            val f = DiveFrame(i / 100f, 720f, 1450f)
            field.project(f, 720f, 1450f)
            if (i <= 90) assertTrue(field.lengths.sum() > 0)
            field.lines.forEachIndexed { index, lines ->
                assertSame(buffers[index], lines)
                for (j in 0 until field.lengths[index] step 4) {
                    val tail = hypot(lines[j] - 360f, lines[j + 1] - f.horizon)
                    val head = hypot(lines[j + 2] - 360f, lines[j + 3] - f.horizon)
                    assertTrue(head.isFinite() && head + .001f >= tail)
                    val radius = hypot(lines[j + 2] - 360f, (lines[j + 3] - f.horizon) / f.aspect)
                    assertTrue(radius + .001f >= f.aperture)
                }
            }
        }
    }
}
