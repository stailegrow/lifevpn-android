package com.stailegrow.lifevpn

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.stailegrow.lifevpn.ui.FoldAxis
import com.stailegrow.lifevpn.ui.FoldGap
import com.stailegrow.lifevpn.ui.components.AdaptiveAppFrame
import com.stailegrow.lifevpn.ui.components.LocalAdaptiveFold
import androidx.compose.ui.Modifier
import com.stailegrow.lifevpn.core.ConnectionManager
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.core.GeoAssets
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.core.RoutingStore
import com.stailegrow.lifevpn.core.ServerStore
import com.stailegrow.lifevpn.core.SettingsStore
import com.stailegrow.lifevpn.core.ThemeStore
import com.stailegrow.lifevpn.model.ProxyConfig
import com.stailegrow.lifevpn.ui.HomeScreen
import com.stailegrow.lifevpn.ui.ServersScreen
import com.stailegrow.lifevpn.ui.StatsScreen
import com.stailegrow.lifevpn.ui.LogsScreen
import com.stailegrow.lifevpn.ui.SettingsScreen
import com.stailegrow.lifevpn.ui.components.AddServerDialog
import com.stailegrow.lifevpn.ui.components.AppBackground
import com.stailegrow.lifevpn.ui.components.HolidayClock
import com.stailegrow.lifevpn.ui.components.AppTab
import com.stailegrow.lifevpn.ui.components.AppTopBar
import com.stailegrow.lifevpn.ui.components.LaunchSplash
import com.stailegrow.lifevpn.ui.theme.LifeVpnTheme

// Интерфейс переведён на три вкладки (Главная/Сервера/Настройки) + общая
// шапка (AppTopBar) — то, что раньше было одним экраном с вордмарком,
// пикерами темы/роутинга и списком серверов вперемешку, теперь разложено
// ровно так, как на присланном пользователем макете мака: роутинг и темы
// переехали в "Настройки" (SettingsScreen.kt), быстрое добавление — из
// текстового поля на экране в диалог по кнопке "+" (AddServerDialog),
// список серверов общий для "Главной" и "Сервера" (ui/components/Cards.kt
// и ServerRow.kt), а "Сервера" дополнительно показывает историю пинга
// (LatencyCard). AppRoot ниже — единственное место, которое знает про все
// три экрана сразу; сами экраны друг про друга не знают.
class MainActivity : ComponentActivity() {

    companion object {
        // Точка входа для VpnQuickTile.kt (плитка "Быстрых настроек"):
        // сама плитка не может показать системный диалог согласия на VPN
        // (это доступно только Activity) - если разрешение ещё не выдано,
        // плитка открывает это Activity с этим action'ом и ID сервера, а
        // дальше просто отрабатывает тот же requestToggle(), что и обычный
        // тап по большой кнопке подключения.
        const val ACTION_TILE_CONNECT = "com.stailegrow.lifevpn.ACTION_TILE_CONNECT"
        const val EXTRA_TILE_SERVER_ID = "tile_server_id"
    }

