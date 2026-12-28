package com.stailegrow.lifevpn.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.model.Subscription
import com.stailegrow.lifevpn.pairing.PairingProtocol
import com.stailegrow.lifevpn.pairing.PairingSendResult
import com.stailegrow.lifevpn.pairing.PairingSubscription
import com.stailegrow.lifevpn.pairing.PhonePairingAttempt
import com.stailegrow.lifevpn.pairing.PhonePairingNetwork
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.cutRect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URI

private enum class SendStep { SCAN, CHOOSE, CONFIRM, SENDING, RECEIVED, ERROR }

/** Separate opt-in sender. The ordinary add/import QR scanner is untouched.
 * Do not use rememberSaveable: QR secret and selection exist only in this dialog.
 * Dismiss/background/cancellation close the active socket and erase the key. */
@Composable
fun PairingSendDialog(subscriptions: List<Subscription>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val palette = LocalPalette.current
    var step by remember { mutableStateOf(SendStep.SCAN) }
    var attempt by remember { mutableStateOf<PhonePairingAttempt?>(null) }
    var selectedID by remember { mutableStateOf<String?>(null) }
    var remaining by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    var permissionPending by remember { mutableStateOf(false) }
    var scanEpoch by remember { mutableStateOf(0) }
    val currentAttempt by rememberUpdatedState(attempt)
    val latestSubscriptions by rememberUpdatedState(subscriptions)
    val selected = subscriptions.firstOrNull { it.id == selectedID }

    fun fail(message: String) {
        attempt?.cancel()
        attempt = null
        error = message
        permissionPending = false
        step = SendStep.ERROR
    }

    fun newScan() {
        attempt?.cancel()
        attempt = null
        selectedID = null
        error = null
        permissionPending = false
        scanEpoch += 1
        step = SendStep.SCAN
    }

    fun close() {
        attempt?.cancel()
        attempt = null
        onDismiss()
    }

    fun beginSend() {
        if (step != SendStep.CONFIRM) return
        val a = attempt ?: return fail(L.t("Откройте новый QR-код на ТВ.", "Open a new QR code on the TV."))
        if (a.remainingMillis() <= 0L) return fail(L.t("QR-код истёк. Откройте новый на ТВ.", "The QR code expired. Open a new one on the TV."))
        val sub = latestSubscriptions.firstOrNull { it.id == selectedID }
            ?: return fail(L.t("Выбранная подписка больше недоступна.", "The selected subscription is no longer available."))
        val payload = PairingSubscription(pairingLabel(sub), sub.url)
        if (!PairingProtocol.validSubscription(payload)) return fail(L.t("Эту подписку нельзя передать.", "This subscription cannot be transferred."))
        error = null
        step = SendStep.SENDING
        scope.launch {
            val result = PhonePairingNetwork.send(context, a, payload)
            if (attempt !== a || step != SendStep.SENDING) return@launch
            a.cancel() // also erase the key if the adapter failed before opening a socket.
            attempt = null
            when (result) {
                PairingSendResult.RECEIVED -> step = SendStep.RECEIVED
                PairingSendResult.EXPIRED -> fail(L.t("QR-код истёк. Откройте новый на ТВ.", "The QR code expired. Open a new one on the TV."))
                PairingSendResult.INVALID_SUBSCRIPTION -> fail(L.t("Эту подписку нельзя передать.", "This subscription cannot be transferred."))
                else -> fail(L.t("ТВ не подтвердил получение. Телефон и ТВ должны быть в одной локальной сети (ТВ может быть по Ethernet). Гостевой Wi-Fi или изоляция устройств могут мешать. Откройте новый QR-код на ТВ и попробуйте снова.", "The TV did not acknowledge receipt. Phone and TV must be on the same LAN (wired Ethernet TV is fine). Guest Wi-Fi or client isolation may block access. Open a new TV QR code and retry."))
            }
        }
    }

    val localPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (permissionPending && step == SendStep.CONFIRM) {
            permissionPending = false
            if (granted) beginSend()
            else error = L.t("Для передачи разрешите доступ к ближайшим устройствам в настройках приложения.", "Allow local network (nearby device) access in the app settings to send.")
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            // A stopped activity must not leave a pairing offer or transfer alive.
            // Runtime permission sheets usually pause, not stop, the host activity.
            if (event == Lifecycle.Event.ON_STOP && currentAttempt != null) {
                currentAttempt?.cancel()
                attempt = null
                permissionPending = false
                error = L.t("Передача остановлена. Откройте новый QR-код на ТВ.", "Transfer stopped. Open a new QR code on the TV.")
                step = SendStep.ERROR
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            currentAttempt?.cancel()
        }
    }

    LaunchedEffect(attempt) {
        val a = attempt ?: return@LaunchedEffect
        while (attempt === a) {
            remaining = a.remainingMillis()
            if (remaining <= 0L) {
                fail(L.t("QR-код истёк. Откройте новый на ТВ.", "The QR code expired. Open a new one on the TV."))
                break
            }
            delay(250L)
        }
    }

    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        AdaptiveDialogFrame { frame ->
            HudCard(title = L.t("Передать подписку на ТВ", "Send subscription to TV"), solid = true,modifier=frame) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (step) {
                        SendStep.SCAN -> {
                            PairingText(L.t("Откройте QR-код в Life VPN на телевизоре и наведите камеру. Телефон и ТВ должны быть в одной локальной сети.", "Open the QR code in Life VPN on the TV and point your camera at it. Both devices must be on the same local network."))
                            key(scanEpoch) {
                                QrScanner(active = true, onFound = { code ->
                                    // CameraX callback runs on its analysis worker; state changes
                                    // are marshalled back to this UI scope. QR string is not logged.
                                    scope.launch {
                                        if (step != SendStep.SCAN) return@launch
                                        try {
                                            val parsed = PairingProtocol.parse(code)
                                            val a = PhonePairingAttempt(parsed)
                                            if (a.remainingMillis() <= 0L) {
                                                a.cancel()
                                                fail(L.t("QR-код истёк. Откройте новый на ТВ.", "The QR code expired. Open a new one on the TV."))
                                            } else {
                                                attempt = a
                                                remaining = a.remainingMillis()
                                                step = SendStep.CHOOSE
                                            }
                                        } catch (_: Exception) {
                                            fail(L.t("Это не действующий QR-код передачи Life VPN. Откройте новый код на ТВ.", "This is not a valid Life VPN pairing QR code. Open a new code on the TV."))
                                        }
                                    }
                                })
                            }
                            PairAction(L.t("Отмена", "Cancel"), accent = false, onClick = ::close)
                        }
                        SendStep.CHOOSE -> {
                            PairingText(L.t("Выберите подписку. Ничего не отправится без вашего подтверждения.", "Choose a subscription. Nothing is sent without your confirmation."))
                            if (subscriptions.isEmpty()) {
                                PairingText(L.t("Нет сохранённых подписок.", "No saved subscriptions."))
                            } else {
                                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).selectableGroup()) {
                                    itemsIndexed(subscriptions, key = { _, sub -> sub.id }) { _, sub ->
                                        val chosen = selectedID == sub.id
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clip(cutRect(12.dp))
                                                .background(if (chosen) palette.accent.copy(alpha = 0.13f) else palette.textPrimary.copy(alpha = 0.07f))
                                                .selectable(selected = chosen, role = Role.RadioButton, onClick = { selectedID = sub.id })
                                                .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RadioButton(selected = chosen, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = palette.accent, unselectedColor = palette.textSecondary))
                                            Text(pairingLabel(sub), style = HudType.body(14.sp), color = palette.textPrimary, modifier = Modifier.weight(1f).padding(start = 8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            PairingText(L.t("Код действует ещё ${remaining / 1000} с.", "Code expires in ${remaining / 1000}s."))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PairAction(L.t("Отмена", "Cancel"), false, Modifier.weight(1f), onClick = ::close)
                                PairAction(L.t("Далее", "Next"), true, Modifier.weight(1f), enabled = selected != null, onClick = { step = SendStep.CONFIRM })
                            }
                        }
                        SendStep.CONFIRM -> {
                            Text(selected?.let(::pairingLabel) ?: L.t("Подписка", "Subscription"), color = palette.textPrimary, style = HudType.body(16.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                            PairingText(L.t("Получатель: ТВ ${attempt?.host.orEmpty()}", "Recipient: TV ${attempt?.host.orEmpty()}"))
                            PairingText(L.t("Передать ссылку этой подписки по зашифрованному локальному соединению? Для загрузки на ТВ потребуется отдельное подтверждение на самом телевизоре.", "Send this subscription link over an encrypted local connection? The TV will ask for its own confirmation before importing."))
                            PairingText(L.t("Код действует ещё ${remaining / 1000} с.", "Code expires in ${remaining / 1000}s."))
                            error?.let { NoticeBanner(it, NoticeTone.ERROR, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PairAction(L.t("Назад", "Back"), false, Modifier.weight(1f), enabled = !permissionPending, onClick = { error = null; step = SendStep.CHOOSE })
                                PairAction(L.t("Передать", "Send"), true, Modifier.weight(1f), enabled = selected != null && !permissionPending && remaining > 0L, onClick = {
                                    if (permissionPending || step != SendStep.CONFIRM) return@PairAction
                                    if (PhonePairingNetwork.hasPermission(context)) beginSend()
                                    else {
                                        permissionPending = true
                                        localPermissionLauncher.launch(PhonePairingNetwork.LOCAL_NETWORK_PERMISSION)
                                    }
                                })
                            }
                        }
                        SendStep.SENDING -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(modifier = Modifier.widthIn(max = 28.dp).heightIn(max = 28.dp), color = palette.accent, strokeWidth = 2.dp)
                                PairingText(L.t("Передаю подписку на ТВ…", "Sending subscription to the TV…"))
                            }
                            PairAction(L.t("Отмена", "Cancel"), false, onClick = ::close)
                        }
                        SendStep.RECEIVED -> {
                            NoticeBanner(L.t("ТВ получил подписку. Подтвердите её добавление на телевизоре.", "The TV received the subscription. Confirm adding it on the TV."), NoticeTone.INFO, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            PairAction(L.t("Готово", "Done"), true, onClick = ::close)
                        }
                        SendStep.ERROR -> {
                            NoticeBanner(error ?: L.t("Передача не завершилась.", "Transfer did not complete."), NoticeTone.ERROR, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PairAction(L.t("Закрыть", "Close"), false, Modifier.weight(1f), onClick = ::close)
                                PairAction(L.t("Новый QR", "New QR"), true, Modifier.weight(1f), onClick = ::newScan)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A name can be a URL/token pasted by the user; never show the subscription URL
 * or query string in this pairing UI. Use the existing name or just safe host. */
internal fun pairingLabel(subscription: Subscription): String {
    val name = subscription.name.trim()
    if (name.isNotEmpty() && name.length <= 128 && !name.contains("://") && !subscription.url.contains(name) && name.none { it.isISOControl() }) return name
    return runCatching { URI(subscription.url).host }.getOrNull()?.takeIf { it.isNotBlank() && it.length <= 128 }
        ?: L.t("Подписка", "Subscription")
}

@Composable
private fun PairingText(text: String) {
    val palette = LocalPalette.current
    Text(text, style = HudType.body(13.sp), color = palette.textSecondary)
}

@Composable
private fun PairAction(text: String, accent: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp), shape = cutRect(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (accent) palette.accent.copy(alpha = 0.18f) else palette.textPrimary.copy(alpha = 0.07f),
            contentColor = if (accent) palette.accent else palette.textPrimary,
            disabledContainerColor = palette.textPrimary.copy(alpha = 0.07f), disabledContentColor = palette.textSecondary.copy(alpha = 0.6f),
        ),
    ) { Text(text, style = HudType.label(12.sp), maxLines = 2) }
}
