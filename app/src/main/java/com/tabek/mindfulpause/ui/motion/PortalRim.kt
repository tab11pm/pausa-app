package com.tabek.mindfulpause.ui.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.*
import com.tabek.mindfulpause.ui.theme.Ice
import com.tabek.mindfulpause.ui.theme.Iris

/** Draw at the local origin so the overlay and home can share the same optics. */
internal class PortalRim {
    private val cyan = Color(0xFF52EBFF)
    private val tunnel = Brush.radialGradient(
        0f to Color(0xFF080825), .37f to Color(0xFF181447), .51f to Color(0xFF4F3CAF),
        .603f to Iris, .632f to Ice, .646f to Color.White, .67f to cyan.copy(.74f),
        .75f to Iris.copy(.33f), 1f to Iris.copy(0f), center = Offset.Zero, radius = 1.55f,
    )
    private val flow = Brush.sweepGradient(
        0f to cyan.copy(0f), .22f to cyan.copy(.44f), .32f to Color.White,
        .34f to Ice.copy(0f), .68f to Iris.copy(.1f), .89f to Ice, 1f to cyan.copy(0f),
        center = Offset.Zero,
    )
    private val crest = Stroke(.045f)
    private val thread = Stroke(.013f)

    fun DrawScope.draw(rx: Float, ry: Float, phase: Float, light: Float) {
        scale(rx, ry, Offset.Zero) {
            drawCircle(tunnel, 1.55f, Offset.Zero, light)
            // Parallax inside the throat. The inner highlights lag the outer current.
            for (i in 0..3) {
                val r = .57f + .135f * i
                rotate(phase * (195f + 84f * i) - 53f * i, Offset.Zero) {
                    drawCircle(flow, r, Offset.Zero, light * (.28f + i * .23f), style = crest)
                    drawCircle(flow, r + .065f, Offset.Zero, light, style = thread)
                }
            }
        }
    }
}
