package com.stailegrow.lifevpn.ui

/** Geometry is expressed in the *available window*, not physical display size.
 * This keeps split-screen, desktop mode and foldables on the same rules. */
internal enum class NavMode { BOTTOM, RAIL, BOOK }
internal enum class FoldAxis { VERTICAL, HORIZONTAL }
internal data class FoldGap(val axis: FoldAxis, val start: Float, val end: Float)
internal data class WindowRegion(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right get() = left + width
    val bottom get() = top + height
}
internal data class AdaptiveWindowPlan(
    val nav: NavMode,
    val region: WindowRegion,
    val navigation: WindowRegion? = null,
    val contentMargin: Float,
    val navMargin: Float,
    val bottomNavWidth: Float,
    val railWidth: Float,
    val contentWidth: Float,
)

internal fun adaptiveWindow(width: Float, height: Float, fold: FoldGap? = null): AdaptiveWindowPlan {
    val full = WindowRegion(0f, 0f, width.coerceAtLeast(0f), height.coerceAtLeast(0f))
    var region = full
    var navigation: WindowRegion? = null
    // Keep an extra 6dp on each side of a separating fold, including a zero-
    // width crease. Nonseparating transparent flat folds are ignored upstream.
    if (fold != null) {
        val extent = if (fold.axis == FoldAxis.VERTICAL) full.width else full.height
        if (fold.start >= 0f && fold.end <= extent && fold.end >= fold.start && fold.start > 0f && fold.end < extent) {
            val a = (fold.start - 6f).coerceAtLeast(0f)
            val b = (fold.end + 6f).coerceAtMost(extent)
            if (fold.axis == FoldAxis.VERTICAL) {
                val left = WindowRegion(0f, 0f, a, full.height)
                val right = WindowRegion(b, 0f, full.width - b, full.height)
                if (left.width >= 240f && right.width >= 280f) {
                    navigation = left
                    region = right
                } else region = if (left.width >= right.width) left else right
            } else {
                val top = WindowRegion(0f, 0f, full.width, a)
                val bottom = WindowRegion(0f, b, full.width, full.height - b)
                // A tabletop fold never has actions straddling its hinge.
                region = if (bottom.height >= top.height) bottom else top
            }
        }
    }
    val w = region.width
    val nav = when {
        navigation != null -> NavMode.BOOK
        w >= 840f || (w >= 600f && region.height < 500f) -> NavMode.RAIL
        else -> NavMode.BOTTOM
    }
    val margin = when { w < 320f -> 10f; w >= 840f -> 24f; else -> 20f }
    // Cover screens keep the five 48dp cells and enough flat rail for
    // the same true-circle active droplet; do not artificially pinch it.
    val outerNav = minOf(if(w<320f)4f else 14f, ((w - 240f) / 2f).coerceAtLeast(0f))
    val navWidth = minOf(440f, (w - outerNav * 2f).coerceAtLeast(0f))
    val rail = if (nav == NavMode.RAIL) if(region.height < 500f) 72f else 92f else 0f
    val contentWidth = (w - rail - margin*2f).coerceAtLeast(0f).coerceAtMost(1112f)
    return AdaptiveWindowPlan(nav, region, navigation, margin, outerNav, navWidth, rail, contentWidth)
}

internal fun useSplitHome(width: Float, height: Float = Float.POSITIVE_INFINITY, fontScale:Float=1f): Boolean =
    width >= 620f || (width >= 500f && height < 440f && fontScale < 1.3f)
internal fun homePaneWidths(width: Float): Pair<Float, Float> {
    val leading = ((width - 16f) * .40f).coerceIn(if(width<620f)240f else 280f, 460f)
    return leading to (width - leading - 16f).coerceAtLeast(0f)
}
internal fun moduleColumns(width: Float, fontScale:Float): Int = if (width >= if (fontScale >= 1.3f) 860f else 720f) 2 else 1
