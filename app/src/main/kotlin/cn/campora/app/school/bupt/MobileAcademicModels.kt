package cn.campora.app.school.bupt

import cn.campora.app.*

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.security.MessageDigest
import cn.campora.app.data.*
import cn.campora.app.feature.academic.*

/** Convert only known business fields; never persist or render arbitrary response payloads. */
internal object MobileAcademicModels {
    private val zone=ZoneId.of("Asia/Shanghai")
    internal val slots=listOf("08:00" to "08:45","08:50" to "09:35","09:50" to "10:35","10:40" to "11:25",
        "11:30" to "12:15","13:00" to "13:45","13:50" to "14:35","14:45" to "15:30",
        "15:40" to "16:25","16:35" to "17:20","17:25" to "18:10","18:30" to "19:15","19:20" to "20:05","20:10" to "20:55")
    private fun rows(value:Any):List<JSONObject> = when(value) {
        is JSONArray -> value.objects().also { require(it.size==value.length()) }
        is JSONObject -> listOf(value)
        else -> error("未识别学校数据结构")
    }
    private fun field(row:JSONObject,vararg keys:String)=keys.firstNotNullOfOrNull { key ->
        row.text(key).trim().takeIf { it.isNotEmpty() }
    }.orEmpty()
    private fun id(vararg fields:String)=MessageDigest.getInstance("SHA-256")
        .digest(JSONArray(fields.toList()).toString().toByteArray()).take(12).joinToString("") { "%02x".format(it) }
    private fun meta()=JSONObject().put("mobileLive",true).put("fetchedAt",OffsetDateTime.now(zone).toString())
    fun term(value:Any):String {
        val root=rows(value).firstOrNull() ?: error("学校未返回学期")
        return field(root,"semesterId","xnxq01id").ifBlank {
            root.optJSONArray("topInfo").objects().firstOrNull()?.let { field(it,"semesterId","xnxq01id") }.orEmpty()
        }.also { require(it.matches(Regex("[A-Za-z0-9_-]{1,64}"))) }
    }
    fun terms(value:Any)=rows(value).map { field(it,"semesterId") }.filter { it.matches(Regex("[A-Za-z0-9_-]{1,64}")) }.distinct().take(40)
    fun schedule(current:Any,all:Any):JSONObject {
        val root=rows(current).firstOrNull() ?: error("未识别当前教学周")
        val date=root.optJSONArray("date").objects().firstOrNull { it.text("mxrq").isNotBlank() && it.text("zc")!="all" }
            ?: error("学校未提供学期起始日期")
        val day=LocalDate.parse(date.text("mxrq"))
        val week=date.text("zc").toIntOrNull() ?: root.text("week").toIntOrNull()
            ?: root.optJSONArray("topInfo").objects().firstOrNull()?.text("week")?.toIntOrNull() ?: error("未识别教学周")
        require(week in 0..32)
        val start=day.minusDays((day.dayOfWeek.value-1).toLong()).minusWeeks((week-1).toLong())
        val source=rows(all).firstOrNull() ?: error("学校未返回课表")
        val raw=mutableListOf<JSONObject>()
        fun visit(v:Any?,depth:Int) {
            require(depth<=10 && raw.size<=500)
            when(v) {
                is JSONArray -> for(i in 0 until v.length()) visit(v.opt(i),depth+1)
                is JSONObject -> {
                    if(v.has("courseName")) raw.add(v)
                    else if(v.has("item")) visit(v.opt("item"),depth+1)
                    else if(v.has("courses")) visit(v.opt("courses"),depth+1)
                    else require(v.length()==0) { "未知课表记录格式" }
                }
                null,JSONObject.NULL -> Unit
                else -> error("未知课表字段")
            }
        }
        require(source.has("item") || source.has("courses"))
        visit(source.opt("item") ?: source.opt("courses"),0)
        val courses=JSONArray();val seen=mutableSetOf<String>();var total=maxOf(week,1)
        raw.forEach { row ->
            val name=field(row,"courseName");require(name.isNotBlank())
            val time=field(row,"classTime")
            val weekday=field(row,"weekDay").ifBlank { time.take(1) }.toIntOrNull() ?: error("未识别上课星期")
            val nodes=if(time.length>=3 && time.drop(1).length%2==0) time.drop(1).chunked(2).mapNotNull { it.toIntOrNull() } else emptyList()
            val periods=nodes.ifEmpty { Regex("[0-9]+").findAll(field(row,"weekNoteDetail")).map { it.value.toInt() }.toList() }
            val first=periods.minOrNull() ?: error("未识别课程节次");val last=periods.maxOrNull() ?: error("未识别课程节次")
            require(weekday in 1..7 && first in 1..14 && last in first..14)
            val details=field(row,"classWeekDetails")
            val weekText=field(row,"classWeek")
            val weeks=if(details.isNotBlank()) Regex("[0-9]+").findAll(details).map { it.value.toInt() }.toList()
            else weekText.split(',', '，', '、').flatMap { part ->
                val numbers=Regex("[0-9]+").findAll(part).map { it.value.toInt() }.toList()
                require(numbers.size in 1..2 && numbers.all { it in 1..32 })
                val range=if(numbers.size==1) numbers else (numbers[0]..numbers[1]).toList()
                range.filter { if(part.contains("单")) it%2==1 else if(part.contains("双")) it%2==0 else true }
            }
            require(weeks.isNotEmpty() && weeks.all { it in 1..32 })
            total=maxOf(total,weeks.maxOrNull()!!)
            val begin=field(row,"startTime").ifBlank { slots[first-1].first }
            val end=field(row,"endTIme","endTime").ifBlank { slots[last-1].second }
            require(AcademicLogic.validSlots(first,last,begin,end))
            val teacher=field(row,"teacherName")
            val building=field(row,"buildingName");val room=field(row,"classroomName","location")
            val place=if(building.isNotBlank() && room.isNotBlank() && !room.contains(building)) "$building-$room" else room.ifBlank { building }
            val key=id(field(row,"jx0408id"),name,teacher,place,weekday.toString(),first.toString(),last.toString(),weeks.distinct().sorted().joinToString(","))
            if(seen.add(key)) courses.put(JSONObject().put("id",key).put("name",name).put("teacher",teacher)
                .put("room",place).put("day",weekday).put("startSlot",first).put("endSlot",last)
                .put("start",begin).put("end",end).put("weeks",JSONArray(weeks.distinct().sorted())).put("source","official"))
        }
        val declared=field(root,"totalWeeks","weekCount").toIntOrNull()?.takeIf { it in 1..32 }
        return meta().put("termId",term(current)).put("termStart",start.toString()).put("weeks",maxOf(total,declared?:1))
            .put("source","bupt-undergraduate").put("schemaVersion",1).put("courses",courses)
    }
    fun grades(value:Any,term:String,previous:JSONObject?):JSONObject {
        val data=rows(value);require(data.size<=1)
        val summary=data.firstOrNull()
        val entries=if(summary==null) emptyList() else {
            val list=summary.optJSONArray("achievement") ?: error("未识别成绩列表")
            rows(list)
        }
        require(entries.size<=500)
        val items=JSONArray()
        entries.forEach { row ->
            val name=field(row,"courseName");require(name.isNotBlank())
            items.put(JSONObject().put("name",name).put("score",field(row,"fraction").ifBlank { "未公布" })
                .put("credit",field(row,"credit").ifBlank { "未提供" }).put("gpa",field(row,"gradePoint","gpa").ifBlank { "未提供" })
                .put("nature",field(row,"courseNature","curriculumAttributes")))
        }
        val current=JSONObject().put("id",term).put("gpa",summary?.let { field(it,"pjxfjd") }.orEmpty()).put("items",items)
        val terms=JSONArray(listOf(current)+previous?.optJSONArray("terms").objects().filter { it.text("id")!=term }.take(39))
        return meta().put("source","bupt-mobile-grades").put("currentTerm",term).put("terms",terms).put("kind","grades")
    }
    fun exams(value:Any,term:String):JSONObject {
        val data=rows(value);require(data.size<=500)
        val items=JSONArray()
        data.forEach { row ->
            val name=field(row,"courseName");require(name.isNotBlank())
            val time=field(row,"time").ifBlank { listOf(field(row,"ksqssj"),field(row,"zssj1"),field(row,"zssj2")).filter { it.isNotBlank() }.joinToString(" ") }
            items.put(JSONObject().put("name",name).put("time",time.ifBlank { "待公布" }).put("place",field(row,"examinationPlace")).put("teacher",field(row,"teacherName")))
        }
        return meta().put("source","bupt-mobile-exams").put("kind","exams").put("termId",term).put("items",items)
    }
    fun rooms(value:Any,campus:String):JSONObject {
        require(campus in setOf("shahe","xitucheng"))
        val list=rows(value)
        require(list.size<=32) { "学校教室列表数量超出限制" }
        data class PeriodBucket(val order:Int,val name:String,val time:String,val rooms:LinkedHashSet<String>)
        val buckets=linkedMapOf<String,PeriodBucket>()
        val splitRegex=Regex("[,，、\\r\\n]+")
        list.forEach { row ->
            val key=listOf("classrooms","CLASSROOMS","Classrooms").firstOrNull { row.has(it) } ?: error("未识别教室列表")
            val rawNode=field(row,"nodeName","NODENAME","nodename")
            if(rawNode.isBlank() && row.opt(key) is JSONObject) return@forEach
            val nodeNum=Regex("[0-9]+").find(rawNode)?.value?.toIntOrNull()
            val displayName=when {
                nodeNum!=null -> "第 $nodeNum 节"
                rawNode.isNotBlank() -> rawNode.take(100)
                else -> error("未识别空闲教室节次")
            }
            val rawTime=field(row,"nodeTime","NODETIME","nodetime")
            val displayTime=rawTime.ifBlank {
                if(nodeNum!=null && nodeNum in 1..slots.size) "${slots[nodeNum-1].first}–${slots[nodeNum-1].second}" else ""
            }.take(80)
            val bucket=buckets.getOrPut(displayName) {
                PeriodBucket(nodeNum ?: Int.MAX_VALUE,displayName,displayTime,linkedSetOf())
            }
            when(val rawRooms=row.opt(key)) {
                is String -> rawRooms.split(splitRegex).map { it.trim() }.filter { it.isNotBlank() }.forEach {
                    require(it.length<=120)
                    bucket.rooms.add(it)
                }
                is JSONArray -> for(i in 0 until rawRooms.length()) {
                    val item=rawRooms.optString(i,"").trim()
                    if(item.isNotBlank()) {
                        require(item.length<=120)
                        bucket.rooms.add(item)
                    }
                }
                else -> Unit
            }
            require(bucket.rooms.size<=3000)
        }
        val ordered=buckets.values.sortedBy { it.order }
        return meta().put("source","bupt-mobile-classrooms").put("kind","rooms").put("campus",campus).put("date",LocalDate.now(zone).toString())
            .put("periods",JSONArray(ordered.map { b ->
                JSONObject().put("name",b.name).put("time",b.time).put("rooms",JSONArray(b.rooms.toList()))
            }))
    }
}
