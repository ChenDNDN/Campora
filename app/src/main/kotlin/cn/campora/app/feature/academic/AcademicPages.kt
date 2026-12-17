package cn.campora.app.feature.academic

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import cn.campora.app.data.ints
import cn.campora.app.data.objects
import cn.campora.app.data.text
import cn.campora.app.design.CampusHintNote
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.campusClickable
import cn.campora.app.design.rememberCampusPressSource
import cn.campora.app.feature.account.CampusDanger
import cn.campora.app.feature.home.CacheNotice
import cn.campora.app.feature.home.CampusPillChip
import cn.campora.app.feature.home.Heading
import cn.campora.app.feature.home.Page
import cn.campora.app.feature.home.Panel
import cn.campora.app.feature.home.PanelDivider
import cn.campora.app.feature.home.campusName
import cn.campora.app.feature.home.today
import cn.campora.app.navigation.BusinessNavigation
import cn.campora.app.school.bupt.BuptUcloudState
import cn.campora.app.school.bupt.MobileAcademicRepository
import cn.campora.app.school.bupt.MobileAcademicState
import cn.campora.app.school.bupt.MobileQuery

private val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")

internal fun visibleCourses(data: JSONObject, week: Int): Pair<List<JSONObject>, Int> {
    val s = data.optJSONObject("academicSchedule")
    val deleted = data.optJSONArray("academicDeletions").objects()
    val owner = s?.text("accountKey").orEmpty().ifBlank { "legacy:${s?.text("accountLabel")}|${s?.text("fetchedAt")}" }
    fun arrayEquals(raw: String, expected: List<String>): Boolean = runCatching {
        val a = JSONArray(raw)
        a.length() == expected.size && expected.indices.all { a.getString(it) == expected[it] }
    }.getOrDefault(false)
    val rules = deleted.filter { arrayEquals(it.text("scope"), listOf(owner, s?.text("termId").orEmpty(), s?.text("termStart").orEmpty())) }
    val courses = s?.optJSONArray("courses").objects().filter { c ->
        val meeting = "${c.optInt("day")}|${c.optInt("startSlot")}|${c.optInt("endSlot")}"
        week in c.optJSONArray("weeks").ints() && rules.none { r ->
            val group = c.text("courseKey")
            val same = if (group.isNotBlank()) r.text("course") == group else arrayEquals(r.text("course"), listOf(c.text("name"), c.text("teacher")))
            same && (r.optInt("week", -1) == 0 || r.optInt("week", -1) == week && r.text("meeting") == meeting)
        }
    }.sortedWith(compareBy({ it.optInt("day") }, { it.optInt("startSlot") }))
    return courses to rules.size
}

