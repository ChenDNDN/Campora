package cn.campora.app.reminder

import cn.campora.app.feature.academic.visibleCourses

import cn.campora.app.school.bupt.busTrips
import org.json.JSONArray
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import cn.campora.app.data.*
import cn.campora.app.feature.academic.*

internal val reminderZone:ZoneId=ZoneId.of("Asia/Shanghai")
internal const val minuteMs=60_000L
internal data class ReminderOptions(
    val enabled:Boolean=false,val before:Boolean=true,val lead:Int=15,
    val live:Boolean=true,val progress:Boolean=true,val breaks:Boolean=true,
    val exams:Boolean=false,val homework:Boolean=false,val bus:Boolean=false,
    val quiet:Boolean=true,val privateLock:Boolean=true,val useArchive:Boolean=false
) {
    fun json()=JSONObject().put("enabled",enabled).put("before",before).put("lead",lead)
        .put("live",live).put("progress",progress).put("breaks",breaks)
        .put("exams",exams).put("homework",homework).put("bus",bus)
        .put("quiet",quiet).put("private",privateLock).put("archive",useArchive).toString()
    companion object {
        fun read(o:JSONObject)=ReminderOptions(o.optBoolean("enabled"),o.optBoolean("before",true),
            o.optInt("lead",15).coerceIn(1,60),o.optBoolean("live",true),o.optBoolean("progress",true),
            o.optBoolean("breaks",true),o.optBoolean("exams"),o.optBoolean("homework"),o.optBoolean("bus"),
            o.optBoolean("quiet",true),o.optBoolean("private",true),o.optBoolean("archive"))
    }
}

internal enum class ReminderKind(val route:String,val label:String,val lead:Int) {
    COURSE("schedule","即将上课",0),EXAM("exams","考试提醒",60),
    HOMEWORK("assignments","作业截止提醒",60),BUS("bus","班车提醒",15)
}

internal data class ReminderEvent(val kind:ReminderKind,val title:String,val room:String,
    val start:Long,val end:Long,val id:String="") {
    fun encode()=JSONArray(listOf(kind.name,title.take(128),room.take(128),start,end,id.take(256)))
    fun startClock()=Instant.ofEpochMilli(start).atZone(reminderZone).format(DateTimeFormatter.ofPattern("HH:mm"))
    companion object {
        fun decode(a:JSONArray)=ReminderEvent(ReminderKind.valueOf(a.getString(0)),a.getString(1),
            a.getString(2),a.getLong(3),a.getLong(4),a.getString(5))
    }
}

internal enum class CoursePhase { BEFORE,IN_CLASS,BREAK }
internal data class CourseCard(val event:ReminderEvent,val phase:CoursePhase) {
    val deadline get()=if(phase==CoursePhase.IN_CLASS) event.end else event.start
    fun progress(now:Long)=((now-event.start)*100/(event.end-event.start).coerceAtLeast(1)).toInt().coerceIn(0,100)
}

internal data class ReminderSyncSpec(
    val keepScheduleWhileBusy: Boolean = false,
    val scheduleAvailable: Boolean = false,
    val examsAvailable: Boolean = false,
    val homeworkAvailable: Boolean = false,
    val busCampus: String = ""
)

internal object ReminderPlan {
    private fun epoch(day:LocalDate,time:LocalTime)=day.atTime(time).atZone(reminderZone).toInstant().toEpochMilli()
    private val dateTime=Regex("""(\d{4})[-年/.](\d{1,2})[-月/.](\d{1,2})日?[ T]+(\d{1,2}):(\d{2})""")
    fun parseDateTime(raw:String):Long? {
        runCatching { OffsetDateTime.parse(raw.trim()).toInstant().toEpochMilli() }.getOrNull()?.let { return it }
        val fields=dateTime.find(raw)?.groupValues?.drop(1)?.map { it.toInt() } ?: return null
        return runCatching { epoch(LocalDate.of(fields[0],fields[1],fields[2]),LocalTime.of(fields[3],fields[4])) }.getOrNull()
    }

    fun lessons(data:JSONObject):List<ReminderEvent> {
        val s=data.optJSONObject("academicSchedule") ?: return emptyList()
        val monday=runCatching { LocalDate.parse(s.text("termStart")) }.getOrNull() ?: return emptyList()
        if(monday.dayOfWeek!=DayOfWeek.MONDAY) return emptyList()
        return (1..s.optInt("weeks").coerceIn(0,32)).flatMap { week ->
            visibleCourses(data,week).first.mapNotNull { row ->
                runCatching {
                    val day=AcademicLogic.courseDate(monday,week,row.getInt("day"))
                    val start=epoch(day,LocalTime.parse(row.text("start")))
                    val end=epoch(day,LocalTime.parse(row.text("end")))
                    ReminderEvent(ReminderKind.COURSE,row.text("name"),row.text("room"),start,end,row.text("id"))
                        .takeIf { start<end && it.title.isNotBlank() }
                }.getOrNull()
            }
        }
    }
    fun deadlines(data:JSONObject,kind:ReminderKind):List<ReminderEvent> {
        val exam=kind==ReminderKind.EXAM
        return data.optJSONObject(if(exam) "examSnapshot" else "assignmentSnapshot")
            ?.optJSONArray("items").objects().mapNotNull { row ->
                if(!exam && !AcademicLogic.assignmentMatches(row.text("status"),"pending")) return@mapNotNull null
                val time=parseDateTime(row.text(if(exam) "time" else "due")) ?: return@mapNotNull null
                val title=row.text(if(exam) "name" else "title")
                val id=row.text("id")
                ReminderEvent(kind,title,row.text(if(exam) "place" else "course"),time,time,id)
                    .takeIf { title.isNotBlank() }
            }
    }

