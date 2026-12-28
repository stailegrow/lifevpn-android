package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.BuildConfig
import com.stailegrow.lifevpn.core.ConnectionManager
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.core.GeoAssets
import com.stailegrow.lifevpn.core.IsolatedApps
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.core.Lang
import com.stailegrow.lifevpn.core.RoutingChecker
import com.stailegrow.lifevpn.core.RoutingStore
import com.stailegrow.lifevpn.core.SettingsStore
import com.stailegrow.lifevpn.core.ThemeStore
import com.stailegrow.lifevpn.core.UpdateChecker
import com.stailegrow.lifevpn.model.RoutingPreset
import com.stailegrow.lifevpn.ui.components.AppPickerDialog
import com.stailegrow.lifevpn.ui.components.AdaptiveModuleGrid
import com.stailegrow.lifevpn.ui.components.HudCard
import com.stailegrow.lifevpn.ui.components.NoticeBanner
import com.stailegrow.lifevpn.ui.components.NoticeTone
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Вкладка "Настройки" — Android-аналог того, что на маке размазано по
 * разным местам (роутинг был на главной, темы тоже) — здесь всё в одном
 * месте, как в последнем макете от пользователя.
 */
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    AdaptiveModuleGrid(modifier) {
        item(key="routing") { RoutingCard() }
        item(key="language") { LanguageCard() }
        item(key="theme") { ThemeCard() }
        item(key="behavior") { BehaviorCard() }
        item(key="update") { UpdateCard() }
        item(key="about") { AboutCard() }
    }
}

