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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.Duration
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
    val scheme=MaterialTheme.colorScheme
    val muted=scheme.onSurfaceVariant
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
            val dateLabel="${date.monthValue}月${date.dayOfMonth}日"
            val dayLabel="星期"+homeWeekdays[date.dayOfWeek.value-1]+(week?.let { " · 第${it}周" }?:"")
            val greeting=HomeDashboardLogic.greeting(now.hour)+"，"+name
            BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
                // Fit the greeting alongside the date only if the name has room at this font scale.
                val sideBySide=selected && maxWidth >= 124.dp + with(LocalDensity.current) { 27.sp.toDp()*greeting.length }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        if(!sideBySide) Text("$dateLabel  $dayLabel",fontSize=14.sp,color=muted)
                        Text(greeting,fontSize=27.sp,lineHeight=34.sp,fontWeight=FontWeight.SemiBold,color=scheme.onSurface)
                        if(selected) {
                            Row(Modifier.campusProfileClickable { go("my/school") }.heightIn(min=32.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text(schoolLabel,Modifier.weight(1f,fill=false),fontSize=13.sp,lineHeight=18.sp,color=muted)
                                Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(16.dp))
                            }
                        }
                    }
                    if(sideBySide) {
                        Column(Modifier.widthIn(max=112.dp),horizontalAlignment=Alignment.End,
                            verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text(dateLabel,fontSize=17.sp,lineHeight=23.sp,fontWeight=FontWeight.SemiBold)
                            Text(dayLabel,fontSize=13.sp,lineHeight=18.sp,color=muted,textAlign=TextAlign.End)
                        }
                    }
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
                            Box(Modifier.size(38.dp).clip(CircleShape)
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
                    CampusHintNote("未验证所属账号 · 点击退出查看")
                }
            }
        }
        if(!showDashboard) item(key="home-onboarding") {
            val dark=LocalCampusDark.current
            val target=when(context.stage) {
                CampusStage.NO_SCHOOL -> "my/school"
                CampusStage.SCHOOL_SELECTED -> "my/auth"
                else -> if(context.provider.supportsMobileAcademic) "my/academic" else "my/school"
            }
            val label=when {
                context.stage==CampusStage.NO_SCHOOL -> "开启校园服务"
                context.stage==CampusStage.SCHOOL_SELECTED -> "认证校园身份"
                !context.provider.supportsMobileAcademic -> "校园身份已记录"
                else -> "连接学校教务"
            }
            val description=when {
                context.stage==CampusStage.NO_SCHOOL -> "选择学校即可使用校园服务，无需登录 QQ。"
                context.stage==CampusStage.SCHOOL_SELECTED -> "通过学校统一身份认证，使用本校服务。"
                !context.provider.supportsMobileAcademic -> "本校教务及校园生活服务尚未接入。"
                else -> "连接移动教务，查看你的课程、考试和成绩。"
            }
            val action=when {
                context.stage==CampusStage.NO_SCHOOL -> "选择学校"
                context.stage==CampusStage.SCHOOL_SELECTED -> "去认证"
                !context.provider.supportsMobileAcademic -> "学校管理"
                else -> "连接教务"
            }
            HomeSurface(onClick={go(target)}) {
                Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        HomeGlyph(if(selected) SettingsGlyphs.shield else SettingsGlyphs.campus)
                        Text(label,Modifier.weight(1f),fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold)
                    }
                    CampusHintNote(description,fontSize=14.sp,lineHeight=21.sp)
                    Box(Modifier.fillMaxWidth().background(CampusPalette.accent(dark),RoundedCornerShape(50))
                        .heightIn(min=48.dp).padding(horizontal=14.dp,vertical=10.dp),contentAlignment=Alignment.Center) {
                        Text(action,color=CampusPalette.onAccent(dark),fontSize=16.sp,fontWeight=FontWeight.Medium)
                    }
                }
            }
        }
        if(showDashboard) item(key="home-feature") {
            val source=when {
                schedule==null -> null
                archive || !schedule.optBoolean("mobileLive") -> "离线课表记录"
                else -> "最近教务查询"
            }
            if(feature!=null) {
                HomeSurface(onClick={openLesson(feature)}) {
                    HomeLessonCard(feature,now,source)
                }
            } else {
                val title=when {
                    schedule==null && bupt -> "连接教务，查看课程"
                    schedule==null -> "暂未获取本校课表"
                    week==null -> "当前不在已获取学期内"
                    courses.isEmpty() -> "今日无课程记录"
                    else -> "今日课程已结束"
                }
                val detail=when {
                    schedule==null && bupt -> "通过学校身份认证和移动教务获取课表"
                    schedule==null -> "从学校管理开始"
                    week==null -> "查看已获取学期的完整课表"
                    tomorrow.isNotEmpty() -> "明日第一节课  ${tomorrow.first().start.format(timeFormat)} · ${tomorrow.first().name}"
                    else -> "查看完整课表"
                }
                HomeSurface(onClick={go(if(schedule!=null) "schedule" else if(bupt) "my/academic" else "my/school")}) {
                    Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        HomeCardTitle("课程表",SettingsGlyphs.clock)
                        Text(title,fontSize=21.sp,lineHeight=28.sp,fontWeight=FontWeight.SemiBold)
                        Text(detail,fontSize=14.sp,lineHeight=20.sp,color=muted)
                        if(source!=null) HomeSource(source)
                    }
                }
            }
        }
        if(showDashboard) item(key="home-counts") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Each heading needs 5 glyphs plus 78dp for the icon, chevron, spacing and insets.
                val stacked=maxWidth < 168.dp + with(LocalDensity.current) { 14.sp.toDp()*10 }
                @Composable fun Metrics(modifier:Modifier) {
                    HomeMetric(modifier,stacked,SettingsGlyphs.homework,
                        if(assignments==null) "—" else pending.toString(),"待完成作业",
                        when {
                            assignments?.optBoolean("mobileLive")==true -> "教学云同步"
                            assignments!=null -> "离线作业记录"
                            bupt && context.identity!=null -> "点击免密查看教学云"
                            else -> "认证后查看作业"
                        },{go("assignments")})
                    HomeMetric(modifier,stacked,SettingsGlyphs.academic,
                        if(exams==null || examRows.isNotEmpty() && undated==examRows.size) "—" else nextExams.size.toString(),"近期考试",
                        when { exams==null->"尚未获取";undated>0->"14天内 · ${undated}项日期未知";else->"未来14天（含今天）" },{go("exams")})
                }
                if(stacked) Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Metrics(Modifier.fillMaxWidth())
                } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Metrics(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        if(context.provider.capabilities.isNotEmpty()) item(key="home-services") {
            Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                HomeSection("校园服务","全部服务",{go("services")})
                HomeSurface {
                    if(bupt) {
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=8.dp)) {
                            val columns=if(maxWidth < 56.dp + with(LocalDensity.current) { 12.sp.toDp()*16 }) 2 else 4
                            FlowRow(Modifier.fillMaxWidth(),maxItemsInEachRow=columns) {
                                listOf(Triple(SettingsGlyphs.identity,"成绩查询","grades"),Triple(SettingsGlyphs.classroom,"空闲教室","rooms"),
                                    Triple(SettingsGlyphs.map,"校园地图","map"),Triple(SettingsGlyphs.bus,"校际班车","bus"))
                                    .filter { context.provider.capabilities.containsKey(it.third) }.forEach { (icon,label,route) ->
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).campusClickable(role=Role.Button){go(route)}
                                        .padding(horizontal=3.dp,vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally,
                                        verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                        HomeGlyph(icon)
                                        Text(label,fontSize=12.sp,fontWeight=FontWeight.Medium,textAlign=TextAlign.Center,lineHeight=16.sp)
                                    }
                                }
                            }
                        }
                    } else Text("本校校园服务尚未接入。",Modifier.padding(16.dp),fontSize=14.sp,color=muted)
                }
            }
        }
        if(context.provider.capabilities["notices"]==ServiceKind.PUBLIC && reference.optJSONArray("notices").objects().isNotEmpty()) item(key="home-notices") {
            Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                HomeSection("校园通知","查看全部",{go("notices")})
                HomeSurface(onClick={go("notices")}) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        HomeSource("内置参考通知 · 非实时")
                        reference.optJSONArray("notices").objects().take(2).forEachIndexed { index,notice ->
                            if(index>0) SettingsCapsuleDivider(0.dp,0.dp)
                            Text(notice.text("title"),fontSize=15.sp,lineHeight=22.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun HomeGlyph(icon:ImageVector) {
    val dark=LocalCampusDark.current
    Box(Modifier.size(44.dp).background(if(dark) CampusPalette.control(dark) else CampusPalette.background(dark),
        RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center) {
        Icon(icon,null,tint=CampusPalette.ink(dark),modifier=Modifier.size(22.dp))
    }
}

@Composable private fun HomeSource(label:String) {
    CampusHintNote(label,fontSize=12.sp,lineHeight=17.sp)
}

@Composable private fun HomeLessonCard(lesson:HomeLesson,now:ZonedDateTime,source:String?) {
    val dark=LocalCampusDark.current
    val muted=CampusPalette.muted(dark)
    val green=if(dark) Color(0xFF7DD7A0) else Color(0xFF187449)
    val ongoing=HomeDashboardLogic.state(lesson,now)==HomeLessonState.ONGOING
    val today=lesson.date==now.toLocalDate()
    val title=when {
        ongoing -> "正在上课"
        today -> "下一节课"
        else -> "明日第一节课"
    }
    val mins=HomeDashboardLogic.minutesUntil(lesson,now)
    val duration=Duration.between(lesson.start,lesson.end).seconds.coerceAtLeast(1)
    val left=Duration.between(now.toLocalTime(),lesson.end).seconds.coerceIn(0,duration)
    Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(Modifier.background(if(today) green.copy(alpha=if(dark) .18f else .10f) else CampusPalette.control(dark),
                RoundedCornerShape(50)).padding(horizontal=10.dp,vertical=5.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                if(ongoing) {
                    val pulse=rememberInfiniteTransition(label="liveClassPulse").animateFloat(
                        initialValue=.35f,targetValue=1f,
                        animationSpec=infiniteRepeatable(tween(1100,easing=FastOutSlowInEasing),RepeatMode.Reverse),
                        label="liveClassAlpha"
                    )
                    Box(Modifier.size(6.dp).clip(CircleShape).background(green.copy(alpha=pulse.value)))
                }
                Text(title,fontSize=13.sp,lineHeight=18.sp,fontWeight=FontWeight.SemiBold,
                    color=if(today) green else CampusPalette.ink(dark))
            }
            if(today) {
                val countdown=if(ongoing) "距下课 "+HomeDashboardLogic.countdown((left+59)/60)
                    else "距上课 "+HomeDashboardLogic.countdown(mins)
                Text(countdown,Modifier.weight(1f),fontSize=13.sp,lineHeight=18.sp,color=muted,textAlign=TextAlign.End)
            } else Spacer(Modifier.weight(1f))
            Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(18.dp))
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.padding(vertical=3.dp).width(3.dp).fillMaxHeight()
                .background(courseColor(lesson.name),RoundedCornerShape(50)))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(lesson.name,fontSize=23.sp,lineHeight=30.sp,fontWeight=FontWeight.SemiBold)
                HomeDetail(SettingsGlyphs.clock,lesson.start.format(timeFormat)+" – "+lesson.end.format(timeFormat))
                if(lesson.room.isNotBlank()) HomeDetail(SettingsGlyphs.location,lesson.room)
            }
        }
        if(ongoing) HomeProgress(1f-left.toFloat()/duration,green)
        else if(today && mins<=60) HomeProgress(1f-mins/60f,green)
        if(source!=null) HomeSource(source)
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
        Text(label,fontSize=14.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun HomeProgress(progress:Float,color:Color) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.15f))) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f,1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}
