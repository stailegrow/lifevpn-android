package com.stailegrow.lifevpn.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.ui.theme.HudType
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

/** A single liquid glass surface, not five moving hit targets. Screen and tab
 * semantics switch immediately; only the illuminated contour and icons ease.
 * Compose's animation duration scale respects the system reduced-motion setting. */
@Composable
fun BottomNav(selected: AppTab, onSelect: (AppTab) -> Unit, modifier: Modifier = Modifier) {
    val position by animateFloatAsState(
        selected.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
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
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = maxWidth < 310.dp || scale > 1.15f
        val height = if (compact) maxOf(72.dp, (47f + 20f * scale).dp) else 58.dp
        Box(Modifier.fillMaxWidth().height(height)) {
            Canvas(Modifier.matchParentSize()) {
                val edge = 1.dp.toPx()
                val left = edge; val right = size.width - edge; val bottom = size.height - edge
                val top = 15.dp.toPx(); val peak = 1.5.dp.toPx()
                val center = navCenter(size.width, effectivePosition, tabs.size)
                val half = min(size.width / tabs.size * .40f, 26.dp.toPx())
                // The wave is continuous with the upper capsule border. Rounded
                // corner radius shrinks only at the two extreme wave positions.
                val bottomRadius = min(19.dp.toPx(), (bottom - top) / 2f)
                val leftRadius = min(bottomRadius, (center - half - left).coerceAtLeast(2.dp.toPx()))
                val rightRadius = min(bottomRadius, (right - center - half).coerceAtLeast(2.dp.toPx()))
                val contour = Path().apply {
                    moveTo(left + leftRadius, top)
                    lineTo(center - half, top)
                    cubicTo(center - half * .55f, top, center - half * .66f, peak, center, peak)
                    cubicTo(center + half * .66f, peak, center + half * .55f, top, center + half, top)
                    lineTo(right - rightRadius, top)
                    quadraticTo(right, top, right, top + rightRadius)
                    lineTo(right, bottom - bottomRadius)
                    quadraticTo(right, bottom, right - bottomRadius, bottom)
                    lineTo(left + bottomRadius, bottom)
                    quadraticTo(left, bottom, left, bottom - bottomRadius)
                    lineTo(left, top + leftRadius)
                    quadraticTo(left, top, left + leftRadius, top)
                    close()
                }
                drawPath(contour, brush = Brush.verticalGradient(listOf(
                    palette.glassFill(opaque).copy(alpha = if (opaque) 1f else if (palette.isDark) .53f else .62f),
                    palette.glassFill(opaque).copy(alpha = if (opaque) 1f else if (palette.isDark) .32f else .45f),
                )))
                if (!opaque) {
                    // Soft radial reflected light clipped precisely to the glass.
                    clipPath(contour) {
                        drawCircle(brush = Brush.radialGradient(listOf(palette.accent.copy(alpha = .30f), palette.accent.copy(alpha = .085f), Color.Transparent), center = Offset(center, 16.dp.toPx()), radius = 37.dp.toPx()), radius = 37.dp.toPx(), center = Offset(center, 16.dp.toPx()))
                    }
                }
                drawPath(contour, brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (palette.isDark) .40f else .88f), palette.glassEdge, palette.textSecondary.copy(alpha = .21f))), style = Stroke(edge))
                val accentLine = Path().apply {
                    moveTo(center - half * .42f, bottom - 4.dp.toPx())
                    quadraticTo(center, bottom - 7.dp.toPx(), center + half * .42f, bottom - 4.dp.toPx())
                }
                drawPath(accentLine, palette.accent.copy(alpha = .22f), style = Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                drawPath(accentLine, palette.accent, style = Stroke(1.7.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Row(Modifier.fillMaxSize().selectableGroup()) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = tab == selected
                    val proximity = tabProximity(index, effectivePosition)
                    val restingColor = if (palette.isDark) palette.textSecondary else palette.textPrimary
                    val activeColor = if (palette.isDark) palette.accent else palette.textPrimary
                    val color = lerp(restingColor, activeColor, proximity)
                    Box(Modifier.weight(1f).fillMaxHeight().selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })) {
                        val iconY = (15f - 12f * proximity).dp
                        Box(Modifier.align(Alignment.TopCenter).offset(y = iconY)) {
                            when (tab) {
                                AppTab.HOME -> HomeIcon(color)
                                AppTab.SERVERS -> ServersIcon(color)
                                AppTab.STATS -> StatsIcon(color)
                                AppTab.LOGS -> LogsIcon(color)
                                AppTab.SETTINGS -> SettingsIcon(color)
                            }
                        }
                        Text(L.t(tab.labelRU, tab.labelEN), style = HudType.label(9.sp), color = if (isSelected) activeColor else restingColor,
                            textAlign = TextAlign.Center, maxLines = if (compact) 2 else 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).offset(y = 37.dp).padding(horizontal = 1.dp))
                    }
                }
            }
        }
    }
}
