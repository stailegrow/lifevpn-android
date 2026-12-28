package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class HolidaySnowTest {
    @Test fun countBoundedAndDeterministicAcrossViewport() {
        assertEquals(32,snowCount(100.0,100.0));assertEquals(42,snowCount(400.0,930.0));assertEquals(48,snowCount(1000.0,1000.0))
        for(i in 0 until 42){
            val a=snowParticle(i,400.0,930.0,1.25,false)
            assertEquals(a,snowParticle(i,400.0,930.0,1.25,false))
            assertTrue(a.y>=-10&&a.y<=940);assertTrue(a.x>=-14&&a.x<=414)
            assertTrue(a.alpha in .20.. .45)
            assertTrue(a.radius in 2.5..6.0)
            val frozen=snowParticle(i,400.0,930.0,1.25,true)
            assertEquals(a.x,frozen.x,0.0);assertEquals(a.y,frozen.y,0.0);assertEquals(a.alpha*.58,frozen.alpha,1e-10)
        }
    }
}