    // Системный диалог "разрешить VPN" можно показать только через Activity,
    // поэтому сам этот запрос живёт здесь, а не в ConnectionManager. Успешный
    // ответ просто повторяет вызов ConnectionManager.connect() — второй раз
    // needsPermission() уже вернёт false.
    private var pendingServer: ProxyConfig? = null
    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val server = pendingServer
        pendingServer = null
        if (server != null) {
            if (result.resultCode == RESULT_OK) {
                ConnectionManager.connect(this, server)
            } else {
                // Пользователь отклонил системный диалог "разрешить VPN" —
                // раньше это молча ничего не делало и кнопка просто гасла,
                // как будто тапа не было; теперь показываем то же состояние
                // Failed, что и explicit-проверка в ConnectionManager.connect().
                ConnectionManager.reportFailed(L.t("Нет разрешения на VPN.", "No VPN permission."))
            }
        }
    }

    // Единственная точка входа для тапа по ConnectSlab: если уже подключены
    // (или подключаемся) именно к этому серверу — отключаем, иначе просим
    // разрешение (если ещё не выдано) и подключаемся.
    private fun requestToggle(server: ProxyConfig) {
        val alreadyThisServer = ConnectionManager.activeServer.value?.id == server.id &&
            (ConnectionManager.state.value.isConnected || ConnectionManager.state.value.isBusy)
        if (alreadyThisServer) {
            ConnectionManager.disconnect(this)
            return
        }
        val prepareIntent: Intent? = VpnService.prepare(this)
        if (prepareIntent != null) {
            pendingServer = server
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            ConnectionManager.connect(this, server)
        }
    }

    override fun onResume() {
        super.onResume()
        // Проверка версии при каждом открытии — до подключения.
        com.stailegrow.lifevpn.core.UpdateChecker.checkOnOpen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ServerStore.init(applicationContext)
        ServerStore.startAutoRefresh()
        ThemeStore.init(applicationContext)
        RoutingStore.init(applicationContext)
        GeoAssets.init(applicationContext)
        SettingsStore.init(applicationContext)
        // An Activity recreated during folding/rotation must not replay a
        // previous tile tap. Restore only the pending explicit consent target.
        pendingServer = savedInstanceState?.getString("pending_vpn_server")?.let { id ->
            ServerStore.servers.value.firstOrNull { it.id == id }
        }
        if (savedInstanceState == null) handleTileIntent(intent)

        // На 120-герцовых экранах (например, Samsung S25) окно по умолчанию
        // не всегда просит максимальную частоту обновления у системы. Раньше
        // здесь стояло preferredRefreshRate = Float.MAX_VALUE — но это поле
        // WindowManager.LayoutParams устарело ещё в API 23 (см. официальный
        // reference на developer.android.com), заменено на
        // preferredDisplayModeId, и система вполне могла молча его
        // игнорировать — отсюда и потолок в 60 Гц, который пользователь
        // увидел на оверлее частоты кадров, а не проблема в анимациях самого
        // приложения. minSdk = 24 (выше API 23), так что
        // preferredDisplayModeId используем без проверки версии; а вот сам
        // Display получаем по-разному: свойство display доступно с API 30,
        // для более старых версий — устаревший, но рабочий
        // windowManager.defaultDisplay.
        val activityDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
        val highestRefreshMode = activityDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
        if (highestRefreshMode != null) {
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = highestRefreshMode.modeId
            }
        }

        enableEdgeToEdge()
        val windowFeatures = WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this)
        setContent {
            val windowInfo by windowFeatures.collectAsState(initial = WindowLayoutInfo(emptyList()))
            val fold = windowInfo.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull {
                it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL
            }
            LifeVpnTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    // Экран запуска показывается один раз за жизнь Activity —
                    // не на каждую рекомпозицию и не после смены темы/языка,
                    // поэтому remember без ключей.
                    var showSplash by rememberSaveable { mutableStateOf(true) }
                    if (showSplash) {
                        LaunchSplash(onFinished = { showSplash = false })
                    } else {
                        AppRoot(onToggle = ::requestToggle, foldFeature = fold)
                    }
                }
            }
        }
    }

    // Плитка вызывает getApplicationContext().startActivity(...) с
    // FLAG_ACTIVITY_NEW_TASK - если Activity уже жива в фоне, система
    // переиспользует её и зовёт onNewIntent(), а не onCreate() заново.
    override fun onSaveInstanceState(outState: Bundle) {
        pendingServer?.id?.let { outState.putString("pending_vpn_server", it) }
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTileIntent(intent)
    }

    /** Разбор ACTION_TILE_CONNECT из VpnQuickTile.kt (см. companion object
     *  выше) - молча ничего не делает на любом другом интенте (обычный
     *  запуск из лаунчера, повторное открытие из недавних и т.д.). */
    private fun handleTileIntent(intent: Intent?) {
        if (intent?.action != ACTION_TILE_CONNECT) return
        val serverID = intent.getStringExtra(EXTRA_TILE_SERVER_ID) ?: return
        val server = ServerStore.servers.value.firstOrNull { it.id == serverID } ?: return
        requestToggle(server)
    }
}

