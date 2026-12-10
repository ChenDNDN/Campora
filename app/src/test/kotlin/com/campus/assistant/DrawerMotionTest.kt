package com.campus.assistant

import org.junit.Assert.*
import org.junit.Test

class DrawerMotionTest {
    @Test fun backdropLeadsAndForegroundSettlesAtEnd() {
        assertEquals(0f,DrawerMotion.backdrop(0f),.001f)
        assertEquals(1f,DrawerMotion.backdrop(1f),.001f)
        assertTrue(DrawerMotion.backdrop(.25f)>0f)
        assertEquals(0f,DrawerMotion.foreground(.25f).opacity,.001f)
        val end=DrawerMotion.foreground(1f)
        assertEquals(1f,end.opacity,.001f)
        assertEquals(0f,end.slide,.001f)
        assertEquals(0f,end.blur,.001f)
        assertEquals(1f,end.footerOpacity,.001f)
    }
    @Test fun blendUsesAdjacentKernelsAndReconstructsProgress() {
        for(i in 0..1000) {
            val p=i/1000f
            val b=DrawerMotion.blurBlend(p)
            assertTrue(b.upper-b.lower in 0..1)
            val lo=DrawerMotion.blurStops[b.lower]
            val hi=DrawerMotion.blurStops[b.upper]
            assertEquals(p,lo+(hi-lo)*b.fraction,.0001f)
        }
    }
}
