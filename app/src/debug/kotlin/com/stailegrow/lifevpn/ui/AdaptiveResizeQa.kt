package com.stailegrow.lifevpn.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.stailegrow.lifevpn.core.ConnectionState
import com.stailegrow.lifevpn.model.ProxyConfig
import com.stailegrow.lifevpn.model.Security
import com.stailegrow.lifevpn.ui.components.*
import com.stailegrow.lifevpn.ui.theme.*

/** Host renderer only. Fake connection and selection are intentionally held
 * inside the movable real screen, not global stores; re-creating the screen
 * at a breakpoint would reset them and fail this proof. No VPN start/stop. */
@Preview(name="Resize fold/unfold state QA",widthDp=1280,heightDp=760)
@Composable private fun ResizeStateQa() {
    LifeVpnPaletteTheme(Palette.holiday) {
        Surface(Modifier.fillMaxSize(),color=Palette.holiday.background) {
            var width by remember{mutableStateOf(280)}
            var fold by remember{mutableStateOf<FoldGap?>(null)}
            var result by remember{mutableStateOf("QA NOT_RUN")}
            var selected by remember{mutableStateOf("")}
            var fakeConnection by remember{mutableStateOf("")}
            var startStopCalls by remember{mutableIntStateOf(0)}
            val observedIdentities=remember{mutableSetOf<Any>()}
            var tab by remember{mutableStateOf(AppTab.HOME)}
            val root=LocalView.current as RootForTest
            val a=remember{ProxyConfig(id="sample-a",name="🇩🇪 Example A",address="a.example.invalid",security=Security.REALITY)}
            val b=remember{ProxyConfig(id="sample-b",name="🇫🇮 Example B",address="b.example.invalid",security=Security.REALITY)}
            Box(Modifier.fillMaxSize()) {
                AdaptiveAppFrame(tab,{tab=it},true,{},modifier=Modifier.width(width.dp).height(680.dp),fold=fold) {
                    val identity=remember{Any()}
                    var selectedNode by remember{mutableStateOf(a.id)}
                    val connection=remember{ConnectionState.Connected}
                    SideEffect {
                        observedIdentities.add(identity)
                        selected=selectedNode
                        fakeConnection=connection.javaClass.simpleName
                    }
                    Column(Modifier.fillMaxSize()) {
                        Text("SYNTHETIC CONNECTED / SELECTED $selectedNode",color=Color.White)
                        ConnectSlab(connection,a.displayName,"192.0.2.1",null,{startStopCalls++},pingMs=42,pingMeasured=true)
                        ServerRow(b,1,selectedNode==b.id,false,true,65,{selectedNode=b.id},null)
                    }
                }
                Text(result,color=Color.White,modifier=Modifier.align(Alignment.BottomCenter))
            }
            LaunchedEffect(Unit) {
                result=runCatching {
                    suspend fun settle(){repeat(2){withFrameNanos{}};root.measureAndLayoutForTest()}
                    settle()
                    fun clickContaining(text:String):Boolean=root.semanticsOwner.getAllSemanticsNodes(mergingEnabled=true).any{n->
                        val cfg=n.config
                        cfg.getOrNull(SemanticsProperties.Text)?.any{it.text.contains(text)}==true && cfg.getOrNull(SemanticsActions.OnClick)?.action?.invoke()==true
                    }
                    check(clickContaining("Example B")){"select action unavailable"};settle();check(selected==b.id){"selection did not change: $selected"}
                    val stages=listOf(672 to null,720 to FoldGap(FoldAxis.VERTICAL,350f,370f),1280 to null,360 to null)
                    for((w,f) in stages){width=w;fold=f;settle();check(selected==b.id){"selection reset at $w"};check(fakeConnection=="Connected"){"connection reset at $w"};check(observedIdentities.size==1){"screen recreated at $w"};check(startStopCalls==0){"unexpected toggle at $w"}}
                    "QA PASS: 280 → 672 → book → 1280 → 360; selected B, CONNECTED, identity 1, toggle 0"
                }.getOrElse{"QA FAIL: "+it.message}
            }
        }
    }
}
