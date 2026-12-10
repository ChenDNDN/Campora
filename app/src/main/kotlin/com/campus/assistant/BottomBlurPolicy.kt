package com.campus.assistant

/** Only a standalone IME without app bottom controls suppresses bottom blur. */
internal fun keepBottomBlur(imeVisible:Boolean,hasBottomControls:Boolean):Boolean =
    !imeVisible || hasBottomControls
