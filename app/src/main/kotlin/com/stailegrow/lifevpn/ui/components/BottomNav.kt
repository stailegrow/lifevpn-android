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
internal enum class NavGeometry { STANDARD, SMALLER_CIRCLE, CLOSER_ICONS, COMBINED, INVARIANT }
internal fun navGeometryInset(width:Float,geometry:NavGeometry):Float =
    when(geometry){
        NavGeometry.INVARIANT -> {
            // Spread the five icons as far as the unchanged circular profile permits.
            // Never trim the contour at an end tab or reduce the hit targets.
            val original=navInvariantOriginalInset(width)
            val support=navCrownSupport(navCircleRadius(width,geometry),NAV_CIRCLE_CENTER_Y,NAV_TOP_DP,navCircleBlend(width,geometry))
            val minInset=(navRailStart(width,geometry)+support+.3f-width/10f)/.8f
            min(original,maxOf(min(18f,original),minInset))
        }
        NavGeometry.CLOSER_ICONS,NavGeometry.COMBINED -> min(14f,((width-AppTab.entries.size*48f)/2f).coerceAtLeast(0f))
        else -> 0f
    }
internal fun navGeometryCenter(width:Float,position:Float,geometry:NavGeometry):Float {
    val inset=navGeometryInset(width,geometry)
    return inset+navCenter(width-2f*inset,position,AppTab.entries.size)
}
// The reference markup is a true circle around the active icon. Keep its
// center exactly on the glyph center, with 11dp clearance around a 30dp glyph.
internal const val NAV_CIRCLE_CENTER_Y = 30f * NAV_SCALE
internal const val NAV_TOP_DP = 18f * NAV_SCALE
internal const val NAV_BLEND_DP = 8f
internal fun navInvariantOriginalInset(width:Float):Float = min(22f,((width-AppTab.entries.size*48f)/2f).coerceAtLeast(0f))
/** Compact cover screens have tighter fixed capsule shoulders, not a
 * smaller selected icon, flattened dome, or selection-dependent contour.
 * Normal phones >=292dp keep the previously approved exact shell. */
internal fun navCapsuleRadius(width:Float,geometry:NavGeometry):Float {
    val regular=19f*NAV_SCALE
    if(geometry!=NavGeometry.INVARIANT || width>=292f)return regular
    val support=navCrownSupport(26f,NAV_CIRCLE_CENTER_Y,NAV_TOP_DP,NAV_BLEND_DP)
    val available=width/10f+.8f*navInvariantOriginalInset(width)-2f*NAV_SCALE-support-1f
    return available.coerceIn(4f,regular)
}
internal fun navRailStart(width:Float,geometry:NavGeometry):Float = 2f*NAV_SCALE+navCapsuleRadius(width,geometry)
internal fun navInvariantRoom(width:Float):Float = (width/10f+.8f*navInvariantOriginalInset(width)-navRailStart(width,NavGeometry.INVARIANT)-1f).coerceAtLeast(1f)
internal fun navCircleRadius(width:Float,geometry:NavGeometry=NavGeometry.STANDARD):Float {
    if(geometry==NavGeometry.INVARIANT) {
        // Fit a single identical dome entirely on the flat rail, with a 1dp
        // safety margin. Narrow phones adapt once, never with active index.
        val room=navInvariantRoom(width);val vertical=NAV_CIRCLE_CENTER_Y-NAV_TOP_DP-3f
        return min(26f,sqrt(room*room+vertical*vertical))
    }
    return min(if(geometry==NavGeometry.SMALLER_CIRCLE || geometry==NavGeometry.COMBINED)24f else 26f,(width/AppTab.entries.size/2f-5.5f).coerceAtLeast(18f))
}
internal fun navCircleBlend(width:Float,geometry:NavGeometry=NavGeometry.STANDARD):Float {
    val radius=navCircleRadius(width,geometry)
    if(geometry==NavGeometry.INVARIANT) {
        val room=navInvariantRoom(width)
        val fit=NAV_CIRCLE_CENTER_Y-NAV_TOP_DP-sqrt((radius*radius-room*room).coerceAtLeast(0f))
        return min(NAV_BLEND_DP,fit.coerceAtLeast(.2f))
    }
    return min(NAV_BLEND_DP,(NAV_TOP_DP-NAV_CIRCLE_CENTER_Y+radius)*.85f)
}
internal fun navCrownSupport(radius:Float,circleY:Float,top:Float,blend:Float):Float =
    sqrt((radius*radius-(circleY-top-blend).coerceAtLeast(0f).let{it*it}).coerceAtLeast(0f))
