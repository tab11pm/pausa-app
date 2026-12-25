package com.tabek.mindfulpause.overlay

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.tabek.mindfulpause.ui.motion.Motion
import com.tabek.mindfulpause.ui.motion.lowMemoryDevice
import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.unit
import com.tabek.mindfulpause.ui.theme.Ice
import com.tabek.mindfulpause.ui.theme.Iris
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*
import kotlin.random.Random

private val space = Color(0xFF03050B)

@Composable
internal fun FallThrough(
    modifier: Modifier,
    active: Boolean,
    motion: Boolean,
    onRevealed: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val time = remember { Animatable(0f) }
    val lowRam = lowMemoryDevice()
    // Generate the disc during the pause. Allocation at release costs most of the fall on slower phones.
    var field by remember(motion, lowRam) { mutableStateOf<ParticleField?>(null) }
    if (motion) LaunchedEffect(lowRam) {
        field = withContext(Dispatchers.Default) {
            ParticleField(if (lowRam) 7000 else 19500)
        }
    }
    val finished by rememberUpdatedState(onRevealed)
    val above by remember { derivedStateOf { time.value < FALL_END } }
    LaunchedEffect(active, motion) {
        if (!active) return@LaunchedEffect
        if (motion) time.animateTo(1f, tween(Motion.DIVE, easing = LinearEasing))
        finished()
    }
    val guard = if (active) Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    } else Modifier
    Box(Modifier.fillMaxSize().then(guard)) {
        if (above) {
            if (active) Box(Modifier.matchParentSize().background(space))
            Box(Modifier.graphicsLayer {
                // Keep the portal shader in screen space while the camera tilts away.
                compositingStrategy = if (active) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                cameraDistance = size.height.coerceAtLeast(1f) * 3f
                val f = (time.value / FALL_END).unit()
                val travel = f * f
                translationY = -size.height * 1.36f * travel
                rotationX = -16f * travel
                rotationZ = -2f * travel
                scaleX = 1f + .22f * travel
                scaleY = scaleX
            }.drawWithCache {
                val shade = Brush.verticalGradient(
                    .78f to space.copy(alpha = 0f), .92f to space.copy(alpha = .46f), 1f to space,
                )
                onDrawWithContent {
                    drawContent()
                    if (time.value > 0f) drawRect(shade, alpha = (time.value / .12f).smooth())
                }
            }.then(modifier), content = content)
        }
        if (active && motion) {
            Box(Modifier.matchParentSize().passage(time.asState(), field, lowRam))
        }
    }
}

private fun Modifier.passage(time: State<Float>, field: ParticleField?, lowRam: Boolean) = drawWithCache {
    val width = size.width
    val height = size.height
    val unit = size.minDimension
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val shades = intArrayOf(0xFFCCD9EE.toInt(), 0xFFE0EEFF.toInt(), 0xFFFFFFFF.toInt())
    val trail = FloatArray(if (lowRam) 52 * 4 else 135 * 4)
    val random = Random(31)
    val dust = FloatArray(trail.size) { random.nextFloat() }
    val rim = Brush.radialGradient(
        0f to space, .69f to space, .731f to Color(0xFF435788), .743f to Ice, .749f to Color.White,
        .765f to Color(0x9543D1FF), .815f to Iris.copy(.24f), 1f to Iris.copy(0f),
        center = Offset.Zero, radius = 1f,
    )
    val mist = Brush.radialGradient(
        0f to Color(0xA7FFFFFF), .18f to Ice.copy(.56f), .45f to Iris.copy(.18f), 1f to Iris.copy(0f),
        center = Offset.Zero, radius = 1f,
    )
    onDrawBehind {
        val t = time.value
        if (t <= 0f || t >= 1f || unit == 0f) return@onDrawBehind
        val frame = DiveFrame(t, width, height)
        val origin = Offset(center.x, frame.horizon)
        val rx = frame.aperture
        val ry = rx * frame.aspect
        if (t >= FALL_END) drawRect(space)
        if (t < .43f) {
            val speed = (t / .23f).smooth() * ((.43f - t) / .16f).smooth()
            val distance = frame.fall * frame.fall
            var used = 0
            for (i in dust.indices step 4) {
                val parallax = .4f + 1.8f * dust[i + 2]
                val x = center.x + width * (dust[i] - .5f) * (1f + distance * .2f)
                val y = height * ((dust[i + 1] + 3f - distance * parallax) % 1f)
                trail[used++] = x
                trail[used++] = y
                trail[used++] = x - (x - center.x) * .02f * speed
                trail[used++] = y + height * (.015f + dust[i + 3] * .04f) * parallax * speed
            }
            paint.color = 0xFFB7D6FF.toInt()
            paint.strokeWidth = max(.7f, unit * .0014f)
            paint.alpha = (135 * speed).toInt()
            drawIntoCanvas { it.nativeCanvas.drawLines(trail, 0, used, paint) }
        }
        if (t < .16f) return@onDrawBehind
        val intensity = ((t - .16f) / .145f).smooth()
        if (field != null) {
            field.project(frame, width, height)
            drawIntoCanvas { canvas ->
                for (i in shades.indices) {
                    paint.color = shades[i]
                    paint.strokeWidth = max(.9f, unit * (.00155f + i * .00044f) * if (lowRam) 1.35f else 1f)
                    paint.alpha = ((152 + 51 * i) * intensity).toInt()
                    canvas.nativeCanvas.drawLines(field.lines[i], 0, field.lengths[i], paint)
                }
            }
        }
        val glow = intensity * ((.60f - t) / .28f).smooth()
        if (glow > 0f) translate(origin.x, origin.y) {
            scale(width * .86f, unit * (.075f + frame.pitch * .5f), Offset.Zero) {
                drawCircle(mist, 1f, Offset.Zero, glow * .57f)
            }
        }
        val edge = rx / .745f + unit * .068f * ((t - .47f) / .20f).smooth() *
            ((.85f - t) / .20f).smooth()
        if (edge > 0f) translate(origin.x, origin.y) {
            scale(edge, edge * frame.aspect, Offset.Zero) {
                drawCircle(rim, 1f, Offset.Zero, ((1f - t) / .09f).smooth())
            }
        }
        // Clear just the window's translucent surface, leaving the app beneath it live.
        if (rx > 0f) drawOval(
            Color.Transparent, origin - Offset(rx, ry), Size(rx * 2f, ry * 2f),
            blendMode = BlendMode.Clear,
        )
    }
}
