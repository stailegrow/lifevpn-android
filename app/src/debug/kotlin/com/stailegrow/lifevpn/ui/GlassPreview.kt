package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
private fun GlassFixture(palette: Palette, settings: Boolean = false, state: ConnectionState = ConnectionState.Connected, previewPhase: Double? = null, tab: AppTab = if (settings) AppTab.SETTINGS else AppTab.HOME, navPosition: Float = tab.ordinal.toFloat(), heroBottom: Boolean = false, bottomInsetDp: Int = 0, scrollToEnd: Boolean = false, navGeometry: NavGeometry = NavGeometry.STANDARD, navHeld: Boolean = false) {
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
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets(bottom=bottomInsetDp.dp)).padding(vertical=14.dp)) {
                    AppTopBar(connected=state is ConnectionState.Connected, onAddClick={},modifier=Modifier.padding(horizontal=20.dp))
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal=20.dp)) {
                    if (tab == AppTab.HOME) {
                        HomeModuleLayout(heroBottom, Modifier.fillMaxSize(), holidayClock, listState=if(scrollToEnd) rememberLazyListState(initialFirstVisibleItemIndex=1,initialFirstVisibleItemScrollOffset=10000) else rememberLazyListState(), hero = {
                            ConnectSlab(state, nodes[0].displayName, if (state is ConnectionState.Connected) "192.0.2.1" else null, if (state is ConnectionState.Connected) System.currentTimeMillis()-112000L else null, {}, protocol="VLESS · REALITY", pingMs=48, pingMeasured=true, docked=heroBottom)
                        }) {
                            item { SubscriptionCard(Subscription(id="sample-sub", name="Life VPN", url="https://example.invalid/sub", usedBytes=12L*1024*1024*1024,totalBytes=100L*1024*1024*1024), nodes.size,false,{},{},{}) }
                            item { ServersCard("Серверы", nodes, nodes[0].id,if(state is ConnectionState.Connected) nodes[0].id else null,state is ConnectionState.Connected,nodes.map{it.id}.toSet(),mapOf(nodes[0].id to 48,nodes[1].id to 81,nodes[2].id to 112),{},null,{},false) }
                        }
                    } else if (tab == AppTab.LOGS) {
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
                            item { BehaviorCard(previewHeroBottom = heroBottom) }
                            item { UpdateCard() }
                            item { AboutCard() }
                        }
                    }
                    }
                    }
                    BottomNavSurface(tab,{},navPosition,modifier=Modifier.padding(horizontal=if(navGeometry==NavGeometry.INVARIANT)14.dp else 20.dp),geometry=navGeometry,testInteractions=if(navHeld)remember{mapOf(AppTab.SETTINGS to RenderPressSource(true))} else null)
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

