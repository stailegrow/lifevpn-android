package com.stailegrow.lifevpn.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.*

internal data class SnowParticle(val x:Double,val y:Double,val radius:Double,val alpha:Double,val flake:Boolean)
internal fun snowCount(widthDp:Double,heightDp:Double)=(24*widthDp*heightDp/372000).roundToInt().coerceIn(18,28)
private fun fract(x:Double)=x-floor(x)
internal fun snowParticle(i:Int,widthDp:Double,heightDp:Double,phase:Double,frozen:Boolean):SnowParticle {
    val k=i+1.0;val origin=fract(k*.61803398875);val lane=fract(k*.7548776662)
    val period=32+24*fract(k*.41421356237)
    val y=fract(origin+phase/period)*(heightDp+20)-10
    val x=lane*widthDp+(6+8*fract(k*.232051))*sin(phase*2*PI/(8+6*fract(k*.271828))+k)
    val flake=(i+1)%5==0
    val radius=if(flake)3.2+1.3*fract(k*.723606798) else .9+1.5*fract(k*.723606798)
    val alpha=(.20+.18*fract(k*.38196601125))*(if(frozen).58 else 1.0)
    return SnowParticle(x,y,radius,alpha,flake)
}

/** Holiday-only layer; called by the existing background canvas, no timer or input target. */
internal fun DrawScope.drawHolidaySnow(phase:Double,frozen:Boolean) {
    val w=size.width/density.toDouble();val h=size.height/density.toDouble()
    repeat(snowCount(w,h)){i->
        val p=snowParticle(i,w,h,phase,frozen)
        val center=Offset(p.x.dp.toPx(),p.y.dp.toPx());val radius=p.radius.dp.toPx();val color=Color.White.copy(alpha=p.alpha.toFloat())
        if(!p.flake){drawCircle(color,radius,center)}else{
            val stroke=.65.dp.toPx()
            repeat(6){arm->
                val theta=arm*PI/3
                fun polar(r:Float,a:Double)=Offset((r*cos(a)).toFloat(),(r*sin(a)).toFloat())
                val tip=center+polar(radius,theta)
                drawLine(color,center,tip,stroke,StrokeCap.Round)
                val fork=center+polar(radius*.65f,theta)
                for(direction in listOf(-1,1)){
                    val twig=fork+polar(radius*.31f,theta+direction*PI/2.5)
                    drawLine(color,fork,twig,stroke,StrokeCap.Round)
                }
            }
        }
    }
}
