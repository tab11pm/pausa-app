package com.tabek.mindfulpause.overlay

import com.tabek.mindfulpause.ui.motion.Motion
import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.unit
import kotlin.math.*
import kotlin.random.Random

internal const val FALL_END = .34f

internal class DiveFrame(progress: Float, width: Float, height: Float) {
    val seconds = progress * Motion.DIVE / 1000f
    val fall = (progress / FALL_END).unit()
    val plunge = ((progress - .55f) / .45f).unit()
    val horizon = height * (.5f + .72f * (1f - fall.smooth()))
    val pitch = (.79f * (seconds - .46f)).coerceAtLeast(.003f) + .72f * plunge.smooth()
    private val open = ((progress - .665f) / .335f).unit()
    val aperture = hypot(width, height) * .515f * (.23f * open.smooth() + .77f * open * open * open)
    val aspect = .37f + .63f * ((progress - .48f) / .42f).smooth()
}

/** Project an expanding disc from grazing incidence to a view straight down its axis. */
internal class ParticleField(count: Int) {
    private val dx = FloatArray(count)
    private val dz = FloatArray(count)
    private val rise = FloatArray(count)
    private val offset = FloatArray(count)
    private val speed = FloatArray(count)
    val lines = Array(3) { FloatArray(((count + 2) / 3) * 4) }
    val lengths = IntArray(lines.size)

    init {
        val seed = Random(4891)
        for (i in dx.indices) {
            val angle = seed.nextFloat() * 2f * PI.toFloat()
            dx[i] = cos(angle)
            dz[i] = sin(angle)
            rise[i] = (seed.nextFloat() + seed.nextFloat() - 1f) * .055f -
                if (dz[i] < 0f) seed.nextFloat() * .095f else 0f
            offset[i] = seed.nextFloat()
            speed[i] = .34f + seed.nextFloat() * .66f
        }
    }

    fun project(frame: DiveFrame, width: Float, height: Float) {
        lengths.fill(0)
        val s = sin(frame.pitch)
        val c = cos(frame.pitch)
        val focal = .78f
        val span = min(height, width * 2.2f)
        val pull = frame.plunge * frame.plunge
        val scale = span * focal * (1f + pull * 1.68f)
        val clock = .68f * frame.seconds + .39f * pull
        val exposure = .034f + .063f * pull
        val halfWidth = width / 2f
        val cy = frame.horizon
        val opening = frame.aperture * frame.aperture
        val aspect2 = frame.aspect * frame.aspect
        for (i in dx.indices) {
            val phase = offset[i] + clock * speed[i]
            val r = (phase - phase.toInt()) * 2.35f
            val y = dz[i] * s + rise[i] * c
            val z = dz[i] * c - rise[i] * s
            val depth = focal + r * z
            if (depth < .025f) continue
            val k = scale * r / depth
            val x0 = halfWidth + dx[i] * k
            val y0 = cy + y * k
            if (x0 < 0f || x0 > width || y0 < 0f || y0 > height) continue
            val tip = r + exposure * (.5f + r) * speed[i]
            val k1 = min(k + .26f * span, scale * tip / max(.015f, focal + tip * z))
            // Turning towards the far edge gives even distant grains a radial streak.
            val sweep = span * .017f * speed[i] * max(0f, z) * (r / (.47f + r))
            val x1 = dx[i] * (k1 + sweep)
            val y1 = y * k1 + sweep * sign(y)
            if (opening > 0f && x1 * x1 + y1 * y1 / aspect2 < opening) continue
            val layer = i % lines.size
            val j = lengths[layer]
            val buffer = lines[layer]
            buffer[j] = x0
            buffer[j + 1] = y0
            buffer[j + 2] = halfWidth + x1
            buffer[j + 3] = cy + y1
            lengths[layer] = j + 4
        }
    }
}
