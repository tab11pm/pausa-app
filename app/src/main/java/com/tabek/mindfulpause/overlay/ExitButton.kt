package com.tabek.mindfulpause.overlay

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.ui.motion.*
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.*

// The point of light drops from below the chin into the liquid.
internal fun Modifier.exitSpark(gleam: State<Float>) = drawWithCache {
    val side = min(size.width, size.height * .76f)
    val from = size.center + Offset(.12f, .41f) * side
    val to = Offset(size.width * .14f, size.height + 44.dp.toPx())
    val glow = Brush.radialGradient(listOf(Color(0xFF52EBFF), Color.Transparent), Offset.Zero, 23.dp.toPx())
    val dot = 3.6.dp.toPx()
    onDrawWithContent {
        drawContent()
        val progress = gleam.value / .36f
        if (progress in .001f..1.24f && size.height - from.y > 44.dp.toPx()) {
            for (i in 12 downTo 0) {
                val u = progress - i*.02f
                if (u !in 0f..1f) continue
                val head = Offset(from.x + (to.x-from.x)*u.smooth(), from.y + (to.y-from.y)*u*u)
                val strength = (1f - i/13f) * (u*6f).smooth()
                if (i == 0) translate(head.x, head.y) { drawCircle(glow, 23.dp.toPx(), Offset.Zero, strength) }
                drawCircle(if (i == 0) Color.White else Lagoon, dot*strength, head, strength)
            }
        }
    }
}

@Composable
private fun rememberLiquid(
    running: Boolean, gleam: State<Float>, press: State<Float>,
): State<ImageBitmap?> {
    val lowRam = lowMemoryDevice()
    val frame = remember { mutableStateOf<ImageBitmap?>(null) }
    val active by rememberUpdatedState(running)
    LaunchedEffect(lowRam) {
        val waves = LiquidWaves(if (lowRam) 32 else 44)
        // Keep the worker away from the texture being presented by RenderThread.
        val buffers = Array(3) { Bitmap.createBitmap(waves.width, waves.height, Bitmap.Config.ARGB_8888) }
        val textures = buffers.map { it.asImageBitmap() }
        var index = 0
        fun publishPixels() {
            buffers[index].setPixels(waves.pixels, 0, waves.width, 0, 0, waves.width, waves.height)
            buffers[index].prepareToDraw()
        }
        // Fill the pool during the flight, before the button becomes visible.
        withContext(Dispatchers.Default) {
            repeat(30) { waves.step(1f / 30f) }
            publishPixels()
        }
        frame.value = textures[index]
        while (isActive) {
            snapshotFlow { active }.first { it }
            var last = withFrameMillis { it }
            while (active && isActive) {
                val now = withFrameMillis { it }
                if (now - last < if (lowRam) 44L else 25L) continue
                val impact = waveProgress(gleam.value)
                val pressure = press.value
                index = (index + 1) % buffers.size
                withContext(Dispatchers.Default) {
                    waves.step((now - last) * .001f, impact, pressure)
                    publishPixels()
                }
                last = now
                frame.value = textures[index]
            }
        }
    }
    return frame
}

private fun waveProgress(gleam: Float) = ((gleam - .3f) / .68f).unit()

