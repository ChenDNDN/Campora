package cn.campora.app.feature.academic

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AcademicRoomsTest {
    @Test
    fun occupiedSlotsTodayExcludesHiddenCoursesAndMatchesDayOfWeek() {
        val today = LocalDate.of(2026, 9, 7) // Monday (week 2 from 2026-08-31)
        val data = JSONObject()
            .put(
                "academicSchedule",
                JSONObject()
                    .put("accountKey", "bupt:2026")
                    .put("termId", "2026-2027-1")
                    .put("termStart", "2026-08-31")
                    .put("weeks", 16)
                    .put(
                        "courses",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("name", "高等数学")
                                    .put("courseKey", "math")
                                    .put("day", 1)
                                    .put("startSlot", 1)
                                    .put("endSlot", 2)
                                    .put("weeks", JSONArray(listOf(1, 2)))
                            )
                            .put(
                                JSONObject()
                                    .put("name", "大学物理")
                                    .put("courseKey", "phys")
                                    .put("day", 1)
                                    .put("startSlot", 3)
                                    .put("endSlot", 4)
                                    .put("weeks", JSONArray(listOf(1, 2)))
                            )
                            .put(
                                JSONObject()
                                    .put("name", "线性代数")
                                    .put("courseKey", "la")
                                    .put("day", 2)
                                    .put("startSlot", 5)
                                    .put("endSlot", 6)
                                    .put("weeks", JSONArray(listOf(2)))
                            )
                    )
            )
            .put(
                "academicDeletions",
                JSONArray().put(
                    JSONObject()
                        .put("scope", """["bupt:2026","2026-2027-1","2026-08-31"]""")
                        .put("course", "phys")
                        .put("week", 0)
                        .put("meeting", "1|3|4")
                )
            )

        assertTrue(AcademicRoomsLogic.hasTodaySchedule(data, today))
        assertEquals(setOf(1, 2), AcademicRoomsLogic.occupiedSlotsToday(data, today))
    }

    @Test
    fun buildSectionsFiltersUpcomingBusyAndGroupsBuildings() {
        val today = LocalDate.of(2026, 9, 7)
        val snapshot = JSONObject()
            .put("date", "2026-09-07")
            .put(
                "periods",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("name", "第 1 节")
                            .put("time", "08:00–08:45")
                            .put("rooms", JSONArray(listOf("教学实验综合楼-N101(200)", "智慧教学楼-102(60)")))
                    )
                    .put(
                        JSONObject()
                            .put("name", "第 3 节")
                            .put("time", "09:50–10:35")
                            .put("rooms", JSONArray(listOf("教学实验综合楼-N201(180)")))
                    )
                    .put(
                        JSONObject()
                            .put("name", "第 6 节")
                            .put("time", "13:00–13:45")
                            .put("rooms", JSONArray(listOf("教学实验综合楼-S103(230)", "智慧教学楼-302(67)", "2-201(180)")))
                    )
            )

        // At 10:00 with avoidBusy={3} and upcomingOnly=true -> period 1 ended, period 3 busy -> only period 6 remains
        val filtered = AcademicRoomsLogic.buildSections(
            snapshot = snapshot,
            query = "",
            avoidBusy = true,
            occupiedSlots = setOf(3),
            upcomingOnly = true,
            today = today,
            nowTime = LocalTime.of(10, 0)
        )
        assertEquals(listOf("第 6 节"), filtered.map { it.name })
        assertEquals(3, filtered[0].totalRooms)
        assertEquals(listOf("教学实验综合楼", "智慧教学楼", "教学楼教室"), filtered[0].groups.map { it.building })
        assertEquals("S103", filtered[0].groups[0].rooms[0].label)
        assertEquals("230", filtered[0].groups[0].rooms[0].capacity)
        assertEquals("2-201", filtered[0].groups[2].rooms[0].label)

        // Query search filters by building or room code cleanly
        val searched = AcademicRoomsLogic.buildSections(
            snapshot = snapshot,
            query = "智慧",
            avoidBusy = false,
            occupiedSlots = emptySet(),
            upcomingOnly = false,
            today = today,
            nowTime = LocalTime.of(10, 0)
        )
        assertEquals(2, searched.size)
        assertFalse(searched.any { s -> s.groups.any { it.building == "教学实验综合楼" } })
    }

    @Test
    fun countUniqueRoomsDeduplicatesAcrossPeriodsButKeepsDistinctBuildings() {
        val sections = listOf(
            RoomPeriodSection(
                key = "p1", name = "第 1 节", time = "08:00-08:45", periodNum = 1,
                groups = listOf(
                    RoomBuildingGroup("教一", listOf(RoomTag("101", "50"), RoomTag("102", "60"))),
                    RoomBuildingGroup("教二", listOf(RoomTag("101", "80")))
                ),
                totalRooms = 3
            ),
            RoomPeriodSection(
                key = "p2", name = "第 2 节", time = "08:50-09:35", periodNum = 2,
                groups = listOf(
                    RoomBuildingGroup("教一", listOf(RoomTag("101", "50"), RoomTag("103", "40")))
                ),
                totalRooms = 2
            )
        )
        // Unique rooms: 教一-101, 教一-102, 教二-101, 教一-103 -> 4 (not 5!)
        assertEquals(4, AcademicRoomsLogic.countUniqueRooms("shahe", sections))
    }

    @Test
    fun historicalSnapshotIgnoresTodayBusyAndUpcomingFilters() {
        val today = LocalDate.of(2026, 12, 18)
        val historical = JSONObject()
            .put("date", "2026-12-10")
            .put("periods", JSONArray().put(
                JSONObject().put("name", "第 1 节").put("time", "08:00-08:45")
                    .put("rooms", JSONArray(listOf("教一-101(50)")))
            ))
        val result = AcademicRoomsLogic.buildSections(
            snapshot = historical,
            query = "",
            avoidBusy = true,
            occupiedSlots = setOf(1),
            upcomingOnly = true,
            today = today,
            nowTime = LocalTime.of(20, 0)
        )
        assertEquals(1, result.size)
    }
}
