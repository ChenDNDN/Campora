package cn.campora.app.feature.academic

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AcademicExamsTest {
    @Test
    fun parseDateSupportsCommonAcademicFormats() {
        assertEquals(LocalDate.of(2026, 6, 22), AcademicExamsLogic.parseDate("2026-06-22 08:30-10:30"))
        assertEquals(LocalDate.of(2026, 7, 3), AcademicExamsLogic.parseDate("2026/7/3 14:00"))
        assertEquals(LocalDate.of(2026, 12, 18), AcademicExamsLogic.parseDate("2026年12月18日 09:00"))
        assertNull(AcademicExamsLogic.parseDate("待公布"))
    }

    @Test
    fun buildItemsSortsTodayUpcomingUndatedPastAndFiltersProperly() {
        val today = LocalDate.of(2026, 6, 20)
        val rows = listOf(
            JSONObject().put("name", "已考课程").put("time", "2026-06-15 09:00-11:00").put("place", "教三 101"),
            JSONObject().put("name", "待定课程").put("time", "待公布"),
            JSONObject().put("name", "较晚考试").put("time", "2026-06-25 14:00-16:00").put("place", "教二 202"),
            JSONObject().put("name", "今日考试").put("time", "2026-06-20 08:30-10:30").put("place", "教一 305"),
            JSONObject().put("name", "明天考试").put("time", "2026-06-21 10:00-12:00").put("place", "教四 102")
        )
        val sorted = AcademicExamsLogic.buildItems(rows, today, LocalTime.of(9, 0))
        assertEquals(
            listOf("今日考试", "明天考试", "较晚考试", "待定课程", "已考课程"),
            sorted.map { it.name }
        )
        assertEquals("今天", sorted[0].badgeLabel)
        assertEquals("明天", sorted[1].badgeLabel)
        assertEquals("还有 5 天", sorted[2].badgeLabel)
        assertEquals("待公布", sorted[3].badgeLabel)
        assertEquals("已结束", sorted[4].badgeLabel)

        assertEquals(AcademicExamsLogic.pendingCount(sorted), AcademicExamsLogic.filter(sorted, "upcoming").size)
        assertEquals(4, AcademicExamsLogic.filter(sorted, "upcoming").size)
        assertEquals(listOf("已考课程"), AcademicExamsLogic.filter(sorted, "past").map { it.name })

        // Same-day exam moves to PAST after explicit end time without fabricating missing end times.
        val afterMorning = AcademicExamsLogic.buildItems(rows, today, LocalTime.of(11, 0))
        assertEquals(ExamPhase.PAST, afterMorning.first { it.name == "今日考试" }.phase)
        val noEndTime = AcademicExamsLogic.buildItems(
            listOf(JSONObject().put("name", "无结束时间").put("time", "2026-06-20 08:30")),
            today,
            LocalTime.of(18, 0)
        )
        assertEquals(ExamPhase.TODAY, noEndTime.single().phase)
    }
}
