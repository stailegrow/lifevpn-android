package com.stailegrow.lifevpn.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.core.CountryResolver
import com.stailegrow.lifevpn.core.CountryLabels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.stailegrow.lifevpn.core.PingQuality
import com.stailegrow.lifevpn.model.ProxyConfig
import com.stailegrow.lifevpn.model.Security
import com.stailegrow.lifevpn.model.Subscription
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.cutRect

/**
 * Разбор "флаг + имя" — Android-порт ServerRow.title(of:)/flag(of:) из
 * macOS Components.swift. Имена серверов на панелях обычно выглядят как
 * "🇳🇱 Netherlands #1": ведущие символы, которые не буква и не цифра,
 * считаются флагом, всё остальное — заголовком.
 */
fun extractTitle(displayName: String): String {
    val stripped = displayName.dropWhile { !it.isLetterOrDigit() }.trim()
    return stripped.ifEmpty { displayName }
}

/** Маленькая уголковая пилюля-лейбл — протокол/транспорт/security теги.
 *  color — переопределение акцентного цвета (по умолчанию — акцент темы):
 *  нужно для предупреждающих чипов вроде "INSECURE", которым не подходит
 *  обычный акцентный цвет темы. */
@Composable
fun Chip(text: String, filled: Boolean = false, color: Color? = null, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val accent = color ?: palette.accent
    val background = if (filled) accent.copy(alpha = 0.16f) else palette.glassFill(LocalOpaqueGlass.current)
    val textColor = if (filled) accent else palette.textSecondary

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50)
            )
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text = text.uppercase(), style = HudType.label(9.sp), color = textColor)
    }
}

/** Флаг страны (или заглушка) в маленькой рамке со срезанным углом. */
@Composable
fun FlagBadge(config: ProxyConfig, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val shape = cutRect(10.dp)
    val context = LocalContext.current.applicationContext
    val preview = LocalInspectionMode.current
    // Preview only: synthetic explicit names, no async access or actual profiles.
    val previewCountry = if (preview) (CountryLabels.classify(config.name) as? CountryLabels.Decision.Known)?.let { CountryResolver.Country(it.code, CountryResolver.Source.LABEL) } else null
    val changes by remember(config.address) { CountryResolver.changesFor(config.address) }.collectAsState(initial = 0L)
    val country by produceState<CountryResolver.Country?>(previewCountry, config.name, config.address, changes) {
        if (!preview) value = CountryResolver.resolved(context, config.name, config.address)
    }
    val code = country?.code
    fun loadFlag(c: String): ImageBitmap? = runCatching {
        context.assets.open("country-flags/${c.lowercase(java.util.Locale.ROOT)}.png").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
    }.getOrNull()
    val previewFlag = if (preview && code != null && code in CountryLabels.iso) remember(code) { loadFlag(code) } else null
    val flag by androidx.compose.runtime.key(code) {
        produceState<ImageBitmap?>(previewFlag, code) {
            if (!preview) {
                value = null
                if (code != null && code in CountryLabels.iso) value = withContext(Dispatchers.IO) { loadFlag(code) }
            }
        }
    }
    val label = country?.let { CountryLabels.display(it.code) + if (it.source == CountryResolver.Source.LABEL) L.t(" — метка узла", " — node label") else L.t(" — примерная страна входящего адреса", " — approximate ingress IP country") }
        ?: L.t("Страна неизвестна", "Unknown country")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(30.dp).clip(shape).background(palette.glassFill(LocalOpaqueGlass.current))
            .semantics { contentDescription = label },
    ) {
        flag?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.size(24.dp,18.dp).clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Fit) }
            ?: Text(text = code?.let(CountryLabels::emoji) ?: "🌐", fontSize = 15.sp)
    }
}

/**
 * Индикатор пинга с тремя состояниями (Core/ServerStore.swift держит
 * `[String: Int?]`, здесь то же самое через два параметра):
 *  - measured=false             → ещё не мерили, рисуем пусто;
 *  - measured=true, ms=null     → мерили, ответа нет — пустые бары + N/A;
 *  - measured=true, ms=значение → цветные бары по PingQuality + значение.
 */
@Composable
fun PingBadge(measured: Boolean, pingMs: Int?, modifier: Modifier = Modifier) {
    if (!measured) return
    val palette = LocalPalette.current

    val activeBars: Int
    val color: Color
    val label: String
    if (pingMs == null) {
        activeBars = 0
        color = palette.textSecondary
        label = L.t("Н/Д", "N/A")
    } else {
        val quality = PingQuality.of(pingMs)
        color = when (quality) {
            PingQuality.GOOD -> palette.goodText
            PingQuality.FAIR -> palette.warnText
            PingQuality.POOR -> palette.badText
        }
        activeBars = when (quality) {
            PingQuality.GOOD -> 3
            PingQuality.FAIR -> 2
            PingQuality.POOR -> 1
        }
        label = "$pingMs ${L.t("мс", "ms")}"
    }

    Row(verticalAlignment = Alignment.Bottom, modifier = modifier) {
        val heights = listOf(3.dp, 5.dp, 7.dp)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (i in 0..2) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(heights[i])
                        .background(if (i < activeBars) color else palette.cardBorder),
                )
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(text = label, color = color, style = HudType.code(10.sp))
    }
}

/**
 * Полоса трафика подписки — Android-аналог TrafficMeter из Components.swift.
 * С лимитом: цветная полоса заполнения + использовано/всего + процент
 * (красный, если больше 90%). Без лимита: точка-маркер + использовано + "∞".
 */
