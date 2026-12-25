package com.tabek.mindfulpause.ui.motion

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.tabek.mindfulpause.ui.theme.*
import kotlin.math.*

internal fun capsuleRim(morph: Float) = 181f - 31f * morph
private const val R = 59f

// A fixed design space keeps glass, coins and particles on the same projection.
internal fun DrawScope.inScene(block: DrawScope.() -> Unit) {
    val factor = min(size.width / 344f, size.height / 300f)
    translate(center.x, center.y) {
        scale(factor, factor, Offset.Zero) { translate(0f, -150f, block) }
    }
}

internal class CoinPainter(private val inCapsule: Boolean = false) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = 18f
    }
    private val rim = Brush.linearGradient(
        listOf(Ice, Color(0xFF404763), Midnight, Ice, Midnight), Offset(-32f,-24f), Offset(26f,32f)
    )
    private val face = Brush.verticalGradient(listOf(Color(0xFF495373), Midnight), -32f, 32f)
    private val shine = Brush.linearGradient(
        listOf(Color.White.copy(.42f), Color.White.copy(0f), Color.White.copy(.12f)),
        Offset(-18f,-24f), Offset(12f,25f),
    )

    fun DrawScope.coin(art: AppArt, yaw: Float = 0f, pitch: Float = 0f, stack: Int = 0) {
        val width = max(.065f, abs(cos(yaw)))
        val depth = 9 * sin(yaw)
        val height = 1 - .68f*pitch
        val count = if (stack > 0) 3 else 1
        for (i in count-1 downTo 0) {
            translate(i*3f, -i*6f) {
                for (edge in 4 downTo 0 step (if (inCapsule) 2 else 1)) {
                    translate(depth*edge*.25f, (2f+7f*pitch)*edge*.25f) {
                        scale(width, height, Offset.Zero) {
                            drawCircle(rim, 32f, Offset.Zero)
                            if (edge != 0) drawCircle(Midnight.copy(.68f), 30f, Offset.Zero)
                        }
                    }
                }
                if (i == 0) scale(width, height, Offset.Zero) {
                    drawCircle(face, 29f, Offset.Zero)
                    if (inCapsule) drawCircle(art.tint, 28f, Offset.Zero, .18f)
                    drawCircle(art.tint.copy(.44f), 28f, Offset.Zero, style = Stroke(1f))
                    val image = art.icon
                    if (image != null && stack == 0) {
                        val ratio = (if (inCapsule) 56f else 48f) / max(image.width, image.height)
                        val w = (image.width*ratio).roundToInt().coerceAtLeast(1)
                        val h = (image.height*ratio).roundToInt().coerceAtLeast(1)
                        drawImage(image, dstOffset = IntOffset(-w/2,-h/2), dstSize = IntSize(w,h),
                            filterQuality = FilterQuality.Medium)
                    } else {
                        val label = if (stack > 0) "+$stack" else art.label.take(1).uppercase()
                        paint.textSize = min(21f, 65f/label.length.coerceAtLeast(1))
                        drawContext.canvas.nativeCanvas.drawText(label, 0f, paint.textSize*.35f, paint)
                    }
                    drawCircle(shine, 30f, Offset.Zero)
                    drawArc(Color.White.copy(.85f), 205f, 76f, false, Offset(-31f,-31f), Size(62f,62f), style = Stroke(1.2f))
                }
            }
        }
    }
}

