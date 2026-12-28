package com.stailegrow.lifevpn.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import com.stailegrow.lifevpn.ui.PresentationKind
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.core.PingQuality
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.Palette
import com.stailegrow.lifevpn.ui.theme.accentBrush
import com.stailegrow.lifevpn.ui.theme.cutRect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Compact hero using the original Life orb and real connection data. */
internal fun useHorizontalHero(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= if (fontScale >= 1.3f) 310f else 245f

/** Keep one real toggle target (the whole card), just as before. */
@Composable
fun ConnectSlab(
    state: ConnectionState,
    serverName: String?,
    externalIP: String?,
    connectedSinceMillis: Long?,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    protocol: String? = null,
    pingMs: Int? = null,
    pingMeasured: Boolean = false,
    docked: Boolean = false,
) {
    val palette = LocalPalette.current
    val connected = state is ConnectionState.Connected
    val connecting = state is ConnectionState.Connecting
    val failed = state is ConnectionState.Failed
    val toggleInteractionSource = remember { MutableInteractionSource() }
    val pressed by toggleInteractionSource.collectIsPressedAsState()
    val fontScale = LocalDensity.current.fontScale
    val action = if (connected || connecting) L.t("Отключить VPN", "Disconnect VPN") else L.t("Подключить VPN", "Connect VPN")
    HudCard(
        modifier = modifier.clickable(
            interactionSource = toggleInteractionSource, indication = null,
            enabled = serverName != null, role = Role.Button, onClickLabel = action, onClick = onToggle,
        ),
        innerPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        emphasizedModule = true,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val availableWidth = maxWidth
            val presentation=LocalScreenPresentation.current.kind
            val compactCover=presentation==PresentationKind.COVER
            val wideLandscape=presentation==PresentationKind.LANDSCAPE
            val widePortrait=presentation==PresentationKind.PORTRAIT&&availableWidth>=420.dp
            val coverHorizontal=compactCover&&availableWidth>=196.dp&&fontScale<=1.2f
            val normalHorizontal = useHorizontalHero(availableWidth.value, fontScale)
            val compactDock = docked && !normalHorizontal && availableWidth >= 240.dp && fontScale <= 1.5f
            if (normalHorizontal || compactDock || coverHorizontal) {
                val orbSize = when { coverHorizontal->minOf(88.dp,availableWidth*.37f);compactDock->minOf(100.dp,availableWidth*.35f);wideLandscape->minOf(132.dp,availableWidth*.40f);else->minOf(156.dp,availableWidth*.47f) }
                Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                Row((if(wideLandscape||widePortrait) Modifier.widthIn(max=480.dp) else Modifier).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BlobConnectButton(connected, connecting, failed, palette, orbSize, pressed)
                    Column(Modifier.weight(1f)) {
                        ConnectionDetails(state, serverName, protocol, connectedSinceMillis, pingMs, pingMeasured, externalIP)
                    }
                }
                }
            } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BlobConnectButton(connected, connecting, failed, palette, minOf(if(compactCover)104.dp else 150.dp, availableWidth), pressed)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                        ConnectionDetails(state, serverName, protocol, connectedSinceMillis, pingMs, pingMeasured, externalIP)
                    }
                }
            }
        }
    }
}

/** Tabletop upper pane: identical real status details, no control or fake
 * connection action. The one actual toggle lives in the lower pane. */
