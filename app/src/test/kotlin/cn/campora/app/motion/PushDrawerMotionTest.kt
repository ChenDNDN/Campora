package cn.campora.app.motion

import org.junit.Assert.*
import org.junit.Test

class PushDrawerMotionTest {
    @Test fun widthAndDragGeometry() {
        assertEquals(.8f,PushDrawerMotion.fraction,.0001f)
        assertEquals(.20f,PushDrawerMotion.scrimAlpha,.0001f)
        assertEquals(.20f,PushDrawerMotion.scrimAlpha(false),.0001f)
        assertEquals(.12f,PushDrawerMotion.scrimAlpha(true),.0001f)
        assertEquals(.5f,PushDrawerMotion.drag(1f,-160f,400f),.0001f)
        assertEquals(0f,PushDrawerMotion.drag(1f,-400f,400f),.0001f)
        assertEquals(1f,PushDrawerMotion.drag(1f,80f,400f),.0001f)
    }
    @Test fun closeThreshold() {
        assertFalse(PushDrawerMotion.shouldClose(1f))
        assertFalse(PushDrawerMotion.shouldClose(.9f))
        assertTrue(PushDrawerMotion.shouldClose(.8f))
        assertTrue(PushDrawerMotion.shouldClose(0f))
    }
}
