package com.campus.assistant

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
