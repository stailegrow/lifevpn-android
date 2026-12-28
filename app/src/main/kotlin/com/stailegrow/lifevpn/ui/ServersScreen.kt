package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.content.pm.PackageManager
import com.stailegrow.lifevpn.core.ConnectionManager
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.core.ServerStore
import com.stailegrow.lifevpn.ui.components.LatencyCard
import com.stailegrow.lifevpn.ui.components.ServersCard
import com.stailegrow.lifevpn.ui.components.SubscriptionCard
import com.stailegrow.lifevpn.ui.components.PairingSendDialog
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.cutRect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Вкладка "Сервера" — Android-аналог ServersTab.swift: та же карточка
 * подписки и та же карточка со списком узлов, что и на главной (они и на
 * маке общие), плюс здесь ещё история задержки по каждому серверу
 * ("// ЗАДЕРЖКА"), которой на главном экране нет — там вместо неё спидтест.
 */
@Composable
fun ServersScreen(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val palette = LocalPalette.current
    val hasCamera = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA) }
    var showPairing by remember { mutableStateOf(false) }

    val servers by ServerStore.servers.collectAsState()
    val subscriptions by ServerStore.subscriptions.collectAsState()
    val selectedID by ServerStore.selectedID.collectAsState()
    val pings by ServerStore.pings.collectAsState()
    val pingHistory by ServerStore.pingHistory.collectAsState()
    val refreshingIDs by ServerStore.refreshingIDs.collectAsState()
    val isPinging by ServerStore.isPinging.collectAsState()
    val activeServer by ConnectionManager.activeServer.collectAsState()
    val connectionState by ConnectionManager.state.collectAsState()

    val manual = remember(servers) { servers.filter { it.subscriptionID == null } }
    val isActiveState = connectionState is ConnectionState.Connected || connectionState is ConnectionState.Connecting

    // Опрос раз в 10 секунд (light=true — по одному TCP-подключению на
    // сервер вместо 4, ради батареи), пока открыта именно эта вкладка —
    // Android-аналог
    // ServerStore.startAutoPing()/stopAutoPing() на маке (там дёргается из
    // ServersTab.onAppear/onDisappear). Тут отдельный стоп не нужен:
    // LaunchedEffect сам отменяется, когда ServersScreen уходит из
    // композиции (ушли на другую вкладку) — то же самое onDisappear, только
    // возможностями Compose. Раньше история пинга (LatencyCard, подпись
    // "опрос каждые 10 с") обновлялась только по ручному нажатию "⟳" —
    // подпись обещала автообновление, которого не было.
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            ServerStore.pingAll(light = true)
        }
    }

    if (showPairing) PairingSendDialog(subscriptions = subscriptions, onDismiss = { showPairing = false })

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
    ) {
        if (hasCamera && subscriptions.isNotEmpty()) item(key = "send-subscription-to-tv") {
            Button(
                onClick = { showPairing = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = cutRect(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.textPrimary.copy(alpha = 0.07f), contentColor = palette.textPrimary),
            ) { Text(L.t("Передать подписку на ТВ", "Send subscription to TV"), style = HudType.label(12.sp)) }
        }
        items(subscriptions, key = { it.id }) { subscription ->
            val nodes = remember(servers, subscription.id) {
                servers.filter { it.subscriptionID == subscription.id }
            }
            androidx.compose.foundation.layout.Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SubscriptionCard(
                    subscription = subscription,
                    nodeCount = nodes.size,
                    isRefreshing = refreshingIDs.contains(subscription.id),
                    onRefresh = { scope.launch { ServerStore.refresh(subscription) } },
                    onDelete = { scope.launch { ServerStore.removeSubscription(subscription.id) } },
                    onRename = { newName -> ServerStore.renameSubscription(subscription.id, newName) },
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
                        onPingAll = null,
                        isPinging = isPinging,
                    )
                }
            }
        }

        if (manual.isNotEmpty()) {
            item(key = "manual") {
                androidx.compose.foundation.layout.Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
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
                    )
                }
            }
        }
    }
}
