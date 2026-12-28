package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class BottomNavTest {
    @Test fun invariantCrownFitsFixedRailAndIsIdenticalUnderTranslation() {
        for(width in listOf(242f,252f,272f,280f,292f,300f,350f,362f,640f)) {
            val r=navCircleRadius(width,NavGeometry.INVARIANT);val blend=navCircleBlend(width,NavGeometry.INVARIANT)
            val support=navCrownSupport(r,NAV_CIRCLE_CENTER_Y,NAV_TOP_DP,blend)
            val rail=navRailStart(width,NavGeometry.INVARIANT)
            assertTrue(navCapsuleRadius(width,NavGeometry.INVARIANT)>0f)
            if(width>=292f)assertEquals(21f*NAV_SCALE,rail,.001f)
            val originalInset=navInvariantOriginalInset(width)
            assertTrue(navGeometryInset(width,NavGeometry.INVARIANT)<=originalInset)
            assertTrue((width-2f*navGeometryInset(width,NavGeometry.INVARIANT))/5f>=48f)
            assertTrue(navGeometryCenter(width,0f,NavGeometry.INVARIANT)-support>=rail)
            assertTrue(navGeometryCenter(width,4f,NavGeometry.INVARIANT)+support<=width-rail)
            val profile=(0..100).map{ i -> navCircleUpper(NAV_TOP_DP,0f,1f,(2f*i/100f-1f)*support,r,NAV_CIRCLE_CENTER_Y,blend) }
            for(phase in 0..40) {
                val center=navGeometryCenter(width,phase/10f,NavGeometry.INVARIANT)
                for(i in 0..100) {
                    val local=(2f*i/100f-1f)*support;val x=center+local
                    val v=navCircleUpper(NAV_TOP_DP,0f,1f,x-center,r,NAV_CIRCLE_CENTER_Y,blend)
                    assertEquals(profile[i].y,v.y,.001f);assertEquals(profile[i].dy,v.dy,.001f)
                }
            }
            assertEquals(NAV_TOP_DP,profile.first().y,.001f);assertEquals(NAV_TOP_DP,profile.last().y,.001f)
            assertEquals(0f,profile.first().dy,.001f);assertEquals(0f,profile.last().dy,.001f)
        }
    }

    @Test fun closerIconsAndCombinedFixedCapsuleCornersDoNotMoveForAnySelection() {
        val edge=2f*NAV_SCALE;val rad=19f*NAV_SCALE
        for(width in listOf(280f,350f,640f)) for(right in listOf(false,true)) for(geometry in listOf(NavGeometry.CLOSER_ICONS,NavGeometry.COMBINED)) {
            val r=navCircleRadius(width,geometry)
            val first=navGeometryCenter(width,0f,geometry)
            for(j in 0..20) {
                val t=j/20f;val baseline=navShoulderPoint(edge,width-edge,NAV_TOP_DP,rad,first,r,NAV_CIRCLE_CENTER_Y,8f,t,right,first,true)
                for(i in 0..40) {
                    val center=navGeometryCenter(width,i/10f,geometry)
                    val point=navShoulderPoint(edge,width-edge,NAV_TOP_DP,rad,center,r,NAV_CIRCLE_CENTER_Y,8f,t,right,first,true)
                    assertEquals(baseline,point)
                    val start=edge+rad;val end=width-edge-rad
                    for(x in listOf(start,end)) {
                        val upper=navFixedRailUpper(NAV_TOP_DP,x,1f,start,end,center,r,NAV_CIRCLE_CENTER_Y,8f,8f)
                        assertEquals(NAV_TOP_DP,upper.y,.001f);assertEquals(0f,upper.dy,.001f)
                    }
                }
            }
        }
    }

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
