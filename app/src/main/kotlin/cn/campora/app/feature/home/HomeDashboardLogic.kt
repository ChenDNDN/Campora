package cn.campora.app.feature.home

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.Duration

internal data class HomeLesson(val id:String,val name:String,val room:String,val date:LocalDate,val start:LocalTime,val end:LocalTime)
internal enum class HomeLessonState { DONE, ONGOING, UPCOMING }
internal object HomeDashboardLogic {
    fun state(lesson:HomeLesson,now:ZonedDateTime):HomeLessonState {
        val instant=now.toLocalDateTime()
        return when {
            !instant.isBefore(lesson.date.atTime(lesson.end)) -> HomeLessonState.DONE
            !instant.isBefore(lesson.date.atTime(lesson.start)) -> HomeLessonState.ONGOING
            else -> HomeLessonState.UPCOMING
        }
    }
    fun featured(today:List<HomeLesson>,tomorrow:List<HomeLesson>,now:ZonedDateTime):HomeLesson? {
        val sorted=today.sortedBy { it.start }
        return sorted.firstOrNull { state(it,now)==HomeLessonState.ONGOING }
            ?: sorted.firstOrNull { state(it,now)==HomeLessonState.UPCOMING }
            ?: if(sorted.isNotEmpty()) tomorrow.minByOrNull { it.start } else null
    }
    fun minutesUntil(lesson:HomeLesson,now:ZonedDateTime):Long =
        ((Duration.between(now.toLocalDateTime(),lesson.date.atTime(lesson.start)).seconds.coerceAtLeast(0L)+59L)/60L)
    fun countdown(minutes:Long):String {
        val hours=minutes/60
        val rest=minutes%60
        return when {
            hours==0L -> "${rest} 分钟"
            rest==0L -> "${hours} 小时"
            else -> "${hours} 小时 ${rest} 分钟"
        }
    }
    fun examDate(value:String):LocalDate?=runCatching { LocalDate.parse(value.trim().take(10)) }.getOrNull()
    fun greeting(hour:Int)=when(hour) { in 5..10->"上午好";in 11..13->"中午好";in 14..17->"下午好";else->"晚上好" }
}
