package com.tabek.mindfulpause.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.tabek.mindfulpause.data.AppInfo
import com.tabek.mindfulpause.ui.motion.AppListLoader
import com.tabek.mindfulpause.ui.motion.rememberLoadPhase
import com.tabek.mindfulpause.ui.theme.*
import kotlinx.coroutines.launch

/** Which subset of apps the picker is currently showing. */
enum class AppFilter(val key: String) {
    SOCIAL("social"),
    ALL("all"),
    ACTIVE("active");

    companion object {
        fun fromKey(key: String): AppFilter = entries.firstOrNull { it.key == key } ?: SOCIAL
    }
}

internal fun appsForFilter(
    apps: List<AppInfo>, filter: AppFilter, tracked: Set<String>, blocked: Set<String>,
): List<AppInfo> = apps.filter { app ->
    when (filter) {
        AppFilter.SOCIAL -> app.isSocial
        AppFilter.ACTIVE -> app.packageName in tracked || app.packageName in blocked
        AppFilter.ALL -> true
    }
}.sortedWith(compareByDescending<AppInfo> { it.usageTimeMs }.thenBy { it.label.lowercase() })

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppPicker(
    header: @Composable () -> Unit,
    footer: @Composable () -> Unit,
    apps: List<AppInfo>,
    tracked: Set<String>,
    blockedPackages: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onOpenBlock: (String) -> Unit,
    filter: AppFilter,
    loading: Boolean,
    soundEnabled: Boolean,
    error: String?,
    onFilterChange: (AppFilter) -> Unit,
    onRetry: () -> Unit,
    editingSocial: Boolean,
    onEditStart: () -> Unit,
    onEditDone: () -> Unit,
    onEditCancel: () -> Unit,
    onToggleSocial: (String, Boolean) -> Unit,
) {
    var query by rememberSaveable(filter, editingSocial) { mutableStateOf("") }
    val subset = if (editingSocial) AppFilter.ALL else filter
    val active = subset == AppFilter.ACTIVE
    val ordered = remember(apps, subset, if (active) tracked else null, if (active) blockedPackages else null) {
        appsForFilter(apps, subset, tracked, blockedPackages)
    }
    val visible = remember(ordered, query) {
        if (query.isBlank()) ordered
        else ordered.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    var searching by rememberSaveable(filter, editingSocial) { mutableStateOf(false) }
    val list = rememberLazyListState()
    val phase = rememberLoadPhase(loading, soundEnabled)
    val scope = rememberCoroutineScope()
    val filters = listOf(AppFilter.SOCIAL, AppFilter.ACTIVE, AppFilter.ALL)
    fun closeSearch() {
        if (searching) scope.launch { list.scrollToItem(0) }
        query = ""
        searching = false
    }
    BackHandler(enabled = searching || editingSocial) {
        if (searching) closeSearch() else onEditCancel()
    }
    val controls: @Composable (Boolean) -> Unit = { narrow ->
        Column(Modifier.fillMaxWidth().background(Background).padding(horizontal = 20.dp)) {
            if (searching) {
                SearchField(query, { query = it }, ::closeSearch)
            } else {
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (editingSocial) "Соцсети" else "Приложения",
                        Modifier.weight(1f).semantics { heading() }, color = TextPrimary, fontSize = if (narrow) 18.sp else 22.sp,
                        letterSpacing = (-.5).sp, fontWeight = FontWeight.SemiBold)
                    if (filter == AppFilter.SOCIAL && !editingSocial) {
                        IconButton(onClick = onEditStart) {
                            Icon(Icons.Outlined.Edit, "Редактировать список соцсетей",
                                Modifier.size(21.dp), tint = Mist)
                        }
                    }
                    IconButton(onClick = {
                        searching = true
                        scope.launch { list.scrollToItem(0) }
                    }) { Icon(Icons.Outlined.Search, "Поиск приложений", tint = TextPrimary) }
                }
            }
            if (editingSocial) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onEditCancel) { Text("Отмена", color = Mist) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onEditDone) { Text("Готово", color = Accent) }
                }
            }
            GlassTabs(listOf("Соцсети", "Активные", "Все"), filters.indexOf(filter)) { i ->
                if (filters[i] != filter) {
                    if (searching) closeSearch()
                    else if (list.firstVisibleItemIndex > 0) scope.launch { list.scrollToItem(1) }
                    onFilterChange(filters[i])
                }
            }
            Spacer(Modifier.height(9.dp))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = maxWidth >= 630.dp
        val left = (maxWidth * .45f).coerceAtMost(420.dp)
        val font = LocalDensity.current.fontScale
        val narrow = (if (split) maxWidth - left else maxWidth) < 126.dp + 112.dp * font
        val loaderHeight = (maxHeight * .4f / font.coerceAtLeast(1f)).coerceIn(136.dp, 300.dp)
        val pin = maxHeight >= 270.dp + 54.dp * font
        Row(Modifier.fillMaxSize()) {
            if (split) {
                Box(Modifier.width(left).fillMaxHeight().verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.CenterStart) { Column { header() } }
            }
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = list,
                contentPadding = PaddingValues(bottom = 22.dp)) {
                item(key = "pause") {
                    if (!split) AnimatedVisibility(!searching,
                        enter = expandVertically(tween(265), Alignment.Bottom),
                        exit = shrinkVertically(tween(215), Alignment.Bottom),
                    ) { Column { header() } }
                }
                if (pin) stickyHeader(key = "controls") { controls(narrow) }
                else item(key = "controls") { controls(narrow) }
                if (editingSocial) item {
                    Text("Отметь приложения для списка «Соцсети».", color = Mist, fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp))
                }
                when {
                    phase != null -> item(key = "loading") {
                        val space by remember(list) {
                            derivedStateOf {
                                val layout = list.layoutInfo
                                val top = layout.visibleItemsInfo.firstOrNull { it.key == "loading" }?.offset
                                top?.let { layout.viewportEndOffset - it }
                            }
                        }
                        val height = with(LocalDensity.current) { space?.toDp() ?: loaderHeight }
                        AppListLoader(phase, Modifier.heightIn(max = height.coerceIn(136.dp, loaderHeight)))
                    }
                    error != null -> item {
                        Column(Modifier.padding(20.dp)) {
                            Text(error, color = TextMuted)
                            TextButton(onClick = onRetry) { Text("Повторить") }
                        }
                    }
                    visible.isEmpty() -> item {
                        Column(Modifier.padding(horizontal = 22.dp, vertical = 16.dp)) {
                            Text(when {
                                query.isNotBlank() -> "Ничего не найдено"
                                filter == AppFilter.SOCIAL -> "В списке соцсетей пока пусто"
                                filter == AppFilter.ACTIVE -> "Пока нет приложений с паузой или блокировкой"
                                else -> "Нет доступных приложений"
                            }, color = Mist, fontSize = 15.sp)
                            if (filter != AppFilter.ALL && !editingSocial) {
                                TextButton(onClick = { closeSearch(); onFilterChange(AppFilter.ALL) }) {
                                    Text("Все приложения")
                                }
                            }
                        }
                    }
                    else -> itemsIndexed(visible, key = { _, app -> app.packageName }) { i, app ->
                        Column {
                            AppRow(
                                app = app,
                                checked = if (editingSocial) app.isSocial else app.packageName in tracked,
                                blocked = !editingSocial && app.packageName in blockedPackages,
                                onCheckedChange = { checked ->
                                    if (editingSocial) onToggleSocial(app.packageName, checked)
                                    else onToggle(app.packageName, checked)
                                },
                                onLockClick = { onOpenBlock(app.packageName) },
                                hideLock = editingSocial,
                            )
                            if (i < visible.lastIndex) {
                                HorizontalDivider(Modifier.padding(start = 76.dp, end = 20.dp),
                                    color = Divider.copy(.65f))
                            }
                        }
                    }
                }
                if (visible.isNotEmpty() && !searching && phase == null && error == null) {
                    item(key = "usage") { footer() }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, close: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).focusRequester(focus),
        placeholder = { Text("Поиск приложения", color = TextMuted, fontSize = 15.sp) },
        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = Accent) },
        trailingIcon = {
            IconButton(onClick = { if (query.isBlank()) close() else onChange("") }) {
                Icon(Icons.Outlined.Close, if (query.isBlank()) "Закрыть поиск" else "Очистить", tint = Mist)
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard.clearFocus() }),
        shape = RoundedCornerShape(18.dp),
    )
}

