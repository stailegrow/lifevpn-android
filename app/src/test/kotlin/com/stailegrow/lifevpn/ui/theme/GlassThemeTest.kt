package com.stailegrow.lifevpn.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.stailegrow.lifevpn.core.ThemeStore
import org.junit.Assert.*
import org.junit.Test

class GlassThemeTest {
    @Test fun onlyRetainedIdsAndIdempotentMigration() {
        assertEquals(listOf("life", "amoled", "peach", "rose", "holiday"), Palette.all.map { it.id })
        val cases = mapOf("amber" to "life", "panel" to "life", "night" to "amoled", "amethyst" to "amoled", "lagoon" to "amoled", "sky" to "peach", "mint" to "peach", "lavender" to "peach", "unknown" to "life") + Palette.all.associate { it.id to it.id }
        cases.forEach { (from, to) ->
            assertEquals(to, ThemeStore.normalize(from))
            assertEquals(to, ThemeStore.normalize(ThemeStore.normalize(from)))
            assertEquals(to, Palette.named(from).id)
        }
        assertEquals("life", ThemeStore.normalize(null))
    }

    @Test fun holidayDefaultAppliesOnceAndManualChoiceWins() {
        assertEquals("holiday", ThemeStore.DEFAULT_PALETTE_ID)
        for (saved in listOf(null,"life","rose","peach","amoled","holiday")) {
            assertEquals("holiday", ThemeStore.initialPalette(saved, false))
            assertEquals(ThemeStore.normalize(saved), ThemeStore.initialPalette(saved, true))
        }
        assertEquals("rose", ThemeStore.initialPalette("rose", true))
    }

    @Test fun glassOnlyChangesAlphaAndOpaqueFallbackPreservesRgb() {
        for (p in Palette.all) {
            val fill = p.glassFill()
            assertEquals(p.card.copy(alpha = if (p.isDark) .20f else .16f), fill)
            assertEquals(Color.White.copy(alpha = if (p.isDark) .15f else .70f), p.glassEdge)
            assertEquals(p.card.copy(alpha = 1f), p.glassFill(solid = true))
            // Primary text stays readable on the worst full-strength original background/blob colors.
            for (background in listOf(p.background,p.blob1,p.blob2,p.blob3)) {
                val backdrop = if (p.id == "holiday") background.copy(alpha = .68f).compositeOver(p.background) else background
                val composite = fill.compositeOver(backdrop)
                val l1 = p.textPrimary.luminance(); val l2 = composite.luminance()
                assertTrue("${p.id} primary contrast", (maxOf(l1,l2)+.05f)/(minOf(l1,l2)+.05f) >= 4.5f)
            }
        }
    }
    @Test fun darkerLightPalettesKeepSmallForegroundTextLegible() {
        for (p in listOf(Palette.peach, Palette.rose)) {
            for (background in listOf(p.background,p.blob1,p.blob2,p.blob3)) {
                val surface=p.glassFill().compositeOver(background)
                for (foreground in listOf(p.textPrimary,p.textSecondary,p.accent,p.goodText,p.warnText,p.badText)) {
                    val a=foreground.luminance(); val b=surface.luminance()
                    assertTrue("${p.id} foreground $foreground on $surface", (maxOf(a,b)+.05f)/(minOf(a,b)+.05f)>=4.5f)
                }
            }
        }
    }

}
