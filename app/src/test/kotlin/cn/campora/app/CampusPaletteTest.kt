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

    @Test fun onlyGlassBottomNavigationUsesBlue() {
        val light = glassBarColors(false)
        val dark = glassBarColors(true)
        assertEquals(Color(0xFF007AFF), light.accent)
        assertEquals(Color(0xFF0A84FF), dark.accent)
        assertEquals(Color.Black, light.content)
        assertEquals(Color.White, dark.content)
        assertFalse(light.isDark)
        assertTrue(dark.isDark)
        assertEquals(Color.Black, CampusPalette.accent(false))
        assertEquals(Color.White, CampusPalette.accent(true))
        assertEquals(Color(0xFFA8A8A8),CampusPalette.tabInk(true,false,true,CampusPalette.darkInk))
        assertEquals(Color(0xFF66666B),CampusPalette.tabInk(false,false,true,Color.Black))
        assertEquals(CampusPalette.darkInk,CampusPalette.tabInk(true,true,true,CampusPalette.darkInk))
        assertEquals(CampusPalette.darkInk,CampusPalette.tabInk(true,true,false,CampusPalette.darkInk))
        assertEquals(CampusPalette.darkInactiveGlyph,CampusPalette.tabInk(true,false,false,CampusPalette.darkInk))
    }

    @Test fun barKeepsRealBackdropButFollowsAppAppearance() {
        val light = glassBarAppearance(false)
        val dark = glassBarAppearance(true)
        for (appearance in listOf(light, dark)) {
            assertTrue(appearance.usesBackdrop)
            assertTrue(appearance.liquidGlassEnabled)
            assertFalse(appearance.adaptiveColorScheme)
        }
        assertTrue(light.resolvedGlassDiffusion < dark.resolvedGlassDiffusion)
    }

    @Test fun neutralSurfaceHierarchyRemainsOrdered() {
        assertTrue(CampusPalette.darkBackground.luminance()<CampusPalette.darkCard.luminance())
        assertTrue(CampusPalette.darkCard.luminance()<CampusPalette.darkPopup.luminance())
        assertTrue(CampusPalette.darkPopup.luminance()<CampusPalette.darkControl.luminance())
        assertTrue(CampusPalette.darkControl.luminance()<CampusPalette.darkSelected.luminance())
        assertTrue(CampusPalette.lightBackground.luminance()>CampusPalette.lightPanel.luminance())
    }
}
