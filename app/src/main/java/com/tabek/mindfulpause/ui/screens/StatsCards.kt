package com.tabek.mindfulpause.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.tabek.mindfulpause.data.*
import com.tabek.mindfulpause.ui.motion.*
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlin.math.*

internal data class OpenCard(val app: AppBreakdown, val bounds: Rect)

@Composable
internal fun StatsPager(
    stats: Stats, art: Map<String, AppArt>, selected: String?, motion: Boolean, hidden: String?, enabled: Boolean,
    reveal: () -> Float, select: (String?) -> Unit, open: (OpenCard) -> Unit,
) = WithoutPressRipple {
    val count = stats.perApp.size + 1
    val initial = count + stats.indexFor(selected)
    // Keep a neighbour on either side of the first and last cards. Recenter only at rest.
    val pager = rememberPagerState(initialPage = initial) { count * 3 }
    val currentSelect by rememberUpdatedState(select)
    val scope = rememberCoroutineScope()
    LaunchedEffect(stats.perApp) {
        if (pager.currentPage != initial) pager.scrollToPage(initial)
        snapshotFlow {
            pager.currentPage.takeIf { !pager.isScrollInProgress && pager.layoutInfo.visiblePagesInfo.isNotEmpty() }
        }.filterNotNull().distinctUntilChanged().collect { page ->
            val index = page % count
            if (page != count + index) pager.scrollToPage(count + index)
            else currentSelect(stats.perApp.getOrNull(index - 1)?.packageName)
        }
    }
    val snap = if (motion) spring<Float>(dampingRatio = .86f, stiffness = 520f) else snap<Float>()
    Column {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = statsCardWidth(maxWidth, LocalDensity.current.fontScale)
            val pad = (maxWidth - width) / 2
            HorizontalPager(
                state = pager, userScrollEnabled = enabled,
                contentPadding = PaddingValues(horizontal = pad, vertical = 4.dp),
                pageSpacing = 2.dp,
                flingBehavior = PagerDefaults.flingBehavior(state = pager, snapAnimationSpec = snap),
                modifier = Modifier.semantics {
                    collectionInfo = CollectionInfo(1, count)
                    horizontalScrollAxisRange = ScrollAxisRange(
                        value = { (pager.currentPage % count).toFloat() },
                        maxValue = { (count - 1).toFloat() },
                    )
                },
            ) { page ->
                val index = page % count
                val app = stats.page(index)
                val info = art.art(app.packageName)
                var layout by remember { mutableStateOf<LayoutCoordinates?>(null) }
                val offset = { (pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(-1f, 1f) }
                val centered = page == pager.settledPage
                Box(
                    Modifier.fillMaxWidth()
                        .onGloballyPositioned { layout = it }
                        .graphicsLayer {
                            val d = offset()
                            val side = abs(d).smooth()
                            val enter = ((reveal() - .12f * side) / .88f).smooth()
                            val depth = 1f - .17f * side
                            shape = CardShape
                            clip = true
                            scaleX = depth
                            scaleY = depth * (.88f + .12f * enter)
                            if (motion) {
                                rotationY = -9f * d
                                rotationX = 12f * (1f - enter)
                                translationY = 38.dp.toPx() * (1f - enter)
                                cameraDistance = 18f * density
                            }
                            alpha = if (hidden == app.packageName && centered) 0f else 1f
                        }
                        .then(if (centered && index == 0) Modifier else Modifier.clickable(
                            enabled = enabled && !pager.isScrollInProgress,
                            onClickLabel = if (centered) "Подробнее" else "Выбрать",
                        ) {
                            if (centered) {
                                val item = layout?.takeIf { it.isAttached } ?: return@clickable
                                open(OpenCard(app, Rect(item.positionInRoot(), item.size.toSize())))
                            } else scope.launch {
                                if (motion) pager.animateScrollToPage(page, animationSpec = snap)
                                else pager.scrollToPage(page)
                            }
                        })
                        .semantics(mergeDescendants = true) {
                            collectionItemInfo = CollectionItemInfo(0, 1, index, 1)
                            stateDescription = "${index + 1} из $count"
                        },
                ) {
                    CardLight(info.tint, null, { Offset(offset(), 0f) }, Modifier.matchParentSize(), reveal)
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = width * CardAspect)
                            .graphicsLayer {
                                val d = offset()
                                alpha = (1f - .5f * abs(d).smooth()) * ((reveal() - .15f) / .74f).smooth()
                                if (motion) translationX = d * 8.dp.toPx()
                            }.padding(CardInset),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        CardHeader(info, index == 0, width)
                        Spacer(Modifier.height(16.dp))
                        DecisionTotal(app.total, width)
                    }
                }
            }
        }
        CardPosition(pager, count, motion)
    }
}

private const val CardAspect = 1.12f
private val CardInset = 20.dp
private val CardShape = RoundedCornerShape(32.dp)
internal fun statsCardWidth(available: Dp, fontScale: Float): Dp {
    val fraction = .60f + .24f * (fontScale - 1f).unit()
    return (available * fraction).coerceAtMost(278.dp)
}

