package com.tabek.mindfulpause.overlay

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.tabek.mindfulpause.R
import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.PortalRim
import com.tabek.mindfulpause.ui.theme.Iris
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.min

@Composable
internal fun rememberPortalFaces(): State<ImageBitmap?> {
    val resources = LocalContext.current.resources
    // Decode and queue the texture during the flight, before the first syllable.
    val image = remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(resources) {
        image.value = withContext(Dispatchers.IO) {
            ImageBitmap.imageResource(resources, R.drawable.portal_faces).apply { prepareToDraw() }
        }
    }
    return image
}

internal const val VOICE_CUE = .54f

// Coordinates in portrait widths. The bottom lip hides the jaw until it clears the opening.
internal class PortalPose(val t: Float) {
    val opening = (t / .34f).smooth()
    val lift = ((t - .36f) / .30f).smooth()
    val settle = ((t - .675f) / .315f).smooth()
    val close = ((t - .615f) / .385f).smooth()
    private val advance = ((t - .05f) / .625f).smooth()
    val depth = advance / (1.65f - .65f * advance)
    val zoom = .06f + 1.03f * depth - .09f * settle
    val x = .045f * (1f - depth) - .053f * sin(PI.toFloat() * lift)
    val y = .28f * opening + .19f * (1f - ((t - .18f) / .22f).smooth()) -
        .375f * lift + .095f * settle
    val gateX = .045f * (1f - opening)
    val gateY = -.025f + .123f * opening + .215f * lift
    val rx = (.078f + .285f * opening + .08f * lift) * (1f - close)
    val ry = (.061f + .155f * opening - .11f * lift) * (1f - close)
    val behindRim get() = t < .635f
}

private fun Modifier.aperture(pose: () -> PortalPose) = drawWithCache {
    val span = min(size.width, size.height * .76f)
    val lip = Path()
    val rim = PortalRim()
    val contact = Brush.radialGradient(
        0f to Color.White, .27f to Color(0xFF52EBFF).copy(.74f), 1f to Iris.copy(0f),
        center = Offset.Zero, radius = 1f,
    )
    onDrawWithContent {
        val p = pose()
        val rx = p.rx * span
        val ry = p.ry * span
        if (p.t == 0f) return@onDrawWithContent
        if (ry < 1f) {
            drawContent()
            return@onDrawWithContent
        }
        val origin = center + Offset(p.gateX, p.gateY) * span
        val light = (p.t / .09f).smooth() * (1f - p.close * p.close)
        translate(origin.x, origin.y) {
            with(rim) { draw(rx, ry, p.t, light) }
        }
        if (p.t < .19f) return@onDrawWithContent
        if (p.behindRim) {
            // Only the near half occludes the face. The hair can cross the far edge first.
            lip.rewind()
            lip.arcTo(Rect(origin - Offset(rx, ry), Size(rx * 2f, ry * 2f)), 0f, 180f, true)
            lip.lineTo(origin.x - rx, size.height)
            lip.lineTo(origin.x + rx, size.height)
            lip.close()
            clipPath(lip, ClipOp.Difference) { this@onDrawWithContent.drawContent() }
            translate(origin.x + p.x * span, origin.y + ry * .98f) {
                scale(rx * .85f, ry * .23f, Offset.Zero) {
                    drawCircle(contact, 1f, Offset.Zero, light * (1f - p.lift))
                }
            }
        } else {
            drawContent()
        }
    }
}

@Composable
internal fun PortalHead(
    faces: ImageBitmap?, speechMs: IntState, motion: Boolean, emergence: State<Float>, modifier: Modifier,
) {
    if (faces == null) {
        Spacer(modifier)
        return
    }
    val entry by remember(motion, emergence) {
        derivedStateOf { PortalPose(if (motion) emergence.value else 1f) }
    }
    val pose by remember(motion, speechMs) {
        derivedStateOf { if (motion) pauseMouthAt(speechMs.intValue) else 0 }
    }
    val emphasis by animateFloatAsState(
        pose / 3f, spring(dampingRatio = .69f, stiffness = 330f), label = "Акцент речи",
    )
    Box(modifier.aperture { entry }, contentAlignment = Alignment.Center) {
        val side = faces.width / 2
        val ink = remember { AngerInk() }
        Canvas(Modifier.matchParentSize().graphicsLayer {
            val stage = entry
            val behind = 1f - stage.depth
            val pitch = stage.lift - stage.settle
            val voice = emphasis
            val hit = if (motion) speechImpulse(speechMs.intValue) else 0f
            val span = min(size.width, size.height * .76f)
            translationX = span * (stage.x - .009f * voice + .018f * hit)
            translationY = span * (stage.y + .024f * voice + .016f * hit)
            rotationY = -32f * behind + 9f * pitch + 2.5f * voice - 5f * hit
            rotationX = 16f * behind - 8f * pitch - 3.8f * voice + 5.5f * hit
            rotationZ = -12f * behind + 4f * pitch - 2.4f * voice + 5.4f * hit
            scaleX = stage.zoom + .024f * voice + .075f * hit
            scaleY = scaleX
        }) {
            val span = min(size.width, size.height * .76f)
            if (span < 1f) return@Canvas
            translate(center.x - span/2f, center.y - span/2f) {
                val haze = ((.61f - entry.t) / .48f).smooth()
                drawImage(
                    image = faces, srcOffset = IntOffset(pose % 2 * side, pose / 2 * side),
                    srcSize = IntSize(side, side), dstSize = IntSize(span.toInt(), span.toInt()),
                    filterQuality = FilterQuality.Medium,
                    colorFilter = if (haze > 0f) ColorFilter.tint(
                        Color(0xFF7465EA).copy(alpha = .64f * haze), BlendMode.SrcAtop,
                    ) else null,
                )
                if (motion && speechMs.intValue >= 0) scale(span / 627f, pivot = Offset.Zero) {
                    with(ink) { drawMarks(speechMs.intValue) }
                }
            }
        }
    }
}
