package com.stailegrow.lifevpn.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.ceil
import kotlin.math.sqrt

enum class AppTab(val labelRU: String, val labelEN: String) {
    HOME("ГЛАВНАЯ", "HOME"),
    SERVERS("СЕРВЕРА", "SERVERS"),
    STATS("СТАТИСТИКА", "STATS"),
    LOGS("ЖУРНАЛ", "LOGS"),
    SETTINGS("НАСТРОЙКИ", "SETTINGS"),
}

internal const val NAV_HEIGHT_DP = 72f
internal const val NAV_SCALE = NAV_HEIGHT_DP / 58f
internal const val NAV_ICON_DP = 30f
internal fun navIconTop(liftFraction:Float):Float = (37f - 7f*liftFraction.coerceIn(0f,1f))*NAV_SCALE - NAV_ICON_DP/2f

internal fun tabProximity(index: Int, position: Float): Float = (1f - abs(index - position)).coerceIn(0f, 1f)
internal fun navCenter(width: Float, position: Float, count: Int): Float = width * (position.coerceIn(0f, count - 1f) + .5f) / count
internal fun waveHalfWidth(width: Float): Float = min(width / AppTab.entries.size * .46f, 33f)
/** Broad true elliptical crown, C2 quintic blend into the flat shoulders.
 * The central cap is an ellipse, not a peaked power cosine. Matching value,
 * first and second derivative at the join preserves a rounded crest and an
 * imperceptible tangent transition into the existing continuous contour. */
internal data class WaveProfile(val lift: Float, val slope: Float)
private const val CROWN_JOIN = .50f
private const val ELLIPSE_RADIUS = .98f
private val crownValue = sqrt(1f - (CROWN_JOIN/ELLIPSE_RADIUS)*(CROWN_JOIN/ELLIPSE_RADIUS))
private val crownSlope = -CROWN_JOIN/(ELLIPSE_RADIUS*ELLIPSE_RADIUS*crownValue)
private val crownCurvature = -1f/(ELLIPSE_RADIUS*ELLIPSE_RADIUS*crownValue*crownValue*crownValue)
private val shoulderSpan = 1f-CROWN_JOIN
private val shoulderA0 = crownValue
private val shoulderA1 = crownSlope*shoulderSpan
private val shoulderA2 = crownCurvature*shoulderSpan*shoulderSpan/2f
private val shoulderA3 = -10f*shoulderA0-6f*shoulderA1-3f*shoulderA2
private val shoulderA4 = 15f*shoulderA0+8f*shoulderA1+3f*shoulderA2
private val shoulderA5 = -6f*shoulderA0-3f*shoulderA1-shoulderA2
internal fun waveProfile(distance: Float, half: Float): WaveProfile {
    if (half <= 0f || abs(distance) >= half) return WaveProfile(0f,0f)
    val q=abs(distance)/half
    val direction=if(distance<0f)-1f else 1f
    if(q<=CROWN_JOIN) {
        val v=sqrt(1f-(q/ELLIPSE_RADIUS)*(q/ELLIPSE_RADIUS))
        return WaveProfile(v,-q/(ELLIPSE_RADIUS*ELLIPSE_RADIUS*v)*direction/half)
    }
    val t=(q-CROWN_JOIN)/shoulderSpan
    val v=shoulderA0+t*(shoulderA1+t*(shoulderA2+t*(shoulderA3+t*(shoulderA4+t*shoulderA5))))
    val slope=shoulderA1+t*(2f*shoulderA2+t*(3f*shoulderA3+t*(4f*shoulderA4+t*5f*shoulderA5)))
    return WaveProfile(v.coerceIn(0f,1f),slope*direction/(shoulderSpan*half))
}
internal fun waveLiftFraction(distance: Float, half: Float): Float = waveProfile(distance,half).lift