@Composable
internal fun ConnectionOverviewCard(state:ConnectionState,serverName:String?,externalIP:String?,connectedSince:Long?,protocol:String?,pingMs:Int?,pingMeasured:Boolean) {
    HudCard(title=L.t("Состояние подключения","Connection status"),innerPadding=PaddingValues(horizontal=16.dp,vertical=10.dp)) {
        ConnectionDetails(state,serverName,protocol,connectedSince,pingMs,pingMeasured,externalIP)
    }
}
@Composable
internal fun CompactConnectAction(state:ConnectionState,serverName:String?,onToggle:()->Unit) {
    val palette=LocalPalette.current;val active=state is ConnectionState.Connected||state is ConnectionState.Connecting
    val interaction=remember{MutableInteractionSource()};val pressed by interaction.collectIsPressedAsState()
    val label=if(active)L.t("Отключить VPN","Disconnect VPN")else L.t("Подключить VPN","Connect VPN")
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).lifeButtonSurface(cutRect(16.dp),palette.glassFill(LocalOpaqueGlass.current),accented=true,pressed=pressed)
        .clickable(interactionSource=interaction,indication=null,enabled=serverName!=null,role=Role.Button,onClickLabel=label,onClick=onToggle)
        .padding(horizontal=14.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
        // A drawn power symbol (not a font-dependent Unicode glyph).
        val powerColor=if(active)palette.goodText else palette.accent
        Canvas(Modifier.size(25.dp)) {
            val d=size.minDimension;val stroke=d*.11f
            drawArc(powerColor,startAngle=-45f,sweepAngle=270f,useCenter=false,
                topLeft=Offset(d*.16f,d*.16f),size=Size(d*.68f,d*.68f),style=Stroke(stroke,cap=StrokeCap.Round))
            drawLine(powerColor,Offset(d*.5f,d*.08f),Offset(d*.5f,d*.46f),stroke,cap=StrokeCap.Round)
        }
        Spacer(Modifier.size(10.dp));Text(label,style=HudType.heading(15.sp),color=palette.textPrimary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectionDetails(
    state: ConnectionState, serverName: String?, protocol: String?, connectedSinceMillis: Long?,
    pingMs: Int?, pingMeasured: Boolean, externalIP: String?,
) {
    val palette = LocalPalette.current
    val connected = state is ConnectionState.Connected
    val headlineText = when (state) {
        is ConnectionState.Connected -> L.t("Подключено", "Connected")
        is ConnectionState.Connecting -> L.t("Подключение", "Connecting")
        is ConnectionState.Failed -> L.t("Ошибка", "Error")
        is ConnectionState.Disconnected -> L.t("Не подключено", "Not connected")
    }
    val nodeText = serverName?.let { listOfNotNull(it, protocol?.takeIf(String::isNotBlank)).joinToString(" · ") }
    val caption = when (state) {
        is ConnectionState.Failed -> state.message
        is ConnectionState.Connecting -> L.t("устанавливаем защищённый канал", "establishing a secure channel")
        else -> nodeText ?: L.t("нажмите, чтобы включить", "tap to turn on")
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text = headlineText, style = HudType.hero(18.sp), color = if (state is ConnectionState.Failed) palette.bad else palette.textPrimary)
        Text(text = caption, style = HudType.body(13.sp), color = palette.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if ((state is ConnectionState.Connecting || state is ConnectionState.Failed) && nodeText != null) {
            Text(text = nodeText, style = HudType.body(13.sp), color = palette.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp), maxItemsInEachRow = 2) {
            StatPill(label = L.t("время", "time")) {
                if (connected && connectedSinceMillis != null) UptimeText(connectedSinceMillis, palette.textPrimary)
                else Text("—", style = HudType.code(13.sp), color = palette.textPrimary)
            }
            StatPill(label = L.t("пинг", "ping")) {
                val pingColor = pingMs?.let { when (PingQuality.of(it)) {
                    PingQuality.GOOD -> palette.goodText
                    PingQuality.FAIR -> palette.warnText
                    PingQuality.POOR -> palette.badText
                } } ?: palette.textSecondary
                val pingText = if (pingMs != null) "$pingMs ${L.t("мс", "ms")}" else if (pingMeasured) L.t("Н/Д", "N/A") else "—"
                Text(pingText, style = HudType.code(13.sp), color = pingColor, maxLines = 1)
            }
        }
        // Previously visible on the Home hero. Keep the actual external IP;
        // time and ping have the two compact chips in the new layout.
        if (connected && !externalIP.isNullOrBlank()) {
            Text("IP · $externalIP", style = HudType.code(11.sp), color = palette.textSecondary)
        }
    }
}

/** Existing glass style, with compact padding to fit two metrics on a phone. */
@Composable
private fun StatPill(label: String, valueContent: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val shape = cutRect(12.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(shape)
            .background(palette.glassFill(LocalOpaqueGlass.current))
            .border(1.dp, palette.glassEdge, shape)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        valueContent()
        Text(text = label, style = HudType.label(9.sp), color = palette.textSecondary)
    }
}

/**
 * Органическое "пятно" с мягким ореолом позади — форма и ореол
 * пересчитываются каждый кадр анимации, кешировать их как cutRect() не
 * имеет смысла. Единственный такой элемент на экране — лишняя перерисовка
 * тут не проблема.
 */
@Composable
private fun BlobConnectButton(connected: Boolean, connecting: Boolean, failed: Boolean, palette: Palette, outerSize: Dp, pressed: Boolean) {
    val infinite = rememberInfiniteTransition(label = "blob")

    // Все "часы" анимации теперь идут с ФИКСИРОВАННЫМ периодом, который
    // никогда не зависит от connecting/connected/failed. Раньше период и
    // диапазон каждого animateFloat пересчитывались по состоянию — при
    // смене состояния (например, тап на кнопку) Compose пересоздавал
    // анимацию с нуля, и текущее значение резко "прыгало" к начальному —
    // это и было причиной дёрганости. Теперь по состоянию плавно (через
    // animateFloatAsState) меняется только АМПЛИТУДА эффекта, а сами часы
    // тикают непрерывно и одинаково всегда.
    val breathePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "blob-breathe",
    )
    val haloPulsePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
        label = "blob-halo-pulse",
    )
    val gradientAngleDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "blob-gradient-angle",
    )
    val sheenAngleDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing)),
        label = "blob-sheen-angle",
    )
    val orbitAngleDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(850, easing = LinearEasing)),
        label = "blob-orbit",
    )
    val spinnerAngleDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing)),
        label = "blob-spinner",
    )

    // Состояние меняет только силу эффекта, и делает это плавным тюином —
    // никогда не сбрасывая часы выше. Это и убирает рывок при переключении
    // Disconnected → Connecting → Connected.
    val easing = tween<Float>(380, easing = FastOutSlowInEasing)
    val rotationAmplitude by animateFloatAsState(
        targetValue = if (failed) 1f else if (connecting) 8f else if (connected) 2f else 4f,
        animationSpec = easing,
        label = "amp-rotation",
    )
    val scaleAmplitude by animateFloatAsState(
        targetValue = if (failed) 0.015f else if (connecting) 0.075f else if (connected) 0.02f else 0.035f,
        animationSpec = easing,
        label = "amp-scale",
    )
    val wobble by animateFloatAsState(
        targetValue = if (failed) 0.3f else if (connecting) 1.35f else if (connected) 0.55f else 0.55f,
        animationSpec = easing,
        label = "amp-wobble",
    )
    val haloPulseAmplitude by animateFloatAsState(
        targetValue = if (failed) 0.10f else if (connecting) 0.26f else if (connected) 0.13f else 0.16f,
        animationSpec = easing,
        label = "amp-halo",
    )

    // Однократная вспышка искр в момент успешного подключения — не
    // бесконечный цикл мерцания, а короткий "выстрел" наружу и затухание.
    val sparkleProgress = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(connected) {
        if (connected) {
            sparkleProgress.snapTo(0f)
            scope.launch { sparkleProgress.animateTo(1f, animationSpec = tween(700, easing = LinearEasing)) }
        }
    }

    // AMOLED — настоящий чёрный экран, и кнопка на нём тоже должна быть
    // чёрной (не цветной), это и есть смысл AMOLED-темы. Раскраска
    // остаётся только для чёткой индикации подключения/ошибки.
    val amoledBlack = palette.id == "amoled" && !connected && !failed

    // Раньше ореол на AMOLED-теме всегда брал palette.accentStart (яркий
    // голубой) независимо от amoledBlack — само тело кнопки было чёрным,
    // но светящийся ореол вокруг него оставался синим, и кнопка визуально
    // читалась как "всё ещё синяя", а не чёрная. Теперь в состояниях
    // покоя/подключения на AMOLED ореол тоже нейтрально-тёмный.
    val haloColor = when {
        failed -> palette.bad
        amoledBlack -> Color(0xFF2A2A31)
        connected && palette.id == "holiday" -> palette.good
        else -> palette.accentStart
    }
    // Глиф обычно рисуется цветом фона экрана — так он читается на фоне
    // цветной заливки кнопки. Но на чёрной AMOLED-кнопке фон = чёрный, и
    // такой глиф был бы не виден — на это время берём светлый цвет текста.
    val glyphColor = if (amoledBlack) palette.textPrimary else palette.onAccent ?: palette.background
    val orbitColor = if (connected) palette.good else palette.accentStart

    val scaling = outerSize.value / 208f
    val opaqueDepth = LocalOpaqueGlass.current

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(outerSize)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val haloRadius = size.minDimension / 2f * (1.05f + haloPulseAmplitude * sin(haloPulsePhase))
            drawCircle(
                brush = Brush.radialGradient(
                    0f to haloColor.copy(alpha = 0.85f),
                    0.55f to haloColor.copy(alpha = 0.50f),
                    1f to haloColor.copy(alpha = 0f),
                    center = center,
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = center,
            )

            val blobRadius = size.minDimension / 2f * 0.60f

            val gradAngleRad = Math.toRadians(gradientAngleDeg.toDouble())
            val gradDx = cos(gradAngleRad).toFloat()
            val gradDy = sin(gradAngleRad).toFloat()
            val gradStart = Offset(center.x - gradDx * blobRadius, center.y - gradDy * blobRadius)
            val gradEnd = Offset(center.x + gradDx * blobRadius, center.y + gradDy * blobRadius)
            val fillBrush = when {
                failed -> Brush.linearGradient(listOf(palette.bad, palette.bad), start = gradStart, end = gradEnd)
                connected -> Brush.linearGradient(listOf(palette.good, palette.connectedAccentEnd ?: palette.accentEnd), start = gradStart, end = gradEnd)
                amoledBlack -> Brush.linearGradient(listOf(Color(0xFF0D0D10), Color(0xFF000000)), start = gradStart, end = gradEnd)
                else -> Brush.linearGradient(listOf(palette.accentStart, palette.accentEnd), start = gradStart, end = gradEnd)
            }

            val scaleFactor = 1f + scaleAmplitude * sin(breathePhase)
            rotate(degrees = rotationAmplitude * sin(breathePhase)) {
                scale(scaleFactor) {
                    val blobPath = buildBlobPath(center, blobRadius, phase = breathePhase, wobble = wobble)
                    drawPath(blobPath, brush = fillBrush)

                    // Мягкий обходящий блик — обрезан по форме пятна через
                    // clipPath, поэтому всегда остаётся внутри "капли".
                    // На чёрной AMOLED-кнопке он же даёт лёгкий "глянцевый"
                    // отблеск вместо статичной матовой заливки.
                    clipPath(blobPath) {
                        val sheenAngleRad = Math.toRadians(sheenAngleDeg.toDouble())
                        val sheenCenter = Offset(
                            center.x + blobRadius * 0.38f * cos(sheenAngleRad).toFloat(),
                            center.y + blobRadius * 0.38f * sin(sheenAngleRad).toFloat(),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color.White.copy(alpha = if (amoledBlack) 0.16f else 0.22f),
                                1f to Color.White.copy(alpha = 0f),
                                center = sheenCenter,
                                radius = blobRadius * 0.75f,
                            ),
                            radius = blobRadius * 0.75f,
                            center = sheenCenter,
                        )
                    }
                    if (!opaqueDepth) {
                        val lighting = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.20f), .43f to Color.Transparent,
                            .62f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.22f),
                            startY = center.y - blobRadius, endY = center.y + blobRadius,
                        )
                        clipPath(blobPath) { drawRect(lighting) }
                        drawPath(blobPath, brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = .24f), .55f to Color.White.copy(alpha = .07f),
                            1f to Color.Black.copy(alpha = .19f), startY = center.y - blobRadius, endY = center.y + blobRadius,
                        ), style = Stroke(.9.dp.toPx()))
                        if (pressed) drawPath(blobPath, Color.Black.copy(alpha = .08f))
                    }
                }
            }

            // Символ внутри — неподвижен по позиции и размеру, реагирует
            // только сменой формы по фазе (питание / загрузка / галочка /
            // крест), не участвует в повороте/масштабе тела пятна.
            drawPhaseGlyph(
                center = center,
                radius = blobRadius,
                color = glyphColor,
                connecting = connecting,
                connected = connected,
                failed = failed,
                spinAngleDeg = spinnerAngleDeg,
            )

            if (connecting) {
                // ВАЖНО: угол орбиты используется напрямую, без умножения
                // на коэффициент скорости — раньше здесь стояло
                // "orbitAngleDeg * 1.6", и из-за этого умножения угол
                // переставал быть периодичным ровно на границе цикла
                // анимации (0°/360°), что и давало заметный "скачок" точек
                // каждые ~1.3 секунды. Скорость орбиты регулируется только
                // периодом самих часов (см. orbitAngleDeg выше).
                val orbitRadius = blobRadius + (26.dp * scaling).toPx()
                val dotRadius = (4.dp * scaling).toPx()
                repeat(3) { index ->
                    val orbitAngleRad = Math.toRadians((orbitAngleDeg + index * 120f).toDouble())
                    val cx = center.x + orbitRadius * cos(orbitAngleRad).toFloat()
                    val cy = center.y + orbitRadius * sin(orbitAngleRad).toFloat()
                    drawCircle(color = orbitColor, radius = dotRadius, center = Offset(cx, cy))
                }
            }

            if (sparkleProgress.value > 0f && sparkleProgress.value < 1f) {
                val burst = sparkleProgress.value
                val fade = 1f - burst
                val travel = blobRadius + (30.dp * scaling).toPx() * burst
                val sparkleAngles = listOf(-70f, 20f, 130f, 205f)
                sparkleAngles.forEach { sparkleAngleDeg ->
                    val sparkleAngleRad = Math.toRadians(sparkleAngleDeg.toDouble())
                    val sx = center.x + travel * cos(sparkleAngleRad).toFloat()
                    val sy = center.y + travel * sin(sparkleAngleRad).toFloat()
                    drawCircle(
                        color = Color.White.copy(alpha = fade * 0.9f),
                        radius = ((2f + 2f * burst).dp * scaling).toPx(),
                        center = Offset(sx, sy),
                    )
                }
            }
        }
    }
}

