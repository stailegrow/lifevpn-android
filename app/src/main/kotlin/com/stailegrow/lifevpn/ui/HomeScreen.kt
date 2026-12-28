package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
    HomeModuleLayout(heroAtBottom, modifier, holidayClock,
        beforeHero = { item(key = "update") { UpdateBanner() } },
        hero = {
            ConnectSlab(
                state = state,
                serverName = slabServer?.displayName,
                externalIP = externalIP,
                connectedSinceMillis = connectedSince,
                protocol = slabServer?.let { server -> listOf(server.kind.rawValue.uppercase(), server.security.rawValue.takeUnless { it == "none" }?.uppercase()).filterNotNull().joinToString(" · ") },
                pingMs = slabServer?.id?.let { pings[it] },
                pingMeasured = slabServer?.id?.let(pings::containsKey) ?: false,
                docked = heroAtBottom,
                onToggle = { slabServer?.let(onToggle) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        routingNotice?.let { notice ->
            item(key = "notice") {
                NoticeBanner(text = notice, tone = NoticeTone.ERROR)
            }
        }

        items(subscriptions, key = { it.id }) { subscription ->
            val nodes = remember(servers, subscription.id) {
                servers.filter { it.subscriptionID == subscription.id }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SubscriptionCard(
                    subscription = subscription,
                    nodeCount = nodes.size,
                    isRefreshing = refreshingIDs.contains(subscription.id),
                    onRefresh = { scope.launch { ServerStore.refresh(subscription) } },
                    onDelete = { scope.launch { ServerStore.removeSubscription(subscription.id) } },
                    onRename = { newName -> ServerStore.renameSubscription(subscription.id, newName) },
                    emphasizedModule = true,
                )
                if (nodes.isNotEmpty()) {
                    ServersCard(
                        title = L.t("Узлы", "Nodes"),
                        servers = nodes,
                        selectedID = selectedID,
                        activeID = activeServer?.id,
                        isActiveState = isActiveState,
                        measuredIDs = pings.keys,
                        pings = pings,
                        onSelect = { id -> ServerStore.select(id) },
                        onDelete = null,
                        onPingAll = { scope.launch { ServerStore.pingAll() } },
                        isPinging = isPinging,
                        emphasizedModule = true,
                    )
                }
            }
        }

        if (manual.isNotEmpty()) {
            item(key = "manual") {
                ServersCard(
                    title = L.t("Свои серверы", "Added manually"),
                    servers = manual,
                    selectedID = selectedID,
                    activeID = activeServer?.id,
                    isActiveState = isActiveState,
                    measuredIDs = pings.keys,
                    pings = pings,
                    onSelect = { id -> ServerStore.select(id) },
                    onDelete = { id -> scope.launch { ServerStore.remove(setOf(id)) } },
                    onPingAll = { scope.launch { ServerStore.pingAll() } },
                    isPinging = isPinging,
                    emphasizedModule = true,
                )
            }
        }

        if (servers.isEmpty() && subscriptions.isEmpty()) {
            item(key = "empty") {
                HudCard {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = L.t("СПИСОК ПУСТ", "THE LIST IS EMPTY"),
                            style = HudType.label(11.sp),
                            color = palette.textSecondary,
                        )
                        Text(
                            text = L.t(
                                "Нажми \"+\" в шапке и вставь ссылку узла (vless://) или подписки",
                                "Tap \"+\" in the header and paste a node link (vless://) or a subscription",
                            ),
                            style = HudType.body(13.sp),
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/** A docked hero never competes for the lazy list's scroll position. Its own
 * maximum is proportional to available safe content height: on unusually short
 * screens or large type the hero itself can scroll, leaving the server list usable.
 * Tree fitting is confined to the remaining list viewport and cannot cover it. */
internal fun maxDockedHeroHeight(availableHeight: Float): Float = (availableHeight * .58f).coerceAtLeast(0f)

@Composable
internal fun HomeModuleLayout(
    heroAtBottom: Boolean,
    modifier: Modifier = Modifier,
    holidayClock: State<HolidayClock>? = null,
    beforeHero: LazyListScope.() -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    hero: @Composable () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val dockMaximum = maxDockedHeroHeight(maxHeight.value).dp
        if (useSplitHome(maxWidth.value,maxHeight.value,LocalDensity.current.fontScale)) {
            // Responsive dashboard: measured lanes, not a single enormous
            // stretched card. Hero and node list can scroll independently.
            val (leading, _) = homePaneWidths(maxWidth.value)
            val overviewState = rememberLazyListState()
            Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                Column(Modifier.width(leading.dp).fillMaxHeight()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(state=overviewState,modifier=Modifier.fillMaxSize(),
                            verticalArrangement=Arrangement.spacedBy(12.dp),
                            contentPadding=PaddingValues(top=4.dp,bottom=12.dp)) {
                            beforeHero()
                            if(!heroAtBottom)item(key="overview-slab"){ hero() }
                            // Ensure the decorative free-space calculation also
                            // works with no update/notice in the overview lane.
                            item(key="overview-free"){ Spacer(Modifier.heightIn(min=1.dp)) }
                        }
                        HolidayTreeFreeSpace(overviewState,holidayClock,Modifier.matchParentSize())
                    }
                    if(heroAtBottom)Box(Modifier.fillMaxWidth().padding(top=4.dp,bottom=4.dp)
                        .heightIn(max=dockMaximum).verticalScroll(rememberScrollState())) { hero() }
                }
                LazyColumn(state=listState,modifier=Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement=Arrangement.spacedBy(12.dp),
                    contentPadding=PaddingValues(top=4.dp,bottom=24.dp),content=content)
            }
        } else {
            val treeAtTop = heroAtBottom && LocalPalette.current.id == "holiday" && !LocalOpaqueGlass.current
            val density=LocalDensity.current
            val treeLeadingSpace by remember(treeAtTop,listState,density) { derivedStateOf {
                if(!treeAtTop) 0.dp else with(density) {
                    val layout=listState.layoutInfo
                    val first=layout.visibleItemsInfo.firstOrNull();val last=layout.visibleItemsInfo.lastOrNull()
                    if(first==null || last==null || first.index!=0 || last.index!=layout.totalItemsCount-1 || listState.canScrollForward || listState.canScrollBackward) 0.dp
                    else {
                        val occupied=(last.offset+last.size-first.offset).toDp().value
                        val slack=layout.viewportSize.height.toDp().value-occupied-12f-1f
                        holidayTopOffset(slack,layout.viewportSize.width.toDp().value).dp
                    }
                }
            } }
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 4.dp + treeLeadingSpace, bottom = if (heroAtBottom) 8.dp else 24.dp),
                    ) {
                        beforeHero()
                        if (!heroAtBottom) item(key = "slab") { hero() }
                        content()
                    }
                    HolidayTreeFreeSpace(listState, holidayClock, Modifier.matchParentSize(),atTop=treeAtTop)
                }
                if (heroAtBottom) {
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp)
                        .heightIn(max = dockMaximum).verticalScroll(rememberScrollState())) { hero() }
                }
            }
        }
    }
}
