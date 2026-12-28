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
import com.stailegrow.lifevpn.ui.theme.*

internal val LocalScreenPresentation=staticCompositionLocalOf{ScreenPresentation()}

/** Orientation-driven shell: phones/portrait keep the original touch bar;
 * landscape is desktop-like with an integrated sidebar; actual folds have
 * two meaningful safe panes instead of putting controls on the hinge. */
@Composable
internal fun AdaptiveAppFrame(selected:AppTab,onSelect:(AppTab)->Unit,connected:Boolean,onAdd:()->Unit,
    modifier:Modifier=Modifier,fold:FoldGap?=null,holidayClock:State<HolidayClock>?=null,content:@Composable ()->Unit) {
    val latestContent by rememberUpdatedState(content)
    val movable=remember{movableContentOf{latestContent()}}
    @Composable fun screen(p:ScreenPresentation){CompositionLocalProvider(LocalScreenPresentation provides p){movable()}}
    BoxWithConstraints(modifier.fillMaxSize()) {
        val plan=adaptiveWindow(maxWidth.value,maxHeight.value,fold)
        val r=plan.region
        when(plan.nav) {
            NavMode.BOOK -> {
                val l=plan.navigation!!;val gap=r.left-l.right
                if(selected==AppTab.HOME) {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth()) {
                            Box(Modifier.width(l.width.dp).padding(horizontal=12.dp)) { AppTopBar(connected,onAdd) }
                            Spacer(Modifier.weight(1f))
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) { screen(ScreenPresentation(PresentationKind.BOOK,l.width,gap,r.width)) }
                        Row(Modifier.fillMaxWidth()) {
                            Box(Modifier.width(l.width.dp),contentAlignment=Alignment.Center) { BottomNav(selected,onSelect,Modifier.width(plan.bottomNavWidth.dp)) }
                            Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    Box(Modifier.offset(l.left.dp,l.top.dp).size(l.width.dp,l.height.dp).clipToBounds().padding(horizontal=12.dp,vertical=6.dp)) {
                        Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                            AppTopBar(connected,onAdd)
                            AdaptiveRail(selected,onSelect,Modifier.widthIn(max=230.dp).fillMaxWidth(),expanded=true,compact=true)
                            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) { SidebarHolidayTree(holidayClock) }
                        }
                    }
                    Box(Modifier.offset(r.left.dp,r.top.dp).size(r.width.dp,r.height.dp).clipToBounds().padding(12.dp),contentAlignment=Alignment.TopCenter) {
                        screen(ScreenPresentation(PresentationKind.BOOK))
                    }
                }
            }
            NavMode.TABLETOP -> {
                val t=plan.navigation!!;val gap=r.top-t.bottom
                if(selected==AppTab.HOME) {
                    // Header and read-only overview occupy the upper pane.
                    // Exactly one actionable connect control is in lower pane.
                    Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                        Box(Modifier.height(64.dp).widthIn(max=660.dp).fillMaxWidth().padding(horizontal=20.dp),contentAlignment=Alignment.Center) { AppTopBar(connected,onAdd) }
                        Box(Modifier.weight(1f).fillMaxWidth()) { screen(ScreenPresentation(PresentationKind.TABLETOP,(t.height-64f).coerceAtLeast(0f),gap,(r.height-72f).coerceAtLeast(0f))) }
                        BottomNav(selected,onSelect,Modifier.width(plan.bottomNavWidth.dp))
                    }
                } else {
                    Box(Modifier.offset(t.left.dp,t.top.dp).size(t.width.dp,t.height.dp).clipToBounds(),contentAlignment=Alignment.Center) {
                        Column(Modifier.widthIn(max=620.dp).fillMaxWidth().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            AppTopBar(connected,onAdd)
                            Text(L.t(selected.labelRU,selected.labelEN),style=HudType.hero(20.sp),color=LocalPalette.current.textPrimary,modifier=Modifier.padding(vertical=20.dp))
                            BottomNav(selected,onSelect,Modifier.width(plan.bottomNavWidth.dp))
                        }
                    }
                    Box(Modifier.offset(r.left.dp,r.top.dp).size(r.width.dp,r.height.dp).clipToBounds().padding(12.dp),contentAlignment=Alignment.TopCenter) {
                        Box(Modifier.widthIn(max=620.dp).fillMaxSize()){screen(ScreenPresentation(PresentationKind.TABLETOP))}
                    }
                }
            }
            NavMode.RAIL -> {
                Box(Modifier.offset(r.left.dp,r.top.dp).size(r.width.dp,r.height.dp).clipToBounds()) {
                    Row(Modifier.fillMaxSize()) {
                        val expanded=plan.railWidth>=160f
                        Box(Modifier.width(plan.railWidth.dp).fillMaxHeight().padding(start=if(expanded)12.dp else 8.dp,end=4.dp,top=12.dp,bottom=12.dp),contentAlignment=Alignment.TopCenter) {
                            AdaptiveRail(selected,onSelect,Modifier.fillMaxWidth().fillMaxHeight(),expanded=expanded,compact=!expanded,integrated=true,holidayClock=holidayClock)
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(),contentAlignment=Alignment.TopCenter) {
                            Column(Modifier.widthIn(max=(plan.contentWidth+plan.contentMargin*2).dp).fillMaxSize()) {
                                AppTopBar(connected,onAdd,Modifier.padding(horizontal=plan.contentMargin.dp))
                                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal=plan.contentMargin.dp)) { screen(ScreenPresentation(PresentationKind.LANDSCAPE)) }
                            }
                        }
                    }
                }
            }
            NavMode.BOTTOM -> {
                Box(Modifier.offset(r.left.dp,r.top.dp).size(r.width.dp,r.height.dp).clipToBounds()) {
                    CompositionLocalProvider(LocalScreenPresentation provides ScreenPresentation(plan.presentation)) {
                        Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                            AppTopBar(connected,onAdd,Modifier.widthIn(max=(plan.contentWidth+plan.contentMargin*2).dp).padding(horizontal=plan.contentMargin.dp))
                            Box(Modifier.weight(1f).widthIn(max=(plan.contentWidth+plan.contentMargin*2).dp).fillMaxWidth().padding(horizontal=plan.contentMargin.dp)) { screen(ScreenPresentation(plan.presentation)) }
                            BottomNav(selected,onSelect,Modifier.width(plan.bottomNavWidth.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveRail(selected:AppTab,onSelect:(AppTab)->Unit,modifier:Modifier=Modifier,expanded:Boolean=false,compact:Boolean=false,
    integrated:Boolean=false,holidayClock:State<HolidayClock>?=null) {
    val palette=LocalPalette.current;val opaque=LocalOpaqueGlass.current
    HudCard(modifier=modifier,innerPadding=PaddingValues(if(expanded)8.dp else 4.dp)) {
        Column(if(integrated)Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            val navModifier=if(integrated)Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth()
            Box(navModifier) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).selectableGroup(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    AppTab.entries.forEach { tab ->
                        val active=tab==selected;val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState()
                        val color=(if(active)palette.accent else palette.textSecondary).let{if(pressed)it.copy(alpha=.83f)else it}
                        val target=Modifier.fillMaxWidth().heightIn(min=56.dp)
                            .then(if(active)Modifier.lifeButtonSurface(cutRect(14.dp),palette.accent.copy(alpha=if(opaque).20f else .14f),accented=true,pressed=pressed)else Modifier)
                            .selectable(active,interactionSource=source,indication=null,role=Role.Tab,onClick={onSelect(tab)})
                            .semantics{contentDescription=L.t(tab.labelRU,tab.labelEN)}
                        if(expanded) Row(target.padding(horizontal=6.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            RailIcon(tab,color); Text(L.t(tab.labelRU,tab.labelEN),style=HudType.label(11.sp),color=color,maxLines=2,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                        } else Box(target.padding(vertical=4.dp),contentAlignment=Alignment.Center){RailIcon(tab,color)}
                    }
                    if(integrated&&expanded)Box(Modifier.fillMaxWidth().height(170.dp),contentAlignment=Alignment.Center){SidebarHolidayTree(holidayClock)}
                }
            }
        }
    }
}
@Composable private fun RailIcon(tab:AppTab,color:Color) {
    val m=Modifier.size(30.dp)
    when(tab){AppTab.HOME->HomeIcon(color,m);AppTab.SERVERS->ServersIcon(color,m);AppTab.STATS->StatsIcon(color,m);AppTab.LOGS->LogsIcon(color,m);AppTab.SETTINGS->SettingsIcon(color,m)}
}
