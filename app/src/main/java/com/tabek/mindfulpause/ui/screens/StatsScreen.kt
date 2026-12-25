package com.tabek.mindfulpause.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.data.*
import com.tabek.mindfulpause.ui.MainViewModel
import com.tabek.mindfulpause.ui.StatsState
import com.tabek.mindfulpause.ui.motion.*
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.flow.first

private val Period.title get() = when (this) {
    Period.TODAY -> "Сегодня"
    Period.WEEK -> "Неделя"
    Period.ALL -> "Всё время"
}

@Composable
fun StatsScreen(vm: MainViewModel) {
    val state by vm.stats.collectAsState()
    val config by vm.pauseConfig.collectAsState()
    StatsContent(state, vm.introPlayed, { vm.introPlayed = true }, vm.selectedPackage,
        { vm.selectedPackage = it }, vm::setPeriod, soundEnabled = config?.exitSound == true)
}

@Composable
internal fun StatsContent(
    state: StatsState, played: Boolean, markPlayed: () -> Unit, selected: String?,
    select: (String?) -> Unit, setPeriod: (Period) -> Unit, soundEnabled: Boolean,
) {
    val motion = motionEnabled()
    val art = rememberArt(state.apps)
    val summary = state.summary
    val empty = state.apps?.isEmpty() == true
    val latest by rememberUpdatedState(state)
    var intro by remember { mutableStateOf(!played) }
    val collecting = intro && !empty && !state.failed && motion
    val sounds by rememberCapsuleSounds(collecting && soundEnabled && state.apps != null)
    var snapshot by remember { mutableStateOf(emptyList<String>()) }
    val timing = remember(snapshot) { CollectionTiming(snapshot.size) }
    val clock = remember { Animatable(0f) }
    val morph = remember { Animatable(0f) }
    var waiting by remember { mutableStateOf(false) }
    var selectedPkg by remember { mutableStateOf(selected) }
    var detail by remember(state.period) { mutableStateOf<OpenCard?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val scroll = rememberScrollState()
    fun skip() {
        markPlayed()
        intro = false
    }
    LaunchedEffect(motion, intro, empty, state.failed, state.apps == null) {
        if (!intro) return@LaunchedEffect
        if (state.failed || empty) {
            if (snapshot.isNotEmpty()) skip()
            return@LaunchedEffect
        }
        if (state.apps == null) return@LaunchedEffect
        if (!motion) {
            skip()
            return@LaunchedEffect
        }
        markPlayed()
        snapshot = state.apps.map { it.packageName }
        val plan = CollectionTiming(snapshot.size)
        var previous = clock.value
        clock.animateTo(plan.closed.toFloat(), tween(plan.closed, easing = LinearEasing)) {
            plan.landingBetween(previous, value)?.let { slot ->
                if (intro) sounds?.land(slot, plan.stackSize(slot) > 0)
            }
            previous = value
        }
        if (intro) sounds?.seal()
        if (latest.summary == null) {
            waiting = true
            snapshotFlow { latest.summary }.first { it != null }
            waiting = false
        }
        morph.animateTo(1f, tween(Motion.MORPH))
        intro = false
    }
    LaunchedEffect(summary) {
        if (summary != null && summary.indexFor(selectedPkg) == 0) {
            selectedPkg = null
            select(null)
        }
    }
    // Both the badge and the coin resolve the same icon, even when it arrives mid-flight.
    val coins = if (collecting) List(timing.slots) { art.art(snapshot[it]) } else emptyList()
    val hidden = if (collecting) Modifier.clearAndSetSemantics {} else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().background(Midnight).onGloballyPositioned { origin = it.positionInRoot() }) {
        val compact = maxHeight < 510.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll, enabled = detail == null && (!collecting || compact))
                .then(if (detail == null) Modifier else Modifier.clearAndSetSemantics {}),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Статистика", Modifier.weight(1f), color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                if (collecting) TextButton(onClick = ::skip) { Text("Пропустить", color = Ice) }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.padding(horizontal = 20.dp)) {
                PeriodSelector(state.period) { period ->
                    if (period != state.period) {
                        if (collecting && snapshot.isNotEmpty()) skip()
                        setPeriod(period)
                    }
                }
            }
            if (state.failed) {
                Spacer(Modifier.height(70.dp))
                Text("Не удалось загрузить статистику",color = TextPrimary)
                TextButton(onClick = { setPeriod(state.period) }) { Text("Повторить",color = Ice) }
                return@Column
            }
            if (empty) {
                Box(Modifier.padding(20.dp)) { EmptyStats() }
                return@Column
            }
            if (summary == null && !collecting) {
                Text("Загружаем данные…", Modifier.padding(32.dp), color = Mist)
                return@Column
            }
            val page = summary?.let { it.page(it.indexFor(selectedPkg)) }
            val info = art.art(page?.packageName.orEmpty())
            val reveal = { if (collecting) morph.value else 1f }
            Box(Modifier.fillMaxWidth().height(288.dp), contentAlignment = Alignment.Center) {
                if (collecting) Capsule(coins, timing, { clock.value }, { morph.value },
                    Modifier.matchParentSize().graphicsLayer {
                        // Keep the loading silhouette in place when the first package list arrives.
                        alpha = (.48f + .52f * (clock.value / Motion.APPEAR).unit()) * (1f - morph.value)
                    })
                if (page != null) {
                    ParticleRing(page.share, info.tint, reveal, motion, Modifier.matchParentSize().graphicsLayer {
                        alpha = reveal()
                    })
                    Box(hidden.graphicsLayer {
                        alpha = reveal()
                        translationY = 22.dp.toPx()*(1f-reveal())
                    }) { RingNumbers(page, motion) }
                }
            }
            Box(contentAlignment = Alignment.TopCenter) {
                if (collecting) CollectionLabel(coins, timing, { clock.value }, waiting,
                    Modifier.padding(horizontal = 18.dp).graphicsLayer { alpha = (1f-morph.value*2f).unit() })
                if (summary != null && page != null) {
                    Column(hidden.fillMaxWidth().graphicsLayer {
                        alpha = ((reveal()-.42f)/.58f).unit()
                        translationY = 56.dp.toPx()*(1f-reveal())
                    }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(info.label, Modifier.padding(horizontal = 16.dp), color = TextPrimary,
                            fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
                        Text("Продолжил · ${page.continued}", color = Mist, fontSize = 14.sp)
                        StatsPager(summary, art, selectedPkg, motion, detail?.app?.packageName, enabled = !collecting,
                            select = { selectedPkg = it; select(it) }, open = { detail = it })
                        AllStats(summary)
                    }
                }
            }
        }
        detail?.let { card ->
            CardDetails(card, art.art(card.app.packageName), state.period.title, origin, motion) { detail = null }
        }
    }
}

