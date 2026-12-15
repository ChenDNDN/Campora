package cn.campora.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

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

    @Test fun glassBarUsesClearDiffusionWithBackdropAndFixedPalette() {
        assertEquals(0f, glassBarAppearance.resolvedGlassDiffusion, 0f)
        assertTrue(glassBarAppearance.usesBackdrop)
        assertTrue(glassBarAppearance.liquidGlassEnabled)
        assertFalse(glassBarAppearance.adaptiveColorScheme)
    }

    @Test fun neutralSurfaceHierarchyRemainsOrdered() {
        assertTrue(CampusPalette.darkBackground.luminance()<CampusPalette.darkCard.luminance())
        assertTrue(CampusPalette.darkCard.luminance()<CampusPalette.darkPopup.luminance())
        assertTrue(CampusPalette.darkPopup.luminance()<CampusPalette.darkControl.luminance())
        assertTrue(CampusPalette.darkControl.luminance()<CampusPalette.darkSelected.luminance())
        assertTrue(CampusPalette.lightBackground.luminance()>CampusPalette.lightPanel.luminance())
    }

    @Test fun themeColorsXmlMatchesCampusPaletteTokens() {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/theme/values/theme_colors.xml")).documentElement
        val nodes = doc.getElementsByTagName("color")
        val xmlColors = buildMap {
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                put(el.getAttribute("name"), el.textContent.trim().uppercase())
            }
        }
        fun hex(color: Color) = String.format("#%08X", color.toArgb())
        val expected = mapOf(
            "theme_light_background" to hex(CampusPalette.lightBackground),
            "theme_light_card" to hex(CampusPalette.lightCard),
            "theme_light_panel" to hex(CampusPalette.lightPanel),
            "theme_light_control" to hex(CampusPalette.lightControl),
            "theme_light_selected" to hex(CampusPalette.lightSelected),
            "theme_light_ink" to hex(CampusPalette.lightInk),
            "theme_light_muted" to hex(CampusPalette.lightMuted),
            "theme_light_inactive_glyph" to hex(CampusPalette.lightInactiveGlyph),
            "theme_light_outline" to hex(CampusPalette.lightOutline),
            "theme_light_outline_strong" to hex(CampusPalette.lightOutlineStrong),
            "theme_light_accent" to hex(CampusPalette.lightAccent),
            "theme_light_on_accent" to hex(CampusPalette.lightOnAccent),
            "theme_light_accent_container" to hex(CampusPalette.lightAccentContainer),
            "theme_light_on_accent_container" to hex(CampusPalette.lightOnAccentContainer),
            "theme_light_glass_nav_accent" to hex(CampusPalette.glassNavigationAccent(false)),
            "theme_dark_background" to hex(CampusPalette.darkBackground),
            "theme_dark_card" to hex(CampusPalette.darkCard),
            "theme_dark_popup" to hex(CampusPalette.darkPopup),
            "theme_dark_control" to hex(CampusPalette.darkControl),
            "theme_dark_selected" to hex(CampusPalette.darkSelected),
            "theme_dark_ink" to hex(CampusPalette.darkInk),
            "theme_dark_muted" to hex(CampusPalette.darkMuted),
            "theme_dark_inactive_glyph" to hex(CampusPalette.darkInactiveGlyph),
            "theme_dark_outline" to hex(CampusPalette.darkOutline),
            "theme_dark_outline_strong" to hex(CampusPalette.darkOutlineStrong),
            "theme_dark_accent" to hex(CampusPalette.darkAccent),
            "theme_dark_on_accent" to hex(CampusPalette.darkOnAccent),
            "theme_dark_accent_container" to hex(CampusPalette.darkAccentContainer),
            "theme_dark_on_accent_container" to hex(CampusPalette.darkOnAccentContainer),
            "theme_dark_glass_nav_accent" to hex(CampusPalette.glassNavigationAccent(true))
        )
        assertEquals(expected, xmlColors)
    }
}