@Composable
internal fun RoutingCard(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val presetID by RoutingStore.presetID.collectAsState()
    val customDomains by SettingsStore.customDirectDomains.collectAsState()
    val excludedApps by SettingsStore.excludedApps.collectAsState()
    val isolateRuApps by SettingsStore.isolateRuApps.collectAsState()
    val appContext = LocalContext.current.applicationContext
    val installedIsolated = remember { IsolatedApps.installed(appContext) }
    val geoStatus by GeoAssets.status.collectAsState()
    val connectionState by ConnectionManager.state.collectAsState()
    val isConnected = connectionState is ConnectionState.Connected
    val scope = rememberCoroutineScope()

    var isUpdatingGeo by remember { mutableStateOf(false) }
    var geoError by remember { mutableStateOf<String?>(null) }
    var editDomainsOpen by remember { mutableStateOf(false) }
    var appPickerOpen by remember { mutableStateOf(false) }
    var isCheckingRoute by remember { mutableStateOf(false) }
    var routeCheckResult by remember { mutableStateOf<RoutingChecker.Result?>(null) }
    var routeCheckError by remember { mutableStateOf<String?>(null) }

    HudCard(title = L.t("Маршрутизация", "Routing"), modifier = modifier) {
        Column {
            for (preset in RoutingPreset.all) {
                val isSelected = preset.id == presetID
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { RoutingStore.select(preset.id) }
                        .padding(vertical = 8.dp),
                ) {
                    RadioButton(selected = isSelected, onClick = { RoutingStore.select(preset.id) })
                    Column(modifier = Modifier.padding(start = 4.dp, top = 12.dp)) {
                        Text(L.t(preset.titleRU, preset.titleEN), style = HudType.body(14.sp), color = palette.textPrimary)
                        Text(
                            text = L.t(preset.subtitleRU, preset.subtitleEN),
                            style = HudType.body(11.sp),
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            if (presetID == RoutingPreset.bypassRU.id) {
                Divider()
                ToggleRow(
                    label = L.t("Изолировать российские приложения", "Isolate Russian apps"),
                    caption = isolationCaption(isolateRuApps, installedIsolated),
                    checked = isolateRuApps,
                    onCheckedChange = { SettingsStore.setIsolateRuApps(it) },
                )
            }

            Divider()

            SettingsRow(
                label = L.t("Свои домены напрямую", "Custom direct domains"),
                value = customDomains.takeIf { it.isNotEmpty() }?.joinToString(", ")
                    ?: L.t("не заданы", "not set"),
                buttonText = L.t("Изменить", "Change"),
                enabled = true,
                onClick = { editDomainsOpen = true },
            )

            Divider()

            SettingsRow(
                label = L.t("Исключённые приложения", "Excluded apps"),
                value = if (excludedApps.isEmpty()) {
                    L.t("все идут через VPN", "everything goes through the VPN")
                } else {
                    L.t("${excludedApps.size} прил. мимо VPN", "${excludedApps.size} apps bypass VPN")
                },
                buttonText = L.t("Изменить", "Change"),
                enabled = true,
                onClick = { appPickerOpen = true },
            )

            Divider()

            SettingsRow(
                label = L.t("Базы правил", "Rule databases"),
                value = geoAssetsSummary(geoStatus),
                buttonText = if (isUpdatingGeo) "…" else L.t("Обновить", "Update"),
                enabled = !isUpdatingGeo,
                onClick = {
                    isUpdatingGeo = true
                    geoError = null
                    scope.launch {
                        val requested = RoutingStore.current()
                        try {
                            withContext(Dispatchers.IO) {
                                GeoAssets.downloadBlocking(
                                    geositeURL = requested.geositeURL.ifEmpty { GeoAssets.DEFAULT_GEOSITE_URL },
                                    geoipURL = requested.geoipURL.ifEmpty { GeoAssets.DEFAULT_GEOIP_URL },
                                )
                            }
                        } catch (e: Exception) {
                            geoError = L.t("Не удалось обновить: ${e.message}", "Failed to update: ${e.message}")
                        }
                        isUpdatingGeo = false
                    }
                },
            )
            geoError?.let {
                NoticeBanner(text = it, tone = NoticeTone.ERROR, modifier = Modifier.padding(top = 8.dp))
            }

            Divider()

            SettingsRow(
                label = L.t("Проверка маршрута", "Route check"),
                value = if (!isConnected) L.t("нужно подключение", "connection required") else routeCheckSummary(routeCheckResult),
                buttonText = if (isCheckingRoute) "…" else L.t("Проверить", "Check"),
                enabled = isConnected && !isCheckingRoute,
                onClick = {
                    isCheckingRoute = true
                    routeCheckError = null
                    scope.launch {
                        try {
                            routeCheckResult = withContext(Dispatchers.IO) { RoutingChecker.checkBlocking(presetID) }
                        } catch (e: Exception) {
                            routeCheckError = e.message ?: L.t("Не удалось проверить маршрут.", "Could not check the route.")
                        }
                        isCheckingRoute = false
                    }
                },
            )
            Text(
                text = L.t(
                    "Приблизительно: внешний IP со страной и, для \"Обход РФ\", доступность ya.ru — " +
                        "не точный трассировщик внутри ядра.",
                    "Approximate: external IP with country and, for \"Bypass RU\", ya.ru reachability — " +
                        "not an exact traceroute inside the core.",
                ),
                style = HudType.body(10.sp),
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
            routeCheckError?.let {
                NoticeBanner(text = it, tone = NoticeTone.ERROR, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }

    if (editDomainsOpen) {
        EditDomainsDialog(
            initial = SettingsStore.customDirectDomainsRaw(),
            onDismiss = { editDomainsOpen = false },
            onSave = { raw ->
                SettingsStore.setCustomDirectDomains(raw)
                editDomainsOpen = false
            },
        )
    }

    if (appPickerOpen) {
        AppPickerDialog(
            initiallyExcluded = excludedApps,
            onDismiss = { appPickerOpen = false },
            onSave = { picked ->
                SettingsStore.setExcludedApps(picked)
                appPickerOpen = false
            },
        )
    }
}

private fun isolationCaption(enabled: Boolean, installed: List<IsolatedApps.App>): String {
    val base = L.t(
        "MAX, VK, Госуслуги, банки и другие идут мимо VPN и не узнают адрес вашего сервера. " +
            "Действует со следующего подключения.",
        "MAX, VK, Gosuslugi, banks and others go around the VPN and cannot learn your server address. " +
            "Applies from the next connection.",
    )
    if (!enabled) return base
    val found = if (installed.isEmpty()) {
        L.t("На телефоне таких нет.", "None installed.")
    } else {
        L.t("Найдено: ", "Found: ") + installed.joinToString(", ") { it.title }
    }
    return "$base $found"
}

private fun routeCheckSummary(result: RoutingChecker.Result?): String {
    if (result == null) return L.t("не проверялась", "not checked yet")
    val countryPart = result.country?.let { " ($it)" } ?: ""
    val ipPart = "${result.externalIP}$countryPart"
    val domesticPart = if (result.domesticSite != null) {
        val status = if (result.domesticReachable == true) {
            L.t("${result.domesticSite}: ${result.domesticLatencyMs} мс", "${result.domesticSite}: ${result.domesticLatencyMs} ms")
        } else {
            L.t("${result.domesticSite}: нет ответа", "${result.domesticSite}: no response")
        }
        " · $status"
    } else ""
    return "$ipPart$domesticPart"
}

private fun geoAssetsSummary(status: GeoAssets.Status): String {
    if (!status.ready) return L.t("не загружены", "not downloaded")
    val kb = status.sizeBytes / 1024
    val updated = status.updatedAtMillis?.let { relativeShort(it) } ?: L.t("давно", "a while ago")
    return L.t("$kb КБ · $updated", "$kb KB · $updated")
}

private fun relativeShort(ms: Long): String {
    val minutes = (System.currentTimeMillis() - ms) / 60000
    return when {
        minutes < 1 -> L.t("только что", "just now")
        minutes < 60 -> L.t("$minutes мин назад", "$minutes min ago")
        minutes < 60 * 24 -> L.t("${minutes / 60} ч назад", "${minutes / 60} h ago")
        else -> L.t("${minutes / (60 * 24)} дн назад", "${minutes / (60 * 24)} d ago")
    }
}

@Composable
private fun SettingsRow(label: String, value: String, buttonText: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = HudType.body(13.sp), color = palette.textPrimary)
            Text(
                text = value,
                style = HudType.body(11.sp),
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        TextButton(onClick = onClick, enabled = enabled) {
            Text(buttonText, color = palette.accent)
        }
    }
}

@Composable
private fun Divider() {
    val palette = LocalPalette.current
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.cardBorder))
}

@Composable
private fun EditDomainsDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val palette = LocalPalette.current
    var text by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.t("Свои домены напрямую", "Custom direct domains")) },
        text = {
            Column {
                Text(
                    text = L.t(
                        "Через запятую — эти адреса всегда идут мимо VPN, независимо от пресета.",
                        "Comma-separated — these addresses always bypass the VPN, regardless of the preset.",
                    ),
                    style = HudType.body(11.sp),
                    color = palette.textSecondary,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    placeholder = { Text("nas.local, printer.local") },
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(L.t("Сохранить", "Save"), color = palette.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.t("Отмена", "Cancel"), color = palette.textSecondary) } },
    )
}

@Composable
internal fun LanguageCard(modifier: Modifier = Modifier) {
    val language by SettingsStore.language.collectAsState()
    HudCard(title = L.t("Язык", "Language"), modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguagePill(
                text = Lang.RU.title,
                selected = language == Lang.RU,
                onClick = { SettingsStore.setLanguage(Lang.RU) },
            )
            LanguagePill(
                text = Lang.EN.title,
                selected = language == Lang.EN,
                onClick = { SettingsStore.setLanguage(Lang.EN) },
            )
        }
    }
}

