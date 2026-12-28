package com.stailegrow.lifevpn.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stailegrow.lifevpn.core.L
import com.stailegrow.lifevpn.ui.theme.*

/** Explicit opt-in; no permission, QR read, network or send until clicked.
 * Identical button is used in wide/compact/fold semantic preview fixtures. */
@Composable
internal fun TvPairingEntryButton(onClick:()->Unit,modifier:Modifier=Modifier) {
    val palette=LocalPalette.current
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    Box(modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        Box(Modifier.widthIn(max=480.dp).fillMaxWidth().heightIn(min=56.dp)
            .lifeButtonSurface(cutRect(14.dp),palette.glassFill(LocalOpaqueGlass.current),accented=false,pressed=pressed)
            .clickable(interactionSource=interaction,indication=null,role=Role.Button,onClick=onClick)
            .padding(horizontal=12.dp,vertical=4.dp),contentAlignment=Alignment.Center) {
            Text(L.t("Передать подписку на ТВ","Send subscription to TV"),style=HudType.label(12.sp),color=palette.textPrimary,textAlign=TextAlign.Center)
        }
    }
}
