package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.ui.theme.HudType
import com.stailegrow.lifevpn.ui.theme.LocalPalette
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.cutRect

/**
 * HudCard — мягкая стеклянная панель прежней формы (cutRect) с тонким
 * двойным тонким краем, мягкой тенью и полупрозрачной заливкой. Диалоги остаются непрозрачными.
 * Заголовок — просто аккуратная надпись капсом, без префикса "// " и без
 * разделительной линии, тем же языком, что подпись "Серверы" в референсном
 * макете Life VPN.
 *
 * Карточка сама никогда не задаёт себе фиксированную ширину — снаружи
 * всегда fillMaxWidth (или weight в Row), высота считается по контенту.
 */
@Composable
fun HudCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    innerPadding: PaddingValues = PaddingValues(16.dp),
    // Диалоги (например, добавление сервера/подписки) сидят поверх
    // анимированного живого фона и системного затемнения диалога сразу —
    // обычная полупрозрачная заливка карточки в этом случае выглядела
    // "грязной"/просвечивающей и почти нечитаемой. solid=true даёт
    // непрозрачную заливку тем же цветом — для модальных окон.
    solid: Boolean = false,
    emphasizedModule: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = LocalPalette.current
    val shape = cutRect(20.dp)
    val opaque = solid || LocalOpaqueGlass.current
    val backgroundColor = palette.glassFill(opaque)
    // Module chrome only, not the controls nested inside this card. Both
    // strokes are drawn inside the existing outline; no padding or size changes.
    val outerEdge = Color.White.copy(alpha = if (palette.isDark) 0.29f else 0.90f)
    val innerTop = Color.White.copy(alpha = if (palette.isDark) 0.28f else 0.94f)
    val innerMiddle = if (palette.isDark) Color.White.copy(alpha = 0.11f) else palette.textPrimary.copy(alpha = 0.08f)
    val innerBottom = if (palette.isDark) Color.White.copy(alpha = 0.065f) else palette.textPrimary.copy(alpha = 0.16f)
    val decoration = when {
        solid -> Modifier // retain the established opaque modal surface
        !emphasizedModule -> if (opaque) Modifier else Modifier.border(1.dp, palette.glassEdge, shape)
        opaque -> Modifier.border(1.dp, palette.textSecondary.copy(alpha = 0.70f), shape)
        else -> Modifier.border(1.7.dp, outerEdge, shape).drawWithCache {
            // The stroke is centered on its path; .8/2 added to the 3.15dp inset.
            // Radius decreases by exactly that centerline inset, including corners.
            val inset = 3.55.dp.toPx()
            val width = 0.8.dp.toPx()
            val radius = (minOf(20.dp.toPx(), size.width / 2f, size.height / 2f) - inset).coerceAtLeast(0f)
            val innerBrush = Brush.verticalGradient(0f to innerTop, .50f to innerMiddle, 1f to innerBottom)
            val lighting = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (palette.isDark) 0.045f else 0.11f),
                .36f to Color.Transparent, .67f to Color.Transparent,
                1f to Color.Black.copy(alpha = if (palette.isDark) 0.07f else 0.045f),
            )
            onDrawWithContent {
                drawRect(lighting)
                drawContent()
                if (size.width > inset * 2 && size.height > inset * 2) drawRoundRect(
                    brush = innerBrush,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width),
                )
            }
        }
    }

    Column(
        modifier = modifier
            .then(if (opaque || !emphasizedModule) Modifier else Modifier.shadow(9.dp, shape = shape, clip = false,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.29f else 0.13f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.29f else 0.13f)))
            .clip(shape)
            .background(backgroundColor)
            .then(decoration)
            .fillMaxWidth(),
    ) {
        if (title != null) {
            Text(
                text = title.uppercase(),
                style = HudType.label(11.sp).copy(letterSpacing = 0.06.em),
                color = palette.textSecondary,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, start = 16.dp, end = 16.dp, bottom = 4.dp),
            )
        }
        Column(modifier = Modifier.fillMaxWidth().padding(innerPadding)) {
            content()
        }
    }
}
