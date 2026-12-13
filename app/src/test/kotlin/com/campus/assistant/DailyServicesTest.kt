package com.campus.assistant

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class DailyServicesTest {
    @Test fun busDaysAndDirectionsUseActualAsset() {
        val file=File("src/main/assets/campus_reference.json")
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

    @Test fun cameraRestartsSampleWindowAfterHitch() {
        val gate=PreviewStability(maximumGapMs=110)
        repeat(5) { assertFalse(gate.observe(it+1L,it*33L)) }
        repeat(5) { assertFalse(gate.observe(it+6L,300L+it*33)) }
        assertTrue(gate.observe(11,465))
    }
}
