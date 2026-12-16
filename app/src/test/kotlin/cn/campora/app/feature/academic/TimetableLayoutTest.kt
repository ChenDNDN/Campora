package cn.campora.app.feature.academic

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class TimetableLayoutTest {
    @Test fun allocatesLanesOnlyForOverlappingCourses() {
        val blocks=TimetableLayout.intervals(listOf(Triple("a",480,570),Triple("b",540,600),Triple("c",600,660)))
        assertEquals(2,blocks.first { it.id=="a" }.lanes)
        assertNotEquals(blocks.first { it.id=="a" }.lane,blocks.first { it.id=="b" }.lane)
        assertEquals(1,blocks.first { it.id=="c" }.lanes)
    }
    @Test fun timePointerRequiresMatchingDateAndRange() {
        val now=ZonedDateTime.parse("2026-12-12T10:27:00+08:00[Asia/Shanghai]")
        assertEquals(627,TimetableLayout.todayMinute(now.toLocalDate(),now,480,1260))
        assertNull(TimetableLayout.todayMinute(now.toLocalDate().minusDays(7),now,480,1260))
        assertNull(TimetableLayout.todayMinute(now.toLocalDate(),now,720,1260))
        assertEquals(605,TimetableLayout.minute("10:05"))
        assertNull(TimetableLayout.minute("invalid"))
    }
}
