package com.tabek.mindfulpause.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.Tab
import com.tabek.mindfulpause.ui.theme.*

@Composable
internal fun AppNavigation(active: Tab, onSelect: (Tab) -> Unit) {
    val index by animateFloatAsState(active.ordinal.toFloat(),
        spring(dampingRatio = .84f, stiffness = 505f), label = "Свет вкладки")
    val bars = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    BoxWithConstraints(Modifier.fillMaxWidth().background(Background)
        .windowInsetsPadding(bars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
        val compact = maxWidth < 207.dp * LocalDensity.current.fontScale
        Row(
            Modifier.fillMaxWidth().selectableGroup().drawWithCache {
                val slot = size.width / Tab.entries.size
                val glow = Brush.radialGradient(listOf(Iris.copy(.32f), Iris.copy(0f)), Offset.Zero,
                    minOf(slot * .68f, size.height))
                val edge = Brush.horizontalGradient(listOf(Iris, Ice, Lagoon), -21.dp.toPx(), 21.dp.toPx())
                onDrawBehind {
                    drawLine(Divider, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
                    val step = if (compact) 68.dp.toPx() else slot
                    translate(left = center.x + step * (index - 1f)) {
                        drawRect(glow, Offset(-slot, 0f), androidx.compose.ui.geometry.Size(slot * 2f, size.height))
                        drawLine(edge, Offset(-21.dp.toPx(), 1.dp.toPx()), Offset(21.dp.toPx(), 1.dp.toPx()),
                            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (tab in Tab.entries) {
                val current = tab == active
                val color by animateColorAsState(if (current) Accent else TextMuted, label = "Раздел")
                val (icon, label) = when (tab) {
                    Tab.HOME -> Icons.Outlined.Home to "Главная"
                    Tab.STATS -> Icons.Outlined.BarChart to "Статистика"
                    Tab.SETTINGS -> Icons.Outlined.Settings to "Настройки"
                }
                val iconOnly = compact && !current
                val space = if (iconOnly) Modifier.width(68.dp) else Modifier.weight(1f)
                PressableTab(current, { onSelect(tab) }, space) {
                    Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, if (iconOnly) label else null, Modifier.size(25.dp), tint = color)
                        if (!iconOnly) {
                            Spacer(Modifier.height(4.dp))
                            Text(label, color = color, textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
        }
    }
}
