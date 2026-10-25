package com.tabek.mindfulpause.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.ui.MainViewModel
import com.tabek.mindfulpause.ui.theme.Accent
import com.tabek.mindfulpause.ui.theme.TextMuted
import com.tabek.mindfulpause.ui.theme.TextPrimary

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
    val now = remember { System.currentTimeMillis() }
    val blockedPackages = remember(timedBlocks, dailyLimits) {
        timedBlocks.filterValues { it.isActive(now) }.keys + dailyLimits.keys
    }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.refreshUsageStats()
    }
    LaunchedEffect(filter, editingSocial) {
        // Editing the social list needs the full app list to pick from.
        vm.loadApps(allApps = filter != AppFilter.SOCIAL || editingSocial)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        Text("Пауза", color = TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(
            "Осознанный вход в соцсети",
            color = TextMuted,
            fontSize = 15.sp,
        )
        Spacer(Modifier.height(24.dp))

        // Show the gate until core perms are granted AND battery is exempt
        // (battery is the usual reason the pause "stops working" on Samsung).
        if (!permissions.allGranted || !permissions.batteryUnrestricted) {
            PermissionGate(
                overlayGranted = permissions.overlayGranted,
                accessibilityEnabled = permissions.accessibilityEnabled,
                batteryUnrestricted = permissions.batteryUnrestricted,
                onRequestOverlay = onRequestOverlay,
                onRequestAccessibility = onRequestAccessibility,
                onRequestBattery = onRequestBattery,
            )
            Spacer(Modifier.height(24.dp))
        }

        // Usage stats permission prompt
        if (!hasUsagePermission) {
            GlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text(
                        "Статистика использования",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Разрешите доступ к статистике, чтобы видеть время использования приложений",
                        color = TextMuted,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.TextButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        },
                    ) {
                        Text("Открыть настройки", color = Accent)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        // Gesture settings
        SectionTitle("ЭКРАН ПАУЗЫ")
        config?.let { cfg ->
            GestureSettings(
                config = cfg,
                onBreathing = { enabled -> vm.setBreathing(enabled) },
                onTimer = { vm.setTimer(it) },
            )
        }
        Spacer(Modifier.height(24.dp))

        SectionTitle("ОТСЛЕЖИВАТЬ ПРИЛОЖЕНИЯ")
        AppPicker(
            apps = apps,
            tracked = tracked,
            blockedPackages = blockedPackages,
            onToggle = vm::toggleApp,
            onOpenBlock = { sheetPackage = it },
            filter = filter,
            loading = appsLoading,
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
        Spacer(Modifier.height(40.dp))
    }

    sheetPackage?.let { pkg ->
        val label = apps.firstOrNull { it.packageName == pkg }?.label ?: pkg
        BlockSheet(
            appLabel = label,
            packageName = pkg,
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
