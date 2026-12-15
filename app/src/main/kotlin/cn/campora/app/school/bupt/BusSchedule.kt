package cn.campora.app.school.bupt

import cn.campora.app.*

import org.json.JSONArray

/** Counts are ordered Monday to Sunday, matching ISO dayOfWeek. */
internal fun busTrips(rows:JSONArray?,day:Int):List<Pair<String,Int>> {
    if(rows==null || day !in 1..7) return emptyList()
    return (0 until rows.length()).mapNotNull { index ->
        val row=rows.optJSONArray(index) ?: return@mapNotNull null
        val count=row.optJSONArray(1)?.optInt(day-1,0) ?: 0
        val time=row.optString(0)
        if(count>0 && time.isNotBlank()) time to count else null
    }
}

internal data class NoticeTrip(val time:String,val counts:List<Int>)

/** 2026-08-19 logistics notice, tables 1–2. Every departure runs one coach daily. */
internal fun noticeRows(rows:JSONArray?,from:String,early:Boolean):List<NoticeTrip> {
    if(early) {
        val times=when(from) {
            "xitucheng" -> listOf("06:30","08:30","12:00","13:30","14:00","19:00")
            "shahe" -> listOf("06:30","09:00","11:00","13:30","15:50","18:50")
            else -> emptyList()
        }
        return times.map { NoticeTrip(it,List(7) { 1 }) }
    }
    val days=(1..7).map { busTrips(rows,it).toMap() }
    return days.flatMap { it.keys }.distinct().sorted().map { time ->
        NoticeTrip(time,days.map { it[time] ?: 0 })
    }
}