internal fun statsCardHeight(available: Dp, fontScale: Float) = statsCardWidth(available, fontScale) * CardAspect

@Composable
private fun CardPosition(pager: PagerState, count: Int, motion: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(24.dp)) {
        // Scroll a nine-dot window over long lists instead of drawing one dot per installed app.
        val visible = min(9, count)
        val raw = (pager.currentPage % count) + if (motion) pager.currentPageOffsetFraction else 0f
        val position = raw.coerceIn(0f, count - 1f)
        val middle = (visible - 1) / 2f
        val start = (position - middle).coerceIn(0f, (count - visible).toFloat())
        val step = 8.dp.toPx()
        val r = 1.65.dp.toPx()
        val cursor = center.x + (position - start - middle) * step
        for (i in floor(start).toInt() until min(count, ceil(start).toInt() + visible)) {
            val d = i - position
            val x = cursor + d * step + d.coerceIn(-1f, 1f) * 5.dp.toPx()
            val edge = min(i - start + 1f, start + visible - i).unit()
            drawCircle(Mist.copy(.36f), r * edge * abs(d).unit(), Offset(x, center.y))
        }
        val stretch = sin(PI.toFloat() * (position % 1f))
        val half = (7.dp.toPx() + 2.5.dp.toPx() * stretch) * (1f - abs(raw - position))
        drawRoundRect(Color.White, Offset(cursor - half, center.y - r),
            Size(2 * half, 2 * r), CornerRadius(r))
    }
}