@Composable
private fun LanguagePill(text: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    val textColor = if (selected) palette.accent else palette.textSecondary
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) palette.accent.copy(alpha = 0.16f) else palette.glassFill(LocalOpaqueGlass.current))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text = text, style = HudType.label(12.sp), color = textColor)
    }
}

@Composable
private fun ThemeCard(modifier: Modifier = Modifier) {
    val paletteId by ThemeStore.paletteId.collectAsState()
    ThemePickerCard(paletteId, ThemeStore::select, modifier)
}

@Composable
internal fun ThemePickerCard(paletteId: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, testInteractions: Map<String, MutableInteractionSource>? = null) {
    val palette = LocalPalette.current
    HudCard(title = L.t("Тема", "Theme"), modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        ) {
            for (p in Palette.all) {
                val isSelected = p.id == paletteId
                // Feedback stays inside the circular color swatch; the label and
                // existing selection ring never acquire a rectangular ripple.
                val interactions = testInteractions?.get(p.id) ?: remember { MutableInteractionSource() }
                val pressed by interactions.collectIsPressedAsState()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(min = 52.dp)
                        .selectable(selected = isSelected, interactionSource = interactions, indication = null, role = Role.RadioButton, onClick = { onSelect(p.id) }),
                ) {
                    Box(
                        modifier = Modifier.size(40.dp)
                            .border(width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) p.accentStart else palette.cardBorder, shape = CircleShape)
                            .padding(4.dp).clip(CircleShape).background(p.accentStart.copy(alpha = if (pressed) .78f else 1f)),
                    )
                    Text(
                        text = L.t(p.nameRU, p.nameEN), style = HudType.label(10.sp),
                        color = if (isSelected) palette.textPrimary else palette.textSecondary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun BehaviorCard(modifier: Modifier = Modifier, previewHeroBottom: Boolean? = null) {
    val bypassLAN by SettingsStore.bypassLAN.collectAsState()
    val pingOnLaunch by SettingsStore.pingOnLaunch.collectAsState()
    val liveBackground by SettingsStore.liveBackground.collectAsState()
    val heroAtBottom by SettingsStore.heroAtBottom.collectAsState()

    HudCard(title = L.t("Поведение", "Behavior"), modifier = modifier) {
        Column {
            ToggleRow(
                label = L.t("Обход локальной сети", "Bypass local network"),
                caption = L.t(
                    "Принтеры, NAS, роутер и соседние машины остаются доступны, пока VPN включён.",
                    "Printers, NAS, router, and nearby devices stay reachable while the VPN is on.",
                ),
                checked = bypassLAN,
                onCheckedChange = { SettingsStore.setBypassLAN(it) },
            )
            Divider()
            ToggleRow(
                label = L.t("Живой фон", "Live background"),
                caption = L.t("Лёгкая дышащая анимация фоновой сетки.", "A gentle breathing animation of the background grid."),
                checked = liveBackground,
                onCheckedChange = { SettingsStore.setLiveBackground(it) },
            )
            Divider()
            ToggleRow(
                label = L.t("Замерять задержку при запуске", "Measure latency on launch"),
                caption = null,
                checked = pingOnLaunch,
                onCheckedChange = { SettingsStore.setPingOnLaunch(it) },
            )
            Divider()
            ToggleRow(
                label = L.t("Блок подключения внизу", "Connection panel at bottom"),
                caption = L.t("На главном экране кнопка подключения будет над нижним меню.", "The connection control stays above the bottom navigation on Home."),
                checked = previewHeroBottom ?: heroAtBottom,
                onCheckedChange = { if (previewHeroBottom == null) SettingsStore.setHeroAtBottom(it) },
            )
        }
    }
}

@Composable
private fun ToggleRow(label: String, caption: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = HudType.body(13.sp), color = palette.textPrimary)
            caption?.let {
                Text(
                    text = it,
                    style = HudType.body(10.sp),
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Карточка "Обновления" — ручная проверка через GitHub Releases (та же
 * логика, что и тихая проверка при запуске приложения, см.
 * UpdateChecker.kt) плюс статус на все случаи: идёт проверка/скачивание,
 * версия последняя, найдена новая, ошибка. Кнопка "Обновить"/"Установить"
 * запускает то же самое действие, что и тап по баннеру на главном экране
 * (UpdateBanner.kt) — единый источник состояния (UpdateChecker.state), тут
 * просто ещё один способ до него добраться.
 *
 * Статус и кнопка собираются через var внутри исчерпывающего when по
 * запечатанному (sealed) State — так компилятор Kotlin сам проверяет, что
 * учтены все варианты, и не нужно городить Pair/Elvis ради nullable-пары
 * "текст кнопки + обработчик", которую тут неоткуда было бы проверить
 * компилятором (сборка на этой машине недоступна).
 */
@Composable
internal fun UpdateCard(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val state by UpdateChecker.state.collectAsState()

    val statusText: String
    var buttonText: String? = null
    var onButtonClick: (() -> Unit)? = null

    when (val s = state) {
        is UpdateChecker.State.Idle -> {
            statusText = L.t("Проверяется при каждом запуске", "Checked on every launch")
            buttonText = L.t("Проверить", "Check")
            onButtonClick = { UpdateChecker.checkManually() }
        }
        is UpdateChecker.State.Checking -> {
            statusText = L.t("Проверяем…", "Checking…")
        }
        is UpdateChecker.State.UpToDate -> {
            statusText = L.t("У вас последняя версия", "You have the latest version")
            buttonText = L.t("Проверить", "Check")
            onButtonClick = { UpdateChecker.checkManually() }
        }
        is UpdateChecker.State.Available -> {
            statusText = L.t("Доступна версия ${s.info.version}", "Version ${s.info.version} available")
            buttonText = L.t("Скачать", "Download")
            onButtonClick = { UpdateChecker.startDownload(context, s.info) }
        }
        is UpdateChecker.State.Downloading -> {
            statusText = L.t("Скачивание… ${s.progress}%", "Downloading… ${s.progress}%")
        }
        is UpdateChecker.State.ReadyToInstall -> {
            statusText = L.t("Скачано — готово к установке", "Downloaded — ready to install")
            buttonText = L.t("Установить", "Install")
            onButtonClick = {
                if (UpdateChecker.canInstallPackages(context)) {
                    UpdateChecker.installUpdate(context, s.apkFile)
                } else {
                    UpdateChecker.openInstallPermissionSettings(context)
                }
            }
        }
        is UpdateChecker.State.Failed -> {
            statusText = s.message
            buttonText = L.t("Повторить", "Retry")
            val info = s.info
            onButtonClick = {
                if (info != null) UpdateChecker.startDownload(context, info) else UpdateChecker.checkManually()
            }
        }
    }

    HudCard(title = L.t("Обновления", "Updates"), modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(statusText, style = HudType.body(12.sp), color = palette.textSecondary, modifier = Modifier.weight(1f))
            val label = buttonText
            val onClick = onButtonClick
            if (label != null && onClick != null) {
                TextButton(onClick = onClick) {
                    Text(label, style = HudType.body(12.sp), color = palette.accent)
                }
            }
        }
    }
}

@Composable
internal fun AboutCard(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    HudCard(title = L.t("О программе", "About"), modifier = modifier) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(L.t("Версия", "Version"), style = HudType.body(12.sp), color = palette.textSecondary)
                Text("Life VPN ${BuildConfig.VERSION_NAME}", style = HudType.code(12.sp), color = palette.textPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(L.t("Пакет", "Package"), style = HudType.body(12.sp), color = palette.textSecondary)
                Text(BuildConfig.APPLICATION_ID, style = HudType.code(12.sp), color = palette.textPrimary)
            }
            Text("IP Geolocation by DB-IP · db-ip.com · CC BY 4.0", style = HudType.body(10.sp), color = palette.textSecondary, modifier = Modifier.padding(top = 8.dp))
            Text(L.t("Флаги: flag-icons 7.9.0 · MIT. Страна IP приблизительная, не гарантирует страну выхода.", "Flags: flag-icons 7.9.0 · MIT. IP country is approximate, not the tunnel exit."), style = HudType.body(10.sp), color = palette.textSecondary)
        }
    }
}