@Composable internal fun Schedule(data: JSONObject, open: (String) -> Unit, go: (String) -> Unit) {
    val s = data.optJSONObject("academicSchedule")
    val start = runCatching { LocalDate.parse(s?.text("termStart")) }.getOrNull()
    val total = s?.optInt("weeks", 1)?.coerceIn(1, 32) ?: 1
    val now by produceState(ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))) {
        while (true) {
            value = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))
            kotlinx.coroutines.delay(15_000L)
        }
    }
    var week by rememberSaveable(s?.text("termId"), s?.text("termStart")) {
        mutableIntStateOf(start?.let { AcademicLogic.week(it, now.toLocalDate(), total) } ?: 1)
    }
    val activeWeek = week.coerceIn(1, total)
    var daily by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableIntStateOf(now.dayOfWeek.value) }
    val (courses, ruleCount) = visibleCourses(data, activeWeek)
    Page {
        if (s == null) item { Heading("课程表"); CacheNotice(null, "schedule", open) }
        else {
            item {
                val dark = LocalCampusDark.current
                val cardFill = CampusPalette.card(dark)
                val cardStroke = CampusPalette.cardBorder(dark)
                val controlFill = CampusPalette.control(dark)
                val ink = CampusPalette.ink(dark)
                val muted = CampusPalette.muted(dark)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Apple Calendar-style floating capsule week switcher
                    Row(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50))
                            .background(cardFill)
                            .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, RoundedCornerShape(50)) else Modifier)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .campusClickable(enabled = activeWeek > 1, role = Role.Button) { week = activeWeek - 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                "上一周",
                                tint = if (activeWeek > 1) ink else muted.copy(alpha = .35f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("第 ${activeWeek} 周", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 17.sp, color = ink, maxLines = 1)
                            start?.let {
                                val monday = AcademicLogic.courseDate(it, activeWeek, 1)
                                val sunday = monday.plusDays(6)
                                Text(
                                    "${monday.monthValue}/${monday.dayOfMonth} – ${sunday.monthValue}/${sunday.dayOfMonth}",
                                    fontSize = 10.sp, lineHeight = 12.sp, color = muted, maxLines = 1
                                )
                            }
                        }
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .campusClickable(enabled = activeWeek < total, role = Role.Button) { week = activeWeek + 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                "下一周",
                                tint = if (activeWeek < total) ink else muted.copy(alpha = .35f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    // Segmented Week / Day capsule
                    Row(
                        Modifier.height(44.dp).clip(RoundedCornerShape(50))
                            .background(controlFill).padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(false to "周", true to "日").forEach { (isDay, lbl) ->
                            val on = daily == isDay
                            Box(
                                Modifier.fillMaxHeight().clip(RoundedCornerShape(50))
                                    .background(if (on) cardFill else Color.Transparent)
                                    .campusClickable(role = Role.Tab) { daily = isDay }
                                    .padding(horizontal = 13.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    lbl,
                                    fontSize = 13.sp,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (on) ink else muted
                                )
                            }
                        }
                    }
                    // Compact Today pill
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(50))
                            .background(cardFill)
                            .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, RoundedCornerShape(50)) else Modifier)
                            .campusClickable(role = Role.Button) {
                                start?.let { AcademicLogic.week(it, now.toLocalDate(), total) }?.let { week = it }
                                day = now.dayOfWeek.value
                            }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("今天", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ink)
                    }
                }
                if (daily) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        weekdays.forEachIndexed { i, n ->
                            CampusPillChip(selected = day == i + 1, label = "周$n") { day = i + 1 }
                        }
                    }
                }
            }
            item {
                AcademicTimetable(courses, start, activeWeek, daily, day, now, onCourse = { go("course/" + Uri.encode(it)) })
            }
            item {
                val live = s.optBoolean("mobileLive")
                val fetched = s.text("fetchedAt").ifBlank { "未提供" }
                val meta = buildList {
                    add(if (live) "学校移动教务 · 已查询" else "离线备份课表")
                    if (s.text("termId").isNotBlank()) add(s.text("termId"))
                    add("获取时间：$fetched")
                    if (ruleCount > 0) add("含 ${ruleCount} 条隐藏规则")
                }.joinToString(" · ")
                CampusHintNote(
                    text = "$meta\n课程信息仅供参考，请以学校官方教务系统为准。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable private fun AcademicTermPicker(terms: List<String>, selected: String, busy: Boolean, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf("") + terms.filter { it.isNotBlank() }.distinct()).forEach { term ->
            CampusPillChip(selected = selected == term, label = term.ifBlank { "当前学期" }, enabled = !busy) { onSelect(term) }
        }
    }
}

@Composable private fun AcademicRefreshStatus(state: MobileAcademicState, kind: MobileQuery, onRefresh: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val active = kind in state.activeQueries
        Text(
            when {
                active -> "刷新中"
                kind in state.failedQueries -> "刷新失败"
                kind in state.completedQueries -> "刷新完成"
                else -> ""
            },
            Modifier.weight(1f),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(interactionSource = rememberCampusPressSource(), enabled = !state.busy, onClick = onRefresh) {
            if (active) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(Icons.Default.Refresh, "刷新")
        }
    }
}