internal data class NavPoint(val x:Float,val y:Float,val dx:Float,val dy:Float)
/** Fixed-radius capsule shoulders, vertically deformed by the same moving
 * wave. Analytic tangents guarantee C1 continuity at shoulders, joins and
 * crest even when the wave overlaps a corner. No shortened edge/stub. */
internal fun navShoulderPoint(left: Float,right: Float,top:Float,radius:Float,center:Float,half:Float,height:Float,t:Float,rightSide:Boolean): NavPoint {
    val angle=(t * PI / 2).toFloat()
    val k=(PI/2).toFloat()
    val x=if(rightSide) right-radius+radius*sin(angle) else left+radius-radius*cos(angle)
    val y=if(rightSide) top+radius-radius*cos(angle) else top+radius-radius*sin(angle)
    val dx=if(rightSide) radius*k*cos(angle) else radius*k*sin(angle)
    val dy=if(rightSide) radius*k*sin(angle) else -radius*k*cos(angle)
    val wave=waveProfile(x-center,half)
    return NavPoint(x,y-height*wave.lift,dx,dy-height*wave.slope*dx)
}

/** A single liquid glass surface, not five moving hit targets. Screen and tab
 * semantics switch immediately; only the illuminated contour and color ease.
 * Compose's animation duration scale respects the system reduced-motion setting. */
@Composable
fun BottomNav(selected: AppTab, onSelect: (AppTab) -> Unit, modifier: Modifier = Modifier) {
    val position by animateFloatAsState(
        selected.ordinal.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 180f),
        label = "liquid navigation",
    )
    BottomNavSurface(selected, onSelect, position, modifier)
}

