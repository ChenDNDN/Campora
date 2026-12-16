package cn.campora.app.motion
import org.junit.Assert.assertEquals
import org.junit.Test
class ImeSearchMotionTest {
    @Test fun progressUsesOnlyNativeInsets() {
        assertEquals(1f,imeSearchExpansion(600,600),0.0001f)
        assertEquals(0.75f,imeSearchExpansion(450,600),0.0001f)
        assertEquals(0f,imeSearchExpansion(0,600),0.0001f)
        assertEquals(0f,imeSearchExpansion(0,0),0.0001f)
    }
}
