package com.tabek.mindfulpause.overlay

import androidx.compose.animation.core.*
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.tabek.mindfulpause.ui.motion.*
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

// A notch sounds once per drag. Skip intermediate clicks on a fast flick.
internal class KeyNotches(initial: Float, downAt: Long) {
    private var furthest = (initial * 4).toInt()
    private var lastTick = downAt

    fun crossed(progress: Float, now: Long): Boolean {
        val notch = (progress * 4).toInt()
        if (notch <= furthest) return false
        furthest = notch
        if (now - lastTick < 70L || progress >= Motion.UNLOCK) return false
        lastTick = now
        return true
    }
}

@Composable
internal fun KeySlider(
    remaining: Int, motion: Boolean, onContinue: () -> Unit, breathing: Boolean,
    onKeyTick: (Float) -> Unit = {},
) {
    val ready by rememberUpdatedState(!breathing && remaining == 0)
    val seconds = remember { remaining.coerceAtLeast(1) }
    val confirm by rememberUpdatedState(onContinue)
    val tick by rememberUpdatedState(onKeyTick)
    val scope = rememberCoroutineScope()
    var progress by remember { mutableFloatStateOf(0f) }
    var seating by remember { mutableStateOf(false) }
    var animation by remember { mutableStateOf<Job?>(null) }

    fun settle(success: Boolean) {
        if (seating) return
        animation?.cancel()
        seating = success
        val end = if (success) 1f else 0f
        animation = scope.launch {
            if (motion) {
                val duration = if (success) Motion.KEY_SEAT else Motion.KEY_RESET
                animate(progress, end, animationSpec = tween(duration, easing = LinearOutSlowInEasing)) { value, _ ->
                    progress = value
                }
            } else progress = end
            if (success) confirm()
        }
    }

    Box(Modifier.fillMaxSize()
        .semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = "Продолжить, проведите ключом вправо"
            if (ready) onClick("Продолжить") { settle(true); true } else {
                stateDescription = if (breathing) "Пауза" else "Продолжить через $remaining с"
                disabled()
            }
        }
        .onKeyEvent {
            if (ready && (it.key == Key.Enter || it.key == Key.Spacebar || it.key == Key.DirectionCenter)) {
                if (it.type == KeyEventType.KeyUp) settle(true)
                true
            } else false
        }
        .focusable(ready)
        .pointerInput(motion) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val travel = size.width - 108.dp.toPx()
                val start = 10.dp.toPx() + progress * travel
                if (!ready || seating || travel <= 0 || down.position.x !in start-8.dp.toPx()..start+72.dp.toPx()
                    || down.position.y !in 0f..size.height.toFloat()) return@awaitEachGesture
                animation?.cancel()
                val initial = progress
                val notches = KeyNotches(initial, down.uptimeMillis)
                tick(initial)
                var dragging = false
                var released = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.singleOrNull() ?: break
                        if (change.id != down.id || change.isConsumed) break
                        val delta = change.position - down.position
                        if (!dragging) {
                            if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                            if (abs(delta.x) > viewConfiguration.touchSlop) dragging = true
                        }
                        if (dragging) {
                            progress = (initial + delta.x / travel).unit()
                            if (notches.crossed(progress, change.uptimeMillis)) tick(progress)
                            change.consume()
                        }
                        if (!change.pressed) {
                            released = dragging && event.type == PointerEventType.Release
                            break
                        }
                    }
                } finally {
                    settle(unlocks(progress, released))
                }
            }
        }
        .drawWithCache {
            val dp = 1.dp.toPx()
            val width = size.width / dp
            val height = size.height / dp
            val capsule = Size(width - 2, height - 2)
            val rounding = CornerRadius(height/2)
            val gap = ((width - 168f) / 6f).coerceIn(8f, 21f)
            val teeth = Path().apply {
                moveTo(8f,-3f)
                lineTo(42f,-3f)
                quadraticTo(46f,-3f,46f,0f)
                lineTo(46f,6f)
                quadraticTo(46f,8f,44f,8f)
                lineTo(40f,8f); lineTo(40f,3f)
                lineTo(34f,3f); lineTo(34f,7f)
                lineTo(29f,7f); lineTo(29f,3f)
                lineTo(8f,3f); close()
            }
            val shackle = Path().apply {
                moveTo(-8f,-1f)
                lineTo(-8f,-9f)
                cubicTo(-8f,-20f,8f,-20f,8f,-9f)
                lineTo(8f,-1f)
            }
            val polish = Brush.verticalGradient(
                listOf(Color.White.copy(.95f),Color.White.copy(.1f),Color.White.copy(.64f)), -9f,9f,
            )
            val gleam = Brush.radialGradient(listOf(Color.White.copy(.32f),Color.White.copy(0f)), Offset.Zero,36f)
            onDrawBehind {
                val p = progress
                val pearl = Mist
                val green = Color(0xFF73FFC1)
                scale(dp,dp,Offset.Zero) {
                    drawRoundRect(Midnight.copy(.32f),Offset(1f,1f),capsule,rounding)
                    drawRoundRect(Mist.copy(.14f),Offset(1f,1f),capsule,rounding,style = Stroke(.8f))
                    val keyX = 30f + p*(width-108f)
                    val available = if (breathing) 0f else 1f - remaining.toFloat()/seconds
                    repeat(7) { i ->
                        val color = lerp(pearl,green,(p*7-i).unit())
                        val tip = Offset(width*.5f + (i-3)*gap + 2f, height/2)
                        if (tip.x in keyX-14f..keyX+52f) return@repeat
                        val alpha = .23f + .31f*(available*7-i).unit() + .42f*(p*7-i).unit()
                        for (side in -1..1 step 2) {
                            drawLine(color.copy(alpha),tip+Offset(-4.5f,side*4.5f),tip,1.5f,StrokeCap.Round)
                        }
                    }
                    translate(keyX, height/2) {
                        val metal = lerp(Mist, Ice, p)
                        val opacity = if (ready) .6f + .4f*p else .42f
                        if (p > 0f) drawCircle(gleam,36f,Offset.Zero,p)
                        drawPath(teeth,metal,opacity)
                        drawPath(teeth,polish,opacity)
                        drawCircle(metal,9f,Offset.Zero,opacity,Stroke(5.6f))
                        drawCircle(polish,9f,Offset.Zero,opacity,Stroke(5.6f))
                        drawLine(Color.White,Offset(11f,-2.5f),Offset(43f,-2.5f),1f,alpha = opacity)
                    }
                    translate(width-37f, height/2) {
                        val open = ((p-.7f)/.2f).smooth()
                        val tone = lerp(pearl.copy(if (ready) .76f else .54f),green,open)
                        rotate(-28f*open,Offset(-8f,-1f)) {
                            drawPath(shackle,tone,style = Stroke(3f,cap = StrokeCap.Round))
                        }
                        drawRoundRect(tone,Offset(-13f,-3f),Size(26f,20f),CornerRadius(6f))
                        drawRoundRect(polish,Offset(-13f,-3f),Size(26f,20f),CornerRadius(6f),alpha = .3f)
                        drawCircle(Midnight,2.6f,Offset(0f,5f))
                        drawLine(Midnight,Offset(0f,6f),Offset(0f,10f),2.8f,StrokeCap.Round)
                    }
                }
            }
        },
    )
}