@Composable
internal fun ExitButton(
    arrived: Boolean, motion: Boolean, gleam: State<Float>,
    reward: ExitReward? = null, onExit: () -> Unit,
) = WithoutPressRipple {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = animateFloatAsState(
        if (pressed && motion) 1f else 0f,
        if (pressed) tween(Motion.PRESS, easing = LinearOutSlowInEasing) else spring(.7f, 520f),
        label = "Нажатие на выход",
    )
    val pool = if (motion) rememberLiquid(arrived, gleam, press) else null
    val charge = if (reward == null) Modifier else with(reward) { Modifier.charge(press) }
    Button(
        onClick = {
            reward?.pressure = press.value.unit()
            onExit()
        },
        interactionSource = interaction,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp)
            .then(charge)
            .graphicsLayer {
                translationY = 4.dp.toPx() * press.value
                scaleX = 1f - .024f * press.value
                scaleY = 1f - .06f * press.value
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val r = h / 2
                val corner = CornerRadius(r)
                val bounds = Rect(Offset.Zero, size)
                val lip = 2.5.dp.toPx()
                val shape = Path().apply { addRoundRect(RoundRect(bounds, corner)) }
                val lens = Path().apply { addRoundRect(RoundRect(bounds.deflate(lip), CornerRadius(r-lip))) }
                val halo = Brush.radialGradient(listOf(Iris.copy(.38f), Iris.copy(0f)), Offset.Zero, w*.64f)
                val still = Brush.linearGradient(
                    0f to Color(0xFF3287CF), .45f to Color(0xFF3141A6), 1f to Color(0xFF685BDD),
                )
                val ripple = Brush.radialGradient(
                    0f to Color.Transparent, .54f to Color.Transparent, .83f to Color(0x3048D9FF),
                    .89f to Color(0x50DDFFFF), 1f to Color.Transparent,
                    center = Offset.Zero, radius = 1f,
                )
                val polish = Brush.verticalGradient(
                    0f to Color.White.copy(.28f), .14f to Ice.copy(.09f),
                    .46f to Ice.copy(0f), .86f to Midnight.copy(.08f), 1f to Ice.copy(.16f),
                )
                val shade = Brush.radialGradient(
                    0f to Midnight.copy(.46f), .62f to Midnight.copy(.43f),
                    1f to Midnight.copy(0f), center = Offset.Zero, radius = 1f,
                )
                val rim = Brush.linearGradient(
                    0f to Ice.copy(.76f), .24f to Ice.copy(.31f), .62f to Ice.copy(.45f),
                    .84f to Lagoon.copy(.36f), 1f to Ice.copy(.72f),
                )
                val labelRadius = max(w*.39f, 27.sp.toPx()*2.9f)
                val baseSize = IntSize(w.roundToInt(), h.roundToInt())
                onDrawBehind {
                    val push = press.value
                    translate(center.x, center.y + h*.14f) {
                        scale(1f, h*1.28f/w, Offset.Zero) {
                            drawCircle(halo, w*.64f, Offset.Zero, .9f - push*.5f)
                        }
                    }
                    drawRoundRect(Midnight.copy(.68f), Offset(0f, lip*(1f-push)), size, corner)
                    drawRoundRect(still, cornerRadius = corner)
                    clipPath(shape) {
                        pool?.value?.let { image ->
                            val src = IntSize(image.width - 2, image.height - 2)
                            drawImage(image, IntOffset(1,1), src, IntOffset.Zero, baseSize)
                            // The outer bevel and the centre of the lens refract at different angles.
                            val dx = (w * (.044f - .025f * push)).roundToInt()
                            val dy = (h * (.09f - .055f * push)).roundToInt()
                            clipPath(lens) {
                                drawImage(image, IntOffset(1,1), src, IntOffset(-dx,-dy),
                                    IntSize(baseSize.width + 2*dx, baseSize.height + 2*dy))
                            }
                            val t = waveProgress(gleam.value)
                            if (t > 0f && t < 1f) {
                                val radius = w * (.025f + t * (.52f - .24f*t))
                                translate(w * .14f, h*.46f) {
                                    scale(radius, radius*.77f, Offset.Zero) {
                                        drawCircle(ripple, 1f, Offset.Zero, 1f-t)
                                    }
                                }
                            }
                        }
                        drawRect(polish)
                        translate(center.x, center.y) {
                            scale(labelRadius, h*.88f, Offset.Zero) { drawCircle(shade, 1f, Offset.Zero) }
                        }
                    }
                    drawPath(lens, Ice.copy(.12f), style = Stroke(.6.dp.toPx()))
                    drawRoundRect(rim, cornerRadius = corner, style = Stroke(1.dp.toPx()))
                }
            },
    ) {
        Text("Выйти", fontWeight = FontWeight.Bold, fontSize = 27.sp, letterSpacing = (-.6).sp,
            style = TextStyle(shadow = Shadow(Midnight.copy(.7f), Offset(0f, 1.5f), 5f)))
    }
}
