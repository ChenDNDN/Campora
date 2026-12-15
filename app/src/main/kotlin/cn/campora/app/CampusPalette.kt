package cn.campora.app

import androidx.compose.ui.graphics.Color

/** Campora's refined neutral palette: Apple/ChatGPT light gray canvas + elevated white cards, OLED carbon dark hierarchy. */
internal object CampusPalette {
    // Light appearance: classic iOS grouped #EFEFF4 canvas with crisp #FFFFFF floating cards
    val lightBackground=Color(0xFFEFEFF4)
    val lightCard=Color.White
    val lightPanel=Color.White
    val lightControl=Color(0xFFE3E3E8)
    val lightSelected=Color(0xFFDADAE0)
    val lightInk=Color(0xFF1C1C1E)
    val lightMuted=Color(0xFF6E6E73)
    val lightInactiveGlyph=Color(0xFF86868B)
    val lightOutline=Color(0xFFDFDFE5)
    val lightOutlineStrong=Color(0xFFC5C5CC)
    val lightAccent=Color(0xFF1C1C1E)
    val lightOnAccent=Color.White
    val lightAccentContainer=Color(0xFFE3E3E8)
    val lightOnAccentContainer=Color(0xFF1C1C1E)

    // Dark appearance: OLED carbon #0E0E10 canvas with clear stepped graphite surfaces
    val darkBackground=Color(0xFF0E0E10)
    val darkCard=Color(0xFF1C1C1E)
    val darkPopup=Color(0xFF262628)
    val darkControl=Color(0xFF2C2C2E)
    val darkSelected=Color(0xFF3A3A3C)
    val darkInk=Color(0xFFF5F5F7)
    val darkMuted=Color(0xFF98989D)
    val darkInactiveGlyph=Color(0xFFAEAEB2)
    val darkOutline=Color(0xFF2C2C2E)
    val darkOutlineStrong=Color(0xFF48484A)
    val darkAccent=Color.White
    val darkOnAccent=Color(0xFF0E0E10)
    val darkAccentContainer=Color(0xFF2C2C2E)
    val darkOnAccentContainer=Color(0xFFF5F5F7)

    fun background(dark:Boolean)=if(dark) darkBackground else lightBackground
    fun card(dark:Boolean)=if(dark) darkCard else lightCard
    fun panel(dark:Boolean)=if(dark) darkCard else lightPanel
    fun popup(dark:Boolean)=if(dark) darkPopup else lightCard
    fun control(dark:Boolean)=if(dark) darkControl else lightControl
    fun outline(dark:Boolean)=if(dark) darkOutline else lightOutline
    fun outlineStrong(dark:Boolean)=if(dark) darkOutlineStrong else lightOutlineStrong
    fun ink(dark:Boolean)=if(dark) darkInk else lightInk
    fun muted(dark:Boolean)=if(dark) darkMuted else lightMuted
    fun accent(dark:Boolean)=if(dark) darkAccent else lightAccent
    fun onAccent(dark:Boolean)=if(dark) darkOnAccent else lightOnAccent
    fun accentContainer(dark:Boolean)=if(dark) darkAccentContainer else lightAccentContainer
    fun onAccentContainer(dark:Boolean)=if(dark) darkOnAccentContainer else lightOnAccentContainer

    // Only the bottom glass lens uses vivid system blue. Daily tabs and classic navigation stay neutral.
    fun glassNavigationAccent(dark:Boolean):Color =
        if (dark) Color(0xFF0A84FF) else Color(0xFF007AFF)

    fun tabInk(dark:Boolean,selected:Boolean,glass:Boolean,onSurface:Color):Color =
        if(glass) {
            if(selected) (if(dark) darkInk else lightInk)
            else if(dark) darkMuted else lightInactiveGlyph
        } else if(dark && !selected) darkInactiveGlyph else onSurface

    fun selected(background:Color)=if(background==darkBackground) darkSelected else lightSelected
}
