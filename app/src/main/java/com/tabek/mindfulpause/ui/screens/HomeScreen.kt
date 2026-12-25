package com.tabek.mindfulpause.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.data.AppInfo
import com.tabek.mindfulpause.ui.MainViewModel
import kotlinx.coroutines.delay
import com.tabek.mindfulpause.ui.motion.HomePortal
import com.tabek.mindfulpause.ui.theme.*

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestBattery: () -> Unit,
) {
    val permissions by vm.permissions.collectAsState()
    val tracked by vm.trackedApps.collectAsState()
    val apps by vm.installedApps.collectAsState()
    val appsLoading by vm.appsLoading.collectAsState()
    val appsError by vm.appsError.collectAsState()
    var appFilter by rememberSaveable { mutableStateOf(AppFilter.SOCIAL.key) }
    val filter = remember(appFilter) { AppFilter.fromKey(appFilter) }
    // Edit mode for the "Соцсети" tab: shows every app, the switch = social membership.
    var editingSocial by rememberSaveable { mutableStateOf(false) }
    val config by vm.pauseConfig.collectAsState()
    val timedBlocks by vm.timedBlocks.collectAsState()
    val dailyLimits by vm.dailyLimits.collectAsState()
    val hasUsagePermission by vm.hasUsagePermission.collectAsState()
    var sheetPackage by rememberSaveable { mutableStateOf<String?>(null) }
    // Refresh lock icons at expiry, and the open sheet when its minute changes.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timedBlocks, sheetPackage) {
        while (true) {
            val current = System.currentTimeMillis()
            now = current
            val remaining = timedBlocks.values.mapNotNull { it.remaining(current) }.filter { it > 0 }
            val next = remaining.minOrNull() ?: break
            val shown = timedBlocks[sheetPackage]?.remaining(current) ?: 0L
            val change = when {
                shown > 60_000 -> (shown - 1) % 60_000L + 1L
                shown == 60_000L -> 1L
                else -> next
            }
            delay(minOf(next, change))
        }
    }
    val blockedPackages = remember(timedBlocks, dailyLimits, now) {
        timedBlocks.filterValues { it.isActive(now) }.keys + dailyLimits.keys
    }
    val context = LocalContext.current
    val requestUsage = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }

    LaunchedEffect(Unit) {
        vm.refreshUsageStats()
    }
    LaunchedEffect(filter, editingSocial) {
        // Editing the social list needs the full app list to pick from.
        vm.loadApps(allApps = filter != AppFilter.SOCIAL || editingSocial)
    }

    var configuring by rememberSaveable { mutableStateOf(false) }
    AppPicker(
        header = {
            HomeHeader(permissions.allGranted, tracked.size) { configuring = true }
            if (permissions.allGranted && !permissions.batteryUnrestricted) {
                TextButton(onClick = onRequestBattery, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Icon(Icons.Outlined.BatteryChargingFull, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Разрешить работу в фоне")
                }
            }
        },
        footer = {
            if (!hasUsagePermission && permissions.allGranted && !editingSocial) {
                TextButton(onClick = requestUsage, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Показать время за неделю")
                }
            }
        },
        apps = apps,
        tracked = tracked,
        blockedPackages = blockedPackages,
        onToggle = vm::toggleApp,
        onOpenBlock = { sheetPackage = it },
        filter = filter,
        loading = appsLoading,
        soundEnabled = config?.exitSound == true,
        error = appsError,
        onFilterChange = {
            // Switching tabs ends the session and keeps whatever was staged,
            // matching "Готово" rather than silently dropping the edits.
            if (editingSocial) vm.commitSocialEdit()
            appFilter = it.key
            editingSocial = false
        },
        onRetry = { vm.loadApps(allApps = filter != AppFilter.SOCIAL || editingSocial) },
        editingSocial = editingSocial,
        onEditStart = {
            vm.beginSocialEdit()
            editingSocial = true
        },
        onEditDone = {
            vm.commitSocialEdit()
            editingSocial = false
        },
        onEditCancel = {
            vm.cancelSocialEdit()
            editingSocial = false
        },
        onToggleSocial = vm::stageSocialOverride,
    )

    if (configuring) {
        PauseSheet("Настройка паузы", onDismiss = { configuring = false }) {
            if (!permissions.allGranted || !permissions.batteryUnrestricted || !hasUsagePermission) {
                PermissionGate(
                    permissions = permissions,
                    hasUsagePermission = hasUsagePermission,
                    onRequestOverlay = onRequestOverlay,
                    onRequestAccessibility = onRequestAccessibility,
                    onRequestBattery = onRequestBattery,
                    onRequestUsage = requestUsage,
                )
                Spacer(Modifier.height(20.dp))
            }
            config?.let { cfg ->
                GestureSettings(
                    config = cfg,
                    onBreathing = { vm.setBreathing(it) },
                    onTimer = { vm.setTimer(it) },
                )
            }
        }
    }

    sheetPackage?.let { pkg ->
        BlockSheet(
            app = apps.firstOrNull { it.packageName == pkg } ?: AppInfo(pkg, pkg, null),
            now = now,
            activeBlock = timedBlocks[pkg],
            dailyLimit = dailyLimits[pkg],
            onBlock = { duration ->
                vm.blockApp(pkg, duration)
                sheetPackage = null
            },
            onUnblock = {
                vm.unblockApp(pkg)
                sheetPackage = null
            },
            onSetLimit = { max -> vm.setDailyLimit(pkg, max) },
            onDismiss = { sheetPackage = null },
        )
    }
}

