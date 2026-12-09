package com.campus.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerGestureTest {
    @Test fun waitsForSlop() { assertEquals(DrawerGestureAxis.UNDECIDED,resolveDrawerGesture(4f,6f,8f,0f)) }
    @Test fun verticalWinsOnMainAndDrawer() {
        for(p in listOf(0f,0.2f,1f)) assertEquals(DrawerGestureAxis.VERTICAL,resolveDrawerGesture(12f,30f,8f,p))
    }
    @Test fun horizontalOpensAndCloses() {
        assertEquals(DrawerGestureAxis.HORIZONTAL,resolveDrawerGesture(30f,3f,8f,0f))
        assertEquals(DrawerGestureAxis.HORIZONTAL,resolveDrawerGesture(-30f,3f,8f,1f))
    }
    @Test fun rejectsMotionPastBounds() {
        assertEquals(DrawerGestureAxis.REJECTED,resolveDrawerGesture(-30f,3f,8f,0f))
        assertEquals(DrawerGestureAxis.REJECTED,resolveDrawerGesture(30f,3f,8f,1f))
    }
}
