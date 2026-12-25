package com.tabek.mindfulpause.ui.motion

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.ui.theme.*
import kotlin.math.*
import kotlin.random.Random

private data class Spark(val unit: Offset, val depth: Float, val size: Float, val angle: Float)

@Composable
internal fun ParticleRing(
    share: Float, tint: Color, morph: () -> Float, motion: Boolean, modifier: Modifier,
) {
    val simple = lowMemoryDevice()
    val particles = remember(simple) {
        val random = Random(29)
        val count = if (simple) 190 else 406
        List(count) { i ->
            val a = (i+random.nextFloat()) / count
            val rad = a*2f*PI.toFloat()
            Spark(Offset(sin(rad),-cos(rad)), ((i*.618034f)%1f-.5f)*29f,
                .67f + random.nextFloat()*1.24f, a)
        }
    }
    val fraction by animateFloatAsState(share, if (motion) tween(Motion.SUMMARY) else snap(), label = "Доля")
    val color by androidx.compose.animation.animateColorAsState(
        tint, if (motion) tween(Motion.SUMMARY) else snap(), label = "Цвет приложения",
    )
    Canvas(modifier) {
        inScene {
            val p = morph()
            val rx = 59f + 39f*p
            val ry = 12f + 86f*p
            val origin = Offset(0f, capsuleRim(p))
            val lit = lerp(color, Color.White, .68f)
            particles.forEach { dot ->
                val depth = dot.depth*p
                val pos = origin + Offset(dot.unit.x*(rx+depth), dot.unit.y*(ry+depth))
                val on = dot.angle < fraction
                val radius = if (on) dot.size else dot.size*.56f
                if (on) {
                    if (!simple) drawCircle(color.copy(.1f), radius*3.85f, pos)
                    drawCircle(color.copy(.32f), radius*2.1f, pos)
                }
                drawCircle(if (on) lit else Mist.copy(.42f), radius, pos)
            }
        }
    }
}

@Composable
internal fun CollectionLabel(
    coins: List<AppArt>, timing: CollectionTiming, time: () -> Float, waiting: Boolean, modifier: Modifier = Modifier,
) {
    val progress by remember(timing,time) { derivedStateOf { timing.collected(time()) } }
    val closing by remember(timing,time) { derivedStateOf { timing.count > 0 && time() >= timing.closing } }
    val wave = if (waiting) rememberInfiniteTransition(label = "Ожидание").animateFloat(
        0f, 1f, infiniteRepeatable(tween(Motion.WAVE, easing = LinearEasing)), label = "Волна",
    ) else null
    Box(modifier.widthIn(max = 330.dp).fillMaxWidth().heightIn(min = 52.dp)
        .clip(RoundedCornerShape(28.dp)).background(Color(0xFF181E36))
        .semantics { if (waiting) liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        if (closing) {
            val edge = remember { Path() }
            Canvas(Modifier.matchParentSize()) {
                val phase = wave?.value ?: ((time()-timing.closing)/Motion.CLOSE).unit()
                val w = size.width
                val h = size.height
                val x = (w + h*1.8f)*phase - h*.36f
                val a = phase*PI.toFloat()*2
                val liquid = Brush.horizontalGradient(
                    listOf(Color(0xFF242263),Color(0xFF3B36A5),Color(0xFF215FA9)),
                )
                if (waiting || phase == 1f) drawRect(liquid)
                if (phase < 1f) {
                    for (i in 0..1) {
                        edge.reset()
                        edge.moveTo(-w,0f)
                        for (j in 0..28) {
                            val y = j/28f
                            val ripple = .11f*sin(y*6f+a*2+i) + .052f*sin(12*y-a)
                            edge.lineTo(x + h*(ripple-i*.10f), h*y)
                        }
                        edge.lineTo(-w,h)
                        edge.close()
                        if (waiting) {
                            drawPath(edge, Brush.horizontalGradient(
                                listOf(Iris.copy(0f), if (i==0) Ice.copy(.32f) else Iris.copy(.68f)),
                                x-h*1.35f, x,
                            ))
                        } else if (i==0) drawPath(edge, Ice.copy(.28f))
                        else drawPath(edge, liquid)
                    }
                }
            }
        }
        if (closing || timing.count == 0) {
            Text(
                if (closing) "Готовим статистику…" else "Загружаем данные…",
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            )
        } else Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                .clipToBounds().clearAndSetSemantics {
                    contentDescription = "Собрано приложений: $progress из ${timing.count}"
                },
        ) {
            // Premeasure the short list. Roll it on the coin clock, without composing at impact.
            for (step in 0..timing.slots) {
                val landed = if (step == timing.slots) timing.count else step
                val app = if (step in 1..timing.individual) coins[step - 1] else null
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 28.dp).drawWithContent {
                        val ms = time()
                        val enter = if (step == 0) 1f else ((ms - timing.impact(step - 1)) / 165f).smooth()
                        val leave = if (step == timing.slots) 0f else ((ms - timing.impact(step)) / 165f).smooth()
                        if (enter > 0f && leave < 1f) {
                            translate(top = size.height * (1f - enter - leave)) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    app?.icon?.let {
                        Image(it, contentDescription = null, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        app?.label ?: if (step == 0) "Собираем приложения" else "Остальные приложения",
                        Modifier.weight(1f), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text("$landed/${timing.count}", Modifier.padding(start = 10.dp), color = Ice, fontSize = 15.sp)
                }
            }
        }
    }
}
