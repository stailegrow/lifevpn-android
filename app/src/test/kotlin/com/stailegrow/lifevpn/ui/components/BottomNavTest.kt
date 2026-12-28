package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class BottomNavTest {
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

    @Test fun broadEllipticCrownIsRoundedWithC2Blend() {
        for (width in listOf(280f,350f,640f)) {
            val half=waveHalfWidth(width)
            assertTrue(waveProfile(half*.50f,half).lift>.85f)
            assertTrue(waveProfile(half*.70f,half).lift>.45f)
            val l=waveProfile(half*.50f-.001f,half)
            val r=waveProfile(half*.50f+.001f,half)
            assertEquals(l.lift,r.lift,.001f)
            assertEquals(l.slope,r.slope,.001f)
            for (i in 0..100) assertTrue(waveProfile(half*i/100f,half).slope <= .0001f)
        }
    }

    @Test fun smoothDomeShouldersHaveVanishingSlopeAndCurvature() {
        for (width in listOf(280f,350f,640f)) {
            val half=waveHalfWidth(width)
            assertEquals(0f,waveProfile(half,half).slope,0f)
            assertEquals(0f,waveProfile(0f,half).slope,0f)
            val near=waveProfile(half-.02f,half)
            val closer=waveProfile(half-.01f,half)
            assertTrue(kotlin.math.abs(near.slope)<.0001f)
            assertTrue(kotlin.math.abs(closer.slope)<kotlin.math.abs(near.slope)*.3f)
            assertTrue(near.lift>=0f && closer.lift>=0f)
        }
    }

    @Test fun fixedRoundedShouldersMirrorAndKeepContinuousTangents() {
        for (width in listOf(280f,350f,640f)) for (step in 0..40) {
            val center=navCenter(width,step/10f,5);val mirrored=width-center;val half=waveHalfWidth(width)
            for(j in 0..20) {
                val t=j/20f;val l=navShoulderPoint(2f,width-2f,18f,19f,center,half,14f,t,false)
                val r=navShoulderPoint(2f,width-2f,18f,19f,mirrored,half,14f,1f-t,true)
                assertEquals(width-l.x,r.x,.001f);assertEquals(l.y,r.y,.002f)
                assertEquals(l.dx,r.dx,.001f);assertEquals(-l.dy,r.dy,.003f)
                assertTrue(l.x in 1.99f..21.01f);assertTrue(l.y in 3.99f..37.01f)
            }
            val start=navShoulderPoint(2f,width-2f,18f,19f,center,half,14f,0f,false)
            assertEquals(2f,start.x,.001f);assertEquals(37f,start.y,.001f);assertEquals(0f,start.dx,.001f)
            val join=navShoulderPoint(2f,width-2f,18f,19f,center,half,14f,1f,false)
            val wave=waveProfile(join.x-center,half)
            assertEquals(18f-14f*wave.lift,join.y,.001f)
            assertEquals(-14f*wave.slope,join.dy/join.dx,.001f)
        }
    }

    @Test fun exactWaveInteriorLiftIsCenteredSmoothAndBounded() {
        for (width in listOf(280f,350f,640f)) {
            val half=waveHalfWidth(width)
            assertEquals(1f,waveLiftFraction(0f,half),0f)
            assertEquals(0f,waveLiftFraction(half,half),0f)
            assertEquals(0f,waveLiftFraction(width/5,half),0f)
            assertEquals(30f,37f-7f*waveLiftFraction(0f,half),0f)
            var prev=1f
            for (step in 0..100) {
                val d=half*step/100f; val lift=waveLiftFraction(d,half)
                assertEquals(lift,waveLiftFraction(-d,half),.0001f)
                assertTrue(lift in 0f..prev); prev=lift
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