internal data class UpperProfile(val y:Float,val dy:Float)
/** Smooth union of a real circular silhouette and the existing rounded glass
 * capsule. Outside the small tangent blend zone the curve IS the true circle
 * (or the untouched capsule). C2 cubic smooth-min preserves derivative at the
 * join, including the first/last tab's curved outer shoulder. */
internal fun navCircleUpper(baseY:Float,baseDy:Float,dx:Float,distance:Float,circleRadius:Float,circleY:Float,blend:Float):UpperProfile {
    if(abs(distance)>=circleRadius || circleRadius<=0f)return UpperProfile(baseY,baseDy)
    val root=sqrt((circleRadius*circleRadius-distance*distance).coerceAtLeast(.000001f))
    val y=circleY-root
    val circleDy=distance/root*dx
    val gap=blend-abs(baseY-y)
    if(gap<=0f || blend<=0f)return if(baseY<=y) UpperProfile(baseY,baseDy) else UpperProfile(y,circleDy)
    val w=.5f*(gap/blend)*(gap/blend)
    val extra=gap*gap*gap/(6f*blend*blend)
    return if(baseY<=y) UpperProfile(baseY-extra,(1f-w)*baseDy+w*circleDy)
        else UpperProfile(y-extra,(1f-w)*circleDy+w*baseDy)
}
/** Preserve every point on the fixed capsule corners. The moving crown is
 * restricted to the flat upper rail; a C2 taper returns to the rail before
 * the corner begins. No selection-dependent change of the exterior side. */
internal fun navFixedRailUpper(top:Float,x:Float,dx:Float,startX:Float,endX:Float,center:Float,circleRadius:Float,circleY:Float,blend:Float,guard:Float):UpperProfile {
    val upper=navCircleUpper(top,0f,dx,x-center,circleRadius,circleY,blend)
    val distance=min(x-startX,endX-x)
    val t=(distance/guard).coerceIn(0f,1f)
    val w=t*t*t*(10f-15f*t+6f*t*t)
    val sign=if(x-startX<=endX-x)1f else -1f
    val dw=if(t<=0f || t>=1f)0f else 30f*t*t*(1f-t)*(1f-t)*sign*dx/guard
    return UpperProfile(top+w*(upper.y-top),w*upper.dy+dw*(upper.y-top))
}
internal fun navIconLift(distance:Float,width:Float,geometry:NavGeometry=NavGeometry.STANDARD):Float {
    val radius=navCircleRadius(width,geometry)
    val crest=NAV_CIRCLE_CENTER_Y-radius
    val upper=navCircleUpper(NAV_TOP_DP,0f,1f,distance,radius,NAV_CIRCLE_CENTER_Y,navCircleBlend(width,geometry)).y
    return ((NAV_TOP_DP-upper)/(NAV_TOP_DP-crest)).coerceIn(0f,1f)
}

internal data class NavPoint(val x:Float,val y:Float,val dx:Float,val dy:Float)
/** Fixed circular capsule shoulders are smoothly united with the moving true
 * circle, preserving the vertical tangent at the extreme outer edge. */
