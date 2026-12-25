package com.tabek.mindfulpause.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.data.AppInfo
import com.tabek.mindfulpause.data.BlockRepository
import com.tabek.mindfulpause.data.TimedBlock
import com.tabek.mindfulpause.ui.theme.*

@Composable
internal fun BlockSheet(
    app: AppInfo,
    now: Long,
    activeBlock: TimedBlock?,
    dailyLimit: Int?,
    onBlock: (durationMs: Long?) -> Unit,
    onUnblock: () -> Unit,
    onSetLimit: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    PauseSheet(app.label, onDismiss, app) {
        if (activeBlock != null && activeBlock.isActive(now)) {
            GlassCard {
                Column(Modifier.padding(18.dp)) {
                    Text("Приложение заблокировано", color = TextPrimary, fontWeight = FontWeight.Medium)
                    Text(activeBlock.remaining(now)?.let { "Осталось ${formatRemaining(it)}" }
                        ?: "Без ограничения времени", color = Accent)
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(onClick = onUnblock, modifier = Modifier.fillMaxWidth()) {
                        Text("Снять блокировку")
                    }
                }
            }
        } else {
            SectionTitle("ВРЕМЯ БЛОКИРОВКИ")
            PresetGrid(onBlock)
            Spacer(Modifier.height(12.dp))
            NumberAction("Часов", "Заблокировать", null, 2) { hours ->
                if (hours != null && hours > 0) onBlock(hours * 3_600_000L)
            }
        }
        Spacer(Modifier.height(24.dp))
        SectionTitle("ЛИМИТ ОТКРЫТИЙ В ДЕНЬ")
        NumberAction("Сколько раз", "Задать", dailyLimit, 3, onSetLimit)
        if (dailyLimit != null) {
            TextButton(onClick = { onSetLimit(null) }) { Text("Убрать лимит", color = Accent) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetGrid(onBlock: (Long?) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / (98.dp * LocalDensity.current.fontScale)).toInt().coerceIn(1, 3)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BlockRepository.PRESETS_MIN.forEach { min ->
                val label = when (min) {
                    null -> "Бессрочно"
                    60 -> "1 час"
                    180 -> "3 часа"
                    300 -> "5 часов"
                    else -> "$min мин"
                }
                FilledTonalButton(
                    onClick = { onBlock(min?.let { it * 60_000L }) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(15.dp),
                ) { Text(label, fontSize = 14.sp) }
            }
        }
    }
}

@Composable
private fun NumberAction(
    label: String, action: String, current: Int?, digits: Int, submit: (Int?) -> Unit,
) {
    var value by rememberSaveable(current) { mutableStateOf(current?.toString().orEmpty()) }
    val shape = RoundedCornerShape(15.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth < 276.dp * LocalDensity.current.fontScale
        val field: @Composable (Modifier) -> Unit = { modifier ->
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.filter(Char::isDigit).take(digits) },
                modifier = modifier,
                label = { Text(label, fontSize = 14.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = shape,
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Divider),
            )
        }
        val confirm: @Composable (Modifier) -> Unit = { modifier ->
            Button(
                onClick = { submit(value.toIntOrNull()) },
                enabled = (value.toIntOrNull() ?: 0) > 0 || current != null,
                modifier = modifier.heightIn(min = 54.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = AccentDeep, contentColor = TextPrimary),
            ) { Text(action, fontSize = 15.sp) }
        }
        if (stack) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            field(Modifier.fillMaxWidth())
            confirm(Modifier.fillMaxWidth())
        } else Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            field(Modifier.weight(1f))
            confirm(Modifier.widthIn(min = 144.dp))
        }
    }
}

internal fun formatRemaining(ms: Long): String {
    if (ms < 60_000L) return "меньше минуты"
    val minutes = (ms - 1) / 60_000L + 1
    return when {
        minutes < 60 -> "$minutes мин"
        minutes % 60 == 0L -> "${minutes / 60} ч"
        else -> "${minutes / 60} ч ${minutes % 60} мин"
    }
}
