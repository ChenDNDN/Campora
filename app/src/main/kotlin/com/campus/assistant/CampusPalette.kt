package com.campus.assistant

import androidx.compose.ui.graphics.Color

/** Owner-approved graphite dark palette (方案 A). */
internal object CampusPalette {
    val darkBackground=Color(0xFF181818)
    val darkCard=Color(0xFF242424)
    val darkPopup=Color(0xFF2C2C2C)
    val darkControl=Color(0xFF303030)
    val darkSelected=Color(0xFF3A3A3A)
    val darkInk=Color(0xFFF2F2F2)
    val darkMuted=Color(0xFFA8A8A8)
    val darkInactiveGlyph=Color(0xFFBFBFBF)
    val darkOutline=Color(0xFF363636)
    val lightSelected=Color(0xFFF4F4F4)
    // Bottom glass lens accent is independent of general text and daily tabs.
    fun glassNavigationAccent(dark:Boolean):Color = if(dark) Color.White else Color.Black
    fun tabInk(dark:Boolean,selected:Boolean,glass:Boolean,onSurface:Color):Color =
        if(glass) {
            if(selected) (if(dark) darkInk else Color.Black)
            else if(dark) darkMuted else Color(0xFF66666B)
        } else if(dark && !selected) darkInactiveGlyph else onSurface
    fun selected(background:Color)=if(background==darkBackground) darkSelected else lightSelected
}