internal fun navShoulderPoint(left: Float,right: Float,top:Float,radius:Float,center:Float,circleRadius:Float,circleY:Float,blend:Float,t:Float,rightSide:Boolean,firstCenter:Float=(left+right)*.1f,fixedCorner:Boolean=false): NavPoint {
    // Use one mirrored left construction for both endpoints. At the extreme
    // selected tab replace the intersection shoulder with a single tangent
    // cubic: no two arcs meet to make a perceptible indentation. Fade back to
    // the precise ordinary circular shoulder as the selection moves inward.
    val totalWidth=left+right
    val c=if(rightSide)totalWidth-center else center
    val u=if(rightSide)1f-t else t
    fun ordinary(q:Float):NavPoint {
        val angle=(q*PI/2).toFloat();val k=(PI/2).toFloat()
        val x=left+radius-radius*cos(angle)
        val y=top+radius-radius*sin(angle)
        val dx=radius*k*sin(angle);val dy=-radius*k*cos(angle)
        val upper=if(fixedCorner)UpperProfile(y,dy) else navCircleUpper(y,dy,dx,x-c,circleRadius,circleY,blend)
        return NavPoint(x,upper.y,dx,upper.dy)
    }
    val q=((c-firstCenter)/(totalWidth*.075f)).coerceIn(0f,1f)
    val weight=if(fixedCorner)0f else 1f-q*q*(3f-2f*q)
    val raw=ordinary(u)
    val result=if(weight<=0f)raw else {
        val a=ordinary(0f);val d=ordinary(1f)
        val bx=a.x;val by=a.y-.44f*(a.y-d.y)
        val dx2=(d.x-a.x)*.44f
        val cx=d.x-dx2;val cy=d.y-d.dy/d.dx*dx2
        val v=1f-u
        fun cubic(a:Float,b:Float,c:Float,d:Float)=v*v*v*a+3f*v*v*u*b+3f*v*u*u*c+u*u*u*d
        fun derivative(a:Float,b:Float,c:Float,d:Float)=3f*(v*v*(b-a)+2f*v*u*(c-b)+u*u*(d-c))
        fun mix(a:Float,b:Float)=a+(b-a)*weight
        NavPoint(mix(raw.x,cubic(a.x,bx,cx,d.x)),mix(raw.y,cubic(a.y,by,cy,d.y)),
            mix(raw.dx,derivative(a.x,bx,cx,d.x)),mix(raw.dy,derivative(a.y,by,cy,d.y)))
    }
    return if(rightSide) NavPoint(totalWidth-result.x,result.y,result.dx,-result.dy) else result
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
    BottomNavSurface(selected, onSelect, position, modifier, geometry = NavGeometry.INVARIANT)
}