/** Точки органического контура соединяются гладкими квадратичными кривыми
 *  через середины отрезков (классический приём построения "блоб"-формы),
 *  а не прямыми линиями — так контур всегда гладкий, без единого острого
 *  угла, как в согласованном эскизе (CSS border-radius blob). */
private fun buildBlobPath(center: Offset, baseRadius: Float, phase: Float, wobble: Float): Path {
    val points = 20
    val pts = ArrayList<Offset>(points)
    for (i in 0 until points) {
        val theta = (i.toFloat() / points) * (2f * PI.toFloat())
        // ВАЖНО: множитель у phase здесь обязан быть ЦЕЛЫМ числом. phase —
        // это зацикленные "часы" с периодом ровно 2π (RepeatMode.Restart),
        // поэтому sin(... + phase) и sin(... - phase) сами по себе идеально
        // бесшовны на стыке цикла. Но если умножить phase на НЕцелый
        // коэффициент (здесь раньше стояло 1.4f), то к моменту, когда phase
        // допрыгивает до 2π и мгновенно сбрасывается на 0, сам множитель
        // "phase * 1.4" не возвращается к тому же значению по модулю 2π —
        // контур пятна заметно "дёргался" ровно раз за цикл дыхания. Любое
        // целое (2f, как сейчас, -1f, 3f и т.д.) сохраняет периодичность.
        val r = baseRadius * (
            1f +
                wobble * 0.11f * sin(3f * theta + phase) +
                wobble * 0.06f * sin(5f * theta - phase * 2f)
            )
        pts.add(Offset(center.x + r * cos(theta), center.y + r * sin(theta)))
    }

    val path = Path()
    val first = pts[0]
    val last = pts[points - 1]
    path.moveTo((last.x + first.x) / 2f, (last.y + first.y) / 2f)
    for (i in 0 until points) {
        val cur = pts[i]
        val next = pts[(i + 1) % points]
        val midX = (cur.x + next.x) / 2f
        val midY = (cur.y + next.y) / 2f
        path.quadraticTo(cur.x, cur.y, midX, midY)
    }
    path.close()
    return path
}

