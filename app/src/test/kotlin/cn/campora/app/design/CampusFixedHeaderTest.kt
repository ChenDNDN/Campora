package cn.campora.app.design

import org.junit.Assert.*
import org.junit.Test

class CampusFixedHeaderTest {
    @Test fun targetSlotsFollowSceneNotOutgoingPage() {
        assertEquals(CampusHeaderScene.Root,CampusHeaderScene.resolve(true,false,"",false))
        assertEquals(CampusHeaderScene.Detail,CampusHeaderScene.resolve(false,false,"",false))
        assertEquals(CampusHeaderScene.SettingsRoot,CampusHeaderScene.resolve(true,true,"",false))
        assertEquals(CampusHeaderScene.SettingsAuth,CampusHeaderScene.resolve(true,true,"统一身份认证",false))
        assertEquals(CampusHeaderScene.SettingsDetail,CampusHeaderScene.resolve(true,true,"通知",false))
        assertEquals(CampusHeaderScene.Scanner,CampusHeaderScene.resolve(true,true,"",true))
        assertEquals(HeaderRight.Plus,CampusHeaderScene.Root.right)
        assertEquals(HeaderRight.Info,CampusHeaderScene.SettingsRoot.right)
        assertEquals(HeaderRight.AuthInfo,CampusHeaderScene.SettingsAuth.right)
        assertNull(CampusHeaderScene.Detail.right)
        assertNull(CampusHeaderScene.SettingsDetail.right)
        assertNull(CampusHeaderScene.Scanner.right)
        assertFalse(CampusHeaderScene.Root.back)
        CampusHeaderScene.values().filter { it!=CampusHeaderScene.Root }.forEach { assertTrue(it.back) }
    }

    @Test fun allHeaderGlyphsUseMatchingContinuousContours() {
        HeaderGlyph.values().forEach { from -> HeaderGlyph.values().forEach { to ->
            val forward=CampusHeaderGeometry.morph(from,to)
            val reverse=CampusHeaderGeometry.morph(to,from)
            assertEquals(3,forward.size)
            forward.forEachIndexed { index,path ->
                assertEquals(26,path.coordinateCount)
                for(i in 0 until path.coordinateCount) {
                    val a=path.coordinate(i,0f)
                    val b=path.coordinate(i,1f)
                    assertTrue(a in 0f..24f && b in 0f..24f)
                    assertEquals(b,reverse[index].coordinate(i,0f),.0001f)
                    assertEquals(a,reverse[index].coordinate(i,1f),.0001f)
                    assertEquals((a+b)/2f,path.coordinate(i,.5f),.0001f)
                    assertEquals(a,CampusHeaderGeometry.blend(a,b,0f),.0001f)
                    assertEquals(b,CampusHeaderGeometry.blend(a,b,1f),.0001f)
                }
            }
        } }
    }
}
