package com.tabek.mindfulpause.overlay

import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.data.PauseConfig
import com.tabek.mindfulpause.data.Choice
import com.tabek.mindfulpause.ui.motion.*
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.*

@Composable
fun PauseScreen(
    config: PauseConfig,
    onContinue: () -> Unit,
    onExit: () -> Unit,
    onPortal: () -> Unit = {},
    onArrival: suspend () -> Unit = {},
    readVoicePositionMs: () -> Int? = { null },
    onKeyTick: (Float) -> Unit = {},
    transition: Choice? = null,
    onRevealed: () -> Unit = {},
    onBurst: () -> Unit = {},
) {
    val motion = motionEnabled()
    val reward = if (motion) rememberExitReward() else null
    if (transition == Choice.REFLECTED) {
        when {
            reward == null -> LaunchedEffect(Unit) { onRevealed() }
            Motion.ORBIT_EXIT -> reward.PlayOrbit(onBurst, onRevealed)
            else -> reward.Play(onRevealed)
        }
        // Keep the actual button and backdrop under the first few frames of the launch.
        if (reward?.showPause != true) return
    }
    val revealing = transition == Choice.CONTINUED
    val faces = rememberPortalFaces()
    val speechMs = remember { mutableIntStateOf(-1) }
    val animateSpeech by rememberUpdatedState(motion && !revealing)
    val gleam = remember { Animatable(0f) }
    val flight = remember { Animatable(if (motion) 0f else 1f) }
    val emergence = remember { Animatable(if (motion) 0f else 1f) }
    val travel = remember { derivedStateOf { .18f + 1.56f*flight.value.smooth() } }
    var arrived by remember { mutableStateOf(!motion) }
    LaunchedEffect(motion) {
        if (!motion) emergence.snapTo(1f)
        else {
            // Let the last point of light open into the rim before the controls are placed.
            snapshotFlow { flight.value >= .94f }.first { it }
            emergence.animateTo(1f, tween(Motion.EMERGENCE, easing = LinearEasing))
        }
    }
    LaunchedEffect(Unit) {
        if (!arrived) {
            withFrameNanos { }
            onPortal()
            flight.animateTo(1f, tween(Motion.PORTAL, easing = LinearEasing))
            arrived = true
        }
        // The clip has 300 ms of lead-in. Bring the mouth past the near rim before the first word.
        snapshotFlow { emergence.value >= VOICE_CUE }.first { it }
        onArrival()
        // Share one playback clock between the jaw, head and ink. Interpolate between player reads.
        var sampleFrame = -50L
        var sampleMs = 0
        while (animateSpeech) {
            val now = withFrameMillis { it }
            if (now - sampleFrame >= 50) {
                sampleMs = readVoicePositionMs() ?: break
                sampleFrame = now
            }
            speechMs.intValue = max(speechMs.intValue, sampleMs + (now - sampleFrame).toInt())
        }
        val spoke = speechMs.intValue >= 350
        speechMs.intValue = -1
        if (spoke && animateSpeech) gleam.animateTo(1f, tween(Motion.EXIT_GLEAM, easing = LinearEasing))
    }
    var breathing by remember { mutableStateOf(config.breathingEnabled && config.breathingSeconds > 0) }
    var remaining by remember { mutableIntStateOf(if (config.timerEnabled) config.timerSeconds else 0) }
    var finger by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(Unit) {
        if (breathing) {
            delay(config.breathingSeconds * 1000L)
            breathing = false
        }
        snapshotFlow { arrived }.first { it }
        while (remaining > 0) {
            delay(1000)
            remaining--
        }
    }
    val scene = Modifier.fillMaxSize().background(Midnight).pointerInput(motion, arrived, revealing) {
        if (motion && arrived && !revealing) awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                finger = event.changes.firstOrNull { it.pressed }?.position
            }
        }
    }
    FallThrough(scene, revealing, motion, onRevealed) {
        Spectrum(if (motion) finger else null, travel, flight.asState())
        if (!arrived) PortalTrails(flight.asState())
        val reveal = remember { Animatable(if (motion) 0f else 1f) }
        LaunchedEffect(arrived) {
            if (arrived) reveal.animateTo(1f, tween(Motion.ARRIVAL, easing = LinearOutSlowInEasing))
        }
        // Spill from the same moving light reaches the controls, even on the Canvas fallback.
        if (arrived) Box(Modifier.matchParentSize().drawWithCache {
            val r = size.width*.82f
            val warm = Brush.radialGradient(
                listOf(Color(0xFFFF706D), Color(0xFFCC4187).copy(.48f), Color(0xFFCC4187).copy(0f)), Offset.Zero,r)
            val cool = Brush.radialGradient(
                listOf(Color(0xFF8B6BFF), Color(0xFF507DF8).copy(.56f),Color(0xFF507DF8).copy(0f)),Offset.Zero,r)
            onDrawBehind {
                val t = travel.value
                val blend = .5f+.5f*cos(2*t-.75f)
                val intensity = reveal.value
                translate(size.width*(.5f+.36f*sin(3*t)),size.height-154.dp.toPx()) {
                    scale(1f,.76f,Offset.Zero) {
                        drawCircle(cool,r,Offset.Zero,.42f*(1f-blend)*intensity)
                        drawCircle(warm,r,Offset.Zero,.39f*blend*intensity)
                    }
                }
            }
        })
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp)
                .padding(top = 14.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val reminder = config.messageEnabled && config.message.isNotBlank()
            val portrait = Modifier.weight(1f).fillMaxWidth()
            PortalHead(faces.value, speechMs, motion, emergence.asState(),
                if (motion && !reminder) portrait.exitSpark(gleam.asState()) else portrait)
            // Measure before landing, but keep the choices out of touch and accessibility until then.
            Column(Modifier.fillMaxWidth().layout { measurable, constraints ->
                val controls = measurable.measure(constraints)
                layout(controls.width, controls.height) {
                    if (arrived) controls.place(0, 0)
                }
            }.graphicsLayer {
                translationY = 24.dp.toPx() * (1f-reveal.value)
                alpha = reveal.value
            }) {
                if (reminder) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 158.dp).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Question(config.message, motion, arrived)
                        Spacer(Modifier.height(24.dp))
                    }
                }
                ExitButton(arrived, motion, gleam.asState(), reward, onExit)
                Spacer(Modifier.height(24.dp))
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(54.dp)) {
                    KeySlider(remaining, motion, onContinue, breathing, onKeyTick)
                }
            }
        }
    }
}