@Composable internal fun Grades(
    data: JSONObject,
    mobile: MobileAcademicState,
    repo: MobileAcademicRepository,
    campus: String,
    open: (String) -> Unit
) {
    val s = data.optJSONObject("gradeSnapshot")
    val terms = s?.optJSONArray("terms").objects()
    val online = mobile.connected && mobile.account != null
    var offlineSelected by rememberSaveable(s?.text("fetchedAt")) { mutableStateOf(s?.text("currentTerm").orEmpty()) }
    val selected = if (online) mobile.gradeTerm else offlineSelected
    val report = if (online) {
        val live = mobile.grades
        val current = if (selected.isBlank()) mobile.currentGradeTerm.ifBlank { live?.text("currentTerm").orEmpty() } else selected
        live?.optJSONArray("terms").objects().firstOrNull { it.text("id") == current }
            ?: if (selected.isBlank() && live == null) terms.firstOrNull { it.text("id") == s?.text("currentTerm") } else null
    } else terms.firstOrNull { it.text("id") == offlineSelected } ?: terms.firstOrNull()
    Page {
        item {
            Heading("成绩查询")
            if (online) {
                AcademicTermPicker(mobile.terms + terms.map { it.text("id") }, selected, mobile.busy) { repo.query(MobileQuery.GRADES, it, campus) }
                AcademicRefreshStatus(mobile, MobileQuery.GRADES) { repo.query(MobileQuery.GRADES, selected, campus) }
            } else if (terms.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    terms.forEach { t -> CampusPillChip(selected = t == report, label = t.text("id")) { offlineSelected = t.text("id") } }
                }
            }
            CacheNotice(if (report == null) null else s, "grades", open)
            report?.let {
                Spacer(Modifier.height(6.dp))
                Panel {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("学期 GPA", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(it.text("id").ifBlank { "当前学期" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(it.text("gpa").ifBlank { "未提供" }, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (report == null) Text("尚未获取所选学期成绩", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(report?.optJSONArray("items").objects()) { c ->
            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(c.text("name"), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "学分 ${c.text("credit")} · 绩点 ${c.text("gpa")}" +
                                c.text("nature").takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(c.text("score"), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable internal fun Snapshot(
    data: JSONObject,
    key: String,
    route: String,
    open: (String) -> Unit,
    mobile: MobileAcademicState? = null,
    repo: MobileAcademicRepository? = null,
    campus: String = "",
    ucloud: BuptUcloudState? = null,
    onSyncUcloud: () -> Unit = {},
    onLoadDetail: (String) -> Unit = {},
    onOpenUcloudWeb: (() -> Unit)? = null
) {
    val online = route == "exams" && mobile?.connected == true && repo != null
    val selected = mobile?.examTerm.orEmpty()
    val s = if (online && selected.isNotBlank()) mobile?.examReports?.get(selected) else data.optJSONObject(key)
    val all = s?.optJSONArray("items").objects()
    var filter by rememberSaveable { mutableStateOf("all") }
    var selectedCourse by rememberSaveable { mutableStateOf("") }
    val courseNames = remember(all, ucloud?.courses) {
        val fromUcloud = ucloud?.courses.orEmpty().map { it.name }.filter { it.isNotBlank() }
        val fromItems = all.map { it.text("course") }.filter { it.isNotBlank() }
        (fromUcloud + fromItems).distinct()
    }
    val rows = if (route == "assignments") {
        all.filter { row ->
            AcademicLogic.assignmentMatches(row.text("status"), filter) &&
                (selectedCourse.isBlank() || row.text("course") == selectedCourse)
        }
    } else all
    Page {
        item {
            Heading(BusinessNavigation.titles.getValue(route))
            if (online && mobile != null && repo != null) {
                AcademicTermPicker(mobile.terms, selected, mobile.busy) { repo.query(MobileQuery.EXAMS, it, campus) }
                AcademicRefreshStatus(mobile, MobileQuery.EXAMS) { repo.query(MobileQuery.EXAMS, selected, campus) }
            }
            if (route == "assignments" && ucloud != null) {
                val dark = LocalCampusDark.current
                Spacer(Modifier.height(8.dp))
                Panel {
                    Text(
                        if (ucloud.configured) "北邮教学云 · 课程与关联作业" else "北邮教学云作业",
                        fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                    )
                    Text(
                        when {
                            ucloud.busy -> "正在同步当前学期课程与作业…"
                            ucloud.configured && ucloud.fetchedAt.isNotBlank() ->
                                "已同步 ${ucloud.courses.size} 门课程 · ${ucloud.assignments.size} 项作业"
                            ucloud.configured && ucloud.status.isNotBlank() -> ucloud.status
                            ucloud.configured -> "点击右侧按钮同步教学云课程与作业"
                            else -> "可直接免密前往北邮教学云查看完整作业与附件"
                        },
                        fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (onOpenUcloudWeb != null) {
                            Box(
                                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(50))
                                    .background(CampusPalette.accent(dark))
                                    .campusClickable(role = Role.Button, onClick = onOpenUcloudWeb)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("免密查看教学云作业", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                            }
                        }
                        if (ucloud.configured) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(CampusPalette.control(dark))
                                    .campusClickable(enabled = !ucloud.busy, role = Role.Button, onClick = onSyncUcloud),
                                contentAlignment = Alignment.Center
                            ) {
                                if (ucloud.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Default.Refresh, "刷新教学云作业", modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            } else {
                CacheNotice(s, route, open)
            }
        }
        if (route == "assignments" && courseNames.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CampusPillChip(selected = selectedCourse.isBlank(), label = "全部课程") { selectedCourse = "" }
                courseNames.forEach { name ->
                    CampusPillChip(selected = selectedCourse == name, label = name) { selectedCourse = name }
                }
            }
        }
        if (route == "assignments" && (all.isNotEmpty() || ucloud == null)) item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "全部", "pending" to "未完成", "done" to "已完成").forEach { (id, label) ->
                    CampusPillChip(selected = filter == id, label = label) { filter = id }
                }
            }
        }
        if (s != null && rows.isEmpty()) item { Text("当前筛选没有记录", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(rows) { c ->
            Panel {
                if (route == "exams") {
                    Text(c.text("name"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(c.text("time"), fontSize = 14.sp)
                    val placeTeacher = listOf(c.text("place"), c.text("teacher")).filter { it.isNotBlank() }.joinToString(" · ")
                    if (placeTeacher.isNotBlank()) Text(placeTeacher, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val dark = LocalCampusDark.current
                    val itemId = c.text("id")
                    val statusCode = c.text("status")
                    val statusLabel = mapOf("99" to "未提交", "0" to "已提交", "1" to "已批改", "2" to "已驳回")[statusCode] ?: "状态未提供"
                    val statusColor = when (statusCode) {
                        "99", "2" -> CampusDanger
                        "0", "1" -> if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)
                        else -> CampusPalette.muted(dark)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.text("course"), Modifier.weight(1f), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(statusColor.copy(alpha = if (dark) .18f else .12f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(statusLabel, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = statusColor)
                        }
                    }
                    Text(c.text("title"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("截止：${c.text("due").ifBlank { "未公布" }}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    var show by remember(itemId) { mutableStateOf(false) }
                    val liveDetail = if (itemId.isNotBlank()) ucloud?.details?.get(itemId) else null
                    val loadingDetail = itemId.isNotBlank() && ucloud?.loadingDetailIds?.contains(itemId) == true
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(CampusPalette.control(dark))
                            .campusClickable(role = Role.Button) {
                                show = !show
                                if (show && itemId.isNotBlank() && ucloud != null) onLoadDetail(itemId)
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(if (show) "收起详情" else "查看详情", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        if (loadingDetail) CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 1.8.dp)
                    }
                    AnimatedVisibility(show) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val bodyText = liveDetail?.content?.takeIf { it.isNotBlank() }
                                ?: c.text("content").ifBlank { if (ucloud != null) "暂无文字详情，可点击上方免密打开教学云查看原页" else "备份中未提供文字详情" }
                            SelectionContainer {
                                Text(bodyText, fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val resources = liveDetail?.resources?.takeIf { it.isNotEmpty() }
                                ?: c.optJSONArray("resources")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { str -> str.isNotBlank() } } }.orEmpty()
                            if (resources.isNotEmpty()) {
                                Text("附件：" + resources.joinToString("、"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!liveDetail?.score.isNullOrBlank()) {
                                Text("得分：${liveDetail?.score}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                            if (!liveDetail?.comment.isNullOrBlank()) {
                                Text("评语：${liveDetail?.comment}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun Rooms(
    data: JSONObject,
    campus: String,
    open: (String) -> Unit,
    mobile: MobileAcademicState? = null,
    repo: MobileAcademicRepository? = null
) {
    val s = data.optJSONArray("classroomSnapshots").objects().find { it.text("campus") == campus }
    val online = mobile != null && repo != null && mobile.connected && mobile.account != null
    var query by rememberSaveable { mutableStateOf("") }
    val periods = s?.optJSONArray("periods").objects()
    Page {
        item {
            Heading("空闲教室", campusName(campus))
            if (online) {
                AcademicRefreshStatus(mobile, MobileQuery.ROOMS) { repo.query(MobileQuery.ROOMS, "", campus) }
                if (MobileQuery.ROOMS in mobile.failedQueries && mobile.status.isNotBlank() && mobile.status != "刷新中") {
                    Text(mobile.status, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(8.dp))
            CacheNotice(s, "rooms", open)
            s?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    "查询日期 " + it.text("date") + if (it.optBoolean("mobileLive") && it.text("date") == today().toString()) " · 今日查询" else " · 历史参考",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索教室") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CampusPalette.card(LocalCampusDark.current),
                    unfocusedContainerColor = CampusPalette.card(LocalCampusDark.current),
                    focusedBorderColor = CampusPalette.outlineStrong(LocalCampusDark.current),
                    unfocusedBorderColor = CampusPalette.outline(LocalCampusDark.current)
                )
            )
        }
        periods.forEach { p ->
            val a = p.optJSONArray("rooms")
            val names = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }.filter { it.contains(query, true) }
            if (names.isNotEmpty()) {
                item {
                    Panel {
                        Text("${p.text("name")} ${p.text("time")}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        names.forEachIndexed { idx, room ->
                            if (idx > 0) PanelDivider()
                            Text(room, fontSize = 15.sp, modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}
