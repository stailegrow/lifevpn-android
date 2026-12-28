package com.stailegrow.lifevpn.ui.theme

import android.app.UiModeManager
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.runtime.staticCompositionLocalOf
import com.stailegrow.lifevpn.core.ThemeStore

/**
 * Текущая палитра — читается из composition local, а не передаётся вручную
 * по всей иерархии экранов (аналог EnvironmentValues.palette на macOS).
 * Дефолт нужен только для превью/раннего доступа до первого LifeVpnTheme —
 * в реальном дереве экрана значение всегда приходит от него.
 */
val LocalPalette = staticCompositionLocalOf { Palette.life }
/** Higher system contrast uses opaque card surfaces, without changing RGB. */
val LocalOpaqueGlass = staticCompositionLocalOf { false }

/**
 * Пять палитр. ThemeStore хранит
 * только id (см. core/ThemeStore.kt), сама палитра резолвится уже здесь —
 * смена темы в ThemePicker (MainActivity.kt) сразу перекрашивает всё дерево.
 */
@Composable
fun LifeVpnTheme(content: @Composable () -> Unit) {
    val paletteId by ThemeStore.paletteId.collectAsState()
    LifeVpnPaletteTheme(Palette.named(paletteId), content)
}

@Composable
fun LifeVpnPaletteTheme(palette: Palette, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var opaqueGlass by remember { mutableStateOf(false) }
    if (Build.VERSION.SDK_INT >= 34 && !LocalInspectionMode.current) {
        val manager = context.getSystemService(UiModeManager::class.java)
        DisposableEffect(manager) {
            opaqueGlass = manager?.contrast?.let { it > 0f } ?: false
            val listener = UiModeManager.ContrastChangeListener { opaqueGlass = it > 0f }
            manager?.addContrastChangeListener(context.mainExecutor, listener)
            onDispose { manager?.removeContrastChangeListener(listener) }
        }
    }
    // Function-reference на перегруженную darkColorScheme/lightColorScheme
    // неоднозначен для компилятора при вызове с именованными аргументами,
    // поэтому просто дублируем вызов в двух ветках, а не пытаемся выбрать
    // "конструктор" единым выражением.
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accentStart,
            onPrimary = palette.onAccent ?: palette.background,
            secondary = palette.accentEnd,
            onSecondary = palette.onAccent ?: palette.background,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.glassFill(solid = true),
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassFill(solid = true),
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.bad,
            onError = palette.background,
        )
    } else {
        lightColorScheme(
            primary = palette.accentStart,
            onPrimary = palette.onAccent ?: palette.background,
            secondary = palette.accentEnd,
            onSecondary = palette.onAccent ?: palette.background,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.glassFill(solid = true),
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassFill(solid = true),
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.bad,
            onError = palette.background,
        )
    }

    CompositionLocalProvider(LocalPalette provides palette, LocalOpaqueGlass provides opaqueGlass) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
