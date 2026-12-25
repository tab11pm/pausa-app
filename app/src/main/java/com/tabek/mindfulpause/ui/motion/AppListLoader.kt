package com.tabek.mindfulpause.ui.motion

import android.content.Context
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.R
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.delay

// Keep the clock outside the lazy item so scrolling cannot replay the cue.
@Composable
internal fun rememberLoadPhase(loading: Boolean, soundEnabled: Boolean): State<Float>? {
    var holding by rememberSaveable { mutableStateOf(true) }
    if (!loading && !holding) return null

    var started by rememberSaveable { mutableLongStateOf(0L) }
    var played by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (started == 0L) {
            holding = true
            // A cold first composition can take longer than a frame.
            started = withFrameMillis { SystemClock.uptimeMillis() }
        }
        delay(remainingAppLoadTime(SystemClock.uptimeMillis() - started))
        holding = false
    }

    if (!motionEnabled()) return remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    LaunchedEffect(soundEnabled, started) {
        // The saved sound setting can arrive after the first frame.
        if (!soundEnabled || played || started == 0L) return@LaunchedEffect
        if (SystemClock.uptimeMillis() - started > 240L) return@LaunchedEffect
        played = true
        val cue = playErosion(context) ?: return@LaunchedEffect
        try {
            delay(Motion.APP_LOAD_MIN)
        } finally {
            cue.release()
        }
    }

    return rememberInfiniteTransition(label = "Загрузка приложений").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(Motion.EROSION_TURN, easing = LinearEasing)),
        label = "Поворот сферы",
    )
}

private fun playErosion(context: Context): SoundPool? {
    val pool = runCatching {
        SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
    }.getOrNull() ?: return null
    return try {
        pool.setOnLoadCompleteListener { player, id, status ->
            if (status == 0) runCatching { player.play(id, .63f, .63f, 1, 0, 1f) }
        }
        pool.load(context, R.raw.erosion, 1)
        pool
    } catch (_: RuntimeException) {
        pool.release()
        null
    }
}

@Composable
internal fun AppListLoader(phase: State<Float>, modifier: Modifier = Modifier) {
    val simple = lowMemoryDevice()
    val field = remember(simple) { ErosionField(simple) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND } }
    Column(
        modifier.fillMaxWidth().padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) {}.progressSemantics(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.weight(1f, fill = false).size(250.dp)) {
            val r = this.size.minDimension * .388f
            field.project(phase.value, r)
            val canvas = drawContext.canvas.nativeCanvas
            fun dots(layer: Int, diameter: Float, color: Int) {
                paint.color = color
                paint.strokeWidth = diameter * r
                canvas.drawPoints(field.points[layer], 0, field.used[layer], paint)
            }
            translate(center.x, center.y) {
                for (i in 0..3) {
                    if (!simple) dots(i, .045f, 0x159593ff)
                    dots(i, (.013f + i * .003f) * if (simple) 1.22f else 1f, core[i])
                }
                for (i in 4..7) {
                    val d = .025f + .013f * (i - 4)
                    if (!simple) dots(i, d * 3.8f, 0x0B6A64FF)
                    dots(i, d * 2.22f, 0x197E77FF)
                    dots(i, d * 1.44f, 0x377D83FF)
                    dots(i, d, core[i])
                }
            }
        }
        Text("Загружаем приложения…", color = Mist, fontSize = 14.sp)
    }
}

private val core = intArrayOf(
    0x994B518C.toInt(), 0xC47883CA.toInt(), 0xEB999EE9.toInt(), Ice.toArgb(),
    0x97777ED0.toInt(), 0xCF9DA6FF.toInt(), 0xF4C8C8FF.toInt(), 0xFFFFEAFF.toInt(),
)
