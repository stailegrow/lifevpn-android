package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.model.ProxyConfig
import com.stailegrow.lifevpn.model.Security
import com.stailegrow.lifevpn.model.Subscription
import com.stailegrow.lifevpn.model.Transport
import com.stailegrow.lifevpn.ui.components.*
import com.stailegrow.lifevpn.ui.theme.LifeVpnPaletteTheme
import com.stailegrow.lifevpn.ui.theme.Palette

/** Debug-only Compose host preview, with real UI components and synthetic nodes.
 * No stores, credentials, actual subscriptions, network, activity or VPN. */
@Composable
private fun GlassFixture(palette: Palette, settings: Boolean = false, state: ConnectionState = ConnectionState.Connected, previewPhase: Double? = null, tab: AppTab = if (settings) AppTab.SETTINGS else AppTab.HOME, navPosition: Float = tab.ordinal.toFloat()) {
    val nodes = listOf(
        ProxyConfig(id="sample-1", name="🇩🇪 Frankfurt", address="frankfurt.example.invalid", security=Security.REALITY),
        ProxyConfig(id="sample-2", name="🇳🇱 Amsterdam", address="amsterdam.example.invalid", security=Security.TLS, transport=Transport.XHTTP),
        ProxyConfig(id="sample-3", name="🇫🇮 Helsinki", address="helsinki.example.invalid", security=Security.REALITY),
    )
    LifeVpnPaletteTheme(palette) {
        Surface(color=palette.background, modifier=Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                val holidayClock = remember { mutableStateOf(HolidayClock(previewPhase ?: 0.0, previewPhase != null)) }
                AppBackground(animated=previewPhase != null, modifier=Modifier.fillMaxSize(), previewPhaseSeconds=previewPhase, holidayClock=holidayClock)
                Column(Modifier.fillMaxSize().padding(horizontal=20.dp, vertical=14.dp)) {
                    AppTopBar(connected=state is ConnectionState.Connected, onAddClick={})
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (tab == AppTab.LOGS) {
                        RoutingLogCard(Modifier.fillMaxSize())
                    } else {
                    val listState = rememberLazyListState()
                    LazyColumn(Modifier.fillMaxSize(), state=listState, verticalArrangement=Arrangement.spacedBy(12.dp), contentPadding=PaddingValues(top=4.dp,bottom=24.dp)) {
                        if (tab == AppTab.SETTINGS && !settings) {
                            item { RoutingCard() }
                        } else if (tab == AppTab.STATS) {
                            item { SpeedCard() }
                            item { TrafficCard() }
                            item { LatencyCard(nodes, nodes.associate { it.id to listOf(48, 54, 41, 58, 48) }) }
                        } else if (tab == AppTab.SERVERS) {
                            item { SubscriptionCard(Subscription(id="sample-sub", name="Life VPN", url="https://example.invalid/sub", usedBytes=12L*1024*1024*1024,totalBytes=100L*1024*1024*1024), nodes.size,false,{},{},{}) }
                            item { ServersCard("Узлы", nodes, nodes[0].id,nodes[0].id,true,nodes.map{it.id}.toSet(),mapOf(nodes[0].id to 48,nodes[1].id to 81,nodes[2].id to 112),{},null,{},false) }
                        } else if (settings) {
                            item { LanguageCard() }
                            item { ThemePickerCard(palette.id, {}) }
                            item { BehaviorCard() }
                            item { UpdateCard() }
                            item { AboutCard() }
                        } else {
                            item { ConnectSlab(state, nodes[0].displayName, if (state is ConnectionState.Connected) "192.0.2.1" else null, if (state is ConnectionState.Connected) System.currentTimeMillis()-112000L else null, {}, protocol="VLESS · REALITY", pingMs=48, pingMeasured=true) }
                            item { SubscriptionCard(Subscription(id="sample-sub", name="Life VPN", url="https://example.invalid/sub", usedBytes=12L*1024*1024*1024,totalBytes=100L*1024*1024*1024), nodes.size,false,{},{},{}, emphasizedModule=true) }
                            item { ServersCard("Серверы", nodes, nodes[0].id,if(state is ConnectionState.Connected) nodes[0].id else null,state is ConnectionState.Connected,nodes.map{it.id}.toSet(),mapOf(nodes[0].id to 48,nodes[1].id to 81,nodes[2].id to 112),{},null,{},false, emphasizedModule=true) }
                        }
                    }
                    if (tab == AppTab.HOME) HolidayTreeFreeSpace(listState, holidayClock, Modifier.matchParentSize())
                    }
                    }
                    BottomNavSurface(tab,{},navPosition)
                }
            }
        }
    }
}