@Composable
fun TrafficMeter(subscription: Subscription, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val summary = subscription.trafficSummary ?: return
    val fraction = subscription.trafficFraction

    Column(modifier = modifier.fillMaxWidth()) {
        if (fraction != null) {
            val percent = (fraction * 100).toInt()
            val barColor = if (percent > 90) palette.bad else palette.accent
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = summary, color = palette.textSecondary, style = HudType.code(11.sp))
                Text(text = "$percent%", color = barColor, style = HudType.code(11.sp))
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.cardBorder),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.toFloat().coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(barColor),
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
                Spacer(Modifier.width(6.dp))
                Text(text = summary, color = palette.textSecondary, style = HudType.code(11.sp))
                Spacer(Modifier.width(4.dp))
                Text(text = "∞", color = palette.accent, style = HudType.code(11.sp))
            }
        }
    }
}

/**
 * Строка сервера в списке. Тап — только select() (Core/ServerStore.swift +
 * ConnectSlab разделены и на macOS: строка выбирает, отдельная панель
 * подключает/отключает) — саму connect/disconnect-логику дергает только
 * ConnectSlab, эта строка про неё вообще не знает.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServerRow(
    config: ProxyConfig,
    index: Int,
    isSelected: Boolean,
    isActive: Boolean,
    measured: Boolean,
    pingMs: Int?,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val shape = cutRect(18.dp)
    val title = remember(config.displayName) { extractTitle(config.displayName) }

    val opaque = LocalOpaqueGlass.current
    // Only the chosen location is raised. A concentric accent outline and
    // exterior shadow give it dimension without a second interior highlight.
    val selectionBorder = if (isSelected) {
        if (opaque) Modifier.border(2.dp, palette.accent, shape)
        else Modifier.border(1.7.dp, palette.accent.copy(alpha = if (palette.isDark) .80f else .90f), shape)
            .drawWithCache {
                val inset = 3.2.dp.toPx()
                val radius = (minOf(18.dp.toPx(),size.width/2f,size.height/2f)-inset).coerceAtLeast(0f)
                val edge = Brush.verticalGradient(0f to Color.White.copy(alpha = if (palette.isDark) .32f else .84f),
                    .5f to palette.accent.copy(alpha = .14f), 1f to Color.Black.copy(alpha = if (palette.isDark) .26f else .20f))
                onDrawWithContent {
                    drawContent()
                    if (size.width>inset*2 && size.height>inset*2) drawRoundRect(brush=edge,topLeft=Offset(inset,inset),
                        size=Size(size.width-2*inset,size.height-2*inset),cornerRadius=CornerRadius(radius),style=Stroke(.8.dp.toPx()))
                }
            }
    } else Modifier

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isSelected && !opaque) Modifier.glassOuterShadow(18.dp,6.dp,if(palette.isDark) .38f else .28f) else Modifier)
            .clip(shape)
            .background(if (isSelected) palette.glassFill(opaque) else Color.Transparent)
            .then(selectionBorder)
            .clickable(onClick = onSelect)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        val narrow = !LocalScreenPresentation.current.legacyPhone && maxWidth < (if(LocalDensity.current.fontScale>=1.3f) 284.dp else 244.dp)
        @Composable fun identity() {
            Text(text="%02d".format(index+1),style=HudType.code(11.sp),color=palette.textSecondary,modifier=Modifier.width(20.dp))
            androidx.compose.runtime.key(config.id,config.name,config.address) { FlagBadge(config) }
            Spacer(Modifier.width(10.dp))
        }
        @Composable fun name(modifier:Modifier=Modifier) {
            Text(text=title,style=HudType.body(14.sp),color=if(isActive)palette.accent else palette.textPrimary,modifier=modifier)
        }
        @Composable fun tags(modifier:Modifier=Modifier) {
            val items:@Composable ()->Unit={
                Chip(text=config.kind.rawValue,filled=true)
                Chip(text=config.transport.rawValue)
                if(config.security!=Security.NONE)Chip(text=config.security.rawValue)
                if(config.allowInsecure)Chip(text=L.t("небезопасно","insecure"),filled=true,color=palette.bad)
            }
            if(LocalScreenPresentation.current.legacyPhone)Row(modifier=modifier,horizontalArrangement=Arrangement.spacedBy(4.dp)){items()}
            else FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalArrangement=Arrangement.spacedBy(3.dp),modifier=modifier){items()}
        }
        @Composable fun metrics() {
            Column(horizontalAlignment=Alignment.End) {
                PingBadge(measured,pingMs)
                if(isActive)Text(L.t("Активен","Active"),style=HudType.label(9.sp),color=palette.accent,modifier=Modifier.padding(top=2.dp))
            }
        }
        @Composable fun delete() {
            if(onDelete!=null)IconButton(onClick=onDelete) {
                Text("✕",color=palette.textSecondary,style=HudType.body(14.sp),modifier=Modifier.semantics { contentDescription=L.t("Удалить сервер","Delete server") })
            }
        }
        if(narrow) {
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    identity();name(Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    tags(Modifier.weight(1f));Spacer(Modifier.width(4.dp));metrics();delete()
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                identity()
                Column(Modifier.weight(1f)) { name();tags(Modifier.padding(top=3.dp)) }
                Spacer(Modifier.width(8.dp));metrics()
                if(onDelete!=null)Spacer(Modifier.width(4.dp))
                delete()
            }
        }
    }
}
