package com.tabek.mindfulpause.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.tabek.mindfulpause.data.AppInfo
import com.tabek.mindfulpause.ui.theme.Accent
import com.tabek.mindfulpause.ui.theme.AccentDeep
import com.tabek.mindfulpause.ui.theme.Divider
import com.tabek.mindfulpause.ui.theme.SurfaceGlass
import com.tabek.mindfulpause.ui.theme.TextMuted
import com.tabek.mindfulpause.ui.theme.TextPrimary

/** Which subset of apps the picker is currently showing. */
enum class AppFilter(val key: String) {
    SOCIAL("social"),
    ALL("all"),
    ACTIVE("active");

    companion object {
        fun fromKey(key: String): AppFilter = entries.firstOrNull { it.key == key } ?: SOCIAL
    }
}

@Composable
fun AppPicker(
    apps: List<AppInfo>,
    tracked: Set<String>,
    blockedPackages: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onOpenBlock: (String) -> Unit,
    filter: AppFilter,
    loading: Boolean,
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
    val ordered = remember(apps, filter, editingSocial, tracked, blockedPackages) {
        apps.asSequence()
            .filter {
                // In edit mode show every app so the user can pick the social set.
                when {
                    editingSocial -> true
                    else -> when (filter) {
                        AppFilter.SOCIAL -> it.isSocial
                        AppFilter.ALL -> true
                        AppFilter.ACTIVE ->
                            it.packageName in tracked || it.packageName in blockedPackages
                    }
                }
            }
            .sortedWith(
                compareByDescending<AppInfo> { it.usageTimeMs }
                    .thenBy { it.label.lowercase() }
            ).toList()
    }
    val visible = remember(ordered, query) {
        if (query.isBlank()) ordered
        else ordered.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    GlassCard {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onFilterChange(AppFilter.SOCIAL) }) {
                Text(
                    "Соцсети",
                    color = if (filter == AppFilter.SOCIAL) Accent else TextMuted,
                    fontSize = 13.sp,
                )
            }
            TextButton(onClick = { onFilterChange(AppFilter.ACTIVE) }) {
                Text(
                    "Активные",
                    color = if (filter == AppFilter.ACTIVE) Accent else TextMuted,
                    fontSize = 13.sp,
                )
            }
            TextButton(onClick = { onFilterChange(AppFilter.ALL) }) {
                Text(
                    "Все",
                    color = if (filter == AppFilter.ALL) Accent else TextMuted,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            if (filter == AppFilter.SOCIAL) {
                if (editingSocial) {
                    TextButton(onClick = onEditCancel) {
                        Text("Отмена", color = TextMuted, fontSize = 13.sp)
                    }
                    TextButton(onClick = onEditDone) {
                        Text("Готово", color = Accent, fontSize = 13.sp)
                    }
                } else {
                    IconButton(onClick = onEditStart) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Редактировать список соцсетей",
                            tint = TextMuted,
                        )
                    }
                }
            }
        }

        if (editingSocial) {
            Text(
                "Отметьте приложения, которые должны быть в списке «Соцсети».",
                color = TextMuted,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        if (loading) {
            Box(
                Modifier.fillMaxWidth().padding(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Accent, strokeWidth = 2.dp)
            }
            return@GlassCard
        }

        if (error != null) {
            Text(error, color = TextMuted, modifier = Modifier.padding(16.dp))
            TextButton(onClick = onRetry) { Text("Повторить", color = Accent) }
            return@GlassCard
        }

        SearchField(
            query = query,
            onQueryChange = { query = it },
        )

        if (visible.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        query.isNotBlank() -> "Ничего не найдено"
                        filter == AppFilter.SOCIAL -> "Соцсети не найдены. Откройте «Все»."
                        filter == AppFilter.ACTIVE ->
                            "Нет приложений с паузой или блокировкой"
                        else -> "Нет доступных приложений"
                    },
                    color = TextMuted,
                    fontSize = 14.sp,
                )
            }
            return@GlassCard
        }

        // A bounded viewport avoids composing every row inside Home's scroll container.
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
            itemsIndexed(visible, key = { _, app -> app.packageName }) { i, app ->
                AppRow(
                    app = app,
                    checked = if (editingSocial) app.isSocial else app.packageName in tracked,
                    blocked = if (editingSocial) false else app.packageName in blockedPackages,
                    onCheckedChange = { checked ->
                        if (editingSocial) onToggleSocial(app.packageName, checked)
                        else onToggle(app.packageName, checked)
                    },
                    onLockClick = { onOpenBlock(app.packageName) },
                    hideLock = editingSocial,
                )
                if (i < visible.lastIndex) {
                    HorizontalDivider(
                        color = Divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(start = 64.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        placeholder = { Text("Поиск приложения", color = TextMuted, fontSize = 15.sp) },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = TextMuted)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Очистить", tint = TextMuted)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = Accent,
            unfocusedBorderColor = Divider,
            cursorColor = Accent,
        ),
    )
}

@Composable
private fun AppRow(
    app: AppInfo,
    checked: Boolean,
    blocked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onLockClick: () -> Unit,
    hideLock: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconPainter = remember(app.packageName) { app.icon?.let { IconPainter(it) } }
        if (iconPainter != null) {
            Image(
                painter = iconPainter,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
            )
        } else {
            Box(Modifier.size(36.dp))
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (app.usageTimeMs > 0) {
                Text(
                    formatUsageTime(app.usageTimeMs),
                    color = TextMuted,
                    fontSize = 12.sp,
                )
            }
        }
        // Lock button — opens the blocking sheet for this app. Hidden while the
        // user is editing the social list, where the switch means something else.
        if (!hideLock) {
            IconButton(onClick = onLockClick) {
                Icon(
                    imageVector = if (blocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = "Блокировка",
                    tint = if (blocked) Accent else TextMuted,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = AccentDeep,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = SurfaceGlass,
                uncheckedBorderColor = Divider,
            ),
        )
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

/** Wraps a Drawable app icon as a Compose Painter. */
private class IconPainter(
    private val drawable: android.graphics.drawable.Drawable,
) : Painter() {
    private val bitmap = drawable.toBitmap(
        width = drawable.intrinsicWidth.coerceAtLeast(1),
        height = drawable.intrinsicHeight.coerceAtLeast(1),
    ).asImageBitmap()

    override val intrinsicSize = androidx.compose.ui.geometry.Size(
        bitmap.width.toFloat(),
        bitmap.height.toFloat(),
    )

    override fun DrawScope.onDraw() {
        drawImage(
            bitmap,
            dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
        )
    }
}