/** Deterministic phase also allows actual Compose host rendering of transitions. */
@Composable
internal fun BottomNavSurface(selected: AppTab, onSelect: (AppTab) -> Unit, position: Float, modifier: Modifier = Modifier, testInteractions: Map<AppTab, MutableInteractionSource>? = null) {
    val palette = LocalPalette.current
    val opaque = LocalOpaqueGlass.current
    val tabs = AppTab.entries
    val effectivePosition = if (opaque) selected.ordinal.toFloat() else position.coerceIn(0f, tabs.lastIndex.toFloat())
    BoxWithConstraints(modifier.fillMaxWidth().height(NAV_HEIGHT_DP.dp)) {
        val widthDp = maxWidth.value
        Canvas(Modifier.matchParentSize()) {
            val edge = NAV_SCALE.dp.toPx()
            val left = (2f*NAV_SCALE).dp.toPx(); val right = size.width - left; val bottom = size.height - (2f*NAV_SCALE).dp.toPx()
            val top = (18f*NAV_SCALE).dp.toPx(); val peak = (4f*NAV_SCALE).dp.toPx()
            val center = navCenter(size.width, effectivePosition, tabs.size)
            val half = waveHalfWidth(widthDp).dp.toPx()
            val radius = min((19f*NAV_SCALE).dp.toPx(), (bottom - top) / 2f)
            val waveHeight = top - peak
            // The moving raised contour is lifted from a fixed rounded capsule,
            // including the two shoulder arcs. Each interval is a cubic Hermite
            // segment preserving the true analytic endpoint tangents.
            fun upper(path: Path) = with(path) {
                fun append(segments:Int, point:(Float)->NavPoint) {
                    var a=point(0f)
                    val dt=1f/segments
                    for(i in 1..segments) {
                        val b=point(i*dt)
                        cubicTo(a.x+a.dx*dt/3f,a.y+a.dy*dt/3f,b.x-b.dx*dt/3f,b.y-b.dy*dt/3f,b.x,b.y)
                        a=b
                    }
                }
                val first=navShoulderPoint(left,right,top,radius,center,half,waveHeight,0f,false)
                moveTo(first.x,first.y)
                append(12){ navShoulderPoint(left,right,top,radius,center,half,waveHeight,it,false) }
                val startX=left+radius; val endX=right-radius; val span=endX-startX
                append(ceil(span/4.dp.toPx()).toInt().coerceAtLeast(1)){ t ->
                    val x=startX+span*t; val wave=waveProfile(x-center,half)
                    NavPoint(x,top-waveHeight*wave.lift,span,-waveHeight*wave.slope*span)
                }
                append(12){ navShoulderPoint(left,right,top,radius,center,half,waveHeight,it,true) }
            }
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
                val glowCenter = Offset(center, (28f*NAV_SCALE).dp.toPx())
                drawCircle(brush = Brush.radialGradient(listOf(palette.accent.copy(alpha = .36f), palette.accent.copy(alpha = .10f), Color.Transparent), center = glowCenter, radius = (38f*NAV_SCALE).dp.toPx()), radius = (38f*NAV_SCALE).dp.toPx(), center = glowCenter)
            }
            drawPath(contour, color = palette.glassEdge, style = Stroke(edge))
            // Closed contour eliminates terminal caps. The illuminated upper
            // edge fades smoothly into the existing lower capsule contour.
            val neon = lerp(palette.accent, Color.White, if (palette.isDark) .43f else .10f)
            val strokeJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            fun lightBrush(color:Color)=Brush.verticalGradient(0f to color, .48f to color, .72f to color.copy(alpha=0f), 1f to Color.Transparent)
            if (!opaque) {
                drawPath(contour, brush=lightBrush(palette.accent.copy(alpha = .17f)), style = Stroke((7f*NAV_SCALE).dp.toPx(), join = strokeJoin))
                drawPath(contour, brush=lightBrush(palette.accent.copy(alpha = .36f)), style = Stroke((3.2f*NAV_SCALE).dp.toPx(), join = strokeJoin))
            }
            drawPath(contour, brush=lightBrush(if (opaque) palette.textPrimary else neon), style = Stroke((1.45f*NAV_SCALE).dp.toPx(), join = strokeJoin))
        }
        Row(Modifier.fillMaxSize().selectableGroup()) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = tab == selected
                val proximity = tabProximity(index, effectivePosition)
                val restingColor = if (palette.isDark) palette.textSecondary else palette.textPrimary
                val activeColor = if (palette.isDark) palette.accent else palette.textPrimary
                // Do not inherit Material ripple: each tab previously drew a
                // rectangular pressed overlay over the custom liquid capsule.
                // Keep one real interaction source and only tint the actual icon.
                val interactions = testInteractions?.get(tab) ?: remember { MutableInteractionSource() }
                val pressed by interactions.collectIsPressedAsState()
                val color = lerp(restingColor, activeColor, proximity).let { if (pressed) it.copy(alpha = it.alpha * .87f) else it }
                Box(Modifier.weight(1f).fillMaxHeight().selectable(selected = isSelected, interactionSource = interactions, indication = null, role = Role.Tab, onClick = { onSelect(tab) })
                    .semantics { contentDescription = L.t(tab.labelRU, tab.labelEN) }) {
                    // Exact scaled interior midpoint, preserve the approved drop centering.
                    // Every icon derives its lift from the same moving Bezier contour.
                    val d = navCenter(widthDp,index.toFloat(),tabs.size) - navCenter(widthDp,effectivePosition,tabs.size)
                    val lift = waveLiftFraction(d, waveHalfWidth(widthDp))
                    Box(Modifier.align(Alignment.TopCenter).offset(y = navIconTop(lift).dp)) {
                        when (tab) {
                            AppTab.HOME -> HomeIcon(color,Modifier.size(NAV_ICON_DP.dp))
                            AppTab.SERVERS -> ServersIcon(color,Modifier.size(NAV_ICON_DP.dp))
                            AppTab.STATS -> StatsIcon(color,Modifier.size(NAV_ICON_DP.dp))
                            AppTab.LOGS -> LogsIcon(color,Modifier.size(NAV_ICON_DP.dp))
                            AppTab.SETTINGS -> SettingsIcon(color,Modifier.size(NAV_ICON_DP.dp))
                        }
                    }
                }
            }
        }
    }
}
