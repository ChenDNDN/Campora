package com.campus.assistant

/** Settings bottom blur belongs to the root search bar only.
 *  Nested settings pages never use it, regardless of keyboard visibility. */
internal fun keepSettingsBottomBlur(hasSearchBar:Boolean):Boolean = hasSearchBar

/** Match the native regional blur and the touch guard to the same dimensions. */
internal object MainChromeMetrics {
    const val topBlurDp=112
    const val classicBottomBlurDp=124
    const val classicBottomSolidDp=62
    const val classicTabSlotDp=62
}
