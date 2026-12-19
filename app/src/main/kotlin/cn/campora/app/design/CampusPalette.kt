package cn.campora.app.design

import androidx.compose.ui.graphics.Color

/** Campora's Apple iOS + ChatGPT flagship neutral palette:
 * Light: #F2F2F7 grouped canvas + borderless crisp #FFFFFF cards;
 * Dark: pure OLED #000000 canvas + #1C1C1E cards with 6% specular hairline. */
internal object CampusPalette {
    // Light appearance
    val lightBackground=Color(0xFFF2F2F7)
    val lightCard=Color.White
    val lightPanel=Color.White
    val lightControl=Color(0xFFE5E5EA)
    // Whisper-soft classic bottom tab highlight pill on #F2F2F7
    val lightSelected=Color(0xFFE5E5EC)
    val lightInk=Color(0xFF1C1C1E)
    val lightMuted=Color(0xFF6E6E73)
    val lightInactiveGlyph=Color(0xFF86868B)
    val lightOutline=Color(0xFFE5E5EA)
    val lightOutlineStrong=Color(0xFFC7C7CC)
    val lightAccent=Color(0xFF1C1C1E)
    val lightOnAccent=Color.White
    val lightAccentContainer=Color(0xFFE5E5EA)
    val lightOnAccentContainer=Color(0xFF1C1C1E)

    // Dark appearance (Pure OLED black + crisp elevated layers)
    val darkBackground=Color(0xFF000000)
    val darkCard=Color(0xFF1C1C1E)
    val darkPopup=Color(0xFF262629)
    val darkControl=Color(0xFF2C2C2E)
    // Whisper-soft classic bottom tab highlight pill on pure #000000
    val darkSelected=Color(0xFF1E1E21)
    val darkInk=Color(0xFFF5F5F7)
    val darkMuted=Color(0xFF98989D)
    val darkInactiveGlyph=Color(0xFFAEAEB2)
    val darkOutline=Color(0xFF2C2C2E)
    val darkOutlineStrong=Color(0xFF48484A)
    val darkAccent=Color.White
    val darkOnAccent=Color(0xFF000000)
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

    // Shared semantic colors (consistent across all pages)
    val lightSuccess=Color(0xFF187449)
    val darkSuccess=Color(0xFF7DD7A0)
    val lightWarning=Color(0xFFB7790A)
    val darkWarning=Color(0xFFF6C667)
    val lightDanger=Color(0xFFC93428)
    val darkDanger=Color(0xFFFF8379)

    // Brand colors reserved for app icon, Welcome screen, and brand showcases
    val brandLightBg=Color(0xFFF6F4EF)
    val brandLightPrimary=Color(0xFF0E4F43)
    val brandLightSecondary=Color(0xFF20765E) // WCAG AA on #F6F4EF
    val brandDarkBg=Color(0xFF101917)
    val brandDarkPrimary=Color(0xFF2EC492)
    val brandDarkSecondary=Color(0xFFF4F1E8)

    fun success(dark:Boolean)=if(dark) darkSuccess else lightSuccess
    fun warning(dark:Boolean)=if(dark) darkWarning else lightWarning
    fun danger(dark:Boolean)=if(dark) darkDanger else lightDanger
    fun link(dark:Boolean)=glassNavigationAccent(dark)
    fun disabled(dark:Boolean)=muted(dark).copy(alpha=.45f)
    fun pressed(dark:Boolean)=if(dark) Color.White.copy(alpha=.08f) else Color.Black.copy(alpha=.05f)
    fun selectedState(dark:Boolean)=if(dark) darkSelected else lightSelected

    /** Borderless pure white cards on light #F2F2F7; 6% white specular hairline on OLED #000000. */
    fun cardBorder(dark:Boolean):Color=if(dark) Color.White.copy(alpha=.06f) else Color.Transparent
    /** Ultra-crisp inset row divider matching Apple HIG / ChatGPT. */
    fun divider(dark:Boolean):Color=if(dark) Color.White.copy(alpha=.09f) else Color.Black.copy(alpha=.07f)

    // Shared blue for links and actions. The glass tab lens uses the classic foreground.
    fun glassNavigationAccent(dark:Boolean):Color =
        if (dark) Color(0xFF0A84FF) else Color(0xFF007AFF)

    fun tabInk(dark:Boolean,selected:Boolean,glass:Boolean,onSurface:Color):Color =
        if(glass) {
            if(selected) (if(dark) darkInk else lightInk)
            else if(dark) darkMuted else lightInactiveGlyph
        } else if(dark && !selected) darkInactiveGlyph else onSurface

    fun selected(background:Color)=if(background==darkBackground) darkSelected else lightSelected
}
