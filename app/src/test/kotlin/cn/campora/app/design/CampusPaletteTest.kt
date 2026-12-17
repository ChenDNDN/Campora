package cn.campora.app.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

class CampusPaletteTest {
    @Test fun lightAndDarkPalettesRemainNeutral() {
        assertEquals(Color(0xFFF2F2F7),CampusPalette.lightBackground)
        assertEquals(Color.White,CampusPalette.lightCard)
        assertEquals(Color.White,CampusPalette.lightPanel)
        assertEquals(Color(0xFFE5E5EA),CampusPalette.lightControl)
        assertEquals(Color(0xFFE5E5EC),CampusPalette.lightSelected)
        assertEquals(Color(0xFF1C1C1E),CampusPalette.lightAccent)
        assertEquals(Color(0xFF000000),CampusPalette.darkBackground)
        assertEquals(Color(0xFF1C1C1E),CampusPalette.darkCard)
        assertEquals(Color(0xFF262629),CampusPalette.darkPopup)
        assertEquals(Color(0xFF2C2C2E),CampusPalette.darkControl)
        assertEquals(Color(0xFF1E1E21),CampusPalette.darkSelected)
        assertEquals(Color.White,CampusPalette.darkAccent)
        assertEquals(Color.Transparent,CampusPalette.cardBorder(false))
        assertEquals(Color.White.copy(alpha=.06f),CampusPalette.cardBorder(true))
        assertEquals(CampusPalette.darkSelected,CampusPalette.selected(CampusPalette.darkBackground))
        assertEquals(CampusPalette.lightSelected,CampusPalette.selected(CampusPalette.lightBackground))
    }

    @Test fun glassLensLabelsAndIconsUseClassicInkWithoutChangingOutsideContent() {
        val light = glassBarColors(false)
        val dark = glassBarColors(true)
        assertEquals(CampusPalette.ink(false), light.accent)
        assertEquals(CampusPalette.ink(true), dark.accent)
        assertEquals(Color.Black, light.content)
        assertEquals(Color.White, dark.content)
        assertFalse(light.isDark)
        assertTrue(dark.isDark)
        assertEquals(Color(0xFF1C1C1E), CampusPalette.accent(false))
        assertEquals(Color.White, CampusPalette.accent(true))
        assertEquals(Color(0xFF98989D),CampusPalette.tabInk(true,false,true,CampusPalette.darkInk))
        assertEquals(Color(0xFF86868B),CampusPalette.tabInk(false,false,true,CampusPalette.lightInk))
        assertEquals(CampusPalette.darkInk,CampusPalette.tabInk(true,true,true,CampusPalette.darkInk))
        assertEquals(CampusPalette.darkInk,CampusPalette.tabInk(true,true,false,CampusPalette.darkInk))
        assertEquals(CampusPalette.darkInactiveGlyph,CampusPalette.tabInk(true,false,false,CampusPalette.darkInk))
    }

    @Test fun glassBarUsesSubtleClearFrostedDiffusionWithBackdropAndFixedPalette() {
        assertEquals(0.18f, glassBarAppearance.resolvedGlassDiffusion, 1e-4f)
        assertTrue(glassBarAppearance.usesBackdrop)
        assertTrue(glassBarAppearance.liquidGlassEnabled)
        assertFalse(glassBarAppearance.adaptiveColorScheme)
    }

    @Test fun neutralSurfaceHierarchyRemainsOrderedAndAccessible() {
        assertTrue(CampusPalette.darkBackground.luminance()<CampusPalette.darkCard.luminance())
        assertTrue(CampusPalette.darkCard.luminance()<CampusPalette.darkSelected.luminance())
        assertTrue(CampusPalette.darkSelected.luminance()<CampusPalette.darkPopup.luminance())
        assertTrue(CampusPalette.darkPopup.luminance()<CampusPalette.darkControl.luminance())
        assertTrue(CampusPalette.lightCard.luminance()>CampusPalette.lightBackground.luminance())
        assertTrue(CampusPalette.lightBackground.luminance()>CampusPalette.lightSelected.luminance())
        assertTrue(CampusPalette.lightSelected.luminance()>=CampusPalette.lightControl.luminance())
        assertTrue((CampusPalette.darkMuted.luminance()+.05f)/(CampusPalette.darkCard.luminance()+.05f)>=4.5f)
        assertTrue((CampusPalette.lightCard.luminance()+.05f)/(CampusPalette.lightMuted.luminance()+.05f)>=4.5f)
    }

    @Test fun settingsCapsuleRestoresChatGptSmallAndLargeGeometry() {
        assertEquals(54.dp, SettingsCapsule.smallHeight)
        assertEquals(70.dp, SettingsCapsule.largeHeight)
        assertEquals(27.dp, SettingsCapsule.corner)
        assertEquals(SettingsCapsule.smallHeight, SettingsCapsule.rowHeight(false))
        assertEquals(SettingsCapsule.largeHeight, SettingsCapsule.rowHeight(true))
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
