package com.stailegrow.lifevpn.ui

/** Geometry is expressed in the *available window*, not physical display size. */
internal enum class NavMode { BOTTOM, RAIL, BOOK, TABLETOP }
internal enum class FoldAxis { VERTICAL, HORIZONTAL }
internal data class FoldGap(val axis: FoldAxis, val start: Float, val end: Float)
internal data class WindowRegion(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right get() = left + width
    val bottom get() = top + height
}
internal enum class PresentationKind { PHONE, COVER, PORTRAIT, LANDSCAPE, BOOK, TABLETOP }
/** For occluding hinges, the home stage has explicit safe panes. Their
 * contents never share the physical gap; non-folded layouts use one stack. */
internal data class ScreenPresentation(val kind:PresentationKind=PresentationKind.PHONE,
    val firstExtent:Float=0f,val gap:Float=0f,val secondExtent:Float=0f) {
    val legacyPhone get()=kind==PresentationKind.PHONE
    val cover get()=kind==PresentationKind.COVER
    val tablet get()=kind==PresentationKind.PORTRAIT || kind==PresentationKind.LANDSCAPE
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
    val presentation:PresentationKind,
)
internal fun adaptiveWindow(width: Float, height: Float, fold: FoldGap? = null): AdaptiveWindowPlan {
    val full=WindowRegion(0f,0f,width.coerceAtLeast(0f),height.coerceAtLeast(0f))
    var region=full;var navigation:WindowRegion?=null;var separated:NavMode?=null
    // Keep 6dp beyond each hardware edge, including a zero-width hinge.
    if(fold!=null) {
        val extent=if(fold.axis==FoldAxis.VERTICAL)full.width else full.height
        if(fold.start>0f && fold.end<extent && fold.end>=fold.start) {
            val a=(fold.start-6f).coerceAtLeast(0f);val b=(fold.end+6f).coerceAtMost(extent)
            if(fold.axis==FoldAxis.VERTICAL) {
                val left=WindowRegion(0f,0f,a,full.height);val right=WindowRegion(b,0f,full.width-b,full.height)
                if(left.width>=240f&&right.width>=280f){navigation=left;region=right;separated=NavMode.BOOK}
                else region=if(left.width>=right.width)left else right
            } else {
                val top=WindowRegion(0f,0f,full.width,a);val bottom=WindowRegion(0f,b,full.width,full.height-b)
                if(top.height>=220f&&bottom.height>=220f&&full.width>=280f){navigation=top;region=bottom;separated=NavMode.TABLETOP}
                else region=if(bottom.height>=top.height)bottom else top
            }
        }
    }
    val w=region.width
    val nav=separated?:if(w>=600f && w>region.height*1.10f)NavMode.RAIL else NavMode.BOTTOM
    val presentation=when(nav){NavMode.BOOK->PresentationKind.BOOK;NavMode.TABLETOP->PresentationKind.TABLETOP;NavMode.RAIL->PresentationKind.LANDSCAPE;else->when{w<320f->PresentationKind.COVER;w<600f->PresentationKind.PHONE;else->PresentationKind.PORTRAIT}}
    val margin=when{w<320f->10f;presentation==PresentationKind.BOOK->12f;w>=840f->24f;else->20f}
    val navWidthRegion=if(nav==NavMode.BOOK)navigation!!.width else w
    val navMargin=minOf(if(navWidthRegion<320f)4f else 14f,((navWidthRegion-240f)/2f).coerceAtLeast(0f))
    val navWidth=minOf(440f,(navWidthRegion-navMargin*2f).coerceAtLeast(0f))
    val rail=if(nav==NavMode.RAIL)if(w<840f||region.height<500f)72f else if(w<1100f)168f else 184f else 0f
    val maxContent=if(nav==NavMode.RAIL)900f else if(presentation==PresentationKind.PORTRAIT)620f else 900f
    val contentWidth=(w-rail-margin*2f).coerceAtLeast(0f).coerceAtMost(maxContent)
    return AdaptiveWindowPlan(nav,region,navigation,margin,navMargin,navWidth,rail,contentWidth,presentation)
}
internal fun moduleColumns(width:Float,fontScale:Float):Int=if(width>=if(fontScale>=1.3f)860f else 720f)2 else 1
