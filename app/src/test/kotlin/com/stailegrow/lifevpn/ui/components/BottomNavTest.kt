package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class BottomNavTest {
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