@Composable
private fun Question(message: String, motion: Boolean, arrived: Boolean) {
    val light = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion, arrived) {
        if (!arrived) return@LaunchedEffect
        if (motion) light.animateTo(1f, tween(Motion.QUESTION, easing = LinearOutSlowInEasing))
        else light.snapTo(1f)
    }
    Text(
        message, color = Color.White, fontSize = 36.sp, lineHeight = 44.sp,
        fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, letterSpacing = (-.9).sp,
        style = androidx.compose.ui.text.TextStyle(shadow = Shadow(Midnight, Offset.Zero, 16f)),
        modifier = Modifier.graphicsLayer {
            translationY = -28.dp.toPx()*(1-light.value)
            rotationX = -22f*(1-light.value)
            compositingStrategy = CompositingStrategy.Offscreen
        }.drawWithContent {
            drawContent()
            val p = light.value
            if (p < 1f) {
                val head = p*size.width*1.7f
                drawRect(Brush.horizontalGradient(
                    listOf(Color.White,Color.Transparent), head-size.width*.7f,head,
                ), blendMode = BlendMode.DstIn)
            }
        },
    )
}

@Composable
private fun Spectrum(finger: Offset?, travel: State<Float>, flight: State<Float>) {
    val phase = remember { derivedStateOf {
        val u = flight.value
        .48f + .52f*sin(PI.toFloat()*u)
    } }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val drag = if (finger != null) finger - origin else Offset.Zero
    val displacement by animateOffsetAsState(
        drag * (.72f / (1 + drag.getDistance()/origin.x.coerceAtLeast(1f) * .56f)),
        if (finger != null) spring(.86f, 320f) else tween(Motion.LIGHT_RETURN), label = "След",
    )
    val simple = lowMemoryDevice()
    val area = Modifier.fillMaxSize().onSizeChanged { origin = Offset(it.width*.5f, it.height*.31f) }
    if (android.os.Build.VERSION.SDK_INT >= 33 && LocalView.current.isHardwareAccelerated &&
        !LocalInspectionMode.current && drawSpectrumShader(area, travel, phase, flight) { displacement }) return
    Box(area.drawWithCache {
        val w = size.width
        val h = size.height
        val home = Offset(w * .5f, h * .31f)
        val r = min(w, h)
        val field = Brush.sweepGradient(
            0f to Color(0xFF172448), .13f to Color(0xFF183E50), .24f to Midnight,
            .42f to Color(0xFF424EA2), .61f to Color(0xFF7952BF),
            .74f to Color(0xFF273677), .93f to Color(0xFF095865), 1f to Color(0xFF172448), center = home,
        )
        val veil = Brush.verticalGradient(0f to Midnight.copy(.23f), .29f to Midnight.copy(0f),
            .51f to Midnight.copy(.68f), .69f to Midnight.copy(.97f), 1f to Midnight)
        val light = Brush.radialGradient(
            0f to Color(0xFFFFF6DA), .09f to Color(0xFFFFDCCA), .19f to Color(0xFFEAD4FF),
            .33f to Color(0xFFA894FF), .59f to Iris.copy(.42f), 1f to Iris.copy(0f),
            center = home, radius = r * .37f,
        )
        val halo = Brush.radialGradient(listOf(Lagoon.copy(.78f), Lagoon.copy(0f)), home, .46f*r)
        val shade = Brush.radialGradient(listOf(Midnight, Midnight.copy(0f)), home, .47f*r)
        val gleam = Brush.radialGradient(listOf(Color.White, Color.White.copy(0f)), home, .12f*r)
        onDrawBehind {
            val t = phase.value
            val time = travel.value
            val u = flight.value.smooth()
            val p = displacement + Offset(.14f*r*sin(time*4f),.12f*r*cos(time*3f))*u +
                Offset(0f,h*.17f*(1-u))
            val angle = -14f + time*171.887f + p.x/w*95
            translate(p.x, p.y) {
                rotate(angle, home) {
                    drawCircle(field, w+h, home)
                    translate(-r*.14f, r*(.14f+.1f*t)) { drawCircle(shade, r*.47f, home) }
                    translate(r*.3f, -r*(.09f+.09f*t)) { drawCircle(halo, r*.46f, home) }
                    if (!simple) {
                        translate(-r*.09f, -r*.16f) {
                            scale(.72f, 1.65f, home) { drawCircle(light, .37f*r, home, .44f) }
                        }
                    }
                    val s = .73f + .56f*t + 2.8f*(1f-abs(flight.value-.55f)*5f).smooth()
                    rotate(-32f + 35*t, home) {
                        scale(s, s*.79f, home) { drawCircle(light, .37f*r, home) }
                        translate(.025f*r, .045f*r) {
                            scale(1f, .35f, home) { drawCircle(gleam, .12f*r, home, .74f) }
                        }
                    }
                }
            }
            drawRect(veil, alpha = u)
        }
    })
}

@Preview(widthDp = 380, heightDp = 760)
@Composable
private fun PausePreview() = PauseScreen(PauseConfig(false, 4, false, "", false, 0), {}, {})

@Preview(widthDp = 380, heightDp = 760)
@Composable
private fun BreathPreview() = PauseScreen(PauseConfig(true, 4, false, "", true, 3), {}, {})
