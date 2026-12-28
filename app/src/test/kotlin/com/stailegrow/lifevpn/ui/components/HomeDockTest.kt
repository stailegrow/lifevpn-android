package com.stailegrow.lifevpn.ui.components

import com.stailegrow.lifevpn.ui.maxDockedHeroHeight
import org.junit.Assert.*
import org.junit.Test
class HomeDockTest {
    @Test fun topTreeUsesOnlyExistingSlackAndNeverCreatesScrollRange() {
        for(width in listOf(280f,350f,640f)) for(slack in 0..500) {
            val offset=holidayTopOffset(slack.toFloat(),width)
            assertTrue(offset<=slack);assertTrue(offset>=0)
            if(offset>0) {
                val tree=fitHolidayTree(offset+4f,width,false,minHeight=72f)!!
                assertEquals(offset,tree.height+16f,.001f)
                assertTrue(tree.height>=72f && tree.height<=170f)
            }
        }
        assertEquals(0f,holidayTopOffset(87f,350f),0f)
        assertEquals(92f,holidayTopOffset(92f,350f),.001f)
    }

    @Test fun independentListAlwaysRetainsUsableShareOfContentViewport() {
        for (height in listOf(160f, 260f, 400f, 650f, 800f)) {
            assertTrue(maxDockedHeroHeight(height)<=height*.58f)
            assertTrue(height-maxDockedHeroHeight(height)>=height*.41f)
        }
        assertEquals(0f,maxDockedHeroHeight(0f),0f)
    }
}