@Composable private fun HomeMetric(modifier:Modifier,stacked:Boolean,icon:ImageVector,value:String,label:String,subtitle:String,onClick:()->Unit) {
    val muted=MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor=if(value=="—") muted else MaterialTheme.colorScheme.onSurface
    HomeSurface(modifier,onClick) {
        if(stacked) {
            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(icon,null,tint=muted,modifier=Modifier.size(20.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Text(label,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium)
                    Text(subtitle,fontSize=12.sp,lineHeight=17.sp,color=muted)
                }
                Text(value,fontSize=24.sp,fontWeight=FontWeight.SemiBold,color=valueColor)
                Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(16.dp))
            }
        } else Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Icon(icon,null,tint=muted,modifier=Modifier.size(18.dp))
                Text(label,Modifier.weight(1f),fontSize=14.sp,lineHeight=19.sp,fontWeight=FontWeight.Medium)
                Icon(Icons.Default.KeyboardArrowRight,null,tint=muted,modifier=Modifier.size(16.dp))
            }
            Text(value,fontSize=28.sp,lineHeight=33.sp,fontWeight=FontWeight.SemiBold,
                color=valueColor)
            Text(subtitle,fontSize=12.sp,lineHeight=17.sp,color=muted)
        }
    }
}
@Composable private fun HomeSection(label:String,actionLabel:String,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(start=4.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
        Row(Modifier.clip(RoundedCornerShape(50)).campusClickable(role=Role.Button,onClick=onClick)
            .heightIn(min=48.dp).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(actionLabel,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(Icons.Default.KeyboardArrowRight,null,modifier=Modifier.size(17.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
