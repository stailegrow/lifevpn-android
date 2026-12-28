package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.ui.theme.LocalOpaqueGlass
import com.stailegrow.lifevpn.ui.theme.LocalPalette

/** Surface for already-filled action controls only; no new wrapping or hit-target change. */
@Composable
internal fun Modifier.lifeButtonSurface(shape: Shape, fill: Color, accented: Boolean, pressed: Boolean): Modifier {
    val palette = LocalPalette.current
    val opaque = LocalOpaqueGlass.current
    if (opaque) return clip(shape).background(fill)
    val top = if (accented) .16f else if (palette.isDark) .10f else .28f
    val bottom = if (accented) .14f else .055f
    return shadow(3.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .14f), spotColor = Color.Black.copy(alpha = .20f))
        .clip(shape).background(fill)
        .drawWithCache {
            val lighting = Brush.verticalGradient(0f to Color.White.copy(alpha = top), .40f to Color.Transparent, .65f to Color.Transparent, 1f to Color.Black.copy(alpha = bottom))
            onDrawWithContent { drawRect(lighting); if (pressed) drawRect(Color.Black.copy(alpha = .07f)); drawContent() }
        }
        .border(.8.dp, Brush.verticalGradient(0f to Color.White.copy(alpha = if (palette.isDark) .28f else .80f), .5f to Color.White.copy(alpha = .10f), 1f to Color.Black.copy(alpha = .16f)), shape)
}
