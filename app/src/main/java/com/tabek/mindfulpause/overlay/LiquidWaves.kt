package com.tabek.mindfulpause.overlay

import kotlin.math.*

/** Velocity and three dye channels in a shallow pool. All buffers live for one pause. */
internal class LiquidWaves(val height: Int) {
    val width = height * 4
    val pixels = IntArray(width * height)
    private var field = Array(5) { FloatArray(pixels.size) }
    private var next = Array(5) { FloatArray(pixels.size) }
    private val pressure = FloatArray(pixels.size)
    private val divergence = FloatArray(pixels.size)
    private val curl = FloatArray(pixels.size)
    private var time = 0f

    fun step(seconds: Float, impact: Float = 0f, press: Float = 0f) {
        val dt = seconds.coerceIn(.001f, .05f)
        time += dt
        // Two continuous currents turn around gently, on opposite sides of the lettering.
        val phase = (time - 1f) * .68f
        val x = 2f - 1.62f * cos(phase)
        val velocity = 1.1f * sin(phase)
        val lift = .14f * sin(2f * phase - .8f)
        inject(x, .76f + lift, velocity, -.18f, 0x16C6FF, dt * 5.2f, .46f)
        inject(4f - x, .18f - lift, -velocity, .17f, 0xAB56F6, dt * 4.7f, -.41f)
        if (impact > 0f && impact < 1f) {
            val angle = impact * 10f
            inject(.48f + 1.12f*impact, .61f + .13f*sin(angle), 1.8f, .7f*cos(angle),
                0x52DCFF, dt * 8f * (1f - impact), .24f)
        }
        if (press > 0) {
            inject(1.28f, .76f, -2f, -.42f, 0x49BEFF, press * dt * 7f)
            inject(2.72f, .24f, 2f, .42f, 0xAD83FF, press * dt * 7f)
        }
        project()
        advect(dt)
    }

    // Lengths are measured in units of button height, independent of resolution.
    private fun inject(x: Float, y: Float, vx: Float, vy: Float, rgb: Int, amount: Float, jet: Float = .34f) {
        val radius = height * abs(jet)
        val whirl = 1.9f / (height * jet)
        val cx = x * height
        val cy = y * height
        val inv = 1f / (radius * radius)
        for (row in max(1, (cy-radius).toInt())..min(height-2, (cy+radius).toInt())) {
            for (col in max(1, (cx-radius).toInt())..min(width-2, (cx+radius).toInt())) {
                val dx = col - cx
                val dy = row - cy
                val f = 1f - (dx*dx + dy*dy)*inv
                if (f <= 0f) continue
                val k = amount * f*f
                val i = row*width + col
                field[0][i] += k*(vx-whirl*dy)
                field[1][i] += k*(vy+whirl*dx)
                field[2][i] += k*(rgb shr 16)
                field[3][i] += k*((rgb shr 8) and 255)
                field[4][i] += k*(rgb and 255)
            }
        }
    }

    // Project the velocity field to keep a jet from simply expanding into a soft blob.
    private fun project() {
        val u = field[0]
        val v = field[1]
        val w = width
        val p = pressure
        for (y in 1 until height-1) for (i in y*w+1 until (y+1)*w-1) {
            divergence[i] = .5f*(u[i+1]-u[i-1] + v[i+w]-v[i-w])
            curl[i] = .5f*(v[i+1]-v[i-1] - u[i+w]+u[i-w])
            p[i] *= .72f
        }
        repeat(5) {
            for (y in 1 until height-1) for (i in y*w+1 until (y+1)*w-1) {
                p[i] = .25f*(p[i-1]+p[i+1]+p[i-w]+p[i+w]-divergence[i])
            }
        }
        for (y in 1 until height-1) for (i in y*w+1 until (y+1)*w-1) {
            u[i] -= .5f*(p[i+1]-p[i-1])
            v[i] -= .5f*(p[i+w]-p[i-w])
        }
    }

    private fun advect(dt: Float) {
        val w = width
        val h = height
        val flow = dt*h
        val retention = exp(-1.5f*dt)
        val drag = exp(-1.6f*dt)
        val u = field[0]
        val v = field[1]
        for (y in 1 until h-1) for (x in 1 until w-1) {
            val i = y*w+x
            val sx = (x - u[i]*flow).coerceIn(.5f, w-1.5f)
            val sy = (y - v[i]*flow).coerceIn(.5f, h-1.5f)
            val j = sy.toInt()*w+sx.toInt()
            val fx = sx - sx.toInt()
            val fy = sy - sy.toInt()
            for (c in 0..4) {
                val a = field[c]
                val top = a[j] + fx*(a[j+1]-a[j])
                val bottom = a[j+w] + fx*(a[j+w+1]-a[j+w])
                val value = top + fy * (bottom - top)
                // Diffuse just the dye so the colour blends while the water keeps its momentum.
                next[c][i] = if (c < 2) value * drag else {
                    val neighbours = a[i-1] + a[i+1] + a[i-w] + a[i+w]
                    (value * .68f + neighbours * .08f) * retention
                }
            }
            // Return small eddies lost to bilinear filtering.
            val gx = abs(curl[i+1]) - abs(curl[i-1])
            val gy = abs(curl[i+w]) - abs(curl[i-w])
            val spin = 8f*dt*curl[i] / sqrt(gx*gx + gy*gy + .00001f)
            next[0][i] = (next[0][i] + gy*spin).coerceIn(-4f, 4f)
            next[1][i] = (next[1][i] - gx*spin).coerceIn(-4f, 4f)
            val red = next[2][i]
            val green = next[3][i]
            val blue = next[4][i]
            // Compress highlights before compositing. Even overlapping currents stay blue.
            val light = .52f / (1f + .0034f * blue)
            pixels[i] = 0xff000000.toInt() or ((49 + (red * light).toInt()) shl 16) or
                ((65 + (green * light).toInt()) shl 8) or min(255, 166 + (blue * light).toInt())
        }
        val old = field
        field = next
        next = old
    }
}