// LocalOverscrollFactory (отключение "резинки" при скролле, см. комментарий
// ниже) в некоторых версиях Compose Foundation помечен экспериментальным —
// @OptIn на всякий случай, лишним он не будет, даже если аннотация сейчас
// и не обязательна для этого конкретного API.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRoot(onToggle: (ProxyConfig) -> Unit, foldFeature: FoldingFeature? = null) {
    var tabName by rememberSaveable { mutableStateOf(AppTab.HOME.name) }
    val tab = AppTab.entries.firstOrNull { it.name == tabName } ?: AppTab.HOME
    var addDialogOpen by rememberSaveable { mutableStateOf(false) }
    val screenState = rememberSaveableStateHolder()
    BackHandler(enabled = tab != AppTab.HOME && !addDialogOpen) { tabName = AppTab.HOME.name }
    val holidayClock = remember { mutableStateOf(HolidayClock()) }

    val state by ConnectionManager.state.collectAsState()
    val connected = state is ConnectionState.Connected
    val liveBackground by SettingsStore.liveBackground.collectAsState()
    // L.t() читает L.current обычным полем, а не через State — Compose
    // сам по себе не узнает о смене языка. key(language) вокруг всего
    // дерева форсирует его пересборку целиком при смене — тот же приём,
    // что .id(settings.language) на маке (App.swift).
    val language by SettingsStore.language.collectAsState()

    // Растягивающийся оверскролл ("резинка" на краях списка) в Compose
    // включён по умолчанию на КАЖДОМ скролле и рендерится всё время, пока
    // палец на экране двигает список — даже если список короче экрана и
    // фактически никуда не прокручивается (ровно наш случай на
    // "Главной"/"Сервера" с парой серверов). Это отдельный, не связанный
    // с живым фоном источник подтормаживания при свайпах, и он одинаков на
    // всех трёх вкладках — что и совпадает с тем, что тормозит везде,
    // включая "Настройки". Отключаем эффект для всего приложения разом;
    // единственное, что меняется внешне — исчезает сама "резинка" на
    // краях списка, к скорости и плавности самого скролла это отношения
    // не имеет.
    key(language) {
    CompositionLocalProvider(LocalOverscrollFactory provides null) {
        Box(modifier = Modifier.fillMaxSize()) {
            AppBackground(animated = liveBackground, modifier = Modifier.fillMaxSize(), holidayClock = holidayClock)

            // WindowManager bounds use window pixels. Convert relative to
            // the actual safe content origin, not to the physical display.
            var safeOrigin by remember { mutableStateOf(Offset.Zero) }
            val density = LocalDensity.current
            val foldGap = foldFeature?.let { feature ->
                with(density) {
                    if (feature.orientation == FoldingFeature.Orientation.VERTICAL)
                        FoldGap(FoldAxis.VERTICAL, (feature.bounds.left-safeOrigin.x).toDp().value,
                            (feature.bounds.right-safeOrigin.x).toDp().value)
                    else FoldGap(FoldAxis.HORIZONTAL, (feature.bounds.top-safeOrigin.y).toDp().value,
                            (feature.bounds.bottom-safeOrigin.y).toDp().value)
                }
            }
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Box(Modifier.fillMaxSize().onGloballyPositioned { safeOrigin = it.positionInWindow() }) {
                    CompositionLocalProvider(LocalAdaptiveFold provides foldGap) {
                        AdaptiveAppFrame(tab, { tabName = it.name }, connected, { addDialogOpen = true }, fold=foldGap,holidayClock=holidayClock) {
                            screenState.SaveableStateProvider(tab.name) {
                                when (tab) {
                                    AppTab.HOME -> HomeScreen(onToggle = onToggle, modifier = Modifier.fillMaxSize(), holidayClock = holidayClock)
                                    AppTab.SERVERS -> ServersScreen(modifier = Modifier.fillMaxSize())
                                    AppTab.STATS -> StatsScreen(modifier = Modifier.fillMaxSize())
                                    AppTab.LOGS -> LogsScreen(modifier = Modifier.fillMaxSize())
                                    AppTab.SETTINGS -> SettingsScreen(modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                        if(addDialogOpen)AddServerDialog(onDismiss={addDialogOpen=false})
                    }
                }
            }
        }

    }
    }
}
