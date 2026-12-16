package cn.campora.app.feature.home

import cn.campora.app.school.bupt.busTrips
import cn.campora.app.school.bupt.formatBusCountdown
import cn.campora.app.school.bupt.nextBusTrip
import cn.campora.app.school.bupt.noticeRows
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import cn.campora.app.feature.academic.*
import cn.campora.app.motion.*

class DailyServicesTest {
    @Test fun busDaysAndDirectionsUseActualAsset() {
        val file=File("src/main/assets/school/bupt/campus_reference.json")
        val schedule=JSONObject(file.readText()).getJSONObject("busSchedule")
        val west=schedule.getJSONArray("xitucheng")
        val north=schedule.getJSONArray("shahe")
        assertEquals(listOf("08:30" to 1),busTrips(west,6))
        assertEquals(listOf("17:30" to 1),busTrips(north,7))
        assertEquals(3,busTrips(west,5).toMap()["12:00"])
        assertFalse(busTrips(north,5).toMap().containsKey("21:10"))
        assertEquals(8,busTrips(north,1).size)
        assertTrue(busTrips(null,1).isEmpty())
        assertTrue(busTrips(west,0).isEmpty())
    }

    @Test fun noticeTablesCoverRegularScheduleAndEveryWeekday() {
        val schedule=JSONObject(File("src/main/assets/school/bupt/campus_reference.json").readText()).getJSONObject("busSchedule")
        fun matrix(origin:String)=noticeRows(schedule.getJSONArray(origin))
            .map { it.time+" "+it.counts.joinToString("") }
        assertEquals(listOf("06:50 2222100","07:50 1111100","08:30 1111111","12:00 2222300",
            "13:30 2222100","16:50 1111000","19:30 1111100"),matrix("xitucheng"))
        assertEquals(listOf("06:30 1111100","09:50 1111100","11:40 2222100","13:00 1111100",
            "15:45 2222200","17:30 1111111","18:25 1111100","21:10 1111000"),matrix("shahe"))
        val nextWest=nextBusTrip(schedule.getJSONArray("xitucheng"),1,8*60+10)
        assertEquals("08:30",nextWest?.time)
        assertEquals(1,nextWest?.count)
        assertEquals(20,nextWest?.minutesRemaining)
        assertNull(nextBusTrip(schedule.getJSONArray("xitucheng"),6,9*60))
        assertEquals("即将发车",formatBusCountdown(0))
        assertEquals("20 分钟后",formatBusCountdown(20))
        assertEquals("2 小时后",formatBusCountdown(120))
        assertEquals("1 小时 15 分钟后",formatBusCountdown(75))
    }

    @Test fun pointerUsesLessonRowsAndCompressesBreaks() {
        assertNull(TimetableLayout.pointerRow(479))
        assertEquals(0f,TimetableLayout.pointerRow(480))
        assertEquals(1f,TimetableLayout.pointerRow(526))
        assertEquals(5f,TimetableLayout.pointerRow(750))
        assertEquals(5f,TimetableLayout.pointerRow(780))
        assertEquals(14f,TimetableLayout.pointerRow(1255))
        assertNull(TimetableLayout.pointerRow(1256))
    }

    @Test fun cameraRestartsSampleWindowAfterHitch() {
        val gate=PreviewStability(maximumGapMs=110)
        repeat(5) { assertFalse(gate.observe(it+1L,it*33L)) }
        repeat(5) { assertFalse(gate.observe(it+6L,300L+it*33)) }
        assertTrue(gate.observe(11,465))
    }
}
