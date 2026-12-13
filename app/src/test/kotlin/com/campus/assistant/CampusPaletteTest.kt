package com.campus.assistant

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class CampusPaletteTest {
    @Test fun glassNavigationAccentIsIndependent() {
        val p=CampusPalette
        assertEquals(Color.White,p.glassNavigationAccent(true))
        assertEquals(Color.Black,p.glassNavigationAccent(false))
        assertEquals(Color(0xFFA8A8A8),p.tabInk(true,false,true,p.darkInk))
        assertEquals(Color(0xFF66666B),p.tabInk(false,false,true,Color.Black))
        assertEquals(p.darkInk,p.tabInk(true,true,true,p.darkInk))
        assertEquals(p.darkInk,p.tabInk(true,true,false,p.darkInk))
        assertEquals(p.darkInactiveGlyph,p.tabInk(true,false,false,p.darkInk))
    }
    @Test fun graphiteRolesAndSelection() {
        val p=CampusPalette
        assertEquals(Color(0xFF181818),p.darkBackground)
        assertEquals(Color(0xFF242424),p.darkCard)
        assertEquals(Color(0xFF2C2C2C),p.darkPopup)
        assertEquals(Color(0xFF303030),p.darkControl)
        assertEquals(Color(0xFF3A3A3A),p.darkSelected)
        assertEquals(Color(0xFFF2F2F2),p.darkInk)
        assertEquals(Color(0xFFA8A8A8),p.darkMuted)
        assertEquals(Color(0xFF363636),p.darkOutline)
        assertEquals(p.darkSelected,p.selected(p.darkBackground))
        assertEquals(p.lightSelected,p.selected(Color.White))
        assertTrue(p.darkBackground.luminance()<p.darkCard.luminance())
        assertTrue(p.darkCard.luminance()<p.darkPopup.luminance())
        assertTrue(p.darkPopup.luminance()<p.darkControl.luminance())
        assertTrue(p.darkControl.luminance()<p.darkSelected.luminance())
        assertTrue((p.darkMuted.luminance()+.05f)/(p.darkCard.luminance()+.05f)>=4.5f)
        assertTrue((p.darkInk.luminance()+.05f)/(p.darkSelected.luminance()+.05f)>=4.5f)
    }
}
