package com.tabek.mindfulpause.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabek.mindfulpause.ui.PermissionState
import com.tabek.mindfulpause.ui.theme.*

@Composable
internal fun PermissionGate(
    permissions: PermissionState,
    hasUsagePermission: Boolean,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestBattery: () -> Unit,
    onRequestUsage: () -> Unit,
) {
    if (!permissions.allGranted) {
        SectionTitle("ОБЯЗАТЕЛЬНЫЕ РАЗРЕШЕНИЯ")
        GlassCard {
            PermissionStep(Icons.Outlined.AccessibilityNew, "Спецвозможности",
                "Включи службу «Unloop», чтобы распознавать открытие приложений.",
                permissions.accessibilityEnabled, onRequestAccessibility)
            HorizontalDivider(Modifier.padding(start = 54.dp), color = Divider)
            PermissionStep(Icons.Outlined.Layers, "Поверх других окон",
                "Разреши показывать паузу перед входом в приложение.",
                permissions.overlayGranted, onRequestOverlay)
        }
    }
    if (!permissions.batteryUnrestricted || !hasUsagePermission) {
        if (!permissions.allGranted) Spacer(Modifier.height(16.dp))
        SectionTitle("ДОПОЛНИТЕЛЬНО")
        GlassCard {
            if (!permissions.batteryUnrestricted) {
                PermissionStep(Icons.Outlined.BatteryChargingFull, "Работа в фоне",
                    "Разреши работу без ограничений, чтобы система не отключала паузу.",
                    false, onRequestBattery)
                if (!hasUsagePermission) HorizontalDivider(Modifier.padding(start = 54.dp), color = Divider)
            }
            if (!hasUsagePermission) {
                PermissionStep(Icons.Outlined.Schedule, "Время за неделю",
                    "Дай доступ к статистике, чтобы видеть время в каждом приложении.",
                    false, onRequestUsage)
            }
        }
    }
}

@Composable
private fun PermissionStep(
    icon: ImageVector, title: String, description: String, granted: Boolean, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().then(if (granted) Modifier else Modifier.clickable(
            role = Role.Button, onClickLabel = "Открыть настройки", onClick = onClick,
        )).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = Accent)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (!granted) Text(description, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(6.dp))
        if (granted) Icon(Icons.Outlined.CheckCircle, "Доступ есть", tint = Lagoon)
        else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextMuted)
    }
}
