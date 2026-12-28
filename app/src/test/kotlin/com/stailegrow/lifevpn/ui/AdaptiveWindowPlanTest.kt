package com.stailegrow.lifevpn.ui

import org.junit.Assert.*
import org.junit.Test
import com.stailegrow.lifevpn.ui.components.*

class AdaptiveWindowPlanTest {
    @Test fun phoneAndCoverKeepFiveReachableTargets() {
        for (width in listOf(280f, 320f, 390f, 480f, 599f)) {
            val p = adaptiveWindow(width, 800f)
            assertEquals(NavMode.BOTTOM, p.nav)
            assertTrue(p.bottomNavWidth >= 240f)
            assertTrue(p.contentWidth <= width)
        }
        assertEquals(14f, adaptiveWindow(390f, 860f).navMargin)
        assertEquals(20f, adaptiveWindow(390f, 860f).contentMargin)
        assertEquals(10f, adaptiveWindow(280f, 700f).contentMargin)
    }

    @Test fun coverDropletHasTheRealCircleAndFiveFullTargets() {
        val width=adaptiveWindow(280f,653f).bottomNavWidth
        assertEquals(272f,width,.01f)
        val geometry=NavGeometry.INVARIANT
        val support=navCrownSupport(navCircleRadius(width,geometry),NAV_CIRCLE_CENTER_Y,NAV_TOP_DP,navCircleBlend(width,geometry))
        assertEquals(26f,navCircleRadius(width,geometry),.01f)
        assertTrue(navGeometryCenter(width,0f,geometry)-support >= navRailStart(width,geometry))
        assertTrue(navGeometryCenter(width,4f,geometry)+support <= width-navRailStart(width,geometry))
        assertTrue((width-2f*navGeometryInset(width,geometry))/5f >= 48f)
        assertEquals(30f,NAV_ICON_DP,0f)
    }

    @Test fun tabletAndCompactLandscapeChooseAppropriateNavigation() {
        assertEquals(NavMode.BOTTOM, adaptiveWindow(600f, 960f).nav)
        assertEquals(NavMode.BOTTOM, adaptiveWindow(720f, 1080f).nav)
        assertEquals(NavMode.RAIL, adaptiveWindow(640f, 360f).nav)
        assertEquals(NavMode.RAIL, adaptiveWindow(840f, 1100f).nav)
        assertEquals(NavMode.RAIL, adaptiveWindow(1280f, 800f).nav)
        assertEquals(440f, adaptiveWindow(720f, 1000f).bottomNavWidth)
        assertTrue(adaptiveWindow(1900f, 1000f).contentWidth <= 1112f)
        assertFalse(useSplitHome(599f))
        assertTrue(useSplitHome(620f))
        assertTrue(useSplitHome(528f,304f))
        assertFalse(useSplitHome(528f,304f,1.3f))
        assertFalse(useSplitHome(528f,700f))
        val compact=homePaneWidths(528f)
        assertTrue(compact.first>=240f && compact.second>=240f)
        val (leading, trailing) = homePaneWidths(1000f)
        assertTrue(leading in 280f..460f)
        assertTrue(trailing >= 300f)
        assertEquals(1000f, leading + trailing + 16f, .01f)
    }

    @Test fun bookFoldKeepsControlsInSeparateVisibleRegions() {
        val p = adaptiveWindow(720f, 880f, FoldGap(FoldAxis.VERTICAL, 350f, 370f))
        assertEquals(NavMode.BOOK, p.nav)
        assertTrue(p.navigation!!.right <= 350f)
        assertTrue(p.region.left >= 370f)
        assertTrue(p.region.width >= 280f)
        assertTrue(p.navigation.width >= 240f)
    }

    @Test fun asymmetricAndTabletopFoldsUseSafeLargestRegion() {
        val p = adaptiveWindow(700f, 900f, FoldGap(FoldAxis.VERTICAL, 100f, 130f))
        assertNotEquals(NavMode.BOOK, p.nav)
        assertTrue(p.region.left >= 130f)
        val table = adaptiveWindow(700f, 900f, FoldGap(FoldAxis.HORIZONTAL, 430f, 460f))
        assertNull(table.navigation)
        assertTrue(table.region.bottom <= 430f || table.region.top >= 460f)
        val crease = adaptiveWindow(720f, 880f, FoldGap(FoldAxis.VERTICAL, 360f, 360f))
        assertTrue(crease.navigation!!.right < 360f)
        assertTrue(crease.region.left > 360f)
    }

    @Test fun outsideWindowFeaturesIgnoredAndAllBoundsNonnegative() {
        val normal = adaptiveWindow(600f, 800f)
        assertEquals(normal, adaptiveWindow(600f, 800f, FoldGap(FoldAxis.VERTICAL, -20f, -10f)))
        val narrow = adaptiveWindow(250f, 320f)
        assertTrue(narrow.bottomNavWidth >= 240f)
        assertTrue(narrow.contentMargin >= 0f)
        for (w in listOf(280f, 340f, 600f, 720f, 840f, 1280f)) for (h in listOf(320f, 480f, 800f, 1200f)) {
            val plan = adaptiveWindow(w,h)
            assertTrue(plan.region.width >= 0f && plan.region.height >= 0f)
            assertTrue(plan.contentWidth <= w)
        }
    }
}
