package com.stailegrow.lifevpn.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import kotlin.math.abs
import kotlin.math.min

enum class AppTab(val labelRU: String, val labelEN: String) {
    HOME("ГЛАВНАЯ", "HOME"),
    SERVERS("СЕРВЕРА", "SERVERS"),
    STATS("СТАТИСТИКА", "STATS"),
    LOGS("ЖУРНАЛ", "LOGS"),
    SETTINGS("НАСТРОЙКИ", "SETTINGS"),
}

internal fun tabProximity(index: Int, position: Float): Float = (1f - abs(index - position)).coerceIn(0f, 1f)
internal fun navCenter(width: Float, position: Float, count: Int): Float = width * (position.coerceIn(0f, count - 1f) + .5f) / count
internal fun waveHalfWidth(width: Float): Float = min(width / AppTab.entries.size * .40f, 29f)
/** Invert the exact symmetric cubic upper contour. Icon center follows the
 * midpoint between local upper contour and bottom edge, never the tip. */
internal fun waveLiftFraction(distance: Float, half: Float): Float {
    if (half <= 0f || abs(distance) >= half) return 0f
    if (distance == 0f) return 1f
    val x = -abs(distance) / half
    var lo = 0f; var hi = 1f
    repeat(14) {
        val t = (lo + hi) / 2f; val u = 1f - t
        val curveX = -u*u*u - 1.56f*u*u*t - 1.86f*u*t*t
        if (curveX < x) lo = t else hi = t
    }
    val t = (lo + hi) / 2f
    return t*t*(3f - 2f*t)
}

/** A single liquid glass surface, not five moving hit targets. Screen and tab
 * semantics switch immediately; only the illuminated contour and color ease.
 * Compose's animation duration scale respects the system reduced-motion setting. */
@Composable
fun BottomNav(selected: AppTab, onSelect: (AppTab) -> Unit, modifier: Modifier = Modifier) {
    val position by animateFloatAsState(
        selected.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 225f),
        label = "liquid navigation",
    )
    BottomNavSurface(selected, onSelect, position, modifier)
}

/** Deterministic phase also allows actual Compose host rendering of transitions. */
@Composable
internal fun BottomNavSurface(selected: AppTab, onSelect: (AppTab) -> Unit, position: Float, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val opaque = LocalOpaqueGlass.current
    val tabs = AppTab.entries
    val effectivePosition = if (opaque) selected.ordinal.toFloat() else position.coerceIn(0f, tabs.lastIndex.toFloat())
    BoxWithConstraints(modifier.fillMaxWidth().height(58.dp)) {
        val widthDp = maxWidth.value
        Canvas(Modifier.matchParentSize()) {
            val edge = 1.dp.toPx()
            val left = 2.dp.toPx(); val right = size.width - left; val bottom = size.height - 2.dp.toPx()
            val top = 18.dp.toPx(); val peak = 4.dp.toPx()
            val center = navCenter(size.width, effectivePosition, tabs.size)
            val half = waveHalfWidth(widthDp).dp.toPx()
            val radius = min(19.dp.toPx(), (bottom - top) / 2f)
            val leftRadius = min(radius, (center - half - left).coerceAtLeast(2.dp.toPx()))
            val rightRadius = min(radius, (right - center - half).coerceAtLeast(2.dp.toPx()))
            // Single tangent-continuous upper edge, starting and ending at
            // the capsule shoulders; the wave travels without moving glyphs.
            fun upper(path: Path) = with(path) {
                moveTo(left, top + leftRadius)
                quadraticTo(left, top, left + leftRadius, top)
                lineTo(center - half, top)
                cubicTo(center - half * .52f, top, center - half * .62f, peak, center, peak)
                cubicTo(center + half * .62f, peak, center + half * .52f, top, center + half, top)
                lineTo(right - rightRadius, top)
                quadraticTo(right, top, right, top + rightRadius)
            }
            val luminousEdge = Path().also { upper(it) }
            val contour = Path().apply {
                upper(this)
                lineTo(right, bottom - radius)
                quadraticTo(right, bottom, right - radius, bottom)
                lineTo(left + radius, bottom)
                quadraticTo(left, bottom, left, bottom - radius)
                close()
            }
            drawPath(contour, brush = Brush.verticalGradient(listOf(
                palette.glassFill(opaque).copy(alpha = if (opaque) 1f else if (palette.isDark) .55f else .62f),
                palette.glassFill(opaque).copy(alpha = if (opaque) 1f else if (palette.isDark) .34f else .45f),
            )))
            if (!opaque) clipPath(contour) {
                val glowCenter = Offset(center, 28.dp.toPx())
                drawCircle(brush = Brush.radialGradient(listOf(palette.accent.copy(alpha = .36f), palette.accent.copy(alpha = .10f), Color.Transparent), center = glowCenter, radius = 38.dp.toPx()), radius = 38.dp.toPx(), center = glowCenter)
            }
            drawPath(contour, color = palette.glassEdge, style = Stroke(edge))
            // All glow strokes trace the SAME upper edge. No isolated indicator.
            val neon = lerp(palette.accent, Color.White, if (palette.isDark) .43f else .10f)
            val strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            val strokeJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            if (!opaque) {
                drawPath(luminousEdge, palette.accent.copy(alpha = .17f), style = Stroke(7.dp.toPx(), cap = strokeCap, join = strokeJoin))
                drawPath(luminousEdge, palette.accent.copy(alpha = .36f), style = Stroke(3.2.dp.toPx(), cap = strokeCap, join = strokeJoin))
            }
            drawPath(luminousEdge, if (opaque) palette.textPrimary else neon, style = Stroke(1.45.dp.toPx(), cap = strokeCap, join = strokeJoin))
        }
        Row(Modifier.fillMaxSize().selectableGroup()) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = tab == selected
                val proximity = tabProximity(index, effectivePosition)
                val restingColor = if (palette.isDark) palette.textSecondary else palette.textPrimary
                val activeColor = if (palette.isDark) palette.accent else palette.textPrimary
                val color = lerp(restingColor, activeColor, proximity)
                Box(Modifier.weight(1f).fillMaxHeight().selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })
                    .semantics { contentDescription = L.t(tab.labelRU, tab.labelEN) }) {
                    // Exact interior midpoint: resting center=37dp, crest center=30dp.
                    // Every icon derives its lift from the same moving Bezier contour.
                    val d = navCenter(widthDp,index.toFloat(),tabs.size) - navCenter(widthDp,effectivePosition,tabs.size)
                    val lift = 7f * waveLiftFraction(d, waveHalfWidth(widthDp))
                    Box(Modifier.align(Alignment.TopCenter).offset(y = (26f - lift).dp)) {
                        when (tab) {
                            AppTab.HOME -> HomeIcon(color)
                            AppTab.SERVERS -> ServersIcon(color)
                            AppTab.STATS -> StatsIcon(color)
                            AppTab.LOGS -> LogsIcon(color)
                            AppTab.SETTINGS -> SettingsIcon(color)
                        }
                    }
                }
            }
        }
    }
}
