package com.stailegrow.lifevpn.ui.components

import com.stailegrow.lifevpn.ui.maxDockedHeroHeight
import org.junit.Assert.*
import org.junit.Test
class HomeDockTest {
    @Test fun independentListAlwaysRetainsUsableShareOfContentViewport() {
        for (height in listOf(160f, 260f, 400f, 650f, 800f)) {
            assertTrue(maxDockedHeroHeight(height)<=height*.58f)
            assertTrue(height-maxDockedHeroHeight(height)>=height*.41f)
        }
        assertEquals(0f,maxDockedHeroHeight(0f),0f)
    }
}
