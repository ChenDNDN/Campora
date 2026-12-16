package cn.campora.app.feature.home

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

class HomeDashboardLogicTest {
    private val now=ZonedDateTime.parse("2026-12-12T10:00:00+08:00[Asia/Shanghai]")
    private fun lesson(id:String,start:String,end:String,date:LocalDate=now.toLocalDate()) =
        HomeLesson(id,id,"S203",date,LocalTime.parse(start),LocalTime.parse(end))
    @Test fun choosesOngoingThenNextThenTomorrow() {
        val past=lesson("past","08:00","09:35")
        val ongoing=lesson("ongoing","09:40","11:10")
        val next=lesson("next","14:00","15:35")
        val tomorrow=lesson("tomorrow","08:00","09:35",now.toLocalDate().plusDays(1))
        assertEquals(ongoing,HomeDashboardLogic.featured(listOf(next,past,ongoing),listOf(tomorrow),now))
        assertEquals(next,HomeDashboardLogic.featured(listOf(next,past),listOf(tomorrow),now))
        assertEquals(tomorrow,HomeDashboardLogic.featured(listOf(past),listOf(tomorrow),now))
        assertNull(HomeDashboardLogic.featured(emptyList(),listOf(tomorrow),now))
    }
    @Test fun compactCountdownKeepsTheMinuteBoundary() {
        assertEquals("1 分钟",HomeDashboardLogic.countdown(1))
        assertEquals("59 分钟",HomeDashboardLogic.countdown(59))
        assertEquals("1 小时",HomeDashboardLogic.countdown(60))
        assertEquals("2 小时 5 分钟",HomeDashboardLogic.countdown(125))
    }
    @Test fun exactStartAndEndAndCountdown() {
        val current=lesson("current","10:00","11:00")
        assertEquals(HomeLessonState.ONGOING,HomeDashboardLogic.state(current,now))
        assertEquals(HomeLessonState.DONE,HomeDashboardLogic.state(current,now.plusHours(1)))
        assertEquals(11L,HomeDashboardLogic.minutesUntil(lesson("next","10:11","11:00"),now.plusSeconds(1)))
        assertNull(HomeDashboardLogic.examDate("待公布"))
        assertEquals(now.toLocalDate(),HomeDashboardLogic.examDate("2026-12-12 10:00"))
    }
}