// Android may use an English device locale. Keep Russian agreement in this Russian-only UI.
internal fun pauseScope(count: Int): String = when {
    count == 0 -> "Выбери приложения"
    count % 10 == 1 && count % 100 != 11 -> "В $count приложении"
    else -> "В $count приложениях"
}

@Composable
private fun HomeHeader(ready: Boolean, count: Int, configure: () -> Unit) {
    val (status, color) = when {
        !ready -> "Нужен доступ" to Color(0xFFFFCF90)
        count == 0 -> "Готово" to Ice
        else -> "Активно" to Lagoon
    }
    BoxWithConstraints(Modifier.fillMaxWidth().drawWithCache {
        val core = Offset(size.width * .76f, size.height * .49f)
        val haze = Brush.radialGradient(listOf(Color(0xFF373382), Iris.copy(.12f), Iris.copy(0f)),
            core, size.height * .49f)
        onDrawBehind { drawRect(haze) }
    }.padding(start = 22.dp, top = 14.dp, bottom = 10.dp)) {
        val scale = LocalDensity.current.fontScale
        val space = minOf(maxWidth * .5f, 212.dp, maxWidth - 134.dp * scale).coerceAtLeast(76.dp)
        val above = space < 105.dp
        HomePortal(count, Modifier.align(if (above) Alignment.TopEnd else Alignment.CenterEnd)
            .width(space).aspectRatio(1f))
        Column(Modifier.align(Alignment.CenterStart).padding(end = if (above) 14.dp else space)
            .padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(color.copy(.14f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(7.dp).background(color, CircleShape))
                }
                Spacer(Modifier.width(6.dp))
                Text(status, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(7.dp))
            Text("Unloop", Modifier.semantics { heading() }, color = TextPrimary, fontSize = 40.sp,
                lineHeight = 45.sp, letterSpacing = (-1.35).sp, fontWeight = FontWeight.Bold)
            Text(pauseScope(count), color = Mist, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(17.dp))
            OutlinedButton(
                onClick = configure,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Iris.copy(.13f), contentColor = TextPrimary,
                ),
                border = BorderStroke(1.dp, Accent.copy(.34f)),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Outlined.Tune, null, Modifier.size(19.dp), tint = Accent)
                Spacer(Modifier.width(8.dp))
                Text(if (ready) "Настроить" else "Дать доступ", fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
