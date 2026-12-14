package cn.campora.app

import androidx.compose.ui.graphics.Color

/** Campora's shared semantic palette: warm ivory light, graphite dark, restrained emerald accent. */
internal object CampusPalette {
    // Light appearance
    val lightBackground=Color(0xFFF6F4EF)
    val lightCard=Color(0xFFFFFFFF)
    val lightPanel=Color(0xFFF0EEE8)
    val lightControl=Color(0xFFE8E6DF)
    val lightSelected=Color(0xFFE6F0EC)
    val lightInk=Color(0xFF20211F)
    val lightMuted=Color(0xFF62665F)
    val lightInactiveGlyph=Color(0xFF74786F)
    val lightOutline=Color(0xFFE7E3DA)
    val lightOutlineStrong=Color(0xFFD0CCC1)
    val lightAccent=Color(0xFF0E4F43)
    val lightOnAccent=Color.White
    val lightAccentContainer=Color(0xFFE6F0EC)
    val lightOnAccentContainer=Color(0xFF153D35)

    // Dark appearance
    val darkBackground=Color(0xFF181818)
    val darkCard=Color(0xFF242724)
    val darkPopup=Color(0xFF2D312E)
    val darkControl=Color(0xFF333A35)
    val darkSelected=Color(0xFF303A35)
    val darkInk=Color(0xFFF2F2F2)
    val darkMuted=Color(0xFFA8B1AA)
    val darkInactiveGlyph=Color(0xFFBFC8C1)
    val darkOutline=Color(0xFF3B443D)
    val darkOutlineStrong=Color(0xFF59615B)
    val darkAccent=Color(0xFF2EC492)
    val darkOnAccent=Color(0xFF083326)
    val darkAccentContainer=Color(0xFF203A31)
    val darkOnAccentContainer=Color(0xFFB7F1DA)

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

    // Glasmio's accent is applied to selected content, never to the glass face itself.
    fun glassNavigationAccent(dark:Boolean):Color=accent(dark)

    fun tabInk(dark:Boolean,selected:Boolean,glass:Boolean,onSurface:Color):Color = when {
        selected -> accent(dark)
        glass -> muted(dark)
        dark -> darkInactiveGlyph
        else -> onSurface
    }

    fun selected(background:Color)=if(background==darkBackground) darkSelected else lightSelected
}
