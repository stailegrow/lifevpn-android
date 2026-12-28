package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.ui.FoldGap
import com.stailegrow.lifevpn.ui.adaptiveWindow

internal val LocalAdaptiveFold = staticCompositionLocalOf<FoldGap?> { null }

/** Custom full-width dialog bodies use the measured *current dialog* bounds,
 * and fit one safe fold pane when an occluding/separating fold is present.
 * System permission dialogs remain managed by Android. */
@Composable
internal fun AdaptiveDialogFrame(content:@Composable (Modifier)->Unit) {
    val fold=LocalAdaptiveFold.current
    if(fold==null) {
        BoxWithConstraints(Modifier.fillMaxWidth().safeDrawingPadding().imePadding().padding(horizontal=12.dp,vertical=8.dp),contentAlignment=Alignment.Center) {
            content(Modifier.widthIn(max=560.dp).heightIn(max=maxHeight).fillMaxWidth())
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            val r=adaptiveWindow(maxWidth.value,maxHeight.value,fold).region
            Box(Modifier.offset(r.left.dp,r.top.dp).size(r.width.dp,r.height.dp).padding(horizontal=12.dp,vertical=8.dp),contentAlignment=Alignment.Center) {
                content(Modifier.widthIn(max=minOf(560f,(r.width-24f).coerceAtLeast(0f)).dp)
                    .heightIn(max=(r.height-16f).coerceAtLeast(0f).dp).fillMaxWidth())
            }
        }
    }
}
