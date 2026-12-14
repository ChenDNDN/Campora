package cn.campora.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class CampusPaletteTest {
    @Test fun glassNavigationAccentUsesBrandAccentWithoutColoringGlassSurface() {
        assertEquals(Color(0xFF2EC492),CampusPalette.glassNavigationAccent(true))
        assertEquals(Color(0xFF0E4F43),CampusPalette.glassNavigationAccent(false))
        assertEquals(CampusPalette.darkAccent,CampusPalette.tabInk(true,true,true,CampusPalette.darkInk))
        assertEquals(CampusPalette.lightAccent,CampusPalette.tabInk(false,true,true,CampusPalette.lightInk))
        assertEquals(CampusPalette.darkMuted,CampusPalette.tabInk(true,false,true,CampusPalette.darkInk))
        assertEquals(CampusPalette.lightMuted,CampusPalette.tabInk(false,false,true,CampusPalette.lightInk))
        assertEquals(CampusPalette.darkAccent,CampusPalette.tabInk(true,true,false,CampusPalette.darkInk))
        assertEquals(CampusPalette.darkInactiveGlyph,CampusPalette.tabInk(true,false,false,CampusPalette.darkInk))
    }

    @Test fun ivoryAndGraphiteSemanticRolesAreStable() {
        assertEquals(Color(0xFFF6F4EF),CampusPalette.lightBackground)
        assertEquals(Color.White,CampusPalette.lightCard)
        assertEquals(Color(0xFFF0EEE8),CampusPalette.lightPanel)
        assertEquals(Color(0xFFE7E3DA),CampusPalette.lightOutline)
        assertEquals(Color(0xFF20211F),CampusPalette.lightInk)
        assertEquals(Color(0xFF0E4F43),CampusPalette.lightAccent)
        assertEquals(Color(0xFF181818),CampusPalette.darkBackground)
        assertEquals(Color(0xFF242724),CampusPalette.darkCard)
        assertEquals(Color(0xFF2D312E),CampusPalette.darkPopup)
        assertEquals(Color(0xFF333A35),CampusPalette.darkControl)
        assertEquals(Color(0xFF303A35),CampusPalette.darkSelected)
        assertEquals(Color(0xFF2EC492),CampusPalette.darkAccent)
        assertEquals(CampusPalette.darkSelected,CampusPalette.selected(CampusPalette.darkBackground))
        assertEquals(CampusPalette.lightSelected,CampusPalette.selected(CampusPalette.lightBackground))
        assertTrue(CampusPalette.lightBackground.luminance()>CampusPalette.lightPanel.luminance())
        assertTrue(CampusPalette.lightPanel.luminance()>CampusPalette.lightSelected.luminance())
        assertTrue(CampusPalette.darkBackground.luminance()<CampusPalette.darkCard.luminance())
        assertTrue(CampusPalette.darkCard.luminance()<CampusPalette.darkPopup.luminance())
        assertTrue(CampusPalette.darkPopup.luminance()<CampusPalette.darkControl.luminance())
    }

    @Test fun semanticTextContrastRemainsAccessible() {
        assertTrue(contrast(CampusPalette.lightInk,CampusPalette.lightBackground)>=7f)
        assertTrue(contrast(CampusPalette.lightMuted,CampusPalette.lightPanel)>=4.5f)
        assertTrue(contrast(CampusPalette.lightAccent,CampusPalette.lightCard)>=7f)
        assertTrue(contrast(CampusPalette.darkInk,CampusPalette.darkCard)>=10f)
        assertTrue(contrast(CampusPalette.darkMuted,CampusPalette.darkCard)>=4.5f)
        assertTrue(contrast(CampusPalette.darkAccent,CampusPalette.darkCard)>=5f)
    }

    private fun contrast(a:Color,b:Color):Float {
        val high=maxOf(a.luminance(),b.luminance())
        val low=minOf(a.luminance(),b.luminance())
        return (high+.05f)/(low+.05f)
    }
}
