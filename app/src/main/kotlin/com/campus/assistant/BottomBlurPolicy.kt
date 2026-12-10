package com.campus.assistant

/** Settings bottom blur belongs to the root search bar only.
 *  Nested settings pages never use it, regardless of keyboard visibility. */
internal fun keepSettingsBottomBlur(hasSearchBar:Boolean):Boolean = hasSearchBar