@Preview(name="Nav wave 0.3",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavWave03()=NavWaveFixture(.3f)
@Preview(name="Nav wave 0.8",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavWave08()=NavWaveFixture(.8f)
@Preview(name="Nav wave 1.3",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavWave13()=NavWaveFixture(1.3f)
@Preview(name="Nav wave 1.8",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavWave18()=NavWaveFixture(1.8f)
@Preview(name="Nav wave home",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavWaveHome()=NavWaveFixture(0f)
@Preview(name="Nav wave stats",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavWaveStats()=NavWaveFixture(2f)
@Preview(name="Nav wave settings",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavWaveSettings()=NavWaveFixture(4f)
@Preview(name="Nav wave narrow",widthDp=320,heightDp=80,fontScale=1.3f,showBackground=true)
@Composable private fun NavWaveNarrow()=NavWaveFixture(1.3f,Palette.peach)
@Composable private fun NavWaveFixture(position:Float,palette:Palette=Palette.holiday) {
    LifeVpnPaletteTheme(palette) {
        Surface(color=palette.background,modifier=Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                AppBackground(false,Modifier.fillMaxSize())
                BottomNavSurface(AppTab.STATS,{},position,Modifier.align(androidx.compose.ui.Alignment.Center).padding(horizontal=20.dp))
            }
        }
    }
}

@Preview(name="Motion 00",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion00()=NavWaveFixture(0.000000f)

@Preview(name="Motion 01",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion01()=NavWaveFixture(0.168401f)

@Preview(name="Motion 02",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion02()=NavWaveFixture(0.499060f)

@Preview(name="Motion 03",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion03()=NavWaveFixture(0.843793f)

@Preview(name="Motion 04",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion04()=NavWaveFixture(1.143815f)

@Preview(name="Motion 05",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion05()=NavWaveFixture(1.383118f)

@Preview(name="Motion 06",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion06()=NavWaveFixture(1.564394f)

@Preview(name="Motion 07",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion07()=NavWaveFixture(1.697109f)

@Preview(name="Motion 08",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion08()=NavWaveFixture(1.791942f)

@Preview(name="Motion 09",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion09()=NavWaveFixture(1.858489f)

@Preview(name="Motion 10",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion10()=NavWaveFixture(1.904535f)

@Preview(name="Motion 11",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion11()=NavWaveFixture(1.936039f)

@Preview(name="Motion 12",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion12()=NavWaveFixture(1.957397f)

@Preview(name="Motion 13",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion13()=NavWaveFixture(1.971766f)

@Preview(name="Motion 14",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion14()=NavWaveFixture(1.981371f)

@Preview(name="Motion 15",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion15()=NavWaveFixture(1.987756f)

@Preview(name="Motion 16",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion16()=NavWaveFixture(1.991980f)

@Preview(name="Motion 17",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion17()=NavWaveFixture(1.994763f)

@Preview(name="Motion 18",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion18()=NavWaveFixture(1.996590f)

@Preview(name="Motion 19",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavMotion19()=NavWaveFixture(2.000000f)

@Preview(name="Home connection top",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun HomeDockTop()=GlassFixture(Palette.holiday,previewPhase=8.0)
@Preview(name="Home connection bottom",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun HomeDockBottom()=GlassFixture(Palette.holiday,heroBottom=true,previewPhase=8.0)
@Preview(name="Home connection bottom disconnected",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun HomeDockDisconnected()=GlassFixture(Palette.holiday,heroBottom=true,state=ConnectionState.Disconnected,previewPhase=8.0)
@Preview(name="Home bottom narrow large text",widthDp=320,heightDp=740,fontScale=1.3f,showBackground=true)
@Composable private fun HomeDockNarrow()=GlassFixture(Palette.holiday,heroBottom=true,previewPhase=8.0)
@Preview(name="Home bottom very short screen",widthDp=320,heightDp=500,fontScale=1.5f,showBackground=true)
@Composable private fun HomeDockShort()=GlassFixture(Palette.holiday,heroBottom=true,previewPhase=8.0)
@Preview(name="Home bottom preference",widthDp=390,heightDp=1080,showBackground=true)
@Composable private fun HomeDockSettings()=GlassFixture(Palette.holiday,settings=true,heroBottom=true,previewPhase=8.0)

@Preview(name="Life",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavPaletteLife()=NavWaveFixture(2f,Palette.life)
@Preview(name="Life night",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavPaletteNight()=NavWaveFixture(2f,Palette.amoled)
@Preview(name="Peach",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavPalettePeach()=NavWaveFixture(2f,Palette.peach)
@Preview(name="Rose",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavPaletteRose()=NavWaveFixture(2f,Palette.rose)

@Preview(name="Corner motion 00",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner00()=NavWaveFixture(0.000000f)

@Preview(name="Corner motion 01",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner01()=NavWaveFixture(0.336802f)

@Preview(name="Corner motion 02",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner02()=NavWaveFixture(0.998120f)

@Preview(name="Corner motion 03",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner03()=NavWaveFixture(1.687585f)

@Preview(name="Corner motion 04",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner04()=NavWaveFixture(2.287631f)

@Preview(name="Corner motion 05",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner05()=NavWaveFixture(2.766236f)

@Preview(name="Corner motion 06",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner06()=NavWaveFixture(3.128788f)

@Preview(name="Corner motion 07",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner07()=NavWaveFixture(3.394217f)

@Preview(name="Corner motion 08",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner08()=NavWaveFixture(3.583884f)

@Preview(name="Corner motion 09",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner09()=NavWaveFixture(3.716978f)

@Preview(name="Corner motion 10",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner10()=NavWaveFixture(3.809070f)

@Preview(name="Corner motion 11",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner11()=NavWaveFixture(3.872078f)

@Preview(name="Corner motion 12",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner12()=NavWaveFixture(3.914794f)

@Preview(name="Corner motion 13",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner13()=NavWaveFixture(3.943532f)

@Preview(name="Corner motion 14",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner14()=NavWaveFixture(3.962742f)

@Preview(name="Corner motion 15",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner15()=NavWaveFixture(3.975512f)

@Preview(name="Corner motion 16",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner16()=NavWaveFixture(3.983960f)

@Preview(name="Corner motion 17",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner17()=NavWaveFixture(3.989526f)

@Preview(name="Corner motion 18",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner18()=NavWaveFixture(3.993179f)

@Preview(name="Corner motion 19",widthDp=390,heightDp=80,showBackground=true)
@Composable private fun NavCorner19()=NavWaveFixture(4.000000f)

@Preview(name="Gesture nav inset 24dp",widthDp=320,heightDp=740,fontScale=1.3f,showBackground=true)
@Composable private fun HomeDockGestureInset()=GlassFixture(Palette.holiday,heroBottom=true,bottomInsetDp=24,scrollToEnd=true,previewPhase=8.0)
@Preview(name="Three button nav inset 48dp",widthDp=320,heightDp=740,fontScale=1.3f,showBackground=true)
@Composable private fun HomeDockThreeButtonInset()=GlassFixture(Palette.holiday,heroBottom=true,bottomInsetDp=48,scrollToEnd=true,previewPhase=8.0)

/** The EXACT source consumed by production selectable is seeded with actual
 * PressInteraction events for host-based render verification (not a fake block).
 * Real pointer dispatch is not supported by the host-only preview renderer. */
private class RenderPressSource(held:Boolean,cancelled:Boolean=false):MutableInteractionSource {
    private val flow=MutableSharedFlow<Interaction>(replay=2,extraBufferCapacity=2)
    override val interactions:Flow<Interaction> = flow
    init {
        val down=PressInteraction.Press(Offset(20f,20f));flow.tryEmit(down)
        if(!held)flow.tryEmit(if(cancelled)PressInteraction.Cancel(down) else PressInteraction.Release(down))
    }
    override suspend fun emit(interaction:Interaction) { flow.emit(interaction) }
    override fun tryEmit(interaction:Interaction):Boolean=flow.tryEmit(interaction)
}
@Composable private fun PressNavFixture(phase:Float,held:Boolean=false,selected:AppTab=AppTab.SETTINGS,pressTab:AppTab=AppTab.SETTINGS,cancelled:Boolean=false) {
    LifeVpnPaletteTheme(Palette.holiday) {
        Surface(color=Palette.holiday.background,modifier=Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                AppBackground(false,Modifier.fillMaxSize())
                val interactions=remember(held,pressTab,cancelled){mapOf(pressTab to RenderPressSource(held,cancelled))}
                BottomNavSurface(selected,{},phase,Modifier.align(androidx.compose.ui.Alignment.Center).padding(horizontal=20.dp),testInteractions=interactions)
            }
        }
    }
}
@Preview(name="Touch before down",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Before()=PressNavFixture(0f,false,AppTab.HOME)
@Preview(name="Touch held down on Settings",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Down()=PressNavFixture(0f,true,AppTab.HOME)
@Preview(name="Touch released",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Up()=PressNavFixture(0f,false,AppTab.SETTINGS)

@Preview(name="Motion 332 00",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion00()=PressNavFixture(0.000000f)

@Preview(name="Motion 332 01",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion01()=PressNavFixture(0.278333f)

@Preview(name="Motion 332 02",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion02()=PressNavFixture(0.849709f)

@Preview(name="Motion 332 03",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion03()=PressNavFixture(1.475643f)

@Preview(name="Motion 332 04",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion04()=PressNavFixture(2.048432f)

@Preview(name="Motion 332 05",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion05()=PressNavFixture(2.528916f)

@Preview(name="Motion 332 06",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion06()=PressNavFixture(2.911746f)

@Preview(name="Motion 332 07",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion07()=PressNavFixture(3.206553f)

@Preview(name="Motion 332 08",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion08()=PressNavFixture(3.428144f)

@Preview(name="Motion 332 09",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion09()=PressNavFixture(3.591713f)

@Preview(name="Motion 332 10",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion10()=PressNavFixture(3.710767f)

@Preview(name="Motion 332 11",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion11()=PressNavFixture(3.796454f)

@Preview(name="Motion 332 12",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion12()=PressNavFixture(3.857562f)

@Preview(name="Motion 332 13",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion13()=PressNavFixture(3.900809f)

@Preview(name="Motion 332 14",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion14()=PressNavFixture(3.931220f)

@Preview(name="Motion 332 15",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion15()=PressNavFixture(3.952486f)

@Preview(name="Motion 332 16",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion16()=PressNavFixture(3.967286f)

@Preview(name="Motion 332 17",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion17()=PressNavFixture(3.977543f)

@Preview(name="Motion 332 18",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion18()=PressNavFixture(3.984625f)

@Preview(name="Motion 332 19",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion19()=PressNavFixture(3.989500f)

@Preview(name="Motion 332 20",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion20()=PressNavFixture(3.992844f)

@Preview(name="Motion 332 21",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun Nav332Motion21()=PressNavFixture(4.000000f)

@Preview(name="End tab cancel",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun RoundEndCancel()=PressNavFixture(0f,false,AppTab.HOME,cancelled=true)
@Preview(name="Center tab before",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun RoundCenterBefore()=PressNavFixture(2f,false,AppTab.STATS,AppTab.STATS)
@Preview(name="Center tab held",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun RoundCenterDown()=PressNavFixture(2f,true,AppTab.STATS,AppTab.STATS)
@Preview(name="Center tab released",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun RoundCenterUp()=PressNavFixture(2f,false,AppTab.STATS,AppTab.STATS)
@Preview(name="Center tab cancel",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun RoundCenterCancel()=PressNavFixture(2f,false,AppTab.STATS,AppTab.STATS,true)

/** Both candidates are actual production Compose Surface instances, with
 * identical palette, spring phase, glyph and background; only radius or spacing varies. */
@Composable private fun CompareNavFixture(phase:Float,held:Boolean=false) {
    LifeVpnPaletteTheme(Palette.holiday) {
        Surface(color=Palette.holiday.background,modifier=Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal=20.dp)) {
                val left=remember(held){mapOf(AppTab.SETTINGS to RenderPressSource(held))}
                androidx.compose.material3.Text("A · Радиус 24 dp",color=Palette.holiday.textPrimary,modifier=Modifier.padding(top=2.dp,bottom=2.dp),fontSize=12.sp)
                Box(Modifier.fillMaxWidth().height(78.dp)) {
                    AppBackground(false,Modifier.fillMaxSize())
                    BottomNavSurface(if(held)AppTab.HOME else AppTab.SETTINGS,{},phase,Modifier.align(androidx.compose.ui.Alignment.Center),testInteractions=left,geometry=NavGeometry.SMALLER_CIRCLE)
                }
                val right=remember(held){mapOf(AppTab.SETTINGS to RenderPressSource(held))}
                androidx.compose.material3.Text("B · Иконки ближе",color=Palette.holiday.textPrimary,modifier=Modifier.padding(top=2.dp,bottom=2.dp),fontSize=12.sp)
                Box(Modifier.fillMaxWidth().height(78.dp)) {
                    AppBackground(false,Modifier.fillMaxSize())
                    BottomNavSurface(if(held)AppTab.HOME else AppTab.SETTINGS,{},phase,Modifier.align(androidx.compose.ui.Alignment.Center),testInteractions=right,geometry=NavGeometry.CLOSER_ICONS)
                }
            }
        }
    }
}
@Preview(name="Compare held",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareHeld()=CompareNavFixture(0f,true)
@Preview(name="Compare home",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareHome()=CompareNavFixture(0f)
@Preview(name="Compare center",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareCenter()=CompareNavFixture(2f)
@Preview(name="Compare end",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareEnd()=CompareNavFixture(4f)
@Preview(name="Compare narrow",widthDp=320,heightDp=230,fontScale=1.3f,showBackground=true)
@Composable private fun CompareNarrow()=CompareNavFixture(0f)

@Preview(name="Compare motion 00",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion00()=CompareNavFixture(0.000000f)

@Preview(name="Compare motion 01",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion01()=CompareNavFixture(0.278333f)

@Preview(name="Compare motion 02",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion02()=CompareNavFixture(0.849709f)

@Preview(name="Compare motion 03",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion03()=CompareNavFixture(1.475643f)

@Preview(name="Compare motion 04",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion04()=CompareNavFixture(2.048432f)

@Preview(name="Compare motion 05",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion05()=CompareNavFixture(2.528916f)

@Preview(name="Compare motion 06",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion06()=CompareNavFixture(2.911746f)

@Preview(name="Compare motion 07",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion07()=CompareNavFixture(3.206553f)

@Preview(name="Compare motion 08",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion08()=CompareNavFixture(3.428144f)

@Preview(name="Compare motion 09",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion09()=CompareNavFixture(3.591713f)

@Preview(name="Compare motion 10",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion10()=CompareNavFixture(3.710767f)

@Preview(name="Compare motion 11",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion11()=CompareNavFixture(3.796454f)

@Preview(name="Compare motion 12",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion12()=CompareNavFixture(3.857562f)

@Preview(name="Compare motion 13",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion13()=CompareNavFixture(3.900809f)

@Preview(name="Compare motion 14",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion14()=CompareNavFixture(3.931220f)

@Preview(name="Compare motion 15",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion15()=CompareNavFixture(3.952486f)

@Preview(name="Compare motion 16",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion16()=CompareNavFixture(3.967286f)

@Preview(name="Compare motion 17",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion17()=CompareNavFixture(3.977543f)

@Preview(name="Compare motion 18",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion18()=CompareNavFixture(3.984625f)

@Preview(name="Compare motion 19",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion19()=CompareNavFixture(3.989500f)

@Preview(name="Compare motion 20",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion20()=CompareNavFixture(3.992844f)

@Preview(name="Compare motion 21",widthDp=390,heightDp=216,showBackground=true)
@Composable private fun CompareMotion21()=CompareNavFixture(4.000000f)

@Composable private fun CombinedNavFixture(phase:Float,held:Boolean=false) {
    LifeVpnPaletteTheme(Palette.holiday) {
        Surface(color=Palette.holiday.background,modifier=Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                AppBackground(false,Modifier.fillMaxSize())
                val interactions=remember(held){mapOf(AppTab.SETTINGS to RenderPressSource(held))}
                BottomNavSurface(if(held)AppTab.HOME else AppTab.SETTINGS,{},phase,Modifier.align(androidx.compose.ui.Alignment.Center).padding(horizontal=20.dp),testInteractions=interactions,geometry=NavGeometry.INVARIANT)
            }
        }
    }
}
@Preview(name="Combined held",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedHeld()=CombinedNavFixture(0f,true)
@Preview(name="Combined center",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedCenter()=CombinedNavFixture(2f)

@Preview(name="Combined motion 00",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion00()=CombinedNavFixture(0.000000f)

@Preview(name="Combined motion 01",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion01()=CombinedNavFixture(0.278333f)

@Preview(name="Combined motion 02",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion02()=CombinedNavFixture(0.849709f)

@Preview(name="Combined motion 03",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion03()=CombinedNavFixture(1.475643f)

@Preview(name="Combined motion 04",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion04()=CombinedNavFixture(2.048432f)

@Preview(name="Combined motion 05",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion05()=CombinedNavFixture(2.528916f)

@Preview(name="Combined motion 06",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion06()=CombinedNavFixture(2.911746f)

@Preview(name="Combined motion 07",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion07()=CombinedNavFixture(3.206553f)

@Preview(name="Combined motion 08",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion08()=CombinedNavFixture(3.428144f)

@Preview(name="Combined motion 09",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion09()=CombinedNavFixture(3.591713f)

@Preview(name="Combined motion 10",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion10()=CombinedNavFixture(3.710767f)

@Preview(name="Combined motion 11",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion11()=CombinedNavFixture(3.796454f)

@Preview(name="Combined motion 12",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion12()=CombinedNavFixture(3.857562f)

@Preview(name="Combined motion 13",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion13()=CombinedNavFixture(3.900809f)

@Preview(name="Combined motion 14",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion14()=CombinedNavFixture(3.931220f)

@Preview(name="Combined motion 15",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion15()=CombinedNavFixture(3.952486f)

@Preview(name="Combined motion 16",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion16()=CombinedNavFixture(3.967286f)

@Preview(name="Combined motion 17",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion17()=CombinedNavFixture(3.977543f)

@Preview(name="Combined motion 18",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion18()=CombinedNavFixture(3.984625f)

@Preview(name="Combined motion 19",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion19()=CombinedNavFixture(3.989500f)

@Preview(name="Combined motion 20",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion20()=CombinedNavFixture(3.992844f)

@Preview(name="Combined motion 21",widthDp=390,heightDp=90,showBackground=true)
@Composable private fun CombinedMotion21()=CombinedNavFixture(4.000000f)

@Preview(name="Invariant narrow left",widthDp=320,heightDp=90,showBackground=true)
@Composable private fun InvariantNarrowLeft()=CombinedNavFixture(0f)
@Preview(name="Invariant narrow center",widthDp=320,heightDp=90,showBackground=true)
@Composable private fun InvariantNarrowCenter()=CombinedNavFixture(2f)
@Preview(name="Invariant narrow right",widthDp=320,heightDp=90,showBackground=true)
@Composable private fun InvariantNarrowRight()=CombinedNavFixture(4f)

@Preview(name="Full Home invariant",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantHome()=GlassFixture(Palette.holiday,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)
@Preview(name="Full Home invariant held",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantHeld()=GlassFixture(Palette.holiday,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT,navHeld=true)
@Preview(name="Full narrow nav invariant",widthDp=320,heightDp=740,fontScale=1.3f,showBackground=true)
@Composable private fun FullInvariantNarrow()=GlassFixture(Palette.holiday,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT,bottomInsetDp=48,scrollToEnd=true)

@Preview(name="Full invariant motion 00",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion00()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=0.000000f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 01",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion01()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=0.278333f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 02",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion02()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=0.849709f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 03",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion03()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=1.475643f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 04",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion04()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=2.048432f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 05",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion05()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=2.528916f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 06",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion06()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=2.911746f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 07",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion07()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.206553f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 08",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion08()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.428144f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 09",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion09()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.591713f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 10",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion10()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.710767f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 11",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion11()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.796454f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 12",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion12()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.857562f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 13",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion13()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.900809f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 14",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion14()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.931220f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 15",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion15()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.952486f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 16",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion16()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.967286f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 17",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion17()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.977543f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 18",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion18()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.984625f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 19",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion19()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.989500f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 20",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion20()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=3.992844f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

@Preview(name="Full invariant motion 21",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun FullInvariantMotion21()=GlassFixture(Palette.holiday,settings=true,tab=AppTab.SETTINGS,navPosition=4.000000f,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)

/** Production theme row with deterministic real PressInteraction events. */
@Composable private fun ThemePressFixture(palette:Palette,press:String="",held:Boolean=false,cancel:Boolean=false) {
    LifeVpnPaletteTheme(palette) {
        Surface(color=palette.background,modifier=Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().padding(12.dp)) {
                val events=remember(press,held,cancel) { if(press.isEmpty()) emptyMap() else mapOf(press to RenderPressSource(held,cancel)) }
                ThemePickerCard(palette.id,{},testInteractions=events)
            }
        }
    }
}
@Preview(name="Theme rest",widthDp=390,heightDp=150,showBackground=true)
@Composable private fun PressThemeRest()=ThemePressFixture(Palette.holiday)
@Preview(name="Theme selected held",widthDp=390,heightDp=150,showBackground=true)
@Composable private fun PressThemeSelected()=ThemePressFixture(Palette.holiday,"holiday",true)
@Preview(name="Theme unselected held",widthDp=390,heightDp=150,showBackground=true)
@Composable private fun PressThemeUnselected()=ThemePressFixture(Palette.holiday,"life",true)
@Preview(name="Theme released",widthDp=390,heightDp=150,showBackground=true)
@Composable private fun PressThemeRelease()=ThemePressFixture(Palette.holiday,"life")
@Preview(name="Theme cancelled",widthDp=390,heightDp=150,showBackground=true)
@Composable private fun PressThemeCancel()=ThemePressFixture(Palette.holiday,"life",false,true)
@Preview(name="Theme peach narrow held",widthDp=320,heightDp=150,fontScale=1.3f,showBackground=true)
@Composable private fun PressThemePeachNarrow()=ThemePressFixture(Palette.peach,"life",true)

@Preview(name="QA Peach home",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun PolishPeachHome()=GlassFixture(Palette.peach,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)
@Preview(name="QA Rose home",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun PolishRoseHome()=GlassFixture(Palette.rose,heroBottom=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)
@Preview(name="QA Life settings",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun PolishLifeSettings()=GlassFixture(Palette.life,settings=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)
@Preview(name="QA Holiday settings",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun PolishHolidaySettings()=GlassFixture(Palette.holiday,settings=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)
@Preview(name="QA Night settings",widthDp=390,heightDp=860,showBackground=true)
@Composable private fun PolishNightSettings()=GlassFixture(Palette.amoled,settings=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT)
@Preview(name="QA Peach narrow",widthDp=320,heightDp=740,fontScale=1.3f,showBackground=true)
@Composable private fun PolishPeachNarrow()=GlassFixture(Palette.peach,settings=true,previewPhase=8.0,navGeometry=NavGeometry.INVARIANT,bottomInsetDp=48)
