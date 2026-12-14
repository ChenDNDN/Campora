package cn.campora.app

import org.junit.Assert.*
import org.junit.Test

class BottomBlurPolicyTest {
    @Test fun rootSettingsWithSearchBarRetainsBottomBlur() {
        assertTrue(keepSettingsBottomBlur(hasSearchBar=true))
    }
    @Test fun nestedSettingsWithoutSearchBarNeverUsesBottomBlur() {
        assertFalse(keepSettingsBottomBlur(hasSearchBar=false))
    }
}