@Composable
private fun RingNumbers(app: AppBreakdown, motion: Boolean) {
    AnimatedContent(app, transitionSpec = {
        if (motion) (slideInVertically(tween(Motion.SUMMARY)) { it/3 } + fadeIn(tween(Motion.SUMMARY)))
            .togetherWith(slideOutVertically(tween(Motion.SUMMARY)) { -it/3 } + fadeOut())
        else EnterTransition.None togetherWith ExitTransition.None
    }, label = "Решения") { item ->
        Column(Modifier.width(158.dp).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${item.reflected} из ${item.total}", color = TextPrimary, fontWeight = FontWeight.Bold,
                fontSize = if (item.total < 100) 24.sp else 18.sp, textAlign = TextAlign.Center)
            Text("Передумал", color = Mist, fontSize = 14.sp)
            Text("${item.percent}%", color = Ice, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AllStats(s: Stats) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
        SectionTitle("ВСЕ ПРИЛОЖЕНИЯ")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigStat(Modifier.weight(1f), "${s.streakDays}", "дней подряд", true)
            BigStat(Modifier.weight(1f), "${s.reflectPercent}%", "передумал", false)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigStat(Modifier.weight(1f), "${s.reflected}", "вышел", false)
            BigStat(Modifier.weight(1f), "${s.continued}", "продолжил", false)
        }
        Spacer(Modifier.height(24.dp))
        SectionTitle("ВСЕ ПРИЛОЖЕНИЯ · ${s.perDay.size} ДН.")
        GlassCard {
            Column(Modifier.padding(16.dp)) {
                DayChart(s.perDay)
                Spacer(Modifier.height(10.dp))
                LegendRow()
            }
        }
    }
}

@Composable
private fun PeriodSelector(selected: Period, onSelect: (Period) -> Unit) {
    GlassTabs(Period.entries.map { it.title }, selected.ordinal) { onSelect(Period.entries[it]) }
}

@Composable
private fun BigStat(modifier: Modifier, value: String, label: String, highlight: Boolean) {
    GlassCard(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, color = if (highlight) Lagoon else TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(label, color = Mist, fontSize = 13.sp)
        }
    }
}

/** Stacked bar chart: reflected (mint) over continued (muted), one bar per day. */
@Composable
private fun DayChart(days: List<DayBucket>) {
    val maxTotal = (days.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp),
    ) {
        val n = days.size
        if (n == 0) return@Canvas
        val gap = size.width * 0.02f
        val barW = (size.width - gap * (n - 1)) / n
        days.forEachIndexed { i, d ->
            val x = i * (barW + gap)
            val totalH = size.height * (d.total.toFloat() / maxTotal)
            val reflH = if (d.total == 0) 0f else totalH * (d.reflected.toFloat() / d.total)
            val contH = totalH - reflH
            // continued (bottom, muted)
            if (contH > 0) {
                drawRoundedBar(x, size.height - contH, barW, contH, Color(0xFF555B7B))
            }
            // reflected (top, green)
            if (reflH > 0) {
                drawRoundedBar(x, size.height - totalH, barW, reflH, Lagoon)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundedBar(
    x: Float, y: Float, w: Float, h: Float, color: Color,
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(x, y),
        size = Size(w, h),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.25f, w * 0.25f),
    )
}

@Composable
private fun LegendRow() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LegendDot(Lagoon, "Передумал")
        LegendDot(Color(0xFF555B7B), "Продолжил")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.size(6.dp))
        Text(label, color = Mist, fontSize = 12.sp)
    }
}

@Composable
private fun EmptyStats() {
    GlassCard {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Пока пусто", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Как только сработает первая пауза — здесь появится статистика.",
                color = TextMuted,
                fontSize = 14.sp,
            )
        }
    }
}
