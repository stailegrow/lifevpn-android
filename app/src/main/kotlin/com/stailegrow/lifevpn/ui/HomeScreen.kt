package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.core.ConnectionManager
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.core.ServerStore
import com.stailegrow.lifevpn.core.SettingsStore
import com.stailegrow.lifevpn.model.ProxyConfig
import com.stailegrow.lifevpn.model.Subscription
import com.stailegrow.lifevpn.ui.components.LocalScreenPresentation
import com.stailegrow.lifevpn.ui.components.ConnectionOverviewCard
import com.stailegrow.lifevpn.ui.components.CompactConnectAction
import com.stailegrow.lifevpn.ui.components.ConnectSlab
import com.stailegrow.lifevpn.ui.components.HudCard
import com.stailegrow.lifevpn.ui.components.HolidayClock
import com.stailegrow.lifevpn.ui.components.HolidayTreeFreeSpace
import com.stailegrow.lifevpn.ui.components.holidayTopOffset
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.components.NoticeBanner
import com.stailegrow.lifevpn.ui.components.NoticeTone
import com.stailegrow.lifevpn.ui.components.ServersCard
import com.stailegrow.lifevpn.ui.components.SpeedCard
import com.stailegrow.lifevpn.ui.components.TrafficCard
import com.stailegrow.lifevpn.ui.components.SubscriptionCard
import com.stailegrow.lifevpn.ui.components.UpdateBanner
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import kotlinx.coroutines.launch

/**
 * Вкладка "Главная" — Android-аналог HomeTab.swift: ConnectSlab (герой
 * экрана), затем те же карточки подписки/серверов, что и на вкладке
 * "Сервера", и в конце — спидтест (пока только интерфейс, см. SpeedCard).
 */
@Composable
fun HomeScreen(onToggle: (ProxyConfig) -> Unit, modifier: Modifier = Modifier, holidayClock: State<HolidayClock>? = null) {
    LaunchedEffect(Unit) {
        ServerStore.prepareOnLaunch(measureLatency = SettingsStore.pingOnLaunch.value)
    }

    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()

    val state by ConnectionManager.state.collectAsState()
    val activeServer by ConnectionManager.activeServer.collectAsState()
    val externalIP by ConnectionManager.externalIP.collectAsState()
    val connectedSince by ConnectionManager.connectedSince.collectAsState()
    val routingNotice by ConnectionManager.routingNotice.collectAsState()
    val selectedID by ServerStore.selectedID.collectAsState()
    val servers by ServerStore.servers.collectAsState()
    val subscriptions by ServerStore.subscriptions.collectAsState()
    val pings by ServerStore.pings.collectAsState()
    val refreshingIDs by ServerStore.refreshingIDs.collectAsState()
    val isPinging by ServerStore.isPinging.collectAsState()

    val isActiveState = state is ConnectionState.Connected || state is ConnectionState.Connecting
    val slabServer = if (isActiveState) activeServer else servers.firstOrNull { it.id == selectedID }
    val manual = remember(servers) { servers.filter { it.subscriptionID == null } }

    val heroAtBottom by SettingsStore.heroAtBottom.collectAsState()
    val protocol=slabServer?.let{server->listOf(server.kind.rawValue.uppercase(),server.security.rawValue.takeUnless{it=="none"}?.uppercase()).filterNotNull().joinToString(" · ")}
    val ping=slabServer?.id?.let{pings[it]};val measured=slabServer?.id?.let(pings::containsKey)?:false
    @Composable fun subCard(subscription:Subscription,nodes:List<ProxyConfig>) {
        SubscriptionCard(subscription,nodes.size,refreshingIDs.contains(subscription.id),
            {scope.launch{ServerStore.refresh(subscription)}},{scope.launch{ServerStore.removeSubscription(subscription.id)}},
            {ServerStore.renameSubscription(subscription.id,it)},emphasizedModule=true)
    }
    @Composable fun nodeCard(nodes:List<ProxyConfig>,manualNodes:Boolean=false) {
        if(nodes.isEmpty())return
        ServersCard(if(manualNodes)L.t("Свои серверы","Added manually")else L.t("Узлы","Nodes"),nodes,
            selectedID,activeServer?.id,isActiveState,pings.keys,pings,{ServerStore.select(it)},
            if(manualNodes)({id:String->scope.launch{ServerStore.remove(setOf(id))};Unit})else null,
            {scope.launch{ServerStore.pingAll()}},isPinging,emphasizedModule=true)
    }
    fun LazyListScope.notice() { routingNotice?.let { item(key="notice"){NoticeBanner(it,NoticeTone.ERROR)} } }
    fun LazyListScope.tail() {
        if(manual.isNotEmpty())item(key="manual"){nodeCard(manual,true)}
        if(servers.isEmpty()&&subscriptions.isEmpty())item(key="empty") {
            HudCard { Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(L.t("СПИСОК ПУСТ","THE LIST IS EMPTY"),style=HudType.label(11.sp),color=palette.textSecondary)
                Text(L.t("Нажми \"+\" в шапке и вставь ссылку узла (vless://) или подписки","Tap \"+\" in the header and paste a node link (vless://) or a subscription"),style=HudType.body(13.sp),color=palette.textSecondary,modifier=Modifier.padding(top=6.dp))
            } }
        }
    }
    HomeModuleLayout(heroAtBottom,modifier,holidayClock,
        beforeHero={item(key="update"){UpdateBanner()}},
        hero={ConnectSlab(state,slabServer?.displayName,externalIP,connectedSince,{slabServer?.let(onToggle)},protocol=protocol,pingMs=ping,pingMeasured=measured,docked=heroAtBottom)},
        statusHero={ConnectionOverviewCard(state,slabServer?.displayName,externalIP,connectedSince,protocol,ping,measured)},
        compactToggle={CompactConnectAction(state,slabServer?.displayName,{slabServer?.let(onToggle)})},
        overviewContent={ items(subscriptions,key={"sub-"+it.id}){subscription->subCard(subscription,servers.filter{it.subscriptionID==subscription.id})} },
        detailContent={ notice();items(subscriptions,key={"nodes-"+it.id}){subscription->nodeCard(servers.filter{it.subscriptionID==subscription.id})};tail() },
        landscapeIntro=subscriptions.firstOrNull()?.let { sub -> @Composable { subCard(sub,servers.filter{it.subscriptionID==sub.id}) } },
        landscapeContent={ notice();subscriptions.firstOrNull()?.let{sub->item(key="land-first-nodes"){nodeCard(servers.filter{it.subscriptionID==sub.id})}};items(subscriptions.drop(1),key={it.id}){sub->
            val nodes=servers.filter{it.subscriptionID==sub.id};Column(verticalArrangement=Arrangement.spacedBy(12.dp)){subCard(sub,nodes);nodeCard(nodes)}
        };tail() },
    ) {
        notice()
        items(subscriptions,key={it.id}) { subscription ->
            val nodes=remember(servers,subscription.id){servers.filter{it.subscriptionID==subscription.id}}
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)){subCard(subscription,nodes);nodeCard(nodes)}
        }
        tail()
    }
}

