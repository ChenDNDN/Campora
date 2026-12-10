package com.campus.assistant

import org.junit.Assert.*
import org.junit.Test

class BottomBlurPolicyTest {
    @Test fun onlyStandaloneKeyboardSuppressesBlur() {
        assertFalse(keepBottomBlur(true,false))
        assertTrue(keepBottomBlur(false,false))
        assertTrue(keepBottomBlur(true,true))
        assertTrue(keepBottomBlur(false,true))
    }
}
