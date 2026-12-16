package cn.campora.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyChannelPolicyTest {
    @Test
    fun normalizeFallsBackToAllFiveChannelsWhenBlankOrInvalid() {
        assertEquals(dailyDestinations, DailyChannelPolicy.normalize(null))
        assertEquals(dailyDestinations, DailyChannelPolicy.normalize(""))
        assertEquals(dailyDestinations, DailyChannelPolicy.normalize("unknown,invalid"))
    }

    @Test
    fun normalizeDeduplicatesAndPreservesOrder() {
        val result = DailyChannelPolicy.normalize("bus, schedule, bus, exams, invalid")
        assertEquals(listOf("bus", "schedule", "exams"), result.map { it.route })
        assertEquals("bus,schedule,exams", DailyChannelPolicy.encode(result))
    }

    @Test
    fun removeAlwaysKeepsAtLeastOneChannel() {
        val one = DailyChannelPolicy.normalize("schedule")
        assertEquals(one, DailyChannelPolicy.remove(one, "schedule"))

        val two = DailyChannelPolicy.normalize("schedule,bus")
        val remaining = DailyChannelPolicy.remove(two, "schedule")
        assertEquals(listOf("bus"), remaining.map { it.route })
        assertEquals(remaining, DailyChannelPolicy.remove(remaining, "bus"))
    }

    @Test
    fun addAndMoveUpdateChannelsSafely() {
        val initial = DailyChannelPolicy.normalize("schedule,bus")
        val added = DailyChannelPolicy.add(initial, "assignments")
        assertEquals(listOf("schedule", "bus", "assignments"), added.map { it.route })
        assertEquals(added, DailyChannelPolicy.add(added, "assignments"))
        assertEquals(added, DailyChannelPolicy.add(added, "nonexistent"))

        val moved = DailyChannelPolicy.move(added, 2, 0)
        assertEquals(listOf("assignments", "schedule", "bus"), moved.map { it.route })
        assertEquals(moved, DailyChannelPolicy.move(moved, -1, 0))
        assertEquals(moved, DailyChannelPolicy.move(moved, 0, 10))

        val hidden = DailyChannelPolicy.hidden(moved)
        assertEquals(listOf("rooms", "exams"), hidden.map { it.route })
        assertTrue(hidden.none { h -> moved.any { it.route == h.route } })
    }
}
