package cn.campora.app

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val campusZone=ZoneId.of("Asia/Shanghai")
private val homeWeekdays=listOf("一","二","三","四","五","六","日")
private val timeFormat=DateTimeFormatter.ofPattern("HH:mm")

private fun dashboardWeek(snapshot:JSONObject?,date:LocalDate):Int? =
    runCatching { AcademicLogic.week(LocalDate.parse(snapshot?.text("termStart")),date,snapshot?.optInt("weeks")?:0) }.getOrNull()

private fun dashboardLessons(data:JSONObject,snapshot:JSONObject?,date:LocalDate):List<HomeLesson> {
    val week=dashboardWeek(snapshot,date) ?: return emptyList()
    return visibleCourses(data,week).first.filter { it.optInt("day")==date.dayOfWeek.value }
        .mapNotNull { course ->
            val start=runCatching { LocalTime.parse(course.text("start")) }.getOrNull() ?: return@mapNotNull null
            val end=runCatching { LocalTime.parse(course.text("end")) }.getOrNull() ?: return@mapNotNull null
            if(start>=end || course.text("name").isBlank()) null else HomeLesson(course.text("id"),course.text("name"),course.text("room"),date,start,end)
        }.sortedBy { it.start }
}

@Composable internal fun CampusHome(
    data:JSONObject,reference:JSONObject,context:CampusBusinessContext,archive:Boolean,go:(String)->Unit,
    cloudNotices:List<CamporaCloudNotice> = emptyList(),onDismissNotice:(String)->Unit = {}
) {
    val school=context.school
    val campus=context.campus
    val schoolName=if(archive) null else context.identity?.name
    if(!context.ready) {
        Page { item { Text("正在恢复学校信息",fontSize=20.sp,fontWeight=FontWeight.Medium) } }
        return
    }
    val now by produceState(ZonedDateTime.now(campusZone)) {
        while(true) { value=ZonedDateTime.now(campusZone); delay(15_000L) }
    }
    val date=now.toLocalDate()
    val dark=LocalCampusDark.current
    val scheme=MaterialTheme.colorScheme
    val muted=scheme.onSurfaceVariant
    val green=if(dark) Color(0xFF7DD7A0) else Color(0xFF187449)
    val selected=CampusSchools.isSelected(school.id)
    val bupt=school.id=="bupt"
    // All data has already been scoped to this school/identity or the explicitly opened archive.
    val showDashboard=context.provider.supportsMobileAcademic && (archive || context.stage==CampusStage.ACADEMIC_CONNECTED)
    val schedule=if(showDashboard) data.optJSONObject("academicSchedule") else null
    val week=dashboardWeek(schedule,date)
    val courses=remember(data,schedule,date) { dashboardLessons(data,schedule,date) }
    val tomorrow=remember(data,schedule,date) { dashboardLessons(data,schedule,date.plusDays(1)) }
    val feature=HomeDashboardLogic.featured(courses,tomorrow,now)
    val assignments=if(archive || (bupt && context.identity!=null)) data.optJSONObject("assignmentSnapshot") else null
    val pending=assignments?.optJSONArray("items").objects().count { AcademicLogic.assignmentMatches(it.text("status"),"pending") }
    val exams=if(showDashboard) data.optJSONObject("examSnapshot") else null
    val examRows=exams?.optJSONArray("items").objects()
    val nextExams=examRows.mapNotNull { row ->
        HomeDashboardLogic.examDate(row.text("time"))?.let { it to row }
    }.filter { (d,_) -> !d.isBefore(date) && d.isBefore(date.plusDays(14)) }.sortedBy { it.first }
    val undated=examRows.count { HomeDashboardLogic.examDate(it.text("time"))==null }
    val schoolLabel=if(selected) listOf(school.name,school.campuses.firstOrNull { it.first==campus }?.second.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ") else "选择学校"
    val name=schoolName?.takeIf { it.isNotBlank() } ?: "同学"
    fun openLesson(lesson:HomeLesson) { if(lesson.id.isNotBlank()) go("course/"+Uri.encode(lesson.id)) else go("schedule") }
    Page {
        item(key="home-greeting") {
            Column(Modifier.fillMaxWidth().padding(start=2.dp,end=2.dp,bottom=6.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text("${date.monthValue}月${date.dayOfMonth}日  星期"+homeWeekdays[date.dayOfWeek.value-1]+(week?.let { " · 第${it}周" }?:""),
                    fontSize=13.sp,color=muted)
                Text(HomeDashboardLogic.greeting(now.hour)+"，"+name,fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.SemiBold)
                Row(Modifier.campusProfileClickable { go("my/school") }.heightIn(min=28.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(schoolLabel,fontSize=13.sp,color=muted,modifier=Modifier.weight(1f,fill=false))
                    Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(16.dp))
                }
            }
        }
        if(cloudNotices.isNotEmpty()) item(key="home-cloud-notices") {
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                cloudNotices.forEach { notice ->
                    HomeSurface {
                        Row(Modifier.fillMaxWidth().padding(start=16.dp,end=10.dp,top=13.dp,bottom=13.dp),
                            verticalAlignment=Alignment.Top) {
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                if(notice.title.isNotBlank()) {
                                    Text(notice.title,fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=scheme.onSurface)
                                }
                                if(notice.content.isNotBlank()) {
                                    Text(notice.content,fontSize=13.5.sp,lineHeight=19.sp,color=muted)
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.size(30.dp).clip(CircleShape)
                                .campusClickable(role=Role.Button) { onDismissNotice(notice.id) },
                                contentAlignment=Alignment.Center) {
                                Icon(Icons.Default.Close,"关闭公告",tint=muted,modifier=Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
        if(archive) item(key="home-archive") {
            HomeSurface(onClick={go("archive/exit")}) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    HomeCardTitle("正在查看离线备份",SettingsGlyphs.database)
                    Text("未验证所属账号 · 点击退出查看",fontSize=13.sp,color=muted)
                }
            }
        }
        if(!showDashboard) item(key="home-onboarding") {
            val target=when(context.stage) {
                CampusStage.NO_SCHOOL -> "my/school"
                CampusStage.SCHOOL_SELECTED -> "my/auth"
                else -> if(context.provider.supportsMobileAcademic) "my/academic" else "my/school"
            }
            val label=when {
                context.stage==CampusStage.NO_SCHOOL -> "选择你的学校"
                context.stage==CampusStage.SCHOOL_SELECTED -> "认证校园身份"
                !context.provider.supportsMobileAcademic -> "校园身份已记录"
                else -> "连接学校教务"
            }
            HomeSurface(onClick={go(target)}) {
                Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(11.dp)) {
                    Icon(if(selected) SettingsGlyphs.shield else SettingsGlyphs.campus,null,modifier=Modifier.size(32.dp))
                    Text(label,fontSize=24.sp,lineHeight=30.sp,fontWeight=FontWeight.SemiBold)
                    Text(when {
                        context.stage==CampusStage.NO_SCHOOL -> "选择学校后，只展示适用于你的校园服务。QQ 登录不是必需条件。"
                        context.stage==CampusStage.SCHOOL_SELECTED -> "完成学校统一身份认证，使用已接入的学校业务。"
                        !context.provider.supportsMobileAcademic -> "本校教务及校园生活服务尚未接入。"
                        else -> "连接移动教务，获取本人课程、考试与成绩。"
                    },fontSize=14.sp,lineHeight=20.sp,color=muted)
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text(when {
                            context.stage==CampusStage.NO_SCHOOL -> "选择学校"
                            context.stage==CampusStage.SCHOOL_SELECTED -> "统一身份认证"
                            !context.provider.supportsMobileAcademic -> "学校管理"
                            else -> "教务查询"
                        },Modifier.weight(1f),fontSize=15.sp,fontWeight=FontWeight.Medium)
                        Icon(Icons.Default.KeyboardArrowRight,null,modifier=Modifier.size(20.dp))
                    }
                }
            }
        }
        if(showDashboard) item(key="home-feature") {
            val state=feature?.let { HomeDashboardLogic.state(it,now) }
            val title=when {
                feature!=null && feature.date!=date -> "明日第一节课"
                feature!=null && state==HomeLessonState.ONGOING -> "正在上课"
                feature!=null -> "下一节课"
                schedule==null -> "课程表"
                week==null -> "当前不在已获取学期内"
                courses.isEmpty() -> "今日无课程记录"
                else -> "今日课程已结束"
            }
            val action:()->Unit={
                if(feature!=null) openLesson(feature)
                else if(schedule==null) go(if(bupt) "my/academic" else "my/school")
                else go("schedule")
            }
            HomeSurface(onClick=action) {
                Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    HomeCardTitle(title,SettingsGlyphs.clock)
                    Text(feature?.name ?: when {
                        schedule==null && bupt -> "连接教务，查看课程"
                        schedule==null && !selected -> "选择你的学校"
                        schedule==null -> "暂未获取本校课表"
                        week==null -> "查看完整课表"
                        courses.isEmpty() -> "今天没有已记录课程"
                        else -> "今天的课程已全部结束"
                    },fontSize=25.sp,lineHeight=31.sp,fontWeight=FontWeight.SemiBold)
                    if(feature!=null) {
                        HomeDetail(SettingsGlyphs.clock,feature.start.format(timeFormat)+" – "+feature.end.format(timeFormat))
                        if(feature.room.isNotBlank()) HomeDetail(SettingsGlyphs.location,feature.room)
                        if(feature.date==date && state==HomeLessonState.UPCOMING) {
                            val mins=HomeDashboardLogic.minutesUntil(feature,now)
                            val remaining=(mins/60f).coerceIn(0f,1f)
                            if(mins<=60) HomeProgress(1f-remaining,green)
                            Text(if(mins>=60) "距离上课还有 ${mins/60} 小时 ${mins%60} 分钟" else "距离上课还有 ${mins} 分钟",
                                fontSize=13.sp,color=green)
                        } else if(feature.date==date && state==HomeLessonState.ONGOING) {
                            val totalMins=java.time.Duration.between(feature.start,feature.end).toMinutes().coerceAtLeast(1L)
                            val elapsedMins=java.time.Duration.between(feature.start,now.toLocalTime()).toMinutes().coerceIn(0L,totalMins)
                            val remainMins=(totalMins-elapsedMins).coerceAtLeast(0L)
                            val pulse=rememberInfiniteTransition(label="liveClassPulse").animateFloat(
                                initialValue=.35f,targetValue=1f,
                                animationSpec=infiniteRepeatable(tween(1100,easing=FastOutSlowInEasing),RepeatMode.Reverse),
                                label="liveClassAlpha"
                            )
                            HomeProgress(elapsedMins.toFloat()/totalMins.toFloat(),green)
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(green.copy(alpha=pulse.value)))
                                Text(if(remainMins>0L) "课程进行中 · 距下课还有 ${remainMins} 分钟" else "课程即将结束",
                                    fontSize=13.sp,fontWeight=FontWeight.Medium,color=green)
                            }
                        }
                        Text(if(schedule?.optBoolean("mobileLive")==true) "最近教务查询" else "离线课表记录",fontSize=12.sp,color=muted)
                    } else {
                        Text(when {
                            schedule==null && bupt -> "通过学校身份认证和移动教务获取真实课表"
                            schedule==null -> "从学校管理开始"
                            week==null -> "教学周未覆盖今天，请查看已获取的学期"
                            tomorrow.isNotEmpty() -> "明日第一节：${tomorrow.first().name} · ${tomorrow.first().start.format(timeFormat)}"
                            else -> "点击查看课表"
                        },fontSize=13.sp,lineHeight=19.sp,color=muted)
                        if(schedule!=null) Text(if(schedule.optBoolean("mobileLive")) "最近教务查询" else "离线课表记录",fontSize=12.sp,color=muted)
                    }
                }
            }
        }
        if(showDashboard) item(key="home-counts") {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                HomeMetric(Modifier.weight(1f),SettingsGlyphs.homework,
                    if(assignments==null) "—" else pending.toString(),"待完成作业",
                    when {
                        assignments?.optBoolean("mobileLive")==true -> "教学云同步"
                        assignments!=null -> "离线作业记录"
                        bupt && context.identity!=null -> "点击免密查看教学云"
                        else -> "认证后查看作业"
                    },{go("assignments")})
                HomeMetric(Modifier.weight(1f),SettingsGlyphs.academic,
                    if(exams==null || examRows.isNotEmpty() && undated==examRows.size) "—" else nextExams.size.toString(),"近期考试",
                    when { exams==null->"尚未获取";undated>0->"14天内 · ${undated}项日期未知";else->"未来14天（含今天）" },{go("exams")})
            }
        }
        if(context.provider.capabilities.isNotEmpty()) item(key="home-services") {
            Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                HomeSection("校园服务","全部服务",{go("services")})
                HomeSurface {
                    if(bupt) {
                        Row(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=8.dp)) {
                            listOf(Triple(SettingsGlyphs.identity,"成绩查询","grades"),Triple(SettingsGlyphs.classroom,"空闲教室","rooms"),
                                Triple(SettingsGlyphs.map,"校园地图","map"),Triple(SettingsGlyphs.bus,"校际班车","bus"))
                                .filter { context.provider.capabilities.containsKey(it.third) }.forEach { (icon,label,route) ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).campusClickable(role=Role.Button){go(route)}
                                    .padding(horizontal=3.dp,vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally,
                                    verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                            .background(CampusPalette.control(dark)),
                                        contentAlignment=Alignment.Center
                                    ) {
                                        Icon(icon,null,tint=CampusPalette.ink(dark),modifier=Modifier.size(22.dp))
                                    }
                                    Text(label,fontSize=12.sp,fontWeight=FontWeight.Medium,textAlign=TextAlign.Center,lineHeight=16.sp)
                                }
                            }
                        }
                    } else Text("本校校园服务尚未接入。",Modifier.padding(16.dp),fontSize=14.sp,color=muted)
                }
            }
        }
        if(context.provider.capabilities["notices"]==ServiceKind.PUBLIC && reference.optJSONArray("notices").objects().isNotEmpty()) item(key="home-notices") {
            Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                HomeSection("校园通知","查看全部",{go("notices")})
                HomeSurface(onClick={go("notices")}) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("内置参考通知 · 非实时",fontSize=12.sp,color=muted)
                        reference.optJSONArray("notices").objects().take(2).forEach { notice ->
                            Text(notice.text("title"),fontSize=14.sp,lineHeight=20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun HomeSurface(modifier:Modifier=Modifier,onClick:(()->Unit)?=null,content:@Composable ()->Unit) {
    val dark=LocalCampusDark.current
    val shape=RoundedCornerShape(24.dp)
    val fill=CampusPalette.card(dark)
    val stroke=CampusPalette.cardBorder(dark)
    val source=rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val shade=if(dark) Color.White.copy(alpha=.08f) else Color.Black.copy(alpha=.045f)
    val click=if(onClick!=null) Modifier.background(if(pressed) shade else Color.Transparent)
        .clickable(interactionSource=source,indication=null,role=Role.Button,onClick=onClick) else Modifier
    Box(modifier.fillMaxWidth().clip(shape).background(fill)
        .then(if(stroke.alpha>0f) Modifier.border(.5.dp,stroke,shape) else Modifier).then(click)) { content() }
}
@Composable private fun HomeCardTitle(label:String,icon:ImageVector) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Icon(icon,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(21.dp))
        Spacer(Modifier.width(7.dp))
        Text(label,Modifier.weight(1f),fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Default.KeyboardArrowRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(20.dp))
    }
}
@Composable private fun HomeDetail(icon:ImageVector,label:String) {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Icon(icon,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(17.dp))
        Text(label,fontSize=14.sp,lineHeight=20.sp)
    }
}
@Composable private fun HomeProgress(progress:Float,color:Color) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.15f))) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f,1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}
@Composable private fun HomeMetric(modifier:Modifier,icon:ImageVector,value:String,label:String,subtitle:String,onClick:()->Unit) {
    HomeSurface(modifier,onClick) {
        Column(Modifier.fillMaxWidth().heightIn(min=137.dp).padding(15.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Icon(icon,null,modifier=Modifier.size(23.dp))
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.KeyboardArrowRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(17.dp))
            }
            Text(value,fontSize=30.sp,lineHeight=34.sp,fontWeight=FontWeight.SemiBold)
            Text(label,fontSize=15.sp,fontWeight=FontWeight.Medium)
            Text(subtitle,fontSize=11.sp,lineHeight=15.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable private fun HomeSection(label:String,actionLabel:String,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(start=2.dp,top=6.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=19.sp,fontWeight=FontWeight.SemiBold)
        Row(Modifier.clip(RoundedCornerShape(50)).campusClickable(role=Role.Button,onClick=onClick)
            .heightIn(min=48.dp).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(actionLabel,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(Icons.Default.KeyboardArrowRight,null,modifier=Modifier.size(17.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
