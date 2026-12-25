package com.tabek.mindfulpause.ui.motion

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import com.tabek.mindfulpause.data.AppBreakdown
import com.tabek.mindfulpause.ui.theme.Iris
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class AppArt(val label: String, val icon: ImageBitmap? = null, val tint: Color = Iris)

// Monochrome icons still need distinct, stable lighting when the order changes.
private val neutralHues = floatArrayOf(277f, 329f, 16f, 188f, 156f)

private fun fallbackTint(pkg: String): Color = if (pkg.isEmpty()) Iris else
    Color.hsv(neutralHues[(pkg.hashCode() ushr 1) % neutralHues.size], .73f, 1f)

internal fun Map<String, AppArt>.art(pkg: String): AppArt =
    this[pkg] ?: AppArt(if (pkg.isEmpty()) "Все приложения" else pkg.substringAfterLast('.'), tint = fallbackTint(pkg))

@Composable
internal fun rememberArt(apps: List<AppBreakdown>?): Map<String, AppArt> {
    val pm = LocalContext.current.packageManager
    val cache = remember { mutableStateMapOf<String, AppArt>() }
    val packages = remember(apps) { apps.orEmpty().map { it.packageName } }
    LaunchedEffect(packages) {
        // Publish the first orbit together instead of rebuilding the scene for each icon.
        packages.filterNot(cache::containsKey).chunked(5).forEach { batch ->
            cache.putAll(withContext(Dispatchers.IO) { batch.associateWith { pm.loadArt(it) } })
        }
    }
    return cache
}

private fun PackageManager.loadArt(pkg: String): AppArt {
    val info = runCatching { getApplicationInfo(pkg, 0) }.getOrNull()
        ?: return AppArt(pkg.substringAfterLast('.'), tint = fallbackTint(pkg))
    val label = runCatching { getApplicationLabel(info).toString() }.getOrDefault(pkg.substringAfterLast('.'))
    return runCatching {
        val icon = getApplicationIcon(info)
        val width = icon.intrinsicWidth.takeIf { it > 0 } ?: 144
        val height = icon.intrinsicHeight.takeIf { it > 0 } ?: 144
        val factor = 144f / maxOf(width, height)
        val bitmap = icon.toBitmap(
            (width * factor).toInt().coerceAtLeast(1),
            (height * factor).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        // Sample saturated pixels so white launcher backgrounds don't wash out the light.
        val hsv = FloatArray(3)
        var tint = fallbackTint(pkg)
        var best = .22f
        for (y in 3 until bitmap.height step 8) for (x in 3 until bitmap.width step 8) {
            val pixel = bitmap.getPixel(x, y)
            if (pixel ushr 24 < 180) continue
            android.graphics.Color.colorToHSV(pixel, hsv)
            val score = hsv[1] * hsv[2]
            if (score > best) {
                best = score
                tint = Color.hsv(hsv[0], .73f, 1f)
            }
        }
        bitmap.prepareToDraw()
        AppArt(label, bitmap.asImageBitmap(), tint)
    }.getOrElse { AppArt(label, tint = fallbackTint(pkg)) }
}
