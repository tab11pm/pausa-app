package com.tabek.mindfulpause.overlay

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.tabek.mindfulpause.R
import com.tabek.mindfulpause.ui.motion.Motion
import com.tabek.mindfulpause.ui.motion.lowMemoryDevice
import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.unit
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

@Composable
internal fun rememberExitReward(): ExitReward {
    val density = LocalDensity.current.density
    val lowRam = lowMemoryDevice()
    val reward = remember(density, lowRam) { ExitReward(density, lowRam) }
    if (Motion.ORBIT_EXIT) return reward
    val resources = LocalContext.current.resources
    LaunchedEffect(reward, resources) {
        reward.wing = withContext(Dispatchers.IO) {
            BitmapFactory.decodeResource(resources, R.drawable.exit_wing, BitmapFactory.Options().apply {
                inSampleSize = if (lowRam) 2 else 1
            })?.apply { prepareToDraw() }
        }
    }
    return reward
}

// Keep the same particle buffers, paths and brushes across the switch to the transparent window.
internal class ExitReward(density: Float, private val lowRam: Boolean) {
    private val light = RewardLight(lowRam, density)
    private val butterfly by lazy(LazyThreadSafetyMode.NONE) { Butterfly(lowRam) }
    private val orbit = if (Motion.ORBIT_EXIT) OrbitingSphere(lowRam) else null
    private val orbitTime = Animatable(0f)
    val showPause by derivedStateOf { Motion.ORBIT_EXIT && orbitTime.value < OrbitField.COVER }
    var wing: Bitmap? = null
    private var bounds = Rect.Zero
    var pressure = 0f

    fun Modifier.charge(press: State<Float>) = this
        .onGloballyPositioned { bounds = it.boundsInRoot() }
        .drawWithContent {
            drawContent()
            val p = press.value.unit()
            if (p > 0f && orbitTime.value == 0f) translate(center.x, center.y) {
                with(light) { gather(size.width, size.height, p, 0f) }
            }
        }

    @Composable
    fun PlayOrbit(onBurst: () -> Unit, onDone: () -> Unit) {
        val burst by rememberUpdatedState(onBurst)
        val finish by rememberUpdatedState(onDone)
        LaunchedEffect(Unit) {
            if (!bounds.isEmpty && orbit != null) {
                var opened = false
                orbitTime.animateTo(Motion.EXIT_REWARD.toFloat(), tween(Motion.EXIT_REWARD, easing = LinearEasing)) {
                    if (!opened && value >= Motion.ORBIT_BURST) {
                        opened = true
                        burst()
                    }
                }
            }
            finish()
        }
        Box(Modifier.fillMaxSize().zIndex(1f).pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent().changes.forEach { it.consume() }
            }
        }.drawBehind {
            val sphere = orbit ?: return@drawBehind
            val ms = orbitTime.value
            val origin = bounds.top - 9f * density
            val y = with(sphere) { drawOrbit(ms, origin) }
            if (ms < 270f) translate(bounds.center.x, bounds.center.y) {
                with(light) { gather(bounds.width, bounds.height, pressure, ms / Motion.ORBIT_BURST, 0f, y - origin) }
            }
        })
    }

    @Composable
    fun Play(onDone: () -> Unit) {
        val progress = remember { Animatable(0f) }
        val finish by rememberUpdatedState(onDone)
        LaunchedEffect(Unit) {
            if (!bounds.isEmpty && wing != null) progress.animateTo(1f, tween(Motion.EXIT_REWARD, easing = LinearEasing))
            finish()
        }
        Box(Modifier.fillMaxSize().drawWithCache {
            val flight = ButterflyFlight(size.width, size.height, bounds.top - density * 9f, density)
            onDrawBehind {
                val image = wing ?: return@onDrawBehind
                val t = progress.value
                translate(bounds.center.x, bounds.center.y) {
                    with(light) {
                        gather(bounds.width, bounds.height, pressure, t, flight.x(t), flight.y(t))
                    }
                }
                translate(bounds.center.x, flight.originY) {
                    with(butterfly) { fly(image, flight, t) }
                }
            }
        })
    }
}

