package com.tabek.mindfulpause.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.data.AppInfo
import com.tabek.mindfulpause.ui.theme.*

private val cardShape = RoundedCornerShape(22.dp)
private val glassEdge = Brush.linearGradient(listOf(Ice.copy(.19f), Divider, Iris.copy(.15f)))

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(cardShape).background(SurfaceGlass)
            .border(1.dp, glassEdge, cardShape),
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PauseSheet(
    title: String, onDismiss: () -> Unit, app: AppInfo? = null, content: @Composable () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Midnight,
        scrimColor = Midnight.copy(.72f),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Mist.copy(.45f)) },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (app != null) {
                    AppIcon(app)
                    Spacer(Modifier.width(12.dp))
                }
                Text(title, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() })
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 4.dp, bottom = 10.dp, top = 4.dp).semantics { heading() },
        color = Mist, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .85.sp,
    )
}

@Composable
internal fun PressableTab(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = WithoutPressRipple {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth by animateFloatAsState(
        if (pressed) 1f else 0f, spring(.82f, 950f), label = "Нажатие на вкладку",
    )
    Box(
        modifier.selectable(selected, interactionSource = source, indication = LocalIndication.current,
            role = Role.Tab, onClick = onClick)
            .graphicsLayer {
                scaleX = 1f - .04f * depth
                scaleY = scaleX
                translationY = 1.dp.toPx() * depth
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
internal fun GlassTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val measure = rememberTextMeasurer()
    val scroll = rememberScrollState()
    val shape = RoundedCornerShape(18.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(shape).background(SurfaceGlass)
        .border(1.dp, Divider, shape).padding(horizontal = 4.dp)) {
        // Use the short label's spare space before letting very large text scroll.
        val density = LocalDensity.current
        val minimum = labels.map { with(density) { measure.measure(it, style).size.width.toDp() + 14.dp } }
        val slot = maxWidth / labels.size
        val spare = (maxWidth - minimum.reduce { a, b -> a + b }).coerceAtLeast(0.dp) / labels.size
        val widths = if (minimum.all { it <= slot }) List(labels.size) { slot }
            else minimum.map { it + spare }
        val target = widths.take(selected).fold(0.dp) { a, b -> a + b }
        val x by animateDpAsState(target, spring(.84f, 520f), label = "Положение вкладки")
        val width by animateDpAsState(widths[selected], spring(.84f, 520f), label = "Ширина вкладки")
        val offset = with(density) { (target + (widths[selected] - maxWidth) / 2).roundToPx() }
        LaunchedEffect(offset, scroll.maxValue) {
            // An unnecessary scroll animation consumes the next tap as a stop gesture.
            val destination = offset.coerceIn(0, scroll.maxValue)
            if (destination != scroll.value) scroll.animateScrollTo(destination)
        }
        Row(
            Modifier.horizontalScroll(scroll).height(IntrinsicSize.Min)
                .selectableGroup().drawWithCache {
                    val fill = Brush.horizontalGradient(listOf(Color(0xFF48418B), Color(0xFF36376B)))
                    val edge = Brush.verticalGradient(listOf(Accent.copy(.4f), Iris.copy(.08f)))
                    val radius = CornerRadius(14.dp.toPx())
                    val stroke = Stroke(1.dp.toPx())
                    onDrawBehind {
                        val origin = Offset(x.toPx(), 4.dp.toPx())
                        val bounds = Size(width.toPx(), size.height - 8.dp.toPx())
                        drawRoundRect(fill, origin, bounds, radius)
                        drawRoundRect(edge, origin, bounds, radius, style = stroke)
                    }
                },
        ) {
            labels.forEachIndexed { i, label ->
                val active = i == selected
                PressableTab(
                    active, { onSelect(i) },
                    Modifier.width(widths[i]).fillMaxHeight().heightIn(min = 48.dp),
                ) {
                    Text(label, Modifier.padding(vertical = 8.dp), style = style,
                        color = if (active) TextPrimary else Mist, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun PauseSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    source: MutableInteractionSource = remember { MutableInteractionSource() },
) = WithoutPressRipple {
    val pressed by source.collectIsPressedAsState()
    val progress by animateFloatAsState(if (checked) 1f else 0f, spring(.76f, 690f), label = "Переключатель")
    val stretch by animateFloatAsState(if (pressed) 1f else 0f, label = "Нажатие")
    val touch = if (onCheckedChange == null) Modifier else Modifier.clip(CircleShape)
        .toggleable(checked, interactionSource = source, indication = LocalIndication.current,
            role = Role.Switch, onValueChange = onCheckedChange)
    Spacer(modifier.size(48.dp).then(touch).drawWithCache {
        val width = 44.dp.toPx()
        val height = 26.dp.toPx()
        val r = CornerRadius(height / 2)
        val track = Size(width, height)
        val top = size.center - Offset(width, height) * .5f
        val active = Brush.linearGradient(listOf(Iris, Color(0xFF696BF5), Color(0xFF559CFF)))
        val border = Stroke(1.dp.toPx())
        onDrawBehind {
            val t = progress.coerceIn(0f, 1f)
            drawRoundRect(SurfaceElevated, top, track, r)
            drawRoundRect(active, top, track, r, alpha = t)
            drawRoundRect(Ice.copy(.28f), top, track, r, style = border)
            val pad = 3.dp.toPx()
            val diameter = height - 2 * pad
            val extra = 4.dp.toPx() * stretch
            val start = top + Offset(pad + (width - height - extra) * progress, pad)
            val thumb = Size(diameter + extra, diameter)
            drawRoundRect(Midnight.copy(.26f), start + Offset(0f, 1.4.dp.toPx()), thumb, r)
            drawRoundRect(lerp(Mist, Color.White, t), start, thumb, r)
        }
    })
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) = WithoutPressRipple {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth().toggleable(checked, interactionSource = source, indication = LocalIndication.current,
            role = Role.Switch, onValueChange = onCheckedChange)
            .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        PauseSwitch(checked, onCheckedChange = null, source = source)
    }
}
