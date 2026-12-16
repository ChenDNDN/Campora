package cn.campora.app.motion

import org.junit.Assert.*
import org.junit.Test

class CampusMorphTest {
    @Test fun everyContourHasFiniteMatchingTopologyAndClampedProgress() {
        CampusMorphPair.values().forEach { pair ->
            assertTrue(pair.strokes.isNotEmpty())
            pair.strokes.forEach { stroke ->
                assertEquals(0,(stroke.coordinateCount-2)%6)
                for(i in 0 until stroke.coordinateCount) {
                    val start=stroke.coordinate(i,0f)
                    val end=stroke.coordinate(i,1f)
                    assertTrue(start in 0f..24f && end in 0f..24f)
                    assertEquals(start,stroke.coordinate(i,-1f),.0001f)
                    assertEquals(start,stroke.coordinate(i,Float.NaN),.0001f)
                    assertEquals(end,stroke.coordinate(i,2f),.0001f)
                    assertEquals((start+end)/2f,stroke.coordinate(i,.5f),.0001f)
                }
            }
        }
    }
    @Test fun menuEndsAtCrossAndPlusCollapsesToMinus() {
        val menu=CampusMorphPair.MenuClose.strokes
        assertEquals(5f,menu[0].coordinate(0,1f),.0001f)
        assertEquals(19f,menu[0].coordinate(7,1f),.0001f)
        assertEquals(19f,menu[1].coordinate(1,1f),.0001f)
        assertEquals(5f,menu[1].coordinate(7,1f),.0001f)
        val vertical=CampusMorphPair.PlusMinus.strokes[1]
        for(i in 0 until vertical.coordinateCount) assertEquals(12f,vertical.coordinate(i,1f),.0001f)
    }
    @Test fun searchCircleBecomesContinuousDiagonal() {
        val ring=CampusMorphPair.SearchClose.strokes[0]
        assertEquals(26,ring.coordinateCount)
        assertEquals(6f,ring.coordinate(0,1f),.0001f)
        assertEquals(18f,ring.coordinate(25,1f),.0001f)
        for(i in 0 until 26 step 2) assertEquals(ring.coordinate(i,1f),ring.coordinate(i+1,1f),.0001f)
    }
}
