package cn.campora.app.design

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassTabIconTest {
    @Test fun selectedGlyphMatchesClassicForegroundAndCalendarCutout() {
        for (dark in listOf(false, true)) {
            val onSurface = if (dark) CampusPalette.darkInk else CampusPalette.lightInk
            val classic = CampusPalette.tabInk(dark, selected = true, glass = false, onSurface = onSurface)
            assertEquals(classic, CampusPalette.ink(dark))
            assertEquals(if (dark) Color(0xFFF5F5F7) else Color(0xFF1C1C1E), classic)
            assertEquals(
                if (dark) Color(0xFF1E1E21) else Color(0xFFE5E5EC),
                CampusPalette.selected(CampusPalette.background(dark))
            )
        }
    }
}
