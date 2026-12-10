package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test

class MenuMorphTest {
    @Test fun exactAnchorAtEveryProgress() {
        for(p in listOf(0f,.25f,.5f,.75f,1f)) {
            val bounds=menuMorphBounds(144f,250f,48f,p)
            assertEquals(144f,bounds.left+bounds.width,.0001f)
            assertTrue(bounds.width in 48f..144f)
            assertTrue(bounds.height in 48f..250f)
        }
        assertEquals(MenuMorphBounds(96f,48f,48f),menuMorphBounds(144f,250f,48f,0f))
        assertEquals(MenuMorphBounds(0f,144f,250f),menuMorphBounds(144f,250f,48f,1f))
    }
    @Test fun shadowDefaultsAreLighterAndWider() {
        val menu=CampusShadows.lobes(CampusElevation.Menu)
        assertEquals(.05f,menu.first().alpha,.00001f)
        assertEquals(4.5f,menu.first().extent,.00001f)
        assertEquals(21f,menu.maxOf { it.extent+it.y },.00001f)
    }
}
