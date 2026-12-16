package cn.campora.app.feature.academic

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

object AcademicLogic {
    fun week(start: LocalDate, date: LocalDate, total: Int): Int? {
        require(start.dayOfWeek == DayOfWeek.MONDAY && total in 1..32)
        val days = ChronoUnit.DAYS.between(start, date)
        return if (days < 0 || days >= total * 7L) null else (days / 7 + 1).toInt()
    }
    fun courseDate(start: LocalDate, week: Int, day: Int): LocalDate {
        require(start.dayOfWeek == DayOfWeek.MONDAY && week in 1..32 && day in 1..7)
        return start.plusDays(((week - 1) * 7 + day - 1).toLong())
    }
    fun validSlots(first: Int, last: Int, start: String, end: String): Boolean = runCatching {
        first in 1..14 && last in first..14 && start.matches(Regex("[0-9]{2}:[0-9]{2}")) && end.matches(Regex("[0-9]{2}:[0-9]{2}")) && LocalTime.parse(start) < LocalTime.parse(end)
    }.getOrDefault(false)
    fun assignmentMatches(status: String, filter: String): Boolean = when(filter) {
        "pending" -> status in setOf("99", "2")
        "done" -> status in setOf("0", "1")
        "all" -> true
        else -> false
    }
}
