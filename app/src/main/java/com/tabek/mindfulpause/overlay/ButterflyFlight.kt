package com.tabek.mindfulpause.overlay

import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.unit
import kotlin.math.*

/** The origin is the light just above the button. The last stroke clears the top of the window. */
internal class ButterflyFlight(width: Float, height: Float, val originY: Float, density: Float) {
    private val reach = minOf(width * .316f, height * .18f, 115f * density)
    private val rise = min(originY * .49f, reach * 1.4f)
    private fun launch(t: Float) = ((t - .38f) / .54f).unit().let { it * it }

    fun x(t: Float) = reach * (.19f * sin(10.8f * t) * (t / .24f).smooth() + .93f * launch(t))

    fun y(t: Float): Float {
        val hover = 1f - (1f - (t / .38f).unit()).pow(3)
        return -rise * hover - launch(t) * (originY - rise + reach) + reach * .06f * sin(17f * t)
    }

    fun span(t: Float) = reach * (.085f + .915f * (t / .154f).smooth()) * (1f - .55f * launch(t))
    fun heading(t: Float) = 12f * cos(8.5f * t) + 17f * ((t - .43f) / .34f).smooth()
}

// The hindwings follow the leading edge. Each downstroke gets shorter as the butterfly leaves.
internal fun fold(t: Float): Float {
    fun beat(start: Float, peak: Float, end: Float) =
        ((t - start) / (peak - start)).smooth() * ((end - t) / (end - peak)).smooth()
    return 1f - (t / .17f).smooth() + beat(.27f, .426f, .57f) +
        .91f * beat(.58f, .688f, .784f) + .82f * beat(.785f, .86f, .94f)
}

/** Project a flexible wing around its hinge. Coordinates correspond to the 384 × 576 wing artwork. */
internal class WingMesh(lowRam: Boolean) {
    val columns = if (lowRam) 6 else 12
    val rows = if (lowRam) 10 else 18
    val colors = IntArray((columns + 1) * (rows + 1))
    val vertices = FloatArray(colors.size * 2)

    fun project(t: Float, side: Float, span: Float) {
        val bank = .16f * sin(12f * t - .5f) + .15f * ((t - .4f) / .36f).smooth()
        val pitch = .14f + .19f * sin(t * 13f)
        val cp = cos(pitch)
        val sp = sin(pitch)
        var index = 0
        for (row in 0..rows) {
            val v = row.toFloat() / rows
            val axial = v * 1.5f - 280f / 384f
            val phase = t - .037f * v
            val angle = .07f + 1.39f * fold(phase) + side * bank
            val lag = 1.39f * (fold(phase - .029f) - fold(phase))
            val band = .4f + .56f * sin(14f * t + v * 2.6f + side)
            val c = cos(angle)
            val s = sin(angle)
            for (col in 0..columns) {
                val u = col.toFloat() / columns
                val bend = u * (.20f * (1f - u) + u * lag)
                val x = side * (u * c - bend * s)
                val z = u * s + bend * c
                val y = cp * axial - sp * z
                val perspective = 3.8f / (3.8f - sp * axial - cp * z)
                vertices[index * 2] = span * x * perspective
                vertices[index * 2 + 1] = span * y * perspective
                // The bright band sweeps over the scales as the surface turns to the light.
                val light = (1f - abs(u - band) * 1.6f).unit()
                val red = (146f + 109f * light).toInt()
                val green = (176f + 79f * light).toInt()
                colors[index++] = (0xff0000ff.toInt() or (red shl 16) or (green shl 8))
            }
        }
    }
}
