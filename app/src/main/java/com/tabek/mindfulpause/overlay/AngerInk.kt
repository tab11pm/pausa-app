package com.tabek.mindfulpause.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.tabek.mindfulpause.ui.motion.smooth
import kotlin.math.sin

// Draw in the portrait's 627 px coordinates so the marks follow its tilt and perspective.
internal class AngerInk {
    private val blue = Color(0xFF35D4FF)
    private val shade = Color(0x77063162)
    private val marker = Stroke(15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val edge = Stroke(18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val fragment = Path()

    private fun stroke(build: Path.() -> Unit) = PathMeasure().apply {
        setPath(Path().apply(build), false)
    }

    private val crease = stroke {
        moveTo(-61f, -13f)
        cubicTo(-24f, -9f, -12f, -20f, -12f, -57f)
    }
    private val leftBolt = stroke {
        moveTo(147f, 268f)
        quadraticTo(74f, 240f, 42f, 141f)
        lineTo(103f, 169f)
        quadraticTo(54f, 101f, 42f, 32f)
        lineTo(102f, 78f)
        quadraticTo(81f, 20f, 95f, -52f)
        lineTo(151f, 14f)
    }
    private val rightBolt = stroke {
        moveTo(498f, 232f)
        quadraticTo(553f, 202f, 586f, 111f)
        lineTo(533f, 138f)
        lineTo(580f, 13f)
        lineTo(514f, 69f)
        quadraticTo(540f, 2f, 521f, -61f)
        lineTo(468f, 21f)
    }
    private val tangle = stroke {
        moveTo(135f, 63f)
        cubicTo(44f, 1f, 241f, -88f, 295f, -23f)
        cubicTo(338f, 35f, 163f, 72f, 198f, 11f)
        cubicTo(246f, -67f, 481f, -56f, 423f, 12f)
        cubicTo(398f, 48f, 279f, 16f, 360f, -22f)
        quadraticTo(477f, -76f, 519f, 23f)
    }

    private fun DrawScope.trace(path: PathMeasure, t: Float) {
        if (t <= 0f || t >= 1f) return
        val tail = ((t - .61f) / .39f).smooth()
        val tip = (t / .39f).smooth()
        fragment.rewind()
        if (!path.getSegment(tail * path.length, tip * path.length, fragment, true)) return
        drawPath(fragment, shade, style = edge)
        drawPath(fragment, blue, style = marker)
    }

    private fun DrawScope.temper(x: Float, y: Float, t: Float) {
        if (t !in 0f..1f) return
        val strain = sin(t * 8f) * .15f
        translate(x, y) {
            rotate(-17f + 32f*strain, Offset.Zero) {
                scale(1f + strain, 1f - strain, Offset.Zero) {
                    repeat(4) { i ->
                        rotate(i * 90f, Offset.Zero) { trace(crease, t * 1.16f - i*.05f) }
                    }
                }
            }
        }
    }

    private fun DrawScope.ray(from: Offset, to: Offset, t: Float) {
        if (t <= 0f || t >= 1f) return
        val d = to - from
        val base = from + d * ((t - .36f) / .64f).smooth()
        val end = from + d * (t / .52f).smooth()
        drawLine(shade, base, end, 16f, StrokeCap.Round)
        drawLine(blue, base, end, 13f, StrokeCap.Round)
    }

    private fun DrawScope.shout(t: Float) {
        if (t !in 0f..1.12f) return
        ray(Offset(233f, 372f), Offset(102f, 339f), t)
        ray(Offset(224f, 428f), Offset(74f, 448f), t-.06f)
        ray(Offset(258f, 484f), Offset(151f, 566f), t-.1f)
        ray(Offset(509f, 372f), Offset(595f, 332f), t-.02f)
        ray(Offset(522f, 428f), Offset(608f, 439f), t-.1f)
        ray(Offset(509f, 479f), Offset(578f, 551f), t-.04f)
    }

    fun DrawScope.drawMarks(ms: Int) {
        temper(146f, 139f, (ms - 140) / 315f)
        shout((ms - 341) / 212f)
        val peak = (ms - 470) / 395f
        if (peak in 0f..1.05f) {
            // Hold each hand-drawn pose for a few frames while the ink travels continuously.
            val bend = if (ms / 66 % 2 == 0) 3.5f else -2.5f
            rotate(bend, Offset(147f, 268f)) { trace(leftBolt, peak) }
            rotate(-bend, Offset(498f, 232f)) { trace(rightBolt, peak - .05f) }
            ray(Offset(257f, 25f), Offset(220f, -63f), peak-.14f)
            ray(Offset(314f, 5f), Offset(316f, -75f), peak-.21f)
            ray(Offset(377f, 16f), Offset(409f, -67f), peak-.17f)
        }
        trace(tangle, (ms - 790) / 292f)
        temper(499f, 142f, (ms - 965) / 392f)
        shout((ms - 1010) / 232f)
    }
}
