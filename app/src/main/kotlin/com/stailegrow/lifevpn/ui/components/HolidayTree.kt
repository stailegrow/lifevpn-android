package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.R
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import kotlin.math.PI
import kotlin.math.cos

/** Sole clock source is AppBackground; Canvas reads it without rebuilding Home. */
data class HolidayClock(val phaseSeconds:Double=0.0,val active:Boolean=false)
internal data class TreeFit(val width:Float,val height:Float)
internal fun fitHolidayTree(freeHeight:Float,width:Float,canScroll:Boolean,minHeight:Float=84f):TreeFit? {
    if(canScroll)return null
    val height=minOf(freeHeight-20f,170f,(width-24f)*738f/512f)
    if(height<minHeight)return null
    return TreeFit(height*512f/738f,height)
}
internal fun treeGlow(phase:Double,offset:Double,maximum:Float):Float =
    ((1-cos((phase/3.4+offset)*2*PI))/2*maximum).toFloat().coerceIn(0f,maximum)

/** Decorative overlay over free viewport space, never a lazy-list item or hit target. */
@Composable
fun HolidayTreeFreeSpace(list:LazyListState,clock:State<HolidayClock>?,modifier:Modifier=Modifier,atTop:Boolean=false,nearContent:Boolean=false) {
    if(LocalPalette.current.id!="holiday" || LocalOpaqueGlass.current)return
    val density=LocalDensity.current
    val fit by remember(list,density,atTop) { derivedStateOf {
        val layout=list.layoutInfo
        val last=layout.visibleItemsInfo.lastOrNull()
        if(last==null || last.index!=layout.totalItemsCount-1 || layout.totalItemsCount==0)null
        else with(density) {
            val free = if(atTop) (layout.visibleItemsInfo.first().offset-layout.viewportStartOffset) else (layout.viewportEndOffset-last.offset-last.size)
            fitHolidayTree(free.toDp().value,layout.viewportSize.width.toDp().value,list.canScrollForward||list.canScrollBackward,minHeight=if(atTop)72f else 84f)
        }
    } }
    val geometry=fit?:return
    val nearOffset by remember(list,density,nearContent) { derivedStateOf {
        if(!nearContent)0.dp else with(density) {
            val info=list.layoutInfo; val last=info.visibleItemsInfo.lastOrNull()
            if(last==null)0.dp else ((last.offset+last.size).toDp()+16.dp)
        }
    } }
    Box(modifier=modifier,contentAlignment=if(atTop||nearContent)Alignment.TopCenter else Alignment.BottomCenter) {
        val placement=if(nearContent)Modifier.offset(y=nearOffset) else Modifier.padding(top=if(atTop)8.dp else 0.dp,bottom=if(atTop)0.dp else 8.dp)
        HolidayTreeArtwork(clock,placement.size(geometry.width.dp,geometry.height.dp))
    }
}
@Composable
internal fun SidebarHolidayTree(clock:State<HolidayClock>?) {
    if(LocalPalette.current.id!="holiday"||LocalOpaqueGlass.current)return
    BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
        val fit=fitHolidayTree(maxHeight.value+20f,maxWidth.value,false,minHeight=64f)?:return@BoxWithConstraints
        HolidayTreeArtwork(clock,Modifier.size(fit.width.dp,fit.height.dp))
    }
}
@Composable private fun HolidayTreeArtwork(clock:State<HolidayClock>?,modifier:Modifier) {
    Box(modifier.clipToBounds()) {
            Image(painterResource(R.drawable.holiday_tree),contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
            Canvas(Modifier.fillMaxSize()) {
                val frame=clock?.value?:HolidayClock()
                if(frame.active){
                    for(light in treeLights){
                        val center=Offset(size.width*light.x,size.height*light.y)
                        val radius=size.width*light.radius
                        val opacity=treeGlow(frame.phaseSeconds,light.phase,light.maximum)
                        drawCircle(brush=Brush.radialGradient(
                            0f to light.color.copy(alpha=opacity), .40f to light.color.copy(alpha=opacity*.60f),
                            1f to Color.Transparent,center=center,radius=radius),radius=radius,center=center,blendMode=BlendMode.Plus)
                    }
                }
            }
    }
}

/** When all lazy items fit, reclaim existing slack as a leading tree slot.
 * It is never a measured list item: no added scroll range. When there is not
 * enough existing space, list arrangement is unchanged and the tree is hidden. */
internal fun holidayTopOffset(free:Float,width:Float):Float =
    fitHolidayTree(free+4f,width,false,minHeight=72f)?.let { it.height+16f } ?: 0f
private data class TreeLight(val x:Float,val y:Float,val color:Color,val radius:Float,val phase:Double,val maximum:Float=.42f)
// Exact normalized points from the shared holiday-tree-lights.json manifest.
private val gold=Color(0xFFFFE291);private val red=Color(0xFFFF6970)
private val treeLights=listOf(
    TreeLight(.44955f,.20037f,gold,.034f,0.0),TreeLight(.50513f,.27515f,red,.034f,.618),
    TreeLight(.59239f,.34946f,gold,.034f,.2361),TreeLight(.33923f,.41745f,red,.034f,.8541),
    TreeLight(.44163f,.4808f,gold,.034f,.4721),TreeLight(.61003f,.52426f,red,.034f,.0902),
    TreeLight(.66963f,.60773f,gold,.034f,.7082),TreeLight(.4027f,.65348f,red,.034f,.3262),
    TreeLight(.20789f,.68684f,gold,.034f,.9443),TreeLight(.50122f,.75932f,gold,.034f,.5623),
    TreeLight(.67284f,.78898f,red,.034f,.1803),TreeLight(.50175f,.07039f,Color(0xFFFFDF86),.075f,.1,.34f),
)
