package com.tabek.mindfulpause.ui.motion

import kotlin.math.*

/** A folded shell and light travelling along the same surface. All lengths are in radii. */
internal class ErosionField(simple: Boolean) {
    private val side = if (simple) 12 else 18
    private val shellCount = 6 * side * side
    private val samples = ArrayList<Sample>(shellCount + 300)

    // A vertex keeps the coefficients of a periodic deformation. No noise lookup in the draw loop.
    private class Sample(x: Float, y: Float, z: Float, val channel: Int = -1, val along: Float = 0f) {
        val u = x + .045f * sin(y * 6f + z * 3f) + .014f * cos(15f * z - 11f * y)
        val v = y + .039f * sin(z * 7f - x * 4f) + .014f * sin(18f * x - 12f * z)
        val w = z + .032f * sin(x * 5f - y * 4f)
        private val fold = sin(4f * u + 2f * w) * cos(3f * v - w)
        val detail = sin(14f * u - 5f * w) * sin(13f * v + 3f * fold)
        val radius = 1f + .139f * fold + .078f * cos(8f * v + 2f * fold + w) *
            sin(6f * w - 3f * u) + .047f * detail
        val swell = .074f * sin(5f * w - 4f * v + 1.4f * u)
        val cut = .055f * cos(9f * u + 3f * w + fold) * sin(7f * v + u)
        val glint = sin(57f * u + 31f * v - 23f * w)
    }

    // Group by brightness so a whole layer takes one Canvas.drawPoints call.
    val points: Array<FloatArray>
    val used = IntArray(8)
    private val heads = FloatArray(12)
    private val pulses = FloatArray(heads.size)

    init {
        // Equal angular spacing on six faces avoids the poles pinching into bright spots.
        for (row in 0 until side) for (col in 0 until side) {
            val a = tan(((row + .5f) / side - .5f) * PI.toFloat() / 2)
            val b = tan(((col + .5f) / side - .5f) * PI.toFloat() / 2)
            val norm = 1f / sqrt(1f + a * a + b * b)
            for (sign in -1..1 step 2) {
                val n = sign * norm
                grid(n, n * a, n * b)
                grid(n * a, n * b, n)
                grid(n * b, n, n * a)
            }
        }
        // Longitude, latitude, heading and curvature in the moving frame of the shell.
        stream(0, -.99f, -.58f, -.91f, .11f)
        stream(1, -.47f, .22f, -1.35f, -.065f)
        stream(2, .32f, -.19f, -.39f, -.082f)
        stream(3, .92f, .39f, -1.05f, .13f)
        stream(4, .45f, -.91f, -.2f, .092f)
        stream(5, .15f, 1.08f, -.48f, -.12f)
        stream(6, -1.82f, -.24f, -.2f, .085f)
        stream(7, -2.04f, .92f, .18f, .09f)
        stream(8, -2.61f, .33f, -.15f, -.065f)
        stream(9, 2.92f, .83f, .55f, .063f)
        stream(10, 2.14f, .38f, 1.08f, -.11f)
        stream(11, 1.68f, -.55f, -.74f, -.09f)
        points = Array(used.size) { FloatArray(2 * if (it < 4) shellCount else samples.size - shellCount) }
    }

    private fun grid(x: Float, y: Float, z: Float) {
        val v = .94f * y - .342f * z
        samples += Sample(.902f * x - .432f * v, .432f * x + .902f * v, .342f * y + .94f * z)
    }

    private fun stream(id: Int, longitude: Float, latitude: Float, heading: Float, bend: Float) {
        val dx = cos(heading)
        val dy = sin(heading)
        for (i in 0..24) {
            val u = i / 24f - .5f
            val arc = bend * (sin(7f * u + id) + .31f * sin(13f * u - id))
            val a = longitude + (u * dx - arc * dy) / cos(latitude)
            val b = latitude + u * dy + arc * dx
            samples += Sample(cos(b) * sin(a), sin(b), cos(b) * cos(a), id, u)
        }
    }

    fun project(phase: Float, scale: Float) {
        val angle = phase * 2f * PI.toFloat()
        val cy = cos(angle)
        val sy = sin(angle)
        val fold = sin(2f * angle)
        val ripple = cos(3f * angle)
        for (i in heads.indices) {
            heads[i] = .207f * sin(2f * angle + 2.4f * i)
            pulses[i] = .80f + .22f * cos(3f * angle + 1.8f * i)
        }
        used.fill(0)
        for (i in samples.indices) {
            val p = samples[i]
            val z = p.w * cy - p.u * sy
            if (z < -.09f) continue
            val r = p.radius + p.swell * fold + p.cut * ripple
            val k = scale * r / (1f - .10f * z * r)
            val layer = if (p.channel < 0) {
                (1.08f + z * 1.45f + p.detail * .86f + 2f * (r - 1f) + .54f * p.glint).toInt().coerceIn(0, 3)
            } else {
                val d = (p.along - heads[p.channel]) * 2.95f
                val edge = ((z + .09f) * 4.5f).coerceIn(0f, 1f)
                val heat = (1f - d * d) * edge * pulses[p.channel] *
                    (.91f + .18f * z + .18f * p.detail + .21f * p.glint)
                if (heat <= 0f) continue
                4 + (heat * 4.3f).toInt().coerceAtMost(3)
            }
            val offset = used[layer]
            points[layer][offset] = (p.u * cy + p.w * sy) * k
            points[layer][offset + 1] = p.v * k
            used[layer] = offset + 2
        }
    }
}
