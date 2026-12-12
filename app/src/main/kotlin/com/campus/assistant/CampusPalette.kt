package com.campus.assistant

import androidx.compose.ui.graphics.Color

/** Dark neutral colors sampled from the owner's reference screenshot. */
internal object CampusPalette {
    val darkBackground=Color(0xFF000000)
    val darkControl=Color(0xFF303030)
    val darkSelected=Color(0xFF1F1F1F)
    val darkInk=Color(0xFFFFFFFF)
    val darkMuted=Color(0xFFA0A0A0)
    val darkInactiveGlyph=Color(0xFFBFBFBF)
    val darkOutline=Color(0xFF414141)
    val lightSelected=Color(0xFFF4F4F4)
    fun tabInk(dark:Boolean,selected:Boolean,glass:Boolean,onSurface:Color):Color =
        if(glass) {
            if(selected) (if(dark) Color.White else Color.Black)
            else if(dark) Color(0xFFAAAAAF) else Color(0xFF66666B)
        } else if(dark && !selected) darkInactiveGlyph else onSurface
    fun selected(background:Color)=if(background==darkBackground) darkSelected else lightSelected
}
