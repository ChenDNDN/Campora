package cn.campora.app.motion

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
    @Test fun normalCameraUsesFastWindow() {
        val gate=PreviewReveal()
        repeat(5) { assertFalse(gate.observe(it+1L,it*33L,true)) }
        assertTrue(gate.observe(6,165,true))
    }

    @Test fun sustainedEightFpsDoesNotRemainCovered() {
        val gate=PreviewReveal()
        repeat(5) { assertFalse(gate.observe(it+1L,it*125L,true)) }
        assertTrue(gate.observe(6,625,true))
    }

    @Test fun pausedStalledAndRepeatedFramesDoNotCount() {
        val gate=PreviewReveal()
        repeat(5) { assertFalse(gate.observe(it+1L,it*120L,true)) }
        assertFalse(gate.observe(6,1100,true))
        assertFalse(gate.observe(6,2100,true))
        assertFalse(gate.observe(7,2200,false))
        assertFalse(gate.observe(8,2300,true))
    }

    @Test fun missingTimestampsRequireContinuouslyActiveSurface() {
        val gate=PreviewReveal()
        assertFalse(gate.observe(0,0,true))
        assertFalse(gate.observe(0,1499,true))
        assertFalse(gate.observe(0,1500,false))
        assertFalse(gate.observe(0,3000,true))
        assertTrue(gate.observe(0,4500,true))
    }

    @Test fun fastScannerRevealsAfterThreeRapidFrames() {
        val gate=PreviewReveal.fastScanner()
        assertFalse(gate.observe(1L,0L,true))
        assertFalse(gate.observe(2L,33L,true))
        assertTrue(gate.observe(3L,66L,true))
    }
}
