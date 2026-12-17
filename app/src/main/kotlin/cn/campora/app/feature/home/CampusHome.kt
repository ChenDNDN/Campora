package cn.campora.app.feature.home

import cn.campora.app.feature.academic.visibleCourses

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.feature.academic.*
import cn.campora.app.motion.rememberCampusListState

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

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun HomeFloatingHeaderTitle(
    data: JSONObject,
    context: CampusBusinessContext,
    archive: Boolean
) {
    val now by produceState(ZonedDateTime.now(campusZone)) {
        while (true) { value = ZonedDateTime.now(campusZone); delay(15_000L) }
    }
    val date = now.toLocalDate()
    val showDashboard = context.provider.supportsMobileAcademic && (archive || context.stage == CampusStage.ACADEMIC_CONNECTED)
    val schedule = if (showDashboard) data.optJSONObject("academicSchedule") else null
    val week = dashboardWeek(schedule, date)
    val dateLabel = "${date.monthValue}月${date.dayOfMonth}日 周${homeWeekdays[date.dayOfWeek.value - 1]}"
    val subLabel = week?.let { "$dateLabel · 第${it}周" } ?: dateLabel
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().height(CampusHeaderButtonSize),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                "Campora",
                fontSize = 17.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subLabel,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatNoticeDate(publishedAtSec: Long): String {
    if (publishedAtSec <= 0L) return ""
    return runCatching {
        val dt = Instant.ofEpochSecond(publishedAtSec).atZone(campusZone).toLocalDate()
        "${dt.monthValue}月${dt.dayOfMonth}日"
    }.getOrDefault("")
}

@Composable private fun NoticePinGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(12.dp)) {
        val s = size.minDimension
        val head = Path().apply {
            moveTo(s * 0.42f, s * 0.14f)
            lineTo(s * 0.86f, s * 0.58f)
            lineTo(s * 0.69f, s * 0.66f)
            lineTo(s * 0.52f, s * 0.83f)
            lineTo(s * 0.17f, s * 0.48f)
            lineTo(s * 0.34f, s * 0.31f)
            close()
        }
        drawPath(
            path = head,
            color = tint,
            style = Stroke(width = s * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawLine(
            color = tint,
            start = Offset(s * 0.34f, s * 0.66f),
            end = Offset(s * 0.13f, s * 0.87f),
            strokeWidth = s * 0.14f,
            cap = StrokeCap.Round
        )
    }
}

@Composable private fun HomeNoticeBanner(
    notice: CamporaCloudNotice,
    bottomGap: Dp,
    onDismiss: () -> Unit
) {
    val dark = LocalCampusDark.current
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    val visibleState = remember(notice.id) { MutableTransitionState(true) }
    var expanded by remember(notice.id) { mutableStateOf(false) }
    var hasOverflow by remember(notice.id) { mutableStateOf(false) }

    LaunchedEffect(visibleState.currentState, visibleState.isIdle, notice.pinned) {
        if (!notice.pinned && !visibleState.currentState && visibleState.isIdle) {
            onDismiss()
        }
    }

    val (accent, pinnedLabel, normalLabel) = when (notice.level.lowercase()) {
        "warn" -> Triple(
            if (dark) Color(0xFFF6C667) else Color(0xFFB7790A),
            "置顶提醒",
            "提醒"
        )
        "error" -> Triple(
            if (dark) Color(0xFFFF8379) else Color(0xFFC93428),
            "紧急置顶",
            "重要"
        )
        else -> Triple(
            if (dark) Color(0xFF34D399) else Color(0xFF0E6B58),
            "置顶公告",
            "公告"
        )
    }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            expandFrom = Alignment.Top
        ),
        exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.97f, animationSpec = tween(220, easing = FastOutSlowInEasing)) +
            shrinkVertically(
                animationSpec = tween(250, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top
            )
    ) {
        Box(Modifier.fillMaxWidth().padding(bottom = bottomGap)) {
            if (notice.pinned) {
                val shape = RoundedCornerShape(24.dp)
                val baseColor = CampusPalette.card(dark)
                val wash = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = if (dark) 0.13f else 0.075f),
                        accent.copy(alpha = if (dark) 0.025f else 0.012f)
                    )
                )
                val borderColor = accent.copy(alpha = if (dark) 0.28f else 0.18f)
                val dateLabel = remember(notice.publishedAtSec) { formatNoticeDate(notice.publishedAtSec) }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (!dark) Modifier.campusShadow(CampusElevation.Content, 24.dp, strength = .46f)
                            else Modifier
                        )
                        .clip(shape)
                        .background(baseColor)
                        .background(wash)
                        .border(0.75.dp, borderColor, shape)
                        .then(
                            if (hasOverflow || expanded) Modifier.campusClickable(role = Role.Button) { expanded = !expanded }
                            else Modifier
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(accent.copy(alpha = if (dark) 0.18f else 0.10f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                NoticePinGlyph(accent)
                                Text(
                                    pinnedLabel,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp,
                                    color = accent
                                )
                            }
                            if (dateLabel.isNotBlank()) {
                                Text(
                                    dateLabel,
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = muted.copy(alpha = 0.85f)
                                )
                            }
                        }
                        if (notice.title.isNotBlank()) {
                            Text(
                                notice.title,
                                fontSize = 16.5.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp,
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (notice.content.isNotBlank()) {
                            Text(
                                notice.content,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = if (dark) scheme.onSurface.copy(alpha = 0.78f) else muted,
                                maxLines = if (expanded) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { res ->
                                    if (!expanded) hasOverflow = res.hasVisualOverflow
                                }
                            )
                            if (hasOverflow) {
                                Text(
                                    if (expanded) "收起" else "展开全文",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            } else {
                val shape = RoundedCornerShape(22.dp)
                val border = CampusPalette.cardBorder(dark)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!dark) Modifier.campusShadow(CampusElevation.Content, 22.dp, strength = .40f)
                            else Modifier
                        )
                        .then(
                            if (hasOverflow || expanded) Modifier.campusClickable(role = Role.Button) { expanded = !expanded }
                            else Modifier
                        ),
                    shape = shape,
                    color = CampusPalette.card(dark),
                    border = if (border.alpha > 0f) androidx.compose.foundation.BorderStroke(0.5.dp, border) else null,
                    tonalElevation = 0.dp
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 13.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                            if (notice.title.isNotBlank()) {
                                Text(
                                    notice.title,
                                    Modifier.weight(1f),
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    normalLabel,
                                    Modifier.weight(1f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent
                                )
                            }
                            Box(
                                Modifier.size(26.dp).clip(CircleShape)
                                    .background(CampusPalette.control(dark))
                                    .campusClickable(role = Role.Button) { visibleState.targetState = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, "关闭公告", tint = muted, modifier = Modifier.size(13.dp))
                            }
                        }
                        if (notice.content.isNotBlank()) {
                            Text(
                                notice.content,
                                Modifier.padding(end = 6.dp),
                                fontSize = 13.5.sp,
                                lineHeight = 19.5.sp,
                                color = muted,
                                maxLines = if (expanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { res ->
                                    if (!expanded) hasOverflow = res.hasVisualOverflow
                                }
                            )
                            if (hasOverflow) {
                                Text(
                                    if (expanded) "收起" else "展开全文",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun CampusHome(
    data:JSONObject,
    reference:JSONObject,
    context:CampusBusinessContext,
    archive:Boolean,
    go:(String)->Unit,
    cloudNotices:List<CamporaCloudNotice> = emptyList(),
    onDismissNotice:(String)->Unit = {},
    onRefreshNotices:()->Unit = {}
) {
    val school=context.school
    if(!context.ready) {
        Page { item { Text("正在恢复学校信息",fontSize=20.sp,fontWeight=FontWeight.Medium) } }
        return
    }
    val listState = rememberCampusListState()
    LaunchedEffect(Unit) { onRefreshNotices() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onRefreshNotices() }
    val noticeSignature = remember(cloudNotices) {
        cloudNotices.map { Triple(it.id, it.pinned, it.publishedAtSec) }
    }
    var previousNoticeSignature by remember { mutableStateOf(noticeSignature) }
    LaunchedEffect(noticeSignature) {
        val changed = noticeSignature != previousNoticeSignature
        previousNoticeSignature = noticeSignature
        if (changed && cloudNotices.isNotEmpty()) {
            val nearTop = listState.firstVisibleItemIndex == 0 ||
                (listState.firstVisibleItemIndex == 1 && listState.firstVisibleItemScrollOffset == 0)
            if (nearTop) {
                listState.scrollToItem(0, 0)
            }
        }
    }
    val now by produceState(ZonedDateTime.now(campusZone)) {
        while(true) { value=ZonedDateTime.now(campusZone); delay(15_000L) }
    }
    val date=now.toLocalDate()
    val scheme=MaterialTheme.colorScheme
    val muted=scheme.onSurfaceVariant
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
    fun openLesson(lesson:HomeLesson) { if(lesson.id.isNotBlank()) go("course/"+Uri.encode(lesson.id)) else go("schedule") }
    val placementSpec = spring<androidx.compose.ui.unit.IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    Page(state = listState, verticalSpacing = 0.dp) {
        item(key = "home-cloud-notices") {
            AnimatedVisibility(
                visible = cloudNotices.isNotEmpty(),
                enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + expandVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                    expandFrom = Alignment.Top
                ),
                exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                    shrinkTowards = Alignment.Top
                )
            ) {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    cloudNotices.forEachIndexed { idx, notice ->
                        key(notice.id) {
                            HomeNoticeBanner(
                                notice = notice,
                                bottomGap = if (idx < cloudNotices.lastIndex) 12.dp else 0.dp,
                                onDismiss = { onDismissNotice(notice.id) }
                            )
                        }
                    }
                }
            }
        }
        if(archive) item(key="home-archive") {
            Box(Modifier.fillMaxWidth().padding(bottom = 12.dp).animateItem(placementSpec = placementSpec)) {
                HomeSurface(onClick={go("archive/exit")}) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        HomeCardTitle("正在浏览备份",SettingsGlyphs.database)
                        CampusHintNote("当前为导入的备份文件，点此返回日常数据")
                    }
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
                context.stage==CampusStage.NO_SCHOOL -> "选择你的学校即可开启校园服务，无需登录账户。"
                context.stage==CampusStage.SCHOOL_SELECTED -> "完成学校统一身份认证后即可使用本校服务。"
                !context.provider.supportsMobileAcademic -> "当前学校的教务与校园服务正在适配中。"
                else -> "连接教务后即可同步你的课程、考试与成绩。"
            }
            val action=when {
                context.stage==CampusStage.NO_SCHOOL -> "选择学校"
                context.stage==CampusStage.SCHOOL_SELECTED -> "去认证"
                !context.provider.supportsMobileAcademic -> "学校管理"
                else -> "连接教务"
            }
            HomeSurface(Modifier.padding(bottom = 12.dp).animateItem(placementSpec = placementSpec),onClick={go(target)}) {
                Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        HomeGlyph(if(context.stage!=CampusStage.NO_SCHOOL) SettingsGlyphs.shield else SettingsGlyphs.campus)
                        Text(label,Modifier.weight(1f),fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold)
                    }
                    CampusHintNote(description,fontSize=14.sp,lineHeight=21.sp)
                    Box(Modifier.fillMaxWidth().background(CampusPalette.accent(dark),RoundedCornerShape(50))
                        .heightIn(min=48.dp).padding(horizontal=14.dp,vertical=10.dp),contentAlignment=Alignment.Center) {
                        CampusCenteredButtonText(action,fontSize=16.sp,color=CampusPalette.onAccent(dark))
                    }
                }
            }
        }
        if(showDashboard) item(key="home-feature") {
            val source=when {
                schedule==null -> null
                archive || !schedule.optBoolean("mobileLive") -> "备份课表"
                else -> "最近同步"
            }
            val itemMod=Modifier.padding(bottom = 12.dp).animateItem(placementSpec = placementSpec)
            if(feature!=null) {
                HomeSurface(itemMod,onClick={openLesson(feature)}) {
                    HomeLessonCard(feature,now,source)
                }
            } else {
                val title=when {
                    schedule==null && bupt -> "连接教务，查看课程"
                    schedule==null -> "暂未获取本校课表"
                    week==null -> "当前不在已获取学期内"
                    courses.isEmpty() -> "今日无课程"
                    else -> "今日课程已结束"
                }
                val detail=when {
                    schedule==null && bupt -> "完成学校认证并连接教务即可查看课表"
                    schedule==null -> "前往学校管理进行设置"
                    week==null -> "查看已获取学期的完整课表"
                    tomorrow.isNotEmpty() -> "明日第一节课  ${tomorrow.first().start.format(timeFormat)} · ${tomorrow.first().name}"
                    else -> "查看完整课表"
                }
                HomeSurface(itemMod,onClick={go(if(schedule!=null) "schedule" else if(bupt) "my/academic" else "my/school")}) {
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
            BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 12.dp).animateItem(placementSpec = placementSpec)) {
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
            Column(Modifier.padding(bottom = 12.dp).animateItem(placementSpec = placementSpec), verticalArrangement=Arrangement.spacedBy(2.dp)) {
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
            Column(Modifier.animateItem(placementSpec = placementSpec), verticalArrangement=Arrangement.spacedBy(2.dp)) {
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
