package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.ui.*
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.cutRect

/** Shared production window shell. The same content lambda moves between
 * bottom/rail/book layouts rather than creating duplicate screen/store instances.
 * Safe drawing insets are consumed *outside* this frame by the activity. */
@Composable
internal fun AdaptiveAppFrame(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    connected: Boolean,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    fold: FoldGap? = null,
    content: @Composable () -> Unit,
) {
    // Movable content is important when crossing a breakpoint while a scroll,
    // text field, or dialog is active. The lambda always reads current state.
    val latestContent by rememberUpdatedState(content)
    val movable = remember { movableContentOf { latestContent() } }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val plan = adaptiveWindow(maxWidth.value,maxHeight.value,fold)
        val region=plan.region
        if(plan.nav==NavMode.BOOK) {
            val left=plan.navigation!!
            // No app controls span the noninteractive fold strip. In book
            // posture the leading pane provides a full navigation sidebar.
            Box(Modifier.offset(left.left.dp,left.top.dp).size(left.width.dp,left.height.dp)
                .clipToBounds().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Column(Modifier.fillMaxSize(), horizontalAlignment=Alignment.CenterHorizontally) {
                    AppTopBar(connected,onAdd,Modifier.fillMaxWidth())
                    Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
                        AdaptiveRail(selected,onSelect,Modifier.widthIn(max=300.dp).fillMaxWidth(),expanded=true)
                    }
                }
            }
            Box(Modifier.offset(region.left.dp,region.top.dp).size(region.width.dp,region.height.dp)
                .clipToBounds().padding(horizontal=plan.contentMargin.dp,vertical=6.dp),contentAlignment=Alignment.TopCenter) {
                Box(Modifier.widthIn(max=plan.contentWidth.dp).fillMaxWidth().fillMaxHeight()) { movable() }
            }
        } else {
            Box(Modifier.offset(region.left.dp,region.top.dp).size(region.width.dp,region.height.dp).clipToBounds()) {
                if(plan.nav==NavMode.RAIL) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.width(plan.railWidth.dp).fillMaxHeight().padding(start=8.dp,end=4.dp,top=6.dp,bottom=8.dp),contentAlignment=if(region.height<500f)Alignment.Center else Alignment.TopCenter) {
                            AdaptiveRail(selected,onSelect,Modifier.fillMaxWidth(),expanded=false,compact=region.height<500f)
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(),contentAlignment=Alignment.TopCenter) {
                            Column(Modifier.widthIn(max=(plan.contentWidth+plan.contentMargin*2).dp).fillMaxSize()) {
                                AppTopBar(connected,onAdd,Modifier.padding(horizontal=plan.contentMargin.dp))
                                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal=plan.contentMargin.dp)) { movable() }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                        AppTopBar(connected,onAdd,Modifier.widthIn(max=(plan.contentWidth+plan.contentMargin*2).dp).padding(horizontal=plan.contentMargin.dp))
                        Box(Modifier.weight(1f).widthIn(max=(plan.contentWidth+plan.contentMargin*2).dp).fillMaxWidth().padding(horizontal=plan.contentMargin.dp)) { movable() }
                        // Exact original 3.3.2 droplet and 30dp glyph remain on
                        // phones. On larger portraits the same rail is centered,
                        // not stretched to the tablet's entire width.
                        BottomNav(selected,onSelect,Modifier.width(plan.bottomNavWidth.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveRail(selected:AppTab,onSelect:(AppTab)->Unit,modifier:Modifier=Modifier,expanded:Boolean=false,compact:Boolean=false) {
    val palette=LocalPalette.current
    val opaque=LocalOpaqueGlass.current
    // Scrolling only if the viewport is unusually short (split-screen or
    // large text); every tab remains a real >=48dp focusable target.
    HudCard(modifier=modifier,innerPadding=PaddingValues(if(expanded) 10.dp else 4.dp)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).selectableGroup(),
            verticalArrangement=Arrangement.spacedBy(4.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            AppTab.entries.forEach { tab ->
                val active=tab==selected
                val source=remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val glyph=if(active) palette.accent else palette.textSecondary
                val shape=cutRect(16.dp)
                val surface=if(active) palette.accent.copy(alpha=if(opaque).20f else .14f) else Color.Transparent
                val label=L.t(tab.labelRU,tab.labelEN)
                val target=Modifier.fillMaxWidth().heightIn(min=if(compact)56.dp else 64.dp)
                    .then(if(active)Modifier.lifeButtonSurface(shape,surface,accented=true,pressed=pressed) else Modifier)
                    .selectable(active,interactionSource=source,indication=null,role=Role.Tab,onClick={onSelect(tab)})
                    .semantics { contentDescription=label }
                if(expanded) {
                    Row(target.padding(horizontal=8.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        RailIcon(tab,glyph)
                        Text(label,style=HudType.label(11.sp),color=glyph,maxLines=2,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                    }
                } else {
                    Column(target.padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        RailIcon(tab,glyph)
                        if(!compact)Text(label,style=HudType.label(8.sp),color=glyph,textAlign=TextAlign.Center,maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun RailIcon(tab:AppTab,color:Color) {
    val m=Modifier.size(30.dp)
    when(tab) {
        AppTab.HOME->HomeIcon(color,m)
        AppTab.SERVERS->ServersIcon(color,m)
        AppTab.STATS->StatsIcon(color,m)
        AppTab.LOGS->LogsIcon(color,m)
        AppTab.SETTINGS->SettingsIcon(color,m)
    }
}