@Composable
private fun CardHeader(
    info: AppArt, summary: Boolean, width: Dp, progress: Float = 0f, tilt: Float = 0f,
) {
    val size = 26.dp + 98.dp * progress
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (summary) Icon(Icons.Default.GridView, null, Modifier.size(size), tint = Color.White)
        else Medallion(info, Modifier.offset(x = ((width - size) / 2 - CardInset) * progress,
            y = 32.dp * progress).size(size)) {
            .55f * sin(PI.toFloat() * progress) + tilt * .48f
        }
        if (progress < .5f) Text(info.label, Modifier.padding(start = 7.dp).alpha(1f - progress * 2),
            color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
            lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DecisionTotal(total: Int, width: Dp, modifier: Modifier = Modifier) {
    val digits = total.toString()
    val font = with(LocalDensity.current) {
        ((width - CardInset * 2) / (.64f * digits.length)).toSp().value.coerceAtMost(51f).sp
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(digits, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1,
            fontSize = font, lineHeight = font * 1.02f, letterSpacing = (-1.6).sp)
        Text("Всего решений", color = Color.White, fontWeight = FontWeight.Medium,
            fontSize = 14.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun Medallion(info: AppArt, modifier: Modifier, yaw: () -> Float = { 0f }) {
    val painter = remember { CoinPainter() }
    Canvas(modifier) {
        translate(center.x, center.y) {
            scale(size.minDimension/68f, size.minDimension/68f, Offset.Zero) {
                with(painter) { coin(info, yaw()) }
            }
        }
    }
}

@Composable
private fun CardLight(
    tint: Color, reveal: (() -> Float)?, tilt: () -> Offset, modifier: Modifier, entrance: () -> Float = { 1f },
) {
    val simple = lowMemoryDevice()
    Box(modifier.background(CardInk).drawWithCache {
        val w = size.width
        val h = size.height
        val radius = CornerRadius(32.dp.toPx())
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(tint.toArgb(), hsv)
        val hue = if (tint == Iris) 239f else hsv[0]
        val core = Color.hsv(hue, .83f, .97f)
        val hot = Color.hsv(when {
            hue < 44f -> hue + 35f
            hue < 175f -> hue + 13f
            hue < 255f -> hue - 26f
            else -> (hue + 10f) % 360f
        }, .43f, 1f)
        val clear = core.copy(0f)
        val sideLight = Brush.horizontalGradient(
            0f to core.copy(.32f), .045f to core.copy(.14f), .16f to clear,
            .80f to clear, .96f to core.copy(.09f), 1f to core.copy(.21f),
        )
        val top = Brush.verticalGradient(listOf(core.copy(.28f), clear), 0f, h * .12f)
        val floor = Brush.verticalGradient(
            .42f to clear, .53f to core.copy(.09f), .65f to core.copy(.55f),
            .80f to core.copy(.91f), .92f to core, 1f to lerp(core, hot, .64f),
        )
        val pool = Brush.radialGradient(
            0f to hot, .38f to hot.copy(.82f), 1f to hot.copy(0f),
            center = Offset.Zero, radius = w * .76f,
        )
        val shade = Brush.radialGradient(
            listOf(Color.Black.copy(.53f), Color.Black.copy(.27f), Color.Transparent),
            Offset(w * .16f, h * .84f), w * .52f,
        )
        val edge = Brush.linearGradient(
            0f to Color.White.copy(.45f), .25f to Ice.copy(.12f),
            .66f to tint.copy(.24f), 1f to hot.copy(.44f),
        )
        val stroke = Stroke(1.7.dp.toPx())
        val contours = List(if (reveal == null) 0 else if (simple) 10 else 26) { i ->
            val y = h * (.09f + .011f * i)
            Path().apply {
                moveTo(0f, y + h * .05f)
                cubicTo(w * .39f, y - h * .15f, w * .64f, y + h * .18f, w, y - h * .035f)
            }
        }
        val lines = Brush.horizontalGradient(listOf(clear, Ice.copy(.45f), tint.copy(.16f), Ice.copy(.65f)))
        val hairline = Stroke(.55.dp.toPx())
        onDrawBehind {
            val p = reveal?.invoke() ?: 0f
            val delta = tilt()
            val offset = delta.x * (1f - p)
            val focus = (1f - abs(offset)).smooth() * (entrance() / .76f).smooth()
            val strength = focus * (1f - .8f * p)
            if (focus > 0f) {
                drawRect(sideLight, alpha = focus)
                drawRect(top, alpha = focus)
            }
            if (strength > 0f) translate(top = h * .29f * (1f - strength)) {
                drawRect(floor, alpha = strength)
                translate(w * (.53f - .38f * offset), h * 1.06f) {
                    scale(1f, .43f, Offset.Zero) { drawCircle(pool, w, Offset.Zero, strength) }
                }
            }
            if (strength > 0f) drawRect(shade, alpha = strength)
            if (p > 0) {
                translate(w * (.5f + .32f * delta.x), h * (.24f + .16f * delta.y)) {
                    drawCircle(pool, w, Offset.Zero, .28f * p)
                }
                translate(0f, delta.y * 10.dp.toPx()) {
                    contours.forEach { drawPath(it, lines, p * .7f, style = hairline) }
                }
            }
            drawRoundRect(edge, cornerRadius = radius, alpha = .52f + .48f * focus, style = stroke)
        }
    })
}

@Composable
internal fun CardDetails(
    card: OpenCard, info: AppArt, period: String, origin: Offset, motion: Boolean, dismiss: () -> Unit,
) {
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(closing, motion) {
        val target = if (closing) 0f else 1f
        if (motion) progress.animateTo(target, tween(Motion.DETAIL, easing = FastOutSlowInEasing))
        else progress.snapTo(target)
        if (closing) dismiss()
    }
    BackHandler { closing = true }
    var finger by remember { mutableStateOf(Offset.Zero) }
    val tilt by animateOffsetAsState(finger, spring(.78f, 280f), label = "Наклон")
    BoxWithConstraints(Modifier.fillMaxSize()
        .drawBehind { drawRect(Midnight.copy(.93f*progress.value)) }
        .semantics { paneTitle = "Подробности приложения" },
    ) {
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { closing = true } })
        val density = LocalDensity.current
        val p = progress.value
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val bounds = card.bounds.translate(-origin)
        val finalW = min(w*.9f, with(density) { 410.dp.toPx() })
        val finalH = min(h*.94f, with(density) { (484.dp*density.fontScale.coerceAtLeast(1f)).toPx() })
        val target = Rect(Offset((w-finalW)/2,(h-finalH)/2), Size(finalW, finalH))
        val frame = androidx.compose.ui.geometry.lerp(bounds,target,p)
        Box(Modifier.offset { IntOffset(frame.left.roundToInt(),frame.top.roundToInt()) }
            .size(with(density){frame.width.toDp()},with(density){frame.height.toDp()})
            .pointerInput(motion) {
                // Observe before child scrolling, leaving the numbers and close button interactive.
                if (motion) awaitPointerEventScope {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed }
                        finger = if (change == null) Offset.Zero else Offset(
                            (2*change.position.x/size.width-1).coerceIn(-1f,1f),
                            (2*change.position.y/size.height-1).coerceIn(-1f,1f),
                        )
                    }
                }
            }
        ) {
            CardLight(info.tint, { p }, { tilt }, Modifier.matchParentSize().graphicsLayer {
                shape = CardShape
                clip = true
                rotationY = 5*tilt.x
                rotationX = -5*tilt.y
                cameraDistance = density.density*16f
            })
            val app = card.app
            val inset = with(density) { frame.width.toDp() }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(CardInset)) {
                CardHeader(info, false, inset, p, tilt.x)
                Spacer(Modifier.height(38.dp + 28.dp * p))
                if (p >= .5f) Column(Modifier.alpha(2 * p - 1)) {
                    Text(info.label, color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(period, color = Mist, fontSize = 15.sp)
                    Spacer(Modifier.height(22.dp))
                    Text("${app.reflected} из ${app.total}", color = Color.White, fontSize = 36.sp,
                        fontWeight = FontWeight.Bold)
                    Text("Передумал · ${app.percent}%", color = Ice, fontSize = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Продолжил · ${app.continued}", color = TextPrimary, fontSize = 16.sp)
                    Spacer(Modifier.height(24.dp))
                }
            }
            if (p < .5f) DecisionTotal(app.total, inset, Modifier.align(Alignment.BottomStart)
                .padding(CardInset).alpha(1f - 2 * p))
            IconButton(onClick = { closing = true }, Modifier.align(Alignment.TopEnd).padding(6.dp).alpha(p)) {
                Icon(Icons.Filled.Close, "Закрыть", tint = TextPrimary)
            }
        }
    }
}
