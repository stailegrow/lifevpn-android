package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class BottomNavTest {
    @Test fun comparisonGeometryKeepsHitTargetsAndCircleAligned() {
        for(width in listOf(280f,350f,640f)) for(geometry in NavGeometry.entries) {
            val inset=navGeometryInset(width,geometry)
            val spacing=(width-2f*inset)/5f
            assertTrue(spacing>=48f)
            assertEquals(width/2f,navGeometryCenter(width,2f,geometry),.001f)
            for(i in 0..3)assertEquals(spacing,navGeometryCenter(width,i+1f,geometry)-navGeometryCenter(width,i.toFloat(),geometry),.001f)
            assertEquals(1f,navIconLift(0f,width,geometry),.001f)
            assertEquals(navGeometryCenter(width,0f,geometry),width-navGeometryCenter(width,4f,geometry),.001f)
        }
        assertEquals(24f,navCircleRadius(350f,NavGeometry.SMALLER_CIRCLE),.001f)
        assertEquals(26f,navCircleRadius(350f,NavGeometry.CLOSER_ICONS),.001f)
        assertTrue(navGeometryCenter(350f,0f,NavGeometry.CLOSER_ICONS)>navGeometryCenter(350f,0f,NavGeometry.STANDARD))
    }

    @Test fun enlargedBarAndGlyphPreserveInteriorMidpointAndHitTargetHeight() {
        assertEquals(72f,NAV_HEIGHT_DP,0f)
        assertEquals(30f,NAV_ICON_DP,0f)
        for(i in 0..100) {
            val lift=i/100f
            assertEquals((37f-7f*lift)*NAV_SCALE,navIconTop(lift)+NAV_ICON_DP/2f,.001f)
            assertTrue(navIconTop(lift)>0f && navIconTop(lift)+NAV_ICON_DP<NAV_HEIGHT_DP)
        }
        assertTrue(NAV_HEIGHT_DP>=48f)
    }

    @Test fun crownFollowsExactCircleCenteredOnGlyph() {
        for(width in listOf(280f,350f,640f)) {
            val r=navCircleRadius(width)
            assertEquals(NAV_CIRCLE_CENTER_Y,navIconTop(1f)+NAV_ICON_DP/2f,.001f)
            for(i in -10..10) {
                val x=r*i/50f
                val p=navCircleUpper(NAV_TOP_DP,0f,1f,x,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width))
                val dy=p.y-NAV_CIRCLE_CENTER_Y
                assertEquals(r*r,x*x+dy*dy,.01f)
                assertEquals(x/-dy,p.dy,.001f)
            }
        }
    }

    @Test fun circleShoulderBlendHasContinuousTangents() {
        for(width in listOf(280f,350f,640f)) {
            val r=navCircleRadius(width)
            for(i in 0..1000) {
                val x=r*i/1000f
                val a=navCircleUpper(NAV_TOP_DP,0f,1f,x-.0001f,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width))
                val b=navCircleUpper(NAV_TOP_DP,0f,1f,x+.0001f,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width))
                assertEquals(a.y,b.y,.001f)
                assertEquals(a.dy,b.dy,.001f)
                assertTrue(a.y<=NAV_TOP_DP+.001f)
            }
        }
    }

    @Test fun fixedRoundedShouldersMirrorAndKeepContinuousTangents() {
        val edge=2f*NAV_SCALE;val rad=19f*NAV_SCALE
        for(width in listOf(280f,350f,640f)) for(step in 0..40) {
            val center=navCenter(width,step/10f,5);val mirrored=width-center;val r=navCircleRadius(width)
            for(j in 0..40) {
                val t=j/40f
                val l=navShoulderPoint(edge,width-edge,NAV_TOP_DP,rad,center,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width),t,false)
                val right=navShoulderPoint(edge,width-edge,NAV_TOP_DP,rad,mirrored,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width),1f-t,true)
                assertEquals(width-l.x,right.x,.001f);assertEquals(l.y,right.y,.003f)
                assertEquals(l.dx,right.dx,.001f);assertEquals(-l.dy,right.dy,.01f)
                assertTrue(l.y.isFinite() && l.dy.isFinite())
            }
            val start=navShoulderPoint(edge,width-edge,NAV_TOP_DP,rad,center,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width),0f,false)
            assertEquals(edge,start.x,.001f);assertEquals(NAV_TOP_DP+rad,start.y,.001f);assertEquals(0f,start.dx,.001f)
            val join=navShoulderPoint(edge,width-edge,NAV_TOP_DP,rad,center,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width),1f,false)
            val upper=navCircleUpper(NAV_TOP_DP,0f,1f,join.x-center,r,NAV_CIRCLE_CENTER_Y,navCircleBlend(width))
            assertEquals(upper.y,join.y,.001f)
            assertEquals(upper.dy,join.dy/join.dx,.001f)
        }
    }

    @Test fun exactCircleLiftIsCenteredSmoothAndBounded() {
        for(width in listOf(280f,350f,640f)) {
            val r=navCircleRadius(width)
            assertEquals(1f,navIconLift(0f,width),.001f)
            assertEquals(0f,navIconLift(r,width),.001f)
            assertEquals(0f,navIconLift(width/5,width),.001f)
            var prev=1f
            for(step in 0..100) {
                val d=r*step/100f; val lift=navIconLift(d,width)
                assertEquals(lift,navIconLift(-d,width),.0001f)
                assertTrue(lift in 0f..prev+.00001f);prev=lift
            }
        }
    }

    @Test fun widthAndPhaseAlwaysKeepWaveInsideFiveStableTabSlots() {
        assertEquals(5, AppTab.entries.size)
        for (width in listOf(280f,350f,640f)) {
            for (i in 0..4) {
                assertEquals(width * (i + .5f) / 5f, navCenter(width, i.toFloat(),5), .0001f)
                assertEquals(1f,tabProximity(i,i.toFloat()),.0001f)
            }
            for (step in 0..40) {
                val phase=step/10f
                assertTrue(navCenter(width,phase,5) in width*.1f..width*.9f)
                assertEquals(1f, AppTab.entries.sumOf { tabProximity(it.ordinal,phase).toDouble() }.toFloat(),.0001f)
            }
        }
        assertEquals(35f,navCenter(350f,-1f,5),.0001f)
        assertEquals(315f,navCenter(350f,5f,5),.0001f)
    }
}
