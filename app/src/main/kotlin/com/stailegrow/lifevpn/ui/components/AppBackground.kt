package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.Palette
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * Живой фон Life VPN 2.0 — несколько мягких пятен, которые не просто
 * дрейфуют, а ещё и переливаются цветом (каждое плавно перетекает между
 * всеми акцентными оттенками темы). Раньше движение было почти незаметным
 * (амплитуда — фиксированные ~30dp, период 22-30 секунд), а на тёмных
 * темах (Ночь/AMOLED) пятна были собственных, почти чёрных оттенков и
 * терялись на чёрном фоне — фон казался статичным. Теперь амплитуда
 * считается от размера экрана (всегда заметна на любом устройстве), период
 * заметно короче, а цвет каждого пятна подмешивает акцентные цвета темы —
 * переливание видно на любой палитре, включая AMOLED.
 *
 * Тумблер "Живой фон" (SettingsStore.liveBackground) управляет параметром
 * animated: выключен — пятна остаются на месте в первом кадре, без
 * движения и без переливания цвета.
 */
@Composable
fun AppBackground(animated: Boolean, modifier: Modifier = Modifier, previewPhaseSeconds: Double? = null, holidayClock: MutableState<HolidayClock>? = null) {
    val palette = LocalPalette.current
    val opaque = LocalOpaqueGlass.current
    val density = LocalDensity.current
    var elapsedMs by remember { mutableStateOf(0L) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    var reduceMotion by remember { mutableStateOf(false) }
    var foreground by remember { mutableStateOf(true) }
    if (!preview) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        DisposableEffect(lifecycle, context) {
            fun updateMotion() {
                reduceMotion = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
            }
            updateMotion()
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { updateMotion() }
            }
            val registered = runCatching {
                context.contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
            }.isSuccess
            val lifecycleObserver = LifecycleEventObserver { _, _ -> foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            lifecycle.addObserver(lifecycleObserver)
            onDispose {
                lifecycle.removeObserver(lifecycleObserver)
                if (registered) context.contentResolver.unregisterContentObserver(observer)
            }
        }
    }
    val running = animated && !opaque && !reduceMotion && foreground && !preview
    LaunchedEffect(running) {
        if (running) {
            val start = SystemClock.elapsedRealtime()
            val base = elapsedMs
            while (true) {
                elapsedMs = advanceBackgroundElapsed(base, start, SystemClock.elapsedRealtime())
                delay(33) // unchanged maximum frame cadence
            }
        }
    }

    val vignetteBrush = remember(canvasSize, density, palette.background, opaque) {
        buildVignetteBrush(canvasSize, density, palette.background, opaque)
    }

    val previewPhase = if (preview) previewPhaseSeconds else null
    val phase = previewPhase ?: elapsedMs / 1000.0
    // Share only the existing background clock. The tree reads this state
    // inside its draw pass and never starts another animation timer.
    if (palette.id == "holiday" && holidayClock != null) SideEffect {
        holidayClock.value = HolidayClock(phase, active = !opaque && (running || previewPhase != null))
    }
    Canvas(modifier = modifier.onSizeChanged { canvasSize = it }) {
        drawSoftBackground(
            palette = palette,
            timeSec = (phase * 1.25).toFloat(),
            animated = phase > 0.0,
            vignetteBrush = vignetteBrush,
            opaque = opaque,
        )
        if (palette.id == "holiday" && !opaque) {
            drawHolidaySnow(phase = phase, frozen = !running && previewPhase == null)
        }
    }
}

/** Виньетка не зависит от времени — считается один раз на размер экрана и
 *  палитру. Задача не "прижать" фон рамкой, а чуть притушить самые края,
 *  чтобы карточки в центре читались лучше даже при более ярком переливании. */
private fun buildVignetteBrush(canvasSize: IntSize, density: Density, backgroundColor: Color, opaque: Boolean): Brush {
    if (canvasSize.width <= 0 || canvasSize.height <= 0) {
        return Brush.radialGradient(listOf(Color.Transparent, Color.Transparent))
    }
    return with(density) {
        val vignetteRadius = 720.dp.toPx()
        val innerStop = (240.dp.toPx() / vignetteRadius).coerceIn(0f, 1f)
        Brush.radialGradient(
            0f to Color.Transparent,
            innerStop to Color.Transparent,
            1f to backgroundColor.copy(alpha = if (opaque) 0.55f else 0.32f),
            center = Offset(canvasSize.width / 2f, canvasSize.height / 2f),
            radius = vignetteRadius,
        )
    }
}

internal fun advanceBackgroundElapsed(base: Long, started: Long, now: Long): Long =
    base + (now - started).coerceAtLeast(0L)