@Preview(name="Life",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassLifePreview()=GlassFixture(Palette.life)
@Preview(name="Life night",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassNightPreview()=GlassFixture(Palette.amoled)
@Preview(name="Peach",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassPeachPreview()=GlassFixture(Palette.peach)
@Preview(name="Rose",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassRosePreview()=GlassFixture(Palette.rose)
@Preview(name="Settings modules",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassSettingsPreview()=GlassFixture(Palette.life,settings=true)
@Preview(name="Narrow settings large text",widthDp=320,heightDp=740,fontScale=1.3f,showBackground=true)
@Composable private fun GlassNarrowSettingsPreview()=GlassFixture(Palette.peach,settings=true)

@Preview(name="Disconnected",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassDisconnectedPreview()=GlassFixture(Palette.life,state=ConnectionState.Disconnected)
@Preview(name="Narrow connected large text",widthDp=320,heightDp=800,fontScale=1.3f,showBackground=true)
@Composable private fun GlassNarrowConnectedPreview()=GlassFixture(Palette.life,state=ConnectionState.Connected)
@Preview(name="Narrow disconnected large text",widthDp=320,heightDp=800,fontScale=1.3f,showBackground=true)
@Composable private fun GlassNarrowDisconnectedPreview()=GlassFixture(Palette.life,state=ConnectionState.Disconnected)

@Preview(name="New Year connected",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassHolidayPreview()=GlassFixture(Palette.holiday)
@Preview(name="New Year disconnected",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassHolidayDisconnectedPreview()=GlassFixture(Palette.holiday,state=ConnectionState.Disconnected)
@Preview(name="New Year selector",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassHolidaySettingsPreview()=GlassFixture(Palette.holiday,settings=true)

@Preview(name="Snow 0s",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassSnow0Preview()=GlassFixture(Palette.holiday,previewPhase=0.0)
@Preview(name="Snow 8s",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassSnow8Preview()=GlassFixture(Palette.holiday,previewPhase=8.0)
@Preview(name="Snow 16s",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun GlassSnow16Preview()=GlassFixture(Palette.holiday,previewPhase=16.0)

@Preview(name="Tree insufficient space",widthDp=320,heightDp=740,fontScale=1.3f,showBackground=true)
@Composable private fun GlassTreeHiddenPreview()=GlassFixture(Palette.holiday,previewPhase=1.7)

@Preview(name="3.3.1 default holiday",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun Release331HomePreview()=GlassFixture(Palette.named(com.stailegrow.lifevpn.core.ThemeStore.initialPalette("life",false)),previewPhase=8.0)
@Preview(name="3.3.1 Servers",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun Release331ServersPreview()=GlassFixture(Palette.holiday,tab=AppTab.SERVERS,previewPhase=8.0)
@Preview(name="3.3.1 Stats",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun Release331StatsPreview()=GlassFixture(Palette.holiday,tab=AppTab.STATS,previewPhase=8.0)
@Preview(name="3.3.1 Logs",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun Release331LogsPreview()=GlassFixture(Palette.holiday,tab=AppTab.LOGS,previewPhase=8.0)
@Preview(name="3.3.1 Routing",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun Release331RoutingPreview()=GlassFixture(Palette.holiday,tab=AppTab.SETTINGS,previewPhase=8.0)
@Preview(name="3.3.1 Settings",widthDp=390,heightDp=1080,showBackground=true)
@Composable private fun Release331SettingsPreview()=GlassFixture(Palette.holiday,settings=true,previewPhase=8.0)
@Preview(name="Nav mid 1",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun Release331NavMid1Preview()=GlassFixture(Palette.holiday,tab=AppTab.STATS,navPosition=.6f,previewPhase=8.0)
@Preview(name="Nav mid 2",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun Release331NavMid2Preview()=GlassFixture(Palette.holiday,tab=AppTab.STATS,navPosition=1.5f,previewPhase=8.0)
@Preview(name="Nav narrow and large text",widthDp=320,heightDp=800,fontScale=1.3f,showBackground=true)
@Composable private fun Release331NavNarrowPreview()=GlassFixture(Palette.peach,tab=AppTab.STATS)