    fun planEvents(
        opt: ReminderOptions,
        scope: String,
        spec: ReminderSyncSpec,
        data: JSONObject,
        old: List<ReminderEvent>,
        now: Long
    ): List<ReminderEvent> {
        if (!opt.enabled) return emptyList()
        return buildList {
            if (scope.isNotEmpty()) {
                if (opt.before || opt.live) {
                    if (spec.scheduleAvailable && data.has("academicSchedule")) addAll(lessons(data))
                    else if (spec.keepScheduleWhileBusy) addAll(old.filter { it.kind == ReminderKind.COURSE })
                }
                if (opt.exams) {
                    if (spec.examsAvailable && data.has("examSnapshot")) addAll(deadlines(data, ReminderKind.EXAM))
                    else if (spec.keepScheduleWhileBusy) addAll(old.filter { it.kind == ReminderKind.EXAM })
                }
                if (opt.homework) {
                    if (spec.homeworkAvailable && data.has("assignmentSnapshot")) addAll(deadlines(data, ReminderKind.HOMEWORK))
                }
            }
        }.filter { retain(it, now, opt) }.distinct().sortedBy { it.start }
    }
    fun buses(reference:JSONObject,campus:String,day:LocalDate):List<ReminderEvent> {
        val rows=reference.optJSONObject("busSchedule")?.optJSONArray(campus) ?: return emptyList()
        val west=campus=="xitucheng"
        return listOf(day,day.plusDays(1)).flatMap { date ->
            busTrips(rows,date.dayOfWeek.value).map { (time,_) ->
                val start=epoch(date,LocalTime.parse(time))
                ReminderEvent(ReminderKind.BUS,if(west) "西土城路 → 沙河" else "沙河 → 西土城路",
                    if(west) "教三楼西侧" else "学生活动中心南侧",start,start)
            }
        }
    }

    fun course(events:List<ReminderEvent>,now:Long,opt:ReminderOptions):CourseCard? {
        val courses=events.filter { it.kind==ReminderKind.COURSE }
        val current=courses.filter { now in it.start until it.end }.maxByOrNull { it.start }
        if(current!=null && opt.live) return CourseCard(current,CoursePhase.IN_CLASS)
        val next=courses.filter { it.start>now }.minByOrNull { it.start } ?: return null
        val previous=courses.filter { it.end<=now }.maxByOrNull { it.end }
        if(opt.live && opt.breaks && current==null && previous!=null &&
            next.start-previous.end<=45*minuteMs && now<next.start)
            return CourseCard(next,CoursePhase.BREAK)
        if(opt.before && next.start-now<=opt.lead*minuteMs) return CourseCard(next,CoursePhase.BEFORE)
        return null
    }
    fun retain(event:ReminderEvent,now:Long,opt:ReminderOptions):Boolean =
        event.end>now || (event.kind==ReminderKind.COURSE && opt.live && opt.breaks && event.end>now-45*minuteMs)

    fun next(events:List<ReminderEvent>,now:Long,opt:ReminderOptions,card:CourseCard?):Long? {
        var next=Long.MAX_VALUE
        fun add(t:Long) { if(t>now && t<next) next=t }
        events.forEach {
            if(it.kind==ReminderKind.COURSE) {
                if(opt.before) add(it.start-opt.lead*minuteMs)
                add(it.start);add(it.end)
            } else add(it.start-it.kind.lead*minuteMs)
        }
        if(card?.phase==CoursePhase.IN_CLASS && opt.progress) add(now+5*minuteMs)
        val local=Instant.ofEpochMilli(now).atZone(reminderZone)
        if(opt.quiet && events.any { it.end>now }) {
            if(local.hour<7 || local.hour>=23) {
                val morning=if(local.hour>=23) local.toLocalDate().plusDays(1) else local.toLocalDate()
                add(epoch(morning,LocalTime.of(7,0)))
            }
            if(local.hour<23) add(epoch(local.toLocalDate(),LocalTime.of(23,0)))
        }
        return next.takeUnless { it==Long.MAX_VALUE }
    }
}