private class DriftingBlob(
    // Точка отдыха в долях ширины/высоты экрана (0..1) — раскладка
    // одинакова на любом размере экрана.
    val restX: Float,
    val restY: Float,
    val radiusFraction: Float,
    val driftFraction: Float,
    val periodSec: Float,
    val phase: Float,
    val colorCyclePeriodSec: Float,
    val colorPhase: Float,
)

// Четыре пятна, разнесённые по экрану и по скорости/фазе — вместе создают
// ощущение живого, переливающегося фона, а не механического повторения
// одной и той же траектории.
private val blobs = listOf(
    DriftingBlob(restX = 0.16f, restY = 0.14f, radiusFraction = 0.60f, driftFraction = 0.16f, periodSec = 11f, phase = 0f, colorCyclePeriodSec = 14f, colorPhase = 0f),
    DriftingBlob(restX = 0.88f, restY = 0.28f, radiusFraction = 0.50f, driftFraction = 0.14f, periodSec = 13f, phase = 2.1f, colorCyclePeriodSec = 17f, colorPhase = 3.5f),
    DriftingBlob(restX = 0.24f, restY = 0.80f, radiusFraction = 0.66f, driftFraction = 0.15f, periodSec = 15f, phase = 4.2f, colorCyclePeriodSec = 20f, colorPhase = 1.7f),
    DriftingBlob(restX = 0.82f, restY = 0.86f, radiusFraction = 0.44f, driftFraction = 0.13f, periodSec = 9f, phase = 5.6f, colorCyclePeriodSec = 12f, colorPhase = 5.0f),
)

private fun DrawScope.drawSoftBackground(
    palette: Palette,
    timeSec: Float,
    animated: Boolean,
    vignetteBrush: Brush,
    opaque: Boolean,
) {
    // На тёмных темах (Ночь/AMOLED) собственные "тёмные" оттенки пятен
    // почти сливаются с фоном — подмешиваем акцентные цвета темы, чтобы
    // переливание было заметно и на чёрном экране.
    val paletteColors = listOf(palette.blob1, palette.blob2, palette.blob3)
    // У «Life» акцент — насыщенный оранжевый: подмешиваем его слабее, чтобы
    // фон тлел тёплым светом, как у Life Panel, а не горел.
    val accentMix = if (palette.id == "life") 0.38f else 0.55f
    val cycleColors = if (palette.id == "holiday") {
        paletteColors + palette.blob1
    } else if (palette.isDark) {
        paletteColors.map { lerp(it, palette.accentStart, accentMix) } + lerp(palette.blob1, palette.accentEnd, accentMix)
    } else {
        paletteColors + lerp(palette.blob2, palette.accentStart, 0.35f)
    }
    val alpha = when {
        palette.id == "holiday" -> if (opaque) 0.50f else 0.68f
        // Preserve the original background at elevated system contrast.
        palette.id == "life" -> if (opaque) 0.42f else 0.70f
        palette.isDark -> if (opaque) 0.5f else 0.76f
        else -> if (opaque) 0.53f else 0.68f
    }
    val minDim = min(size.width, size.height)

    blobs.forEachIndexed { index, blob ->
        val t = if (!animated) 0f else (timeSec / blob.periodSec + blob.phase) * (2f * Math.PI.toFloat())
        val driftPx = blob.driftFraction * minDim
        val offsetX = sin(t) * driftPx
        val offsetY = sin(t * 0.8f + 1.3f) * driftPx

        val centerX = blob.restX * size.width + offsetX
        val centerY = blob.restY * size.height + offsetY

        // Дыхание радиуса — пятно чуть "пульсирует" в размере, а не только
        // ездит по экрану.
        val pulse = if (!animated) 0f else sin(t * 1.3f)
        val radiusPx = blob.radiusFraction * minDim * (1f + pulse * 0.08f)

        // Переливание цвета — каждое пятно плавно перетекает между всеми
        // оттенками палитры по кругу, со своим периодом и фазой.
        val colorT = if (palette.id == "holiday") {
            // Different existing seasonal hues are visible even in the frozen frame.
            ((if (animated) timeSec / blob.colorCyclePeriodSec else 0f) + index.toFloat() / cycleColors.size) % 1f
        } else if (!animated) 0f else (timeSec / blob.colorCyclePeriodSec + blob.colorPhase) % 1f
        val segment = colorT * cycleColors.size
        val i0 = segment.toInt().coerceIn(0, cycleColors.size - 1)
        val i1 = (i0 + 1) % cycleColors.size
        val frac = segment - i0
        val color = lerp(cycleColors[i0], cycleColors[i1], frac)

        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = alpha),
                0.7f to color.copy(alpha = alpha * 0.5f),
                1f to color.copy(alpha = 0f),
                center = Offset(centerX, centerY),
                radius = radiusPx,
            ),
            radius = radiusPx,
            center = Offset(centerX, centerY),
        )
    }

    // Мягкая виньетка поверх пятен — держит края чуть тише, чтобы карточки
    // в центре читались лучше.
    drawRect(brush = vignetteBrush)
}
