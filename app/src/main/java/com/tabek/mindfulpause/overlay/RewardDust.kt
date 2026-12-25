package com.tabek.mindfulpause.overlay

import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.unit
import kotlin.math.*
import kotlin.random.Random

// Recreate the same streams in the button and the transparent window, even on a very short tap.
internal class RewardDust(perShade: Int) {
    val points = Array(3) { FloatArray(perShade * 2) }
    private val seeds = Random(813).let { rng -> FloatArray(perShade * points.size * 4) { rng.nextFloat() } }

    fun collect(width: Float, height: Float, lift: Float, amount: Float, targetX: Float = 0f) {
        var i = 0
        for (shade in points) {
            for (p in shade.indices step 2) {
                val x = seeds[i++] * 2f - 1f
                val side = if (x > 0) 1f else -1f
                val y = seeds[i++] - .5f
                val lag = seeds[i++]
                val curl = seeds[i++] - .5f
                val t = ((amount - .31f * lag) / .69f).smooth()
                val remaining = 1f - t
                val bend = 4f * remaining * t
                val startX = x * width * .48f
                val x2 = x * x
                val startY = height * (y * .23f - .32f + .23f * x2 * x2 * x2)
                shade[p] = startX * remaining + targetX * t + height * (curl * .19f + side * (.44f - t)) * bend
                shade[p + 1] = startY * remaining - lift * t - height * (.29f + curl * .23f) * bend
            }
        }
    }
}

internal fun gatherProgress(pressure: Float, time: Float): Float {
    val gathered = .46f * pressure.unit()
    return gathered + (1f - gathered) * (time / .246f).unit()
}
