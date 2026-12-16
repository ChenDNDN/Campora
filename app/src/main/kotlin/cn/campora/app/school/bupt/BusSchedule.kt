package cn.campora.app.school.bupt

import org.json.JSONArray

/** Counts are ordered Monday to Sunday, matching ISO dayOfWeek. */
internal fun busTrips(rows: JSONArray?, day: Int): List<Pair<String, Int>> {
    if (rows == null || day !in 1..7) return emptyList()
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONArray(index) ?: return@mapNotNull null
        val count = row.optJSONArray(1)?.optInt(day - 1, 0) ?: 0
        val time = row.optString(0)
        if (count > 0 && time.isNotBlank()) time to count else null
    }
}

internal data class NoticeTrip(val time: String, val counts: List<Int>)

internal data class NextBusInfo(val time: String, val count: Int, val minutesRemaining: Int)

/** Parses the regular semester weekly timetable (effective 2026-09-07). */
internal fun noticeRows(rows: JSONArray?): List<NoticeTrip> {
    val days = (1..7).map { busTrips(rows, it).toMap() }
    return days.flatMap { it.keys }.distinct().sorted().map { time ->
        NoticeTrip(time, days.map { it[time] ?: 0 })
    }
}

internal fun parseBusMinutes(time: String): Int? {
    val parts = time.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

/** Finds the next departure today at or after [nowMinutes] (minutes since 00:00). */
internal fun nextBusTrip(rows: JSONArray?, dayOfWeek: Int, nowMinutes: Int): NextBusInfo? {
    val trips = busTrips(rows, dayOfWeek)
    for ((time, count) in trips) {
        val dep = parseBusMinutes(time) ?: continue
        if (dep >= nowMinutes) {
            return NextBusInfo(time = time, count = count, minutesRemaining = dep - nowMinutes)
        }
    }
    return null
}

internal fun formatBusCountdown(minutes: Int): String = when {
    minutes <= 0 -> "即将发车"
    minutes < 60 -> "${minutes} 分钟后"
    minutes % 60 == 0 -> "${minutes / 60} 小时后"
    else -> "${minutes / 60} 小时 ${minutes % 60} 分钟后"
}
