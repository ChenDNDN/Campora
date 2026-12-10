package com.campus.assistant

import org.junit.Assert.*
import org.junit.Test

class PreviewStabilityTest {
    @Test fun needsDistinctRegularFrames() {
        val gate=PreviewStability()
        assertFalse(gate.observe(0,0))
        for(i in 1..5) assertFalse(gate.observe(i.toLong(),i*33L))
        assertTrue(gate.observe(6,198))
    }
    @Test fun stalledOrRepeatedFrameCannotReveal() {
        val gate=PreviewStability()
        assertFalse(gate.observe(1,0))
        repeat(10) { assertFalse(gate.observe(1,100L+it*100L)) }
        assertFalse(gate.observe(2,1200))
    }
}
