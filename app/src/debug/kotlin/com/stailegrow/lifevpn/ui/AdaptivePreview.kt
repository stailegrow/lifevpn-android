package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.model.ProxyConfig
import com.stailegrow.lifevpn.model.Security
import com.stailegrow.lifevpn.model.Transport
import com.stailegrow.lifevpn.model.Subscription
import com.stailegrow.lifevpn.ui.components.*
import com.stailegrow.lifevpn.ui.theme.*

// Actual shared Compose components, fixed animation phase and no stores,
// no real profile/connection, DNS or network. All URLs/IPs are reserved.
@Composable private fun AdaptiveFixture(palette:Palette=Palette.holiday,tab:AppTab=AppTab.HOME,fold:FoldGap?=null,heroBottom:Boolean=false) {
    val nodes=remember { listOf(
        ProxyConfig(id="sample-de",name="🇩🇪 Frankfurt",address="frankfurt.example.invalid",security=Security.REALITY),
        ProxyConfig(id="sample-nl",name="🇳🇱 Amsterdam",address="amsterdam.example.invalid",security=Security.TLS,transport=Transport.XHTTP),
        ProxyConfig(id="sample-fi",name="🇫🇮 Helsinki",address="helsinki.example.invalid",security=Security.REALITY),
        ProxyConfig(id="sample-sg",name="🇸🇬 Singapore",address="singapore.example.invalid",security=Security.REALITY),
    ) }
    val subscription=remember { Subscription(id="sample-sub",name="Life VPN",url="https://example.invalid/sub",usedBytes=12L*1024*1024*1024,totalBytes=100L*1024*1024*1024) }
    val pings=nodes.mapIndexed { i,n -> n.id to 48+i*19 }.toMap()
    val holidayClock=remember { mutableStateOf(HolidayClock(8.0,true)) }
    val state=ConnectionState.Connected
    var current by remember { mutableStateOf(tab) }
    LifeVpnPaletteTheme(palette) {
        Surface(color=palette.background,modifier=Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                AppBackground(animated=true,modifier=Modifier.fillMaxSize(),previewPhaseSeconds=8.0,holidayClock=holidayClock)
                AdaptiveAppFrame(current,{ current=it },true,{},fold=fold,holidayClock=holidayClock) {
                    when(current) {
                        AppTab.HOME->HomeModuleLayout(heroBottom,Modifier.fillMaxSize(),holidayClock,hero={
                            ConnectSlab(state,nodes[0].displayName,"192.0.2.1",System.currentTimeMillis()-112000L,{},
                                protocol="VLESS · REALITY",pingMs=48,pingMeasured=true,docked=heroBottom)
                        },statusHero={ConnectionOverviewCard(state,nodes[0].displayName,"192.0.2.1",System.currentTimeMillis()-112000L,"VLESS · REALITY",48,true)},
                            compactToggle={CompactConnectAction(state,nodes[0].displayName,{})},
                            overviewContent={item(key="subscription-overview"){SubscriptionCard(subscription,nodes.size,false,{},{},{})}},
                            detailContent={item(key="nodes-detail"){ServersCard("Узлы",nodes,nodes[0].id,nodes[0].id,true,pings.keys,pings,{},null,{},false)}},
                            landscapeIntro={SubscriptionCard(subscription,nodes.size,false,{},{},{})},
                            landscapeContent={item(key="landscape-nodes"){ServersCard("Узлы",nodes,nodes[0].id,nodes[0].id,true,pings.keys,pings,{},null,{},false)}},
                            trafficModule={TrafficCardContent(true,com.stailegrow.lifevpn.core.SessionTraffic.Snapshot(112L*1024*1024,340L*1024*1024),listOf(subscription),it)},
                            speedModule={SpeedCardContent(true,false,null,null,{},it)}) {
                            item(key="subscription"){ SubscriptionCard(subscription,nodes.size,false,{},{},{}) }
                            item(key="servers"){ ServersCard("Серверы",nodes,nodes[0].id,nodes[0].id,true,pings.keys,pings,{},null,{},false) }
                        }
                        AppTab.SERVERS->AdaptiveModuleGrid(Modifier.fillMaxSize()) {
                            item(key="send-subscription-to-tv",span=StaggeredGridItemSpan.FullLine){ TvPairingEntryButton({}) }
                            item(key="subscription",span=StaggeredGridItemSpan.FullLine){ SubscriptionCard(subscription,nodes.size,false,{},{},{}) }
                            item(key="servers",span=StaggeredGridItemSpan.FullLine){ ServersCard("Узлы",nodes,nodes[0].id,nodes[0].id,true,pings.keys,pings,{},{},{},false) }
                        }
                        AppTab.SETTINGS->AdaptiveModuleGrid(Modifier.fillMaxSize()) {
                            item(key="routing"){ RoutingCard() }
                            item(key="language"){ LanguageCard() }
                            item(key="theme"){ ThemePickerCard(palette.id,{}) }
                            item(key="behavior"){ BehaviorCard(previewHeroBottom=heroBottom) }
                            item(key="update"){ UpdateCard() }
                            item(key="about"){ AboutCard() }
                        }
                        AppTab.STATS->AdaptiveModuleGrid(Modifier.fillMaxSize()) {
                            item(key="speed"){ SpeedCard() }
                            item(key="traffic"){ TrafficCard() }
                            item(key="latency",span=StaggeredGridItemSpan.FullLine){ LatencyCard(nodes,nodes.associate{it.id to listOf(48,54,41,58,48)}) }
                        }
                        AppTab.LOGS->RoutingLogCard(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}
@Preview(name="Phone 390×860",widthDp=390,heightDp=860) @Composable private fun AdaptivePhone()=AdaptiveFixture()
@Preview(name="Fold cover 280×653",widthDp=280,heightDp=653) @Composable private fun AdaptiveCover280()=AdaptiveFixture()
@Preview(name="Fold cover 360×800",widthDp=360,heightDp=800) @Composable private fun AdaptiveCover360()=AdaptiveFixture()
@Preview(name="Fold unfolded 672×840",widthDp=672,heightDp=840) @Composable private fun AdaptiveUnfolded()=AdaptiveFixture()
@Preview(name="7in tablet portrait 600×960",widthDp=600,heightDp=960) @Composable private fun AdaptiveTablet7()=AdaptiveFixture()
@Preview(name="10in portrait 800×1280",widthDp=800,heightDp=1280) @Composable private fun AdaptiveTablet10Portrait()=AdaptiveFixture()
@Preview(name="10in landscape 1280×800",widthDp=1280,heightDp=800) @Composable private fun AdaptiveTablet10Landscape()=AdaptiveFixture()
@Preview(name="12in portrait 900×1440",widthDp=900,heightDp=1440) @Composable private fun AdaptiveTablet12Portrait()=AdaptiveFixture()
@Preview(name="12in landscape 1440×900",widthDp=1440,heightDp=900) @Composable private fun AdaptiveTablet12Landscape()=AdaptiveFixture()
@Preview(name="Multiwindow 360×600",widthDp=360,heightDp=600) @Composable private fun AdaptiveMultiwindow()=AdaptiveFixture(heroBottom=true)
@Preview(name="Phone landscape 640×360",widthDp=640,heightDp=360) @Composable private fun AdaptiveLandscapePhone()=AdaptiveFixture()
@Preview(name="Book hinge 720×880",widthDp=720,heightDp=880) @Composable private fun AdaptiveBookFold()=AdaptiveFixture(fold=FoldGap(FoldAxis.VERTICAL,350f,370f))
@Preview(name="Tabletop hinge 720×880",widthDp=720,heightDp=880) @Composable private fun AdaptiveTabletopFold()=AdaptiveFixture(fold=FoldGap(FoldAxis.HORIZONTAL,420f,440f))
@Preview(name="Settings wide light",widthDp=1280,heightDp=800) @Composable private fun AdaptiveSettingsLight()=AdaptiveFixture(Palette.peach,AppTab.SETTINGS)
@Preview(name="Settings 280 large type",widthDp=280,heightDp=700,fontScale=1.3f) @Composable private fun AdaptiveSettingsCover()=AdaptiveFixture(Palette.peach,AppTab.SETTINGS)
@Preview(name="Servers wide",widthDp=1280,heightDp=800) @Composable private fun AdaptiveServersWide()=AdaptiveFixture(Palette.life,AppTab.SERVERS)
@Preview(name="Stats wide",widthDp=1280,heightDp=800) @Composable private fun AdaptiveStatsWide()=AdaptiveFixture(Palette.amoled,AppTab.STATS)
@Preview(name="Logs wide",widthDp=1280,heightDp=800) @Composable private fun AdaptiveLogsWide()=AdaptiveFixture(Palette.rose,AppTab.LOGS)

@Preview(name="Pairing 280 cover",widthDp=280,heightDp=653) @Composable private fun AdaptivePairingCover()=AdaptiveFixture(Palette.holiday,AppTab.SERVERS)
@Preview(name="Pairing book hinge",widthDp=720,heightDp=880) @Composable private fun AdaptivePairingBook()=AdaptiveFixture(Palette.holiday,AppTab.SERVERS,FoldGap(FoldAxis.VERTICAL,350f,370f))
@Preview(name="Pairing wide tablet",widthDp=1280,heightDp=800) @Composable private fun AdaptivePairingWide()=AdaptiveFixture(Palette.holiday,AppTab.SERVERS)