@Composable
private fun AppRow(
    app: AppInfo,
    checked: Boolean,
    blocked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onLockClick: () -> Unit,
    hideLock: Boolean,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 20.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (app.usageTimeMs > 0) {
                Spacer(Modifier.height(3.dp))
                Text(formatUsageTime(app.usageTimeMs), color = TextMuted, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
        if (!hideLock) {
            IconButton(onClick = onLockClick, modifier = Modifier.semantics {
                stateDescription = if (blocked) "Есть ограничение" else "Без ограничений"
            }) {
                Icon(if (blocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    "Блокировка и лимит для ${app.label}", Modifier.size(20.dp),
                    tint = if (blocked) Lagoon else TextMuted)
            }
        }
        Spacer(Modifier.width(6.dp))
        PauseSwitch(checked, onCheckedChange, Modifier.semantics {
            contentDescription = if (hideLock) "В списке соцсетей, ${app.label}" else "Пауза для ${app.label}"
        })
    }
}

@Composable
internal fun AppIcon(app: AppInfo) {
    val icon = remember(app.icon) { app.icon?.toBitmap(128, 128)?.asImageBitmap() }
    if (icon != null) {
        Image(icon, null, Modifier.size(42.dp))
    } else {
        Box(Modifier.size(42.dp).background(SurfaceElevated, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center) {
            Text(app.label.take(1), color = Ice, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatUsageTime(ms: Long): String {
    val minutes = ms / 1000 / 60
    val time = when {
        minutes < 1 -> "< 1 мин"
        minutes < 60 -> "${minutes} мин"
        else -> {
            val hours = minutes / 60
            val remainingMinutes = minutes % 60
            if (remainingMinutes == 0L) "${hours} ч"
            else "${hours} ч ${remainingMinutes} мин"
        }
    }
    // Usage is aggregated over the last 7 days, so label it as a weekly total.
    return "$time за неделю"
}