private class Butterfly(private val lowRam: Boolean) {
    private val mesh = WingMesh(lowRam)
    private val paint = AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG or AndroidPaint.ANTI_ALIAS_FLAG)
    private val underlight = Brush.radialGradient(
        0f to Color(0x920E3B7D), .34f to Color(0x5C478FEC), .56f to Color(0x2B4B8FED),
        .80f to Color(0x0B4977E0), 1f to Color(0x003F6AF8),
        center = Offset.Zero, radius = 1f,
    )
    private val wake = Brush.radialGradient(
        0f to Color(0xFFBCEEFF), .24f to Color(0xA559C2FF), .58f to Color(0x383B86E8),
        1f to Color(0x003F6AF8), center = Offset.Zero, radius = 1f,
    )
    private val body = Path().apply {
        moveTo(0f, -.118f)
        cubicTo(-.056f, -.117f, -.018f, .14f, 0f, .198f)
        cubicTo(.018f, .14f, .056f, -.117f, 0f, -.118f)
    }
    private val shell = Brush.horizontalGradient(
        listOf(Midnight, Ice, Color(0xFF406C9B), Midnight), -.031f, .031f
    )
    private val antenna = Path().apply {
        moveTo(-.01f, -.095f)
        quadraticTo(-.03f, -.21f, -.116f, -.238f)
        moveTo(.01f, -.095f)
        quadraticTo(.03f, -.21f, .116f, -.238f)
    }

    fun DrawScope.fly(image: Bitmap, path: ButterflyFlight, t: Float) {
        val strength = (t / .09f).smooth()
        if (strength == 0f) return
        trail(path, t)
        val radius = path.span(t)
        val flutter = fold(t)
        translate(path.x(t), path.y(t)) {
            val halo = radius * 1.49f
            scale(halo, halo * .84f, Offset.Zero) {
                drawCircle(underlight, 1f, Offset.Zero, strength * (1f - .44f * flutter))
            }
        }
        // Brief afterimages follow the trailing edge on the two strongest strokes.
        if (!lowRam) {
            val speed = abs(flutter - fold(t - .043f))
            if (speed > .035f) {
                wings(image, path, (t - .035f).unit(), speed * .27f)
                wings(image, path, (t - .018f).unit(), speed * .42f)
            }
        }
        wings(image, path, t, strength)
        translate(path.x(t), path.y(t)) {
            rotate(path.heading(t), Offset.Zero) {
                scale(radius, radius, Offset.Zero) {
                    drawPath(antenna, Ice, strength * .82f, style = Stroke(.006f, cap = StrokeCap.Round))
                    drawPath(body, shell, strength)
                    drawCircle(Color.White, .016f, Offset(0f, -.11f), strength)
                }
            }
        }
    }

    private fun DrawScope.wings(image: Bitmap, path: ButterflyFlight, t: Float, opacity: Float) {
        val span = path.span(t)
        translate(path.x(t), path.y(t)) {
            rotate(path.heading(t), Offset.Zero) {
                paint.alpha = (255f * opacity).roundToInt()
                drawIntoCanvas { canvas ->
                    for (side in -1..1 step 2) {
                        mesh.project(t, side.toFloat(), span)
                        canvas.nativeCanvas.drawBitmapMesh(
                            image, mesh.columns, mesh.rows, mesh.vertices, 0, mesh.colors, 0, paint,
                        )
                    }
                }
            }
        }
    }

    private fun DrawScope.trail(path: ButterflyFlight, t: Float) {
        // Light hangs in the air at the past positions of the two lower wings.
        for (i in 1..8 step if (lowRam) 3 else 1) {
            val age = i / 9f
            val past = t - age * .16f
            if (past <= 0f) break
            val span = path.span(past)
            val strength = .15f * (past / .16f).smooth() * (1f - age)
            translate(path.x(past), path.y(past) + age * span * .51f) {
                rotate(path.heading(past), Offset.Zero) {
                    val separation = .51f * span * (1f - .88f * fold(past - .025f))
                    for (side in -1..1 step 2) translate(side * separation, span * .42f) {
                        scale(span * .6f, span * .88f, Offset.Zero) {
                            drawCircle(wake, 1f, Offset.Zero, strength)
                        }
                    }
                }
            }
        }
        val count = if (lowRam) 28 else 74
        for (i in 0 until count) {
            val age = (i * .618034f + t * 3.4f) % 1f
            val past = t - age * .294f
            if (past <= 0f) continue
            val side = if (i % 2 == 0) -1 else 1
            val radius = path.span(past)
            val spread = (.57f - .42f * fold(past - .025f)) * (1f - age * .7f)
            val x = path.x(past) + radius * (side * spread + .22f * sin(i * 13f + age * 4f))
            val y = path.y(past) + radius * (.38f + age * .55f + .19f * sin(i * 3.4f))
            val light = (past / .1f).smooth() * (age * 6f).smooth() * (1f - age)
            val width = (.55f + (i % 5) * .21f) * density
            val color = if (i % 3 == 0) Color.White else Ice
            drawLine(color, Offset(x, y), Offset(x, y + width * 1.3f), width, StrokeCap.Round, alpha = light)
            if (i % 7 == 0) {
                val ray = width * 3.8f * light
                drawLine(color, Offset(x - ray, y), Offset(x + ray, y), width, alpha = light)
                drawLine(color, Offset(x, y - ray), Offset(x, y + ray), width, alpha = light)
            }
        }
    }
}

