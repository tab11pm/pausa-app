package com.tabek.mindfulpause.ui.screens

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.ui.geometry.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.*

internal data class OpenCard(val app: AppBreakdown, val bounds: Rect)

@Composable
internal fun StatsPager(
    stats: Stats, art: Map<String, AppArt>, selected: String?, motion: Boolean, hidden: String?, enabled: Boolean,
    select: (String?) -> Unit, open: (OpenCard) -> Unit,
) = WithoutPressRipple {
    val initial = stats.indexFor(selected)
    val pager = rememberPagerState(initialPage = initial) { stats.perApp.size + 1 }
    val currentSelect by rememberUpdatedState(select)
    LaunchedEffect(stats.perApp) {
        if (pager.currentPage != initial) pager.scrollToPage(initial)
        snapshotFlow { pager.settledPage }.collect { page ->
            currentSelect(stats.perApp.getOrNull(page-1)?.packageName)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pad = ((maxWidth - 224.dp)/2).coerceAtLeast(24.dp).coerceAtMost(maxWidth*.20f)
        HorizontalPager(
            state = pager, userScrollEnabled = enabled, contentPadding = PaddingValues(horizontal = pad, vertical = 10.dp),
            pageSpacing = 14.dp, key = { stats.page(it).packageName },
        ) { i ->
            val app = stats.page(i)
            val info = art.art(app.packageName)
            var bounds by remember { mutableStateOf(Rect.Zero) }
            val offset = { (pager.currentPage - i + pager.currentPageOffsetFraction).coerceIn(-1f,1f) }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 176.dp)
                    .onGloballyPositioned { bounds = Rect(it.positionInRoot(), it.size.toSize()) }
                    .graphicsLayer {
                        val d = offset()
                        if (motion) {
                            rotationY = -14f*d
                            translationY = abs(d)*8.dp.toPx()
                            cameraDistance = 16f*density
                        }
                        alpha = if (hidden == app.packageName) 0f else 1f-abs(d)*.57f
                    }
                    .clip(CardShape)
                    .then(if (i == 0) Modifier else Modifier.clickable(
                        enabled = enabled && i == pager.settledPage && !pager.isScrollInProgress,
                        onClickLabel = "Подробнее",
                    ) { open(OpenCard(app,bounds)) })
                    .semantics(mergeDescendants = true) {}
            ) {
                CardLight(info.tint, { 0f }, { Offset(offset(),0f) }, Modifier.matchParentSize())
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (i == 0) Icon(Icons.Default.GridView, null, Modifier.size(34.dp), tint = Ice)
                        else Medallion(info, Modifier.size(34.dp))
                        Spacer(Modifier.width(9.dp))
                        Text(info.label, color = TextPrimary, fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(38.dp))
                    Text("${app.total}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 36.sp)
                    Text("Всего решений", color = TextPrimary, fontSize = 14.sp)
                }
            }
        }
    }
}

private val CardShape = RoundedCornerShape(24.dp)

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
private fun CardLight(tint: Color, reveal: () -> Float, tilt: () -> Offset, modifier: Modifier) {
    val simple = lowMemoryDevice()
    Box(modifier.clip(CardShape).background(Color(0xFF10121D)).drawWithCache {
        val w = size.width
        val h = size.height
        val contours = List(if (simple) 10 else 26) { i ->
            val y = h*(.09f + .011f*i)
            Path().apply {
                moveTo(0f,y+h*.05f)
                cubicTo(w*.39f,y-h*.15f,w*.64f,y+h*.18f,w,y-h*.035f)
            }
        }
        val edge = Brush.linearGradient(listOf(Ice.copy(.56f),tint.copy(.2f),tint,Ice.copy(.48f)))
        val lines = Brush.horizontalGradient(listOf(tint.copy(0f),Ice.copy(.45f),tint.copy(.16f),Ice.copy(.65f)))
        val light = Brush.radialGradient(listOf(lerp(tint, Color.White, .38f), tint, tint.copy(0f)), Offset.Zero, w*.85f)
        val shade = Brush.verticalGradient(listOf(Midnight.copy(0f), Midnight.copy(.34f)), h*.65f,h)
        onDrawBehind {
            val p = reveal()
            val delta = tilt()
            translate(w*(.68f-.28f*delta.x), h*(1.08f-.31f*p)) {
                scale(1.3f,.58f,Offset.Zero) { drawCircle(light,w*1.5f,Offset.Zero,1f-.73f*p) }
            }
            translate(w*(.32f+.35f*delta.x), h*(.16f+.13f*delta.y)) {
                drawCircle(light,w,Offset.Zero,.07f+.24f*p)
            }
            drawRect(shade)
            if (p>0f) translate(0f,delta.y*10.dp.toPx()) {
                contours.forEach { drawPath(it,lines,p*.7f,style = Stroke(.55.dp.toPx())) }
            }
            drawRoundRect(edge,cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx()),
                style = Stroke(1.8.dp.toPx()))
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
                rotationY = 5*tilt.x
                rotationX = -5*tilt.y
                cameraDistance = density.density*16f
            })
            val app = card.app
            val size = 34.dp + 90.dp*p
            val inset = with(density) { frame.width.toDp() }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Medallion(info, Modifier.offset(x = ((inset - size)/2-18.dp)*p, y = 32.dp*p).size(size)) {
                        .55f*sin(PI.toFloat()*p)+tilt.x*.48f
                    }
                    if (p < .5f) Text(info.label, Modifier.padding(start = 9.dp).alpha(1f-p*2),
                        color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2)
                }
                Spacer(Modifier.height(38.dp + 28.dp*p))
                if (p < .5f) {
                    Column(Modifier.alpha(1f-p*2)) {
                        Text("${app.total}",color = TextPrimary,fontWeight = FontWeight.Bold,fontSize = 36.sp)
                        Text("Всего решений",color = TextPrimary,fontSize = 14.sp)
                    }
                } else Column(Modifier.alpha(2*p-1)) {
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
            IconButton(onClick = { closing = true }, Modifier.align(Alignment.TopEnd).padding(6.dp).alpha(p)) {
                Icon(Icons.Filled.Close, "Закрыть", tint = TextPrimary)
            }
        }
    }
}
