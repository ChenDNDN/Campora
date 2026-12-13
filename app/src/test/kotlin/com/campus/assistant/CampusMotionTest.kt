package com.campus.assistant

import org.junit.Assert.*
import org.junit.Test

class CampusMotionTest {
    @Test fun noBounceAndReducedTravel() {
        assertEquals(.1f,PageMotion.distance,.00001f)
        assertEquals(400f,PageMotion.stiffness,.00001f)
        assertEquals(1f,PageMotion.damping,.00001f)
        assertEquals(108,PageMotion.offset(1080,true))
        assertEquals(-108,PageMotion.offset(1080,false))
    }

    @Test fun predictiveProgressIsBoundedAndReversible() {
        assertEquals(0f,PageMotion.previewFraction(-1f),.00001f)
        assertEquals(.175f,PageMotion.previewFraction(.5f),.00001f)
        assertEquals(.35f,PageMotion.previewFraction(2f),.00001f)
    }
}
