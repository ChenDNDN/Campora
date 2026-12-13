package com.campus.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

internal object CourseSheetInfo {
    const val fraction=.30f
    fun weeks(values:List<Int>):String {
        val sorted=values.filter { it>0 }.distinct().sorted()
        if(sorted.isEmpty()) return "周次未提供"
        val ranges=mutableListOf<String>()
        var first=sorted.first()
        var last=first
        fun appendRange() { ranges+=if(first==last) "$first" else "$first–$last" }
        for(value in sorted.drop(1)) {
            if(value!=last+1) { appendRange();first=value }
            last=value
        }
        appendRange()
        return "第"+ranges.joinToString("、")+"周"
    }
    fun time(course:JSONObject):String {
        val day=course.optInt("day")
        val first=course.optInt("startSlot")
        val last=course.optInt("endSlot")
        val start=course.text("start")
        val end=course.text("end")
        return buildList {
            if(day in 1..7) add("周"+"一二三四五六日"[day-1])
            if(start.isNotBlank() && end.isNotBlank()) add("$start – $end")
            if(first>0 && last>=first) add(if(first==last) "第 $first 节" else "第 $first–$last 节")
        }.joinToString("   ·   ").ifBlank { "时间未提供" }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun CourseSheet(data:JSONObject,id:String,onDismiss:()->Unit) {
    val schedule=data.optJSONObject("academicSchedule")
    val course=schedule?.optJSONArray("courses").objects().firstOrNull { it.text("id")==id }
    val name=course?.text("name").orEmpty().ifBlank { if(course==null) "未找到该课程" else "未命名课程" }
    val colors=MaterialTheme.colorScheme
    val state=rememberModalBottomSheetState(skipPartiallyExpanded=true)
    val scope=rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=state,
        shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),
        containerColor=if(LocalCampusDark.current) CampusPalette.darkControl else colors.surface,
        contentColor=colors.onSurface,tonalElevation=0.dp,
        dragHandle=null,contentWindowInsets={ WindowInsets(0,0,0,0) }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(CourseSheetInfo.fraction)
            .semantics { paneTitle="课程详情" }.navigationBarsPadding()) {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top=9.dp,bottom=5.dp)
                .size(36.dp,4.dp).background(colors.onSurface.copy(alpha=.24f),CircleShape))
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start=22.dp,end=16.dp,bottom=12.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp,22.dp).background(courseColor(name),CircleShape))
                    Text(name,Modifier.weight(1f).padding(horizontal=10.dp).semantics { heading() },
                        fontWeight=FontWeight.SemiBold,fontSize=22.sp,lineHeight=28.sp)
                    IconButton(onClick={ scope.launch { state.hide();if(!state.isVisible) onDismiss() } },
                        interactionSource=rememberCampusPressSource()) {
                        Box(Modifier.size(32.dp).background(colors.onSurface.copy(alpha=.07f),CircleShape),
                            contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.Close,"关闭课程详情",Modifier.size(19.dp))
                        }
                    }
                }
                if(course!=null) {
                    Text(CourseSheetInfo.time(course),fontSize=15.sp,lineHeight=21.sp,fontWeight=FontWeight.Medium)
                    HorizontalDivider(Modifier.padding(top=12.dp,bottom=8.dp,end=6.dp),color=colors.outlineVariant)
                    CourseField(Icons.Default.Place,"教室",course.text("room").ifBlank { "教室未提供" })
                    CourseField(Icons.Default.Person,"教师",course.text("teacher").ifBlank { "教师未提供" })
                    Row(Modifier.fillMaxWidth().padding(end=6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            CourseField(Icons.Default.DateRange,"周次",CourseSheetInfo.weeks(course.optJSONArray("weeks").ints()))
                        }
                        Text(if(schedule?.optBoolean("mobileLive")==true) "学校查询" else "离线备份",
                            fontSize=12.sp,color=colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable private fun CourseField(icon:ImageVector,label:String,value:String) {
    Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.Top) {
        Icon(icon,label,Modifier.padding(top=1.dp).size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value,Modifier.padding(start=10.dp,end=6.dp),fontSize=15.sp,lineHeight=20.sp)
    }
}
