package com.tabek.mindfulpause.overlay

import org.junit.Assert.*
import org.junit.Test

class LiquidWavesTest {
    @Test fun blueCurrentCrossesTheButtonAndReturnsWithoutWhiteFlares() {
        val waves = LiquidWaves(32)
        fun currentPosition(steps: Int): Float {
            repeat(steps) { waves.step(1f / 30f) }
            var sum = 0f
            var weight = 0f
            for ((i, color) in waves.pixels.withIndex()) {
                val red = (color ushr 16) and 255
                val green = (color ushr 8) and 255
                assertTrue(red < 175 && green < 200)
                val blueLight = (green - red - 16).coerceAtLeast(0)
                weight += blueLight
                sum += blueLight * (i % waves.width)
            }
            return sum / (weight * waves.width)
        }
        assertTrue(currentPosition(30) < .25f)
        assertTrue(currentPosition(69) in .3f.. .7f)
        assertTrue(currentPosition(69) > .75f)
        assertTrue(currentPosition(139) < .25f)
    }

    @Test fun dyeTravelsAndPressAndSparkDisturbTheSamePool() {
        val water = LiquidWaves(32)
        val spark = LiquidWaves(32)
        val press = LiquidWaves(32)
        repeat(46) {
            water.step(1f / 30)
            spark.step(1f / 30)
            press.step(1f / 30)
        }
        val still = water.pixels.copyOf()
        assertTrue(still.toSet().size > 100)
        assertArrayEquals(still, spark.pixels)
        repeat(6) {
            water.step(.025f)
            spark.step(.025f, impact = .8f)
            press.step(.025f, press = .8f)
        }
        assertFalse(still.contentEquals(water.pixels))
        assertFalse(water.pixels.contentEquals(spark.pixels))
        assertFalse(water.pixels.contentEquals(press.pixels))
        assertFalse(spark.pixels.contentEquals(press.pixels))
    }

    @Test fun slowFramesStayBoundedWithoutFreezingTheAnimation() {
        val waves = LiquidWaves(32)
        repeat(240) { waves.step(.2f) }
        val before = waves.pixels.copyOf()
        waves.step(1f / 60)
        assertFalse(before.contentEquals(waves.pixels))
        assertTrue(waves.pixels.toSet().size > 100)
    }
}