/** Глиф внутри кнопки — по фазе: классический значок питания в покое
 *  (кольцо с разрывом сверху + риска), та же дуга во время подключения,
 *  но вращается как спиннер, галочка при успехе, крестик при ошибке.
 *  Простые обводки вместо экспериментальной заливной формы — надёжнее и
 *  привычнее читаются на маленьком размере. Рисуется отдельно от тела
 *  пятна и не участвует в его повороте/масштабе — положение и размер
 *  символа всегда стабильны. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPhaseGlyph(
    center: Offset,
    radius: Float,
    color: Color,
    connecting: Boolean,
    connected: Boolean,
    failed: Boolean,
    spinAngleDeg: Float,
) {
    val glyphRadius = radius * 0.38f
    val strokeWidth = glyphRadius * 0.26f

    when {
        connecting -> {
            rotate(degrees = spinAngleDeg, pivot = center) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 260f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    topLeft = Offset(center.x - glyphRadius, center.y - glyphRadius),
                    size = Size(glyphRadius * 2f, glyphRadius * 2f),
                )
            }
        }
        connected -> {
            val checkPath = Path().apply {
                moveTo(center.x - glyphRadius * 0.55f, center.y + glyphRadius * 0.05f)
                lineTo(center.x - glyphRadius * 0.1f, center.y + glyphRadius * 0.5f)
                lineTo(center.x + glyphRadius * 0.65f, center.y - glyphRadius * 0.45f)
            }
            drawPath(
                checkPath,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
            )
        }
        failed -> {
            val a = glyphRadius * 0.5f
            drawLine(
                color = color,
                start = Offset(center.x - a, center.y - a),
                end = Offset(center.x + a, center.y + a),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(center.x + a, center.y - a),
                end = Offset(center.x - a, center.y + a),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
        else -> {
            // Классический значок питания: разрыв кольца СВЕРХУ (по
            // 35 градусов в обе стороны от 12 часов), и риска идёт ровно
            // через этот разрыв. Раньше здесь стоял startAngle = -235f —
            // при sweepAngle = 290f разрыв получался не сверху, а СНИЗУ
            // кольца (около 6 часов), а риска рисовалась сверху и ни с
            // чем не совпадала: выходил почти сплошной круг с торчащей
            // палочкой, а не узнаваемый символ питания. startAngle = -55f
            // с тем же sweepAngle даёт разрыв ровно там, где риска.
            drawArc(
                color = color,
                startAngle = -55f,
                sweepAngle = 290f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                topLeft = Offset(center.x - glyphRadius, center.y - glyphRadius),
                size = Size(glyphRadius * 2f, glyphRadius * 2f),
            )
            drawLine(
                color = color,
                start = Offset(center.x, center.y - glyphRadius * 1.25f),
                end = Offset(center.x, center.y - glyphRadius * 0.15f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}
@Composable
private fun UptimeText(sinceMillis: Long?, color: Color) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sinceMillis) {
        while (sinceMillis != null) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val text = sinceMillis?.let { formatUptime(now - it) } ?: "--:--"
    Text(text = text, style = HudType.code(13.sp), color = color)
}

internal fun formatUptime(elapsedMillis: Long): String {
    val totalSeconds = (elapsedMillis / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}
