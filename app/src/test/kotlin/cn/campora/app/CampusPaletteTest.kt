package cn.campora.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class CampusPaletteTest {
    @Test fun lightAndDarkPalettesRemainNeutral() {
        assertEquals(Color.White,CampusPalette.lightBackground)
        assertEquals(Color.White,CampusPalette.lightCard)
        assertEquals(Color(0xFFF3F3F3),CampusPalette.lightPanel)
        assertEquals(Color(0xFFE8E8E8),CampusPalette.lightControl)
        assertEquals(Color(0xFFF4F4F4),CampusPalette.lightSelected)
        assertEquals(Color.Black,CampusPalette.lightAccent)
        assertEquals(Color(0xFF181818),CampusPalette.darkBackground)
        assertEquals(Color(0xFF242424),CampusPalette.darkCard)
        assertEquals(Color(0xFF2C2C2C),CampusPalette.darkPopup)
        assertEquals(Color(0xFF303030),CampusPalette.darkControl)
        assertEquals(Color(0xFF3A3A3A),CampusPalette.darkSelected)
        assertEquals(Color.White,CampusPalette.darkAccent)
        assertEquals(CampusPalette.darkSelected,CampusPalette.selected(CampusPalette.darkBackground))
        assertEquals(CampusPalette.lightSelected,CampusPalette.selected(CampusPalette.lightBackground))
    }

    @Test fun glassNavigationAccentAndSelectedContentStayMonochrome() {
        assertEquals(Color.White,CampusPalette.glassNavigationAccent(true))
        assertEquals(Color.Black,CampusPalette.glassNavigationAccent(false))
        assertEquals(Color(0xFFA8A8A8),CampusPalette.tabInk(true,false,true,CampusPalette.darkInk))
        assertEquals(Color(0xFF66666B),CampusPalette.tabInk(false,false,true,Color.Black))
        assertEquals(CampusPalette.darkInk,CampusPalette.tabInk(true,true,true,CampusPalette.darkInk))
        assertEquals(CampusPalette.darkInk,CampusPalette.tabInk(true,true,false,CampusPalette.darkInk))
        assertEquals(CampusPalette.darkInactiveGlyph,CampusPalette.tabInk(true,false,false,CampusPalette.darkInk))
    }

    @Test fun glassTabInkFollowsMaterialWithoutAddingHue() {
        val light = CampusPalette.glassTabContent(0f)
        val dark = CampusPalette.glassTabContent(1f)
        assertEquals(light, CampusPalette.glassTabContent(-.1f))
        assertEquals(dark, CampusPalette.glassTabContent(1.1f))
        assertTrue(light.luminance() < CampusPalette.lightInactiveGlyph.luminance())
        assertTrue(dark.luminance() > CampusPalette.darkInactiveGlyph.luminance())
        var previous = -1f
        for (step in 0..10) {
            val ink = CampusPalette.glassTabContent(step / 10f)
            assertEquals(1f, ink.alpha, 0f)
            assertEquals(ink.red, ink.green, .005f)
            assertEquals(ink.green, ink.blue, .005f)
            assertTrue(ink.luminance() > previous)
            previous = ink.luminance()
        }
    }

    @Test fun neutralSurfaceHierarchyRemainsOrdered() {
        assertTrue(CampusPalette.darkBackground.luminance()<CampusPalette.darkCard.luminance())
        assertTrue(CampusPalette.darkCard.luminance()<CampusPalette.darkPopup.luminance())
        assertTrue(CampusPalette.darkPopup.luminance()<CampusPalette.darkControl.luminance())
        assertTrue(CampusPalette.darkControl.luminance()<CampusPalette.darkSelected.luminance())
        assertTrue(CampusPalette.lightBackground.luminance()>CampusPalette.lightPanel.luminance())
    }
}