private class RewardLight(lowRam: Boolean, val dp: Float) {
    private val dust = RewardDust(if (lowRam) 86 else 320)
    private val paint = Paint().apply { strokeCap = StrokeCap.Round }
    private val tones = arrayOf(Color(0xFFA494FF), Color(0xFF78DFFF), Color(0xFFF0FDFF))
    private val glow = Brush.radialGradient(
        0f to Color.White, .12f to Ice, .34f to Ice.copy(.42f),
        .56f to Color(0x33499BFF), .78f to Iris.copy(.05f), 1f to Iris.copy(0f),
        center = Offset.Zero, radius = 1f,
    )
    private val glint = Path().apply {
        moveTo(0f, -1f)
        quadraticTo(.08f, -.06f, .8f, 0f)
        quadraticTo(.08f, .06f, 0f, 1f)
        quadraticTo(-.08f, .06f, -.8f, 0f)
        quadraticTo(-.08f, -.06f, 0f, -1f)
        close()
    }

    fun DrawScope.gather(w: Float, h: Float, pressure: Float, t: Float, x: Float = 0f, y: Float = 0f) {
        val lift = h * .5f + dp * 9f - y
        val opacity = (pressure + t * 18f).unit()
        val amount = gatherProgress(pressure, t)
        if (amount < 1f) {
            dust.collect(w, h, lift, amount, x)
            drawIntoCanvas { canvas ->
                for ((i, points) in dust.points.withIndex()) {
                    paint.color = tones[i]
                    paint.strokeWidth = dp * (1.65f - i * .32f)
                    paint.alpha = (.61f + .175f * i) * opacity * ((1f - amount) * 4f).smooth()
                    canvas.drawRawPoints(PointMode.Points, points, paint)
                }
            }
        }
        val tail = ((.26f - t) / .19f).smooth()
        if (tail == 0f) return
        val core = (1f - (t / .16f).smooth()) * opacity
        translate(x, -lift) {
            val halo = dp * (26f + 83f * (t / .24f).smooth())
            scale(halo, halo, Offset.Zero) { drawCircle(glow, 1f, Offset.Zero, opacity * tail) }
            if (core > 0f) {
                val r = dp * (19f - 10f * pressure + 8f * (t / .14f).smooth())
                scale(r * 1.5f, r, Offset.Zero) { drawPath(glint, Color.White, core) }
            }
        }
    }
}
