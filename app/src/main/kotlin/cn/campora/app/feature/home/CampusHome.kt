package cn.campora.app.feature.home

import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.feature.academic.AcademicExamsLogic
import cn.campora.app.feature.academic.AcademicLogic
import cn.campora.app.feature.academic.ExamPhase
import cn.campora.app.feature.academic.visibleCourses
import cn.campora.app.motion.rememberCampusListState
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

private val homeWeekdays = listOf("一", "二", "三", "四", "五", "六", "日")

private fun dashboardWeek(snapshot: JSONObject?, date: LocalDate): Int? =
    runCatching { AcademicLogic.week(LocalDate.parse(snapshot?.text("termStart")), date, snapshot?.optInt("weeks") ?: 0) }.getOrNull()

private fun dashboardLessons(data: JSONObject, snapshot: JSONObject?, date: LocalDate): List<HomeLesson> {
    val week = dashboardWeek(snapshot, date) ?: return emptyList()
    return visibleCourses(data, week).first.filter { it.optInt("day") == date.dayOfWeek.value }
        .mapNotNull { course ->
            val start = runCatching { LocalTime.parse(course.text("start")) }.getOrNull() ?: return@mapNotNull null
            val end = runCatching { LocalTime.parse(course.text("end")) }.getOrNull() ?: return@mapNotNull null
            if (start >= end || course.text("name").isBlank()) null
            else HomeLesson(course.text("id"), course.text("name"), course.text("room"), date, start, end)
        }.sortedBy { it.start }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun HomeFloatingHeaderTitle(
    data: JSONObject,
    context: CampusBusinessContext,
    archive: Boolean
) {
    val now by rememberCampusMinuteClock()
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
                style = CampusTypography.topBarTitle,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subLabel,
                style = CampusTypography.badge,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable internal fun CampusHome(
    data: JSONObject,
    reference: JSONObject,
    context: CampusBusinessContext,
    archive: Boolean,
    go: (String) -> Unit,
    cloudNotices: List<CamporaCloudNotice> = emptyList(),
    onDismissNotice: (String) -> Unit = {},
    onRefreshNotices: () -> Unit = {}
) {
    val school = context.school
    if (!context.ready) {
        Page { item { Text("正在恢复学校信息", style = CampusTypography.sectionTitle) } }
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
        // Only stay anchored to top when the user is already at the very top of Home.
        if (changed && cloudNotices.isNotEmpty() &&
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        ) {
            listState.scrollToItem(0, 0)
        }
    }

    val now by rememberCampusMinuteClock()
    val date = now.toLocalDate()
    val nowTime = now.toLocalTime()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val bupt = school.id == "bupt"
    val showDashboard = context.provider.supportsMobileAcademic && (archive || context.stage == CampusStage.ACADEMIC_CONNECTED)
    val schedule = if (showDashboard) data.optJSONObject("academicSchedule") else null
    val week = dashboardWeek(schedule, date)
    val courses = remember(data, schedule, date) { dashboardLessons(data, schedule, date) }
    val tomorrow = remember(data, schedule, date) { dashboardLessons(data, schedule, date.plusDays(1)) }
    val feature = HomeDashboardLogic.featured(courses, tomorrow, now)
    val assignments = if (archive || (bupt && context.identity != null)) data.optJSONObject("assignmentSnapshot") else null
    val pending = remember(assignments) {
        assignments?.optJSONArray("items").objects().count { AcademicLogic.assignmentMatches(it.text("status"), "pending") }
    }
    val exams = if (showDashboard) data.optJSONObject("examSnapshot") else null
    val examItems = remember(exams, date, nowTime) {
        AcademicExamsLogic.buildItems(exams?.optJSONArray("items").objects(), date, nowTime)
    }
    val nextExamsCount = remember(examItems) {
        examItems.count { (it.phase == ExamPhase.TODAY || it.phase == ExamPhase.UPCOMING) && (it.daysDelta ?: 99L) < 14L }
    }
    val undated = remember(examItems) { examItems.count { it.phase == ExamPhase.UNDATED } }

    fun openLesson(lesson: HomeLesson) {
        if (lesson.id.isNotBlank()) go("course/" + Uri.encode(lesson.id)) else go("schedule")
    }

    val placementSpec = spring<androidx.compose.ui.unit.IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    Page(state = listState, verticalSpacing = 0.dp) {
        item(key = "home-cloud-notices") {
            HomeCloudNoticesSection(cloudNotices, onDismissNotice)
        }
        if (archive) item(key = "home-archive") {
            Box(Modifier.fillMaxWidth().padding(bottom = CampusSpacing.cardGap).animateItem(placementSpec = placementSpec)) {
                HomeSurface(onClick = { go("archive/exit") }) {
                    Column(Modifier.padding(CampusSpacing.cardInner), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        HomeCardTitle("正在浏览备份", SettingsGlyphs.database)
                        CampusHintNote("当前为导入的备份文件，点此返回日常数据")
                    }
                }
            }
        }
        if (!showDashboard) item(key = "home-onboarding") {
            val dark = LocalCampusDark.current
            val target = when (context.stage) {
                CampusStage.NO_SCHOOL -> "my/school"
                CampusStage.SCHOOL_SELECTED -> "my/auth"
                else -> if (context.provider.supportsMobileAcademic) "my/academic" else "my/school"
            }
            val label = when {
                context.stage == CampusStage.NO_SCHOOL -> "开启校园服务"
                context.stage == CampusStage.SCHOOL_SELECTED -> "认证校园身份"
                !context.provider.supportsMobileAcademic -> "校园身份已记录"
                else -> "连接学校教务"
            }
            val description = when {
                context.stage == CampusStage.NO_SCHOOL -> "选择你的学校即可开启校园服务，无需登录账户。"
                context.stage == CampusStage.SCHOOL_SELECTED -> "完成学校统一身份认证后即可使用本校服务。"
                !context.provider.supportsMobileAcademic -> "当前学校的教务与校园服务正在适配中。"
                else -> "连接教务后即可同步你的课程、考试与成绩。"
            }
            val action = when {
                context.stage == CampusStage.NO_SCHOOL -> "选择学校"
                context.stage == CampusStage.SCHOOL_SELECTED -> "去认证"
                !context.provider.supportsMobileAcademic -> "学校管理"
                else -> "连接教务"
            }
            HomeSurface(Modifier.padding(bottom = CampusSpacing.cardGap).animateItem(placementSpec = placementSpec), onClick = { go(target) }) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeGlyph(if (context.stage != CampusStage.NO_SCHOOL) SettingsGlyphs.shield else SettingsGlyphs.campus)
                        Text(label, Modifier.weight(1f), style = CampusTypography.coreValue)
                    }
                    CampusHintNote(description, fontSize = CampusTypography.secondaryBody.fontSize, lineHeight = CampusTypography.secondaryBody.lineHeight)
                    Box(
                        Modifier.fillMaxWidth()
                            .background(CampusPalette.accent(dark), CampusShapes.pill)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CampusCenteredButtonText(action, fontSize = CampusTypography.body.fontSize, color = CampusPalette.onAccent(dark))
                    }
                }
            }
        }
        if (showDashboard) item(key = "home-feature") {
            // Hide "最近同步" during normal online state; only label offline/backup schedules.
            val source = when {
                schedule == null -> null
                archive || !schedule.optBoolean("mobileLive") -> "备份课表"
                else -> null
            }
            val itemMod = Modifier.padding(bottom = CampusSpacing.cardGap).animateItem(placementSpec = placementSpec)
            if (feature != null) {
                HomeSurface(itemMod, onClick = { openLesson(feature) }) {
                    HomeLessonCard(feature, now, source)
                }
            } else {
                val title = when {
                    schedule == null && bupt -> "连接教务，查看课程"
                    schedule == null -> "暂未获取本校课表"
                    week == null -> "当前不在已获取学期内"
                    courses.isEmpty() -> "今日无课程"
                    else -> "今日课程已结束"
                }
                val detail = when {
                    schedule == null && bupt -> "完成学校认证并连接教务即可查看课表"
                    schedule == null -> "前往学校管理进行设置"
                    week == null -> "查看已获取学期的完整课表"
                    tomorrow.isNotEmpty() -> "明日第一节课  ${tomorrow.first().start.format(homeTimeFormat)} · ${tomorrow.first().name}"
                    else -> "查看完整课表"
                }
                HomeSurface(itemMod, onClick = { go(if (schedule != null) "schedule" else if (bupt) "my/academic" else "my/school") }) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeCardTitle("课程表", SettingsGlyphs.clock)
                        Text(title, style = CampusTypography.coreValue)
                        Text(detail, style = CampusTypography.secondaryBody, color = muted)
                        if (source != null) HomeSource(source)
                    }
                }
            }
        }
        if (showDashboard) item(key = "home-counts") {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = CampusSpacing.cardGap).animateItem(placementSpec = placementSpec)) {
                val stacked = maxWidth < 168.dp + with(LocalDensity.current) { CampusTypography.secondaryBody.fontSize.toDp() * 10 }
                @Composable fun Metrics(modifier: Modifier) {
                    HomeMetric(
                        modifier, stacked, SettingsGlyphs.homework,
                        if (assignments == null) "—" else pending.toString(),
                        "待交作业",
                        when {
                            assignments?.optBoolean("mobileLive") == true -> "已同步"
                            assignments != null -> "离线备份"
                            bupt && context.identity != null -> "前往同步"
                            else -> "认证后查看"
                        },
                        { go("assignments") }
                    )
                    HomeMetric(
                        modifier, stacked, SettingsGlyphs.academic,
                        if (exams == null || (examItems.isNotEmpty() && undated == examItems.size)) "—" else nextExamsCount.toString(),
                        "近期考试",
                        when {
                            exams == null -> "尚未获取"
                            undated > 0 -> "含 $undated 场待公布"
                            else -> "未来 14 天"
                        },
                        { go("exams") }
                    )
                }
                if (stacked) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Metrics(Modifier.fillMaxWidth())
                } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CampusSpacing.cardGap)) {
                    Metrics(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        if (context.provider.capabilities.isNotEmpty()) item(key = "home-services") {
            Column(Modifier.padding(bottom = CampusSpacing.cardGap).animateItem(placementSpec = placementSpec), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HomeSection("校园服务", "全部") { go("services") }
                HomeSurface {
                    if (bupt) {
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)) {
                            val columns = if (maxWidth < 56.dp + with(LocalDensity.current) { CampusTypography.badge.fontSize.toDp() * 16 }) 2 else 4
                            FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = columns) {
                                listOf(
                                    Triple(SettingsGlyphs.identity, "成绩查询", "grades"),
                                    Triple(SettingsGlyphs.classroom, "空教室", "rooms"),
                                    Triple(SettingsGlyphs.map, "校园地图", "map"),
                                    Triple(SettingsGlyphs.bus, "班车", "bus")
                                ).filter { context.provider.capabilities.containsKey(it.third) }.forEach { (icon, label, route) ->
                                    Column(
                                        Modifier.weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .campusClickable(role = Role.Button) { go(route) }
                                            .padding(horizontal = 3.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HomeGlyph(icon)
                                        Text(label, style = CampusTypography.badge, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    } else {
                        Text("本校校园服务尚未接入。", Modifier.padding(CampusSpacing.cardInner), style = CampusTypography.secondaryBody, color = muted)
                    }
                }
            }
        }
        if (context.provider.capabilities["notices"] == ServiceKind.PUBLIC && reference.optJSONArray("notices").objects().isNotEmpty()) item(key = "home-notices") {
            Column(Modifier.animateItem(placementSpec = placementSpec), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HomeSection("校园通知", "全部") { go("notices") }
                HomeSurface(onClick = { go("notices") }) {
                    Column(Modifier.padding(CampusSpacing.cardInner), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeSource("非实时通知")
                        reference.optJSONArray("notices").objects().take(2).forEachIndexed { index, notice ->
                            if (index > 0) CampusDivider(0.dp, 0.dp)
                            Text(notice.text("title"), style = CampusTypography.secondaryBody.copy(fontWeight = FontWeight.Medium))
                        }
                    }
                }
            }
        }
    }
}
