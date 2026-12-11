package com.campus.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class CampusOverflowMetricsTest {
    @Test fun equalIconCenterDistancesAndSymmetricEndWhitespace() {
        val pitch=CampusOverflowMetrics.pitch.value
        val edge=CampusOverflowMetrics.edge.value
        val icon=CampusOverflowMetrics.iconSize.value
        val centers=(0..4).map { edge+pitch*(it+.5f) }
        for(i in 1 until centers.size) assertEquals(pitch,centers[i]-centers[i-1],.001f)
        val cardHeight=pitch*5+2*edge
        assertEquals(centers.first()-icon/2,cardHeight-centers.last()-icon/2,.001f)
        assertEquals((pitch-icon)/2+edge,centers.first()-icon/2,.001f)
    }
}
