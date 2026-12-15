package cn.campora.app

import androidx.compose.ui.graphics.Color

/** Campora's restrained neutral palette: white, graphite, and grayscale interaction states. */
internal object CampusPalette {
    // Light appearance
    val lightBackground=Color.White
    val lightCard=Color.White
    val lightPanel=Color(0xFFF3F3F3)
    val lightControl=Color(0xFFE8E8E8)
    val lightSelected=Color(0xFFF4F4F4)
    val lightInk=Color(0xFF202020)
    val lightMuted=Color(0xFF666666)
    val lightInactiveGlyph=Color(0xFF66666B)
    val lightOutline=Color(0xFFE0E0E0)
    val lightOutlineStrong=Color(0xFFBDBDBD)
    val lightAccent=Color.Black
    val lightOnAccent=Color.White
    val lightAccentContainer=Color(0xFFF4F4F4)
    val lightOnAccentContainer=Color(0xFF202020)

    // Dark appearance
    val darkBackground=Color(0xFF181818)
    val darkCard=Color(0xFF242424)
    val darkPopup=Color(0xFF2C2C2C)
    val darkControl=Color(0xFF303030)
    val darkSelected=Color(0xFF3A3A3A)
    val darkInk=Color(0xFFF2F2F2)
    val darkMuted=Color(0xFFA8A8A8)
    val darkInactiveGlyph=Color(0xFFBFBFBF)
    val darkOutline=Color(0xFF363636)
    val darkOutlineStrong=Color(0xFF626262)
    val darkAccent=Color.White
    val darkOnAccent=Color.Black
    val darkAccentContainer=Color(0xFF3A3A3A)
    val darkOnAccentContainer=Color(0xFFF2F2F2)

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

    // Selected glass content remains monochrome; the glass surface itself is not tinted.
    fun glassNavigationAccent(dark:Boolean):Color=if(dark) Color.White else Color.Black

    // More contrast than a fixed muted gray over text moving beneath the glass.
    fun glassTabContent(darkFraction:Float):Color = androidx.compose.ui.graphics.lerp(
        Color(0xFF383838), Color(0xFFDEDEDE), darkFraction.coerceIn(0f,1f)
    )

    fun tabInk(dark:Boolean,selected:Boolean,glass:Boolean,onSurface:Color):Color =
        if(glass) {
            if(selected) (if(dark) darkInk else Color.Black)
            else if(dark) darkMuted else Color(0xFF66666B)
        } else if(dark && !selected) darkInactiveGlyph else onSurface

    fun selected(background:Color)=if(background==darkBackground) darkSelected else lightSelected
}
