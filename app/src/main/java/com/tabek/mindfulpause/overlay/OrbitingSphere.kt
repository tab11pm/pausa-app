package com.tabek.mindfulpause.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.unit
import com.tabek.mindfulpause.ui.theme.Ice
import com.tabek.mindfulpause.ui.theme.Midnight
import kotlin.math.*

internal class OrbitingSphere(lowRam: Boolean) {
    private val field = OrbitField(lowRam)
    private val colors = arrayOf(
        Color(0xFF3385E0), Color(0xFFFFE56B), Color(0xFFF12F52), Color.White, Color(0xFFFF883C),
    )
    private val ink = Paint().apply {
        style = PaintingStyle.Stroke
        strokeCap = StrokeCap.Round
    }
    private val opening = Brush.radialGradient(
        .59f to Midnight.copy(alpha = 0f), .87f to Midnight.copy(alpha = .84f), 1f to Midnight,
        center = Offset.Zero, radius = 1f,
    )
    private val flash = Brush.radialGradient(
        0f to Color.White, .08f to Color(0xFFFFF2CC), .2f to Color(0xAEFF9648),
        .42f to Color(0x42E83C68), .72f to Color(0x183C78FD), 1f to Color.Transparent,
        center = Offset.Zero, radius = 1f,
    )

    fun DrawScope.drawOrbit(ms: Float, originY: Float): Float {
        field.update(ms)
        val y = originY + (size.height * .48f - originY) * field.lift
        val r = size.minDimension * .352f
        val burst = field.burst
        val reveal = (burst / .51f).unit()
        if (burst == 0f) drawRect(Midnight, alpha = (ms / OrbitField.COVER).smooth())
        translate(center.x, y) {
            if (reveal > 0f && reveal < 1f) {
                // A transparent centre lets the launcher show through the outward-moving edge.
                val edge = 1f + size.maxDimension * 1.28f * reveal * sqrt(reveal)
                scale(edge, edge, Offset.Zero) {
                    drawRect(opening, Offset(-size.width / edge, -y / edge),
                        Size(size.width * 2f / edge, size.height / edge))
                }
            }
            val spark = (field.squeeze * .56f + .44f * (burst * 22f).unit()) * (1f - (burst / .52f).smooth())
            if (spark > 0f) {
                val size = r * (.45f + 3.6f * reveal)
                scale(size, size, Offset.Zero) { drawCircle(flash, 1f, Offset.Zero, spark) }
            }
            if (ms > 52f) drawRings(r, ((ms - 52f) / 100f).smooth())
            if (burst > 0f && burst < .42f) {
                val wave = burst / .42f
                ink.color = Ice
                ink.alpha = .75f * (1f - wave).pow(2)
                ink.strokeWidth = r * (.006f + .029f * (1f - wave))
                drawIntoCanvas { it.drawCircle(Offset.Zero, r * (.18f + 1.55f * wave * (2f - wave)), ink) }
            }
        }
        return y
    }

    private fun DrawScope.drawRings(r: Float, visibility: Float) {
        drawIntoCanvas { canvas ->
            for (ring in field.rings) {
                val x = ring.x * r
                val y = ring.y * r
                ink.color = colors[ring.shade]
                ink.alpha = ring.alpha * visibility
                ink.strokeWidth = max(1f, r * ring.stroke)
                if (field.burst > 0f) {
                    val u = field.burst
                    val trail = .54f + .064f * ring.shade
                    ink.alpha *= (u * 8f).unit() * .82f
                    val fleck = Offset(x * trail - y * u * .28f, y * trail + x * u * .28f)
                    canvas.drawLine(fleck, fleck * (1.015f + .012f * ring.shade), ink)
                    ink.alpha = ring.alpha * visibility
                }
                if (ring.trail > 0f) {
                    canvas.drawLine(Offset(x, y) * (1f - ring.trail), Offset(x, y), ink)
                }
                if (ring.major > 0f) {
                    val a = max(.5f, ring.minor * r)
                    val b = ring.major * r
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.rotate(ring.angle)
                    canvas.drawOval(-a, -b, a, b, ink)
                    canvas.restore()
                }
            }
        }
    }
}