/** A docked hero never competes for the lazy list's scroll position. Its own
 * maximum is proportional to available safe content height: on unusually short
 * screens or large type the hero itself can scroll, leaving the server list usable.
 * Tree fitting is confined to the remaining list viewport and cannot cover it. */
internal fun maxDockedHeroHeight(availableHeight: Float): Float = (availableHeight * .58f).coerceAtLeast(0f)

@Composable
internal fun HomeModuleLayout(
    heroAtBottom:Boolean,modifier:Modifier=Modifier,holidayClock:State<HolidayClock>?=null,
    beforeHero:LazyListScope.()->Unit={},listState:LazyListState=rememberLazyListState(),
    hero:@Composable ()->Unit,
    statusHero:(@Composable ()->Unit)?=null,compactToggle:(@Composable ()->Unit)?=null,
    overviewContent:LazyListScope.()->Unit={},detailContent:(LazyListScope.()->Unit)?=null,
    landscapeIntro:(@Composable ()->Unit)?=null,landscapeContent:(LazyListScope.()->Unit)?=null,
    trafficModule:@Composable (Modifier)->Unit={TrafficCard(it)},speedModule:@Composable (Modifier)->Unit={SpeedCard(it)},
    content:LazyListScope.()->Unit,
) {
    val pres=LocalScreenPresentation.current
    val overviewState=rememberLazyListState()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val dockMaximum=maxDockedHeroHeight(maxHeight.value).dp
        val roomyPortrait=pres.kind==PresentationKind.PORTRAIT&&maxHeight>=760.dp&&maxWidth>=520.dp
        val roomyLandscape=pres.kind==PresentationKind.LANDSCAPE&&maxHeight>=470.dp&&maxWidth>=680.dp
        val roomyBook=pres.kind==PresentationKind.BOOK&&maxHeight>=600.dp&&pres.secondExtent>=300f
        @Composable fun metricsRow() {
            // Reuse real existing Stats modules, not decorative filler. Speed
            // remains explicitly manual; traffic observes existing counters.
            if(maxWidth>=560.dp&&LocalDensity.current.fontScale<1.3f)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                trafficModule(Modifier.weight(1f));speedModule(Modifier.weight(1f))
            } else Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                trafficModule(Modifier.fillMaxWidth());speedModule(Modifier.fillMaxWidth())
            }
        }
        if(pres.kind==PresentationKind.BOOK && pres.firstExtent>0 && detailContent!=null) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(pres.firstExtent.dp).fillMaxHeight().padding(horizontal=12.dp)) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            LazyColumn(state=overviewState,modifier=Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(top=4.dp,bottom=12.dp)) {
                                beforeHero();if(!heroAtBottom)item(key="book-hero"){hero()};overviewContent()
                            }
                            HolidayTreeFreeSpace(overviewState,holidayClock,Modifier.matchParentSize(),nearContent=true)
                        }
                        if(heroAtBottom)Box(Modifier.fillMaxWidth().padding(vertical=4.dp).heightIn(max=dockMaximum).verticalScroll(rememberScrollState())){hero()}
                    }
                }
                Spacer(Modifier.width(pres.gap.dp))
                LazyColumn(state=listState,modifier=Modifier.weight(1f).fillMaxHeight().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(top=4.dp,bottom=16.dp)) {
                    detailContent()
                    if(roomyBook) {item(key="book-traffic"){trafficModule(Modifier.fillMaxWidth())};item(key="book-speed"){speedModule(Modifier.fillMaxWidth())}}
                }
            }
        } else if(pres.kind==PresentationKind.TABLETOP && pres.firstExtent>0 && detailContent!=null && statusHero!=null && compactToggle!=null) {
            Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally) {
                // Upper pane deliberately has read-only status + subscription;
                // no duplicate toggle. Lower pane contains the actual action.
                Box(Modifier.height(pres.firstExtent.dp).widthIn(max=640.dp).fillMaxWidth().padding(horizontal=12.dp)) {
                    LazyColumn(state=overviewState,modifier=Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(top=4.dp,bottom=8.dp)) {
                        beforeHero();item(key="tabletop-overview"){statusHero()};overviewContent()
                    }
                }
                Spacer(Modifier.heightIn(min=pres.gap.dp,max=pres.gap.dp))
                Column(Modifier.weight(1f).widthIn(max=640.dp).fillMaxWidth().padding(horizontal=12.dp)) {
                    Box(Modifier.fillMaxWidth().padding(top=4.dp,bottom=6.dp)){compactToggle()}
                    LazyColumn(state=listState,modifier=Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=8.dp),content=detailContent)
                }
            }
        } else if(pres.kind==PresentationKind.LANDSCAPE && maxWidth>=680.dp && !heroAtBottom && landscapeIntro!=null && landscapeContent!=null) {
            // The desktop-like top line is balanced; unlike the abandoned
            // two-column screen, the nodes span BOTH columns beneath it.
            LazyColumn(state=listState,modifier=Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=4.dp,bottom=24.dp)) {
                beforeHero()
                item(key="desktop-overview") {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top) {
                        Box(Modifier.weight(1f)){hero()};Box(Modifier.weight(1f)){landscapeIntro()}
                    }
                }
                landscapeContent()
                if(roomyLandscape)item(key="desktop-metrics"){metricsRow()}
            }
        } else {
            // Exactly the approved phone stack if PHONE. Portrait tablets use
            // the same cohesive stack, with the tree close to free card space.
            val treeAtTop=heroAtBottom&&LocalPalette.current.id=="holiday"&&!LocalOpaqueGlass.current
            val density=LocalDensity.current
            val treeLeadingSpace by remember(treeAtTop,listState,density){derivedStateOf{
                if(!treeAtTop)0.dp else with(density){val layout=listState.layoutInfo;val first=layout.visibleItemsInfo.firstOrNull();val last=layout.visibleItemsInfo.lastOrNull()
                    if(first==null||last==null||first.index!=0||last.index!=layout.totalItemsCount-1||listState.canScrollForward||listState.canScrollBackward)0.dp else{
                        val occupied=(last.offset+last.size-first.offset).toDp().value;val slack=layout.viewportSize.height.toDp().value-occupied-12f-1f
                        holidayTopOffset(slack,layout.viewportSize.width.toDp().value).dp
                    }
                }
            }}
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(state=listState,modifier=Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp),
                        contentPadding=PaddingValues(top=4.dp+treeLeadingSpace,bottom=if(heroAtBottom)8.dp else 24.dp)){
                        beforeHero();if(!heroAtBottom)item(key="slab"){hero()};content()
                        if(roomyPortrait||roomyLandscape)item(key="tablet-metrics"){metricsRow()}
                    }
                    if(pres.kind!=PresentationKind.LANDSCAPE)HolidayTreeFreeSpace(listState,holidayClock,Modifier.matchParentSize(),atTop=treeAtTop,nearContent=pres.kind==PresentationKind.PORTRAIT&&!treeAtTop)
                }
                if(heroAtBottom)Box(Modifier.fillMaxWidth().padding(top=4.dp,bottom=4.dp).heightIn(max=dockMaximum).verticalScroll(rememberScrollState())){hero()}
            }
        }
    }
}
