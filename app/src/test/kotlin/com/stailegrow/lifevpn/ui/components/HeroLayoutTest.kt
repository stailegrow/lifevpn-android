package com.stailegrow.lifevpn.ui.components

import org.junit.Assert.*
import org.junit.Test

class HeroLayoutTest {
    @Test fun keepsHorizontalOnNormalPhoneAndFallsBackForLargeText() {
        assertTrue(useHorizontalHero(330f,1f))
        assertTrue(useHorizontalHero(260f,1f))
        assertTrue(useHorizontalHero(330f,1.3f))
        assertFalse(useHorizontalHero(260f,1.3f))
        assertFalse(useHorizontalHero(220f,1f))
    }
    @Test fun backgroundClockResumesFromFrozenOffset() {
        assertEquals(1200L, advanceBackgroundElapsed(1000L, 4000L, 4200L))
        assertEquals(1200L, advanceBackgroundElapsed(1200L, 5000L, 4900L))
    }
    @Test fun durationRemainsActualAndDoesNotTurnNegative() {
        assertEquals("01:52",formatUptime(112000))
        assertEquals("1:00:01",formatUptime(3601000))
        assertEquals("00:00",formatUptime(-1000))
    }
}
