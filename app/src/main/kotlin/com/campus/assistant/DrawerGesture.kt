package com.campus.assistant

import kotlin.math.abs

internal enum class DrawerGestureAxis { UNDECIDED, HORIZONTAL, VERTICAL, REJECTED }

/** Resolve only once per touch; a vertical scroll cannot later become a drawer swipe. */
internal fun resolveDrawerGesture(dx:Float,dy:Float,slop:Float,progress:Float):DrawerGestureAxis {
    if(maxOf(abs(dx),abs(dy))<slop) return DrawerGestureAxis.UNDECIDED
    if(abs(dy)>=abs(dx)) return DrawerGestureAxis.VERTICAL
    if((progress<=0f && dx<0f)||(progress>=1f && dx>0f)) return DrawerGestureAxis.REJECTED
    return DrawerGestureAxis.HORIZONTAL
}
