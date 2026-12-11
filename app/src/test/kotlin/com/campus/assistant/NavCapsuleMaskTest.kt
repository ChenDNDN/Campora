package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
class NavCapsuleMaskTest {
    @Test fun movesContinuouslyAcrossSlots() {
        val a=navCapsuleMask(320,60,4f,3,0f,0f)
        val b=navCapsuleMask(320,60,4f,3,.5f,1f)
        val c=navCapsuleMask(320,60,4f,3,1f,0f)
        assertTrue(a.left<b.left && b.left<c.left)
        assertTrue(b.width>a.width)
        assertEquals(52,a.height)
    }
    @Test fun clampedAtBothEdges() {
        for(p in listOf(-2f,0f,1f,2f,5f)) {
            val m=navCapsuleMask(320,60,4f,3,p,1f)
            assertTrue(m.left>=0 && m.right<=320 && m.top>=0 && m.bottom<=60)
        }
    }
}
