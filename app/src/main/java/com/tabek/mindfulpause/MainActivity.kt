package com.tabek.mindfulpause

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import com.tabek.mindfulpause.data.requestIgnoreBatteryOptimizationsIntent
import com.tabek.mindfulpause.ui.MainViewModel
import com.tabek.mindfulpause.ui.screens.HomeScreen
import com.tabek.mindfulpause.ui.screens.SettingsScreen
import com.tabek.mindfulpause.ui.screens.StatsScreen
import com.tabek.mindfulpause.ui.screens.AppNavigation
import com.tabek.mindfulpause.ui.theme.Background
import com.tabek.mindfulpause.ui.theme.MindfulPauseTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {

    companion object {
        private val resumed = MutableStateFlow(false)
        internal val isForeground = resumed.asStateFlow()
    }

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
        vm.loadApps()
        setContent {
            PauseApp(vm, ::openOverlaySettings, ::openAccessibilitySettings, ::requestBatteryExemption)
        }
    }

    override fun onResume() {
        super.onResume()
        resumed.value = true
        // Permissions are granted in external system screens, so re-check here.
        vm.refreshPermissions()
    }

    override fun onPause() {
        resumed.value = false
        super.onPause()
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        startActivity(intent)
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun requestBatteryExemption() {
        runCatching {
            startActivity(requestIgnoreBatteryOptimizationsIntent(this))
        }.onFailure {
            // Some OEMs lack the direct dialog; fall back to the settings list.
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }
}

internal enum class Tab { HOME, STATS, SETTINGS }

@Composable
internal fun PauseApp(
    vm: MainViewModel,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestBattery: () -> Unit,
) {
    MindfulPauseTheme {
        var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
        val screens = rememberSaveableStateHolder()
        Scaffold(
            containerColor = Background,
            bottomBar = { AppNavigation(tab) { tab = it } },
        ) { inner ->
            Surface(
                modifier = Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).imePadding(),
                color = Background,
            ) {
                screens.SaveableStateProvider(tab) {
                    when (tab) {
                        Tab.HOME -> HomeScreen(vm, onRequestOverlay, onRequestAccessibility, onRequestBattery)
                        Tab.STATS -> StatsScreen(vm)
                        Tab.SETTINGS -> SettingsScreen(vm)
                    }
                }
            }
        }
    }
}
