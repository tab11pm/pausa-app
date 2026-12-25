package com.tabek.mindfulpause.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.tabek.mindfulpause.R
import com.tabek.mindfulpause.ui.theme.*
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

@Composable
internal fun HomePortal(count: Int, modifier: Modifier) {
    val mark = ImageBitmap.imageResource(R.drawable.pause_mark)
    val motion = motionEnabled()
    // Remember the landing when the lazy header leaves the viewport.
    var landed by rememberSaveable { mutableStateOf(false) }
    val lift = remember { Animatable(if (motion && !landed) 0f else 1f) }
    val wave = remember { Animatable(1f) }
    var previous by remember { mutableIntStateOf(count) }
    var direction by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(motion) {
        if (motion && !landed) {
            withFrameMillis { }
            lift.animateTo(1f, tween(1050, easing = LinearEasing))
        } else lift.snapTo(1f)
        landed = true
    }
    LaunchedEffect(count, motion) {
        val delta = count - previous
        previous = count
        if (!motion) wave.snapTo(1f)
        else if (landed && delta != 0) {
            direction = if (delta > 0) 1f else -1f
            wave.snapTo(0f)
            wave.animateTo(1f, tween(720, easing = LinearEasing))
        }
    }
    Spacer(modifier.drawWithCache {
        val rim = PortalRim()
        val lip = Path()
        val light = Brush.radialGradient(
            listOf(Iris.copy(.53f), Iris.copy(.18f), Iris.copy(0f)), Offset.Zero, 1f,
        )
        val beam = Brush.radialGradient(
            listOf(Ice, Lagoon.copy(.34f), Iris.copy(0f)), Offset.Zero, 1f,
        )
        val random = Random(21)
        val dust = List(48) { Offset(random.nextFloat() - .5f, random.nextFloat() - .5f) }
        val span = size.minDimension
        val origin = size.center + Offset(0f, span * .24f)
        val tilt = -8f
        val sign = (span * .69f).toInt()
        val markSize = IntSize(sign, sign)
        val markCorner = IntOffset(-sign / 2, -sign / 2)
        onDrawBehind {
            val t = lift.value
            val p = wave.value
            val liftOff = ((t - .08f) / .64f).smooth()
            val settle = ((t - .72f) / .28f).smooth()
            val response = sin(PI.toFloat() * p) * (1f - p) * direction
            val open = .38f + .62f * (t / .39f).smooth()
            val rx = span * (.401f + .04f * response) * open
            val ry = span * (.105f + .072f * (1f - liftOff)) * open
            val phase = .82f * t + .74f + .3f * response
            translate(origin.x, origin.y) {
                scale(span * .84f, span * .30f, Offset.Zero) { drawCircle(light, 1f, Offset.Zero) }
                for ((i, dot) in dust.withIndex()) {
                    val drift = .24f * (1f - t) + .18f * response
                    val point = Offset(dot.x * 1.1f, dot.y - .24f + drift * (i % 3 - 1)) * span
                    val radius = (.002f + (i % 7) * .00056f) * span
                    drawCircle(if (i % 3 == 0) Lagoon else Ice, radius, point, (.28f + kotlin.math.abs(response)) * open)
                }
                rotate(tilt, Offset.Zero) {
                    with(rim) { draw(rx, ry, phase, open) }
                    if (p < 1f) scale(1f, .29f, Offset.Zero) {
                        val radius = if (direction > 0) 1f + .38f * p else 1.3f - .3f * p
                        drawCircle(Ice, rx * radius, Offset.Zero, kotlin.math.abs(response),
                            style = Stroke(span * .008f))
                    }
                }
                // The near lip masks the prism until it actually clears the aperture.
                lip.rewind()
                lip.arcTo(Rect(Offset(-rx, -ry), Size(rx * 2f, ry * 2f)), 0f, 180f, true)
                lip.lineTo(rx, span)
                lip.lineTo(-rx, span)
                lip.close()
                rotate(tilt, Offset.Zero) {
                    clipPath(lip, ClipOp.Difference) {
                        val z = .28f + .78f * liftOff - .06f * settle
                        val y = .23f - .57f * liftOff + .028f * settle - .07f * response
                        translate(top = span * y) {
                            rotate(-tilt - 25f * (1f - liftOff) + 7f * response, Offset.Zero) {
                                scale(z, z, Offset.Zero) {
                                    drawImage(mark, dstOffset = markCorner, dstSize = markSize,
                                        filterQuality = FilterQuality.Medium)
                                }
                            }
                        }
                    }
                    scale(rx * .83f, ry * .45f, Offset.Zero) {
                        drawCircle(beam, 1f, Offset.Zero, .24f + .6f * (1f - liftOff) + .2f * response)
                    }
                }
            }
        }
    })
}