private class Glass {
    val shell = Path().apply {
        moveTo(-R, 0f)
        lineTo(-R, 38f)
        cubicTo(-R, 119f, R, 119f, R, 38f)
        lineTo(R, 0f)
        cubicTo(36f, 16f, -36f, 16f, -R, 0f)
        close()
    }
    val wall = Brush.horizontalGradient(
        0f to Ice.copy(.47f), .06f to Iris.copy(.26f), .13f to Ice.copy(.38f),
        .24f to Ice.copy(.07f), .62f to Ice.copy(.025f), .88f to Lagoon.copy(.13f),
        .97f to Ice.copy(.42f), 1f to Iris.copy(.28f), startX = -R, endX = R,
    )
    val bevel = Brush.horizontalGradient(
        listOf(Ice, Iris, Color.White, Color(0xFF4239B8), Lagoon, Ice), -R, R
    )
    val reflection = Brush.verticalGradient(listOf(Color.White.copy(.8f), Ice.copy(0f)), 16f, 67f)
    val pool = Brush.radialGradient(listOf(Iris.copy(.45f), Iris.copy(0f)), Offset.Zero, 116f)
    val highlight = Path().apply {
        moveTo(-48f, 24f)
        cubicTo(-47f, 66f, -38f, 68f, -30f, 73f)
    }
    fun DrawScope.half() {
        drawPath(shell, wall)
        drawPath(shell, bevel, alpha = .68f, style = Stroke(1.2f))
        drawPath(highlight, reflection, style = Stroke(4f, cap = StrokeCap.Round))
        drawArc(Ice.copy(.67f), 18f, 37f, false, Offset(-54f,-18f), Size(108f,110f), style = Stroke(1.5f))
        drawOval(Ice.copy(.2f), Offset(-R,-12f), Size(2*R,24f), style = Stroke(1.2f))
    }
}

@Composable
internal fun Capsule(
    items: List<AppArt>, timing: CollectionTiming,
    time: () -> Float, morph: () -> Float, modifier: Modifier,
) {
    val glass = remember { Glass() }
    val coins = remember { CoinPainter(inCapsule = true) }
    val flights = remember(timing) { Array(timing.slots) { CoinFlight(timing, it) } }
    Canvas(modifier) {
        inScene {
            val ms = time()
            val show = (ms/Motion.APPEAR).smooth()
            for (flight in flights) flight.update(ms)
            val closing = ((ms-timing.closing)/Motion.CLOSE).unit()
            val drop = closing * closing * (2f - closing)
            val p = morph()
            val y = capsuleRim(p) + 13*(1-show)
            val rx = R + 39*p
            val ry = 12 + 86*p
            with(glass) {
                translate(0f, y + 101f) {
                    scale(1f, .16f, Offset.Zero) { drawCircle(pool,116f,Offset.Zero,show) }
                    drawOval(Midnight.copy(.78f),Offset(-57f,-5f), Size(114f,10f))
                }
                // Separate the rear orbit from the stack with the back wall of the bowl.
                for (layer in 0..2) {
                    if (layer == 1) translate(0f, y) {
                        drawPath(shell, Midnight.copy(.84f))
                        drawOval(bevel, Offset(-R,-12f),Size(2*R,24f), alpha = .48f, style = Stroke(3f))
                        drawOval(Iris.copy(.18f), Offset(-R,-12f),Size(2*R,24f))
                    }
                    if (layer == 2) {
                        translate(0f, y) { half() }
                        drawArc(bevel, 0f, 180f, false, Offset(-rx,y-ry), Size(rx*2,ry*2),
                            style = Stroke(5f*(1-p)+.6f))
                    }
                    for (index in flights.indices) {
                        // Stack from the bottom up, but keep the next app in front on its approach.
                        val i = if (layer == 1) index else flights.lastIndex - index
                        val flight = flights[i]
                        if (flight.layer != layer) continue
                        val size = (flight.scale * show).coerceAtLeast(.001f)
                        translate(flight.x, y + flight.y) {
                            rotate(flight.tilt, Offset.Zero) {
                                scale(size, size, Offset.Zero) {
                                    with(coins) { coin(items[i], flight.yaw, flight.pitch, flight.stack) }
                                }
                            }
                        }
                    }
                }
                translate((1-drop)*14f, y - (1-drop)*(77f+12f*(1-show))) {
                    rotate((1-drop)*(9f + 2f*sin(ms*.005f)), Offset.Zero) {
                        scale(1f,-1f,Offset.Zero) { half() }
                    }
                }
                if (closing > 0) {
                    drawOval(bevel, Offset(-rx,y-ry), Size(rx*2,ry*2), style = Stroke(2f))
                    val angle = (1-closing)*PI.toFloat()
                    translate(cos(angle)*rx, y + sin(angle)*ry) {
                        scale(.34f,.15f,Offset.Zero) { drawCircle(pool,116f,Offset.Zero) }
                        drawCircle(Color.White, 3f, Offset.Zero)
                    }
                }
            }
        }
    }
}
