package cn.campora.app.motion
import org.junit.Assert.assertEquals
import org.junit.Test
class PageScrollMemoryTest {
    @Test fun positionsAreIndependentAndRestored() {
        val memory=PageScrollMemory()
        memory.put("home",3,42)
        memory.put("schedule",8,15)
        assertEquals(ScrollPosition(3,42),memory.get("home"))
        assertEquals(ScrollPosition(8,15),memory.get("schedule"))
        assertEquals(ScrollPosition(),memory.get("notices"))
    }
}
