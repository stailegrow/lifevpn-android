package com.stailegrow.lifevpn.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp

/** Soft depth outside the rounded silhouette only. Native elevation shadows
 * can visibly darken the inset rim behind a translucent layer; the difference
 * clip here guarantees the entire interior is free of a shadow mask. */
internal fun Modifier.glassOuterShadow(corner: Dp, softness: Dp, opacity: Float): Modifier = drawWithCache {
    val radius = corner.toPx().coerceAtMost(minOf(size.width,size.height)/2f)
    val blur = softness.toPx()
    val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero,size),CornerRadius(radius))) }
    onDrawWithContent {
        clipPath(outline, ClipOp.Difference) {
            // Six low-opacity nested layers approximate a soft spot shadow
            // without any offscreen bitmap, per-frame allocations or inside tint.
            for (step in 6 downTo 1) {
                val grow = blur * step / 6f
                drawRoundRect(color=Color.Black.copy(alpha=opacity * (7-step)/31f),
                    topLeft=Offset(-grow, blur*.28f-grow),size=Size(size.width+2f*grow,size.height+2f*grow),
                    cornerRadius=CornerRadius(radius+grow))
            }
        }
        drawContent()
    }
}
