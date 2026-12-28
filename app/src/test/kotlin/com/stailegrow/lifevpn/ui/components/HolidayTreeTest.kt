package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class HolidayTreeTest {
    @Test fun freeSpaceOnlyAndAspectRatioPreserved(){
        assertNull(fitHolidayTree(200f,340f,true));assertNull(fitHolidayTree(100f,340f,false))
        val fit=fitHolidayTree(120f,340f,false)!!
        assertEquals(100f,fit.height,0.01f);assertEquals(512f/738f,fit.width/fit.height,.001f)
        assertEquals(170f,fitHolidayTree(500f,600f,false)!!.height,.01f)
        assertNull(fitHolidayTree(300f,70f,false))
    }
    @Test fun softPeriodicBoundedLights(){
        assertEquals(0f,treeGlow(0.0,0.0,.42f),.0001f)
        assertEquals(.42f,treeGlow(1.7,0.0,.42f),.0001f)
        assertEquals(0f,treeGlow(3.4,0.0,.42f),.0001f)
        for(i in 0..100)assertTrue(treeGlow(i/10.0,.1,.34f) in 0f.. .34f)
    }
}
