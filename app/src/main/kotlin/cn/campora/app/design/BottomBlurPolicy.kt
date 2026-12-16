package cn.campora.app.design

/** Settings bottom blur belongs to the root search bar only.
 *  Nested settings pages never use it, regardless of keyboard visibility. */
internal fun keepSettingsBottomBlur(hasSearchBar:Boolean):Boolean = hasSearchBar

/** The optical transition and solid input guard intentionally have different extents. */
internal object MainChromeMetrics {
    const val topBlurDp=112
    const val topSolidExtraDp=10
    const val classicBottomBlurDp=124
    const val classicBottomSolidDp=62
    const val classicTabSlotDp=62
}

internal object DailyHeaderMetrics {
    const val underlineGapFraction=.25f
    fun labelTop(buttonHeight:Int,labelHeight:Int)=(buttonHeight-labelHeight)/2
}
