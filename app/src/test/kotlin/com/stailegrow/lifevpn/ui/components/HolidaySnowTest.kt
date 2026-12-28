package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class HolidaySnowTest {
    @Test fun countBoundedAndDeterministicAcrossViewport() {
        assertEquals(18,snowCount(100.0,100.0));assertEquals(24,snowCount(400.0,930.0));assertEquals(28,snowCount(1000.0,1000.0))
        for(i in 0 until 24){
            val a=snowParticle(i,400.0,930.0,1.25,false)
            assertEquals(a,snowParticle(i,400.0,930.0,1.25,false))
            assertTrue(a.y>=-10&&a.y<=940);assertTrue(a.x>=-14&&a.x<=414)
            assertTrue(a.alpha in .20.. .38)
            assertEquals((i+1)%5==0,a.flake)
            val frozen=snowParticle(i,400.0,930.0,1.25,true)
            assertEquals(a.x,frozen.x,0.0);assertEquals(a.y,frozen.y,0.0);assertEquals(a.alpha*.58,frozen.alpha,1e-10)
        }
    }
}
