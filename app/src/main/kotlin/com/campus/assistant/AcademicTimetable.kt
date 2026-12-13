package com.campus.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal data class TimetableInterval(val id:String,val start:Int,val end:Int,val lane:Int,val lanes:Int)
internal object TimetableLayout {
    fun minute(text:String):Int?=runCatching { LocalTime.parse(text).let { it.hour*60+it.minute } }.getOrNull()
    /** Greedy lane assignment by connected overlap group. Adjacent classes do not overlap. */
    fun intervals(entries:List<Triple<String,Int,Int>>):List<TimetableInterval> {
        val sorted=entries.filter { it.second<it.third }.sortedWith(compareBy({it.second},{it.third},{it.first}))
        val output=mutableListOf<TimetableInterval>()
        val group=mutableListOf<TimetableInterval>()
        val laneEnds=mutableListOf<Int>()
        var groupEnd=-1
        fun flush() {
            output.addAll(group.map { it.copy(lanes=laneEnds.size) })
            group.clear();laneEnds.clear()
        }
        sorted.forEach { (id,start,end) ->
            if(start>=groupEnd) { flush();groupEnd=-1 }
            var lane=laneEnds.indexOfFirst { it<=start }
            if(lane<0) { lane=laneEnds.size;laneEnds.add(end) } else laneEnds[lane]=end
            group.add(TimetableInterval(id,start,end,lane,1))
            groupEnd=maxOf(groupEnd,end)
        }
        flush()
        return output
    }
    private val periods=MobileAcademicModels.slots.map { (start,end) -> minute(start)!! to minute(end)!! }
    // Compress breaks to the boundary between adjacent equal-height lesson rows.
    fun pointerRow(minute:Int):Float? {
        if(minute !in periods.first().first..periods.last().second) return null
        periods.forEachIndexed { i,(start,end) ->
            if(minute<=end) return i+(minute-start).coerceAtLeast(0).toFloat()/(end-start)
        }
        return null
    }
    fun todayMinute(date:LocalDate?,now:ZonedDateTime,start:Int,end:Int):Int? {
        val minute=now.hour*60+now.minute
        return minute.takeIf { date==now.toLocalDate() && it in start..end }
    }
}
private val dayLabels=listOf("一","二","三","四","五","六","日")
private val classColors=listOf(Color(0xFF588BD1),Color(0xFF43A087),Color(0xFFB58043),Color(0xFF9876C8),Color(0xFFC76583),Color(0xFF458C9D))
internal fun courseColor(name:String)=classColors[(name.hashCode() and Int.MAX_VALUE)%classColors.size]
@Composable internal fun AcademicTimetable(courses:List<JSONObject>,termStart:LocalDate?,week:Int,daily:Boolean,day:Int,now:ZonedDateTime,onCourse:(String)->Unit) {
    val scheme=MaterialTheme.colorScheme
    val line=scheme.outlineVariant.copy(alpha=.65f)
    val text=scheme.onSurfaceVariant
    val pointer=Color(0xFFE34D52)
    val slots=MobileAcademicModels.slots
    val density=androidx.compose.ui.platform.LocalDensity.current
    val rowHeight=with(density) { maxOf(42.dp,36.sp.toDp()).roundToPx().toDp() }
    val height=rowHeight*slots.size
    val headerHeight=42.dp
    val rail=with(density) { maxOf(34.dp,29.sp.toDp()) }
    val todayColumn=(1..7).firstOrNull { d -> termStart?.let { AcademicLogic.courseDate(it,week,d) }==now.toLocalDate() }
    val pointerRow=TimetableLayout.pointerRow(now.hour*60+now.minute)
    val scroll=key(week) { rememberScrollState(initial=if((todayColumn ?: 0)>5) Int.MAX_VALUE else 0) }
    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp,line,RoundedCornerShape(14.dp))) {
            val colWidth=if(daily) (maxWidth-rail).coerceAtLeast(70.dp) else ((maxWidth-rail)/5).coerceAtLeast(48.dp)
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.width(rail)) {
                    Box(Modifier.fillMaxWidth().height(headerHeight),contentAlignment=Alignment.Center) {
                        Text("节次",fontSize=10.sp,color=text)
                    }
                    slots.forEachIndexed { i,(begin,end) ->
                        Column(Modifier.fillMaxWidth().height(rowHeight).border(.5.dp,line),
                            verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                            Text((i+1).toString(),fontSize=11.sp,lineHeight=14.sp,fontWeight=FontWeight.SemiBold)
                            Text(begin,fontSize=8.sp,lineHeight=10.sp,color=text)
                            Text(end,fontSize=8.sp,lineHeight=10.sp,color=text)
                        }
                    }
                }
                Row(if(daily) Modifier.weight(1f) else Modifier.weight(1f).horizontalScroll(scroll)) {
                    val days=if(daily) listOf(day.coerceIn(1,7)) else (1..7).toList()
                    days.forEach { d ->
                        val date=termStart?.let { AcademicLogic.courseDate(it,week,d) }
                        val isToday=d==todayColumn
                        val dayCourses=courses.filter { it.optInt("day")==d }
                        val intervals=TimetableLayout.intervals(dayCourses.mapNotNull { c ->
                            val begin=c.optInt("startSlot")-1
                            val end=c.optInt("endSlot")
                            if(begin !in slots.indices || end !in (begin+1)..slots.size) return@mapNotNull null
                            Triple(c.text("id"),begin,end)
                        })
                        Column(Modifier.width(colWidth)) {
                            Column(Modifier.fillMaxWidth().height(headerHeight).background(if(isToday) scheme.primary.copy(alpha=.10f) else scheme.surface)
                                .border(.5.dp,line),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                                Text("周"+dayLabels[d-1],fontSize=12.sp,fontWeight=FontWeight.SemiBold,color=if(isToday) scheme.primary else scheme.onSurface)
                                date?.let { Text("${it.monthValue}/${it.dayOfMonth}",fontSize=10.sp,color=text) }
                            }
                            Box(Modifier.width(colWidth).height(height).border(.5.dp,line).clipToBounds().background(if(isToday) scheme.primary.copy(alpha=.025f) else scheme.surface)) {
                                for(i in 1 until slots.size) {
                                    Box(Modifier.offset(y=rowHeight*i).fillMaxWidth().height(.5.dp).background(line))
                                }
                                intervals.forEach { block ->
                                    val c=dayCourses.first { it.text("id")==block.id }
                                    val width=colWidth/block.lanes
                                    val color=courseColor(c.text("name"))
                                    Box(Modifier.offset(x=width*block.lane+1.5.dp,y=rowHeight*block.start+1.5.dp)
                                        .width((width-3.dp).coerceAtLeast(1.dp)).height(rowHeight*(block.end-block.start)-3.dp)
                                        .clip(RoundedCornerShape(6.dp)).background(color.copy(alpha=.17f)).border(.7.dp,color.copy(alpha=.55f),RoundedCornerShape(6.dp))
                                        .campusClickable { onCourse(block.id) }.padding(3.dp)) {
                                        Column {
                                            Text(c.text("name"),fontSize=if(daily) 15.sp else 11.sp,fontWeight=FontWeight.SemiBold,color=scheme.onSurface,
                                                maxLines=if(block.end-block.start==1) 1 else if(daily) 2 else 3,overflow=TextOverflow.Ellipsis,lineHeight=if(daily) 18.sp else 13.sp)
                                            val room=c.text("room")
                                            if(room.isNotBlank()) Text(room,fontSize=if(daily) 12.sp else 9.sp,color=text,lineHeight=if(daily) 15.sp else 11.sp,maxLines=if(block.end-block.start==1) 1 else 3,overflow=TextOverflow.Ellipsis)
                                            if(daily) Text(c.text("start")+" – "+c.text("end"),fontSize=11.sp,color=text,maxLines=1)
                                        }
                                    }
                                }
                                if(isToday && pointerRow!=null) {
                                    val y=(rowHeight*pointerRow).coerceIn(0.dp,height-1.5.dp)
                                    Box(Modifier.zIndex(2f).offset(y=y).fillMaxWidth().height(1.5.dp).background(pointer))
                                    Box(Modifier.zIndex(3f).offset(y=(y-2.5.dp).coerceIn(0.dp,height-6.dp))
                                        .size(6.dp).clip(RoundedCornerShape(50)).background(pointer))
                                    val labelY=if(y<17.dp) y+2.dp else y-16.dp
                                    Text(now.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
                                        Modifier.zIndex(4f).offset(x=3.dp,y=labelY).clip(RoundedCornerShape(4.dp))
                                            .background(pointer).padding(horizontal=3.dp,vertical=1.dp),
                                        color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=9.sp,lineHeight=12.sp,maxLines=1)
                                }
                            }
                        }
                    }
                }
            }
        }
        if(courses.isEmpty()) Text("该周没有课程记录",fontSize=13.sp,color=text,modifier=Modifier.padding(top=8.dp))
    }
}