/** Deterministic phase also allows actual Compose host rendering of transitions. */
@Composable
internal fun BottomNavSurface(selected: AppTab, onSelect: (AppTab) -> Unit, position: Float, modifier: Modifier = Modifier, testInteractions: Map<AppTab, MutableInteractionSource>? = null, geometry:NavGeometry=NavGeometry.STANDARD) {
    val palette = LocalPalette.current
    val opaque = LocalOpaqueGlass.current
    // Keep the approved light-theme decorative neon, independent of the
    // higher-contrast foreground accent used by the rest of the interface.
    val neonAccent = if (palette.isDark) palette.accent else palette.accentStart
    val tabs = AppTab.entries
    val effectivePosition = if (opaque) selected.ordinal.toFloat() else position.coerceIn(0f, tabs.lastIndex.toFloat())
    BoxWithConstraints(modifier.fillMaxWidth().height(NAV_HEIGHT_DP.dp)) {
        val widthDp = maxWidth.value
        Canvas(Modifier.matchParentSize()) {
            val edge = NAV_SCALE.dp.toPx()
            val left = (2f*NAV_SCALE).dp.toPx(); val right = size.width - left; val bottom = size.height - (2f*NAV_SCALE).dp.toPx()
            val top = NAV_TOP_DP.dp.toPx()
            val center = navGeometryCenter(widthDp,effectivePosition,geometry).dp.toPx()
            val circleRadius = navCircleRadius(widthDp,geometry).dp.toPx()
            val circleY = NAV_CIRCLE_CENTER_Y.dp.toPx()
            val blend = navCircleBlend(widthDp,geometry).dp.toPx()
            val firstCenter=navGeometryCenter(widthDp,0f,geometry).dp.toPx()
            val fixedCorner=geometry==NavGeometry.COMBINED || geometry==NavGeometry.CLOSER_ICONS || geometry==NavGeometry.INVARIANT
            val invariant=geometry==NavGeometry.INVARIANT
            val radius = min(navCapsuleRadius(widthDp,geometry).dp.toPx(), (bottom - top) / 2f)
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
                val first=navShoulderPoint(left,right,top,radius,center,circleRadius,circleY,blend,0f,false,firstCenter,fixedCorner)
                moveTo(first.x,first.y)
                append(12){ navShoulderPoint(left,right,top,radius,center,circleRadius,circleY,blend,it,false,firstCenter,fixedCorner) }
                val startX=left+radius; val endX=right-radius; val span=endX-startX
                if(invariant) {
                    // The raised profile is parameterized locally, independent
                    // of the selected index: exactly the same Hermite control
                    // points are translated horizontally for every frame.
                    val support=navCrownSupport(circleRadius,circleY,top,blend)
                    lineTo(center-support,top)
                    append(32){ t ->
                        val d=(2f*t-1f)*support;val dx=2f*support
                        val upper=navCircleUpper(top,0f,dx,d,circleRadius,circleY,blend)
                        NavPoint(center+d,upper.y,dx,upper.dy)
                    }
                    lineTo(endX,top)
                } else append(ceil(span/4.dp.toPx()).toInt().coerceAtLeast(1)){ t ->
                    val x=startX+span*t; val upper=if(fixedCorner)navFixedRailUpper(top,x,span,startX,endX,center,circleRadius,circleY,blend,8.dp.toPx()) else navCircleUpper(top,0f,span,x-center,circleRadius,circleY,blend)
                    NavPoint(x,upper.y,span,upper.dy)
                }
                append(12){ navShoulderPoint(left,right,top,radius,center,circleRadius,circleY,blend,it,true,firstCenter,fixedCorner) }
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
                drawCircle(brush = Brush.radialGradient(listOf(neonAccent.copy(alpha = .36f), neonAccent.copy(alpha = .10f), Color.Transparent), center = glowCenter, radius = (38f*NAV_SCALE).dp.toPx()), radius = (38f*NAV_SCALE).dp.toPx(), center = glowCenter)
            }
            drawPath(contour, color = palette.glassEdge, style = Stroke(edge))
            // Closed contour eliminates terminal caps. The illuminated upper
            // edge fades smoothly into the existing lower capsule contour.
            val neon = lerp(neonAccent, Color.White, if (palette.isDark) .43f else .10f)
            val strokeJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            fun lightBrush(color:Color)=Brush.verticalGradient(0f to color, .48f to color, .72f to color.copy(alpha=0f), 1f to Color.Transparent)
            if (!opaque) {
                drawPath(contour, brush=lightBrush(neonAccent.copy(alpha = .17f)), style = Stroke((7f*NAV_SCALE).dp.toPx(), join = strokeJoin))
                drawPath(contour, brush=lightBrush(neonAccent.copy(alpha = .36f)), style = Stroke((3.2f*NAV_SCALE).dp.toPx(), join = strokeJoin))
            }
            drawPath(contour, brush=lightBrush(if (opaque) palette.textPrimary else neon), style = Stroke((1.45f*NAV_SCALE).dp.toPx(), join = strokeJoin))
        }
        Row(Modifier.fillMaxSize().padding(horizontal=navGeometryInset(widthDp,geometry).dp).selectableGroup()) {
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
                    val d = navGeometryCenter(widthDp,index.toFloat(),geometry) - navGeometryCenter(widthDp,effectivePosition,geometry)
                    val lift = navIconLift(d,widthDp,geometry)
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
