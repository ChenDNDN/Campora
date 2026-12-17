package cn.campora.app.feature.academic

import android.net.Uri
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import cn.campora.app.design.CampusOverflowMenu
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.campusClickable
import cn.campora.app.design.rememberCampusPressSource
import cn.campora.app.motion.CampusAnimatedMorphIcon
import cn.campora.app.motion.CampusMorphPair
import cn.campora.app.feature.home.CacheNotice
import cn.campora.app.feature.home.CampusPillChip
import cn.campora.app.feature.home.Heading
import cn.campora.app.feature.home.Page
import cn.campora.app.feature.home.Panel
import cn.campora.app.feature.home.PanelDivider
import cn.campora.app.feature.home.campusName
import cn.campora.app.feature.home.today
import cn.campora.app.navigation.BusinessNavigation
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

internal fun academicTermOptions(terms: List<String>, includeCurrent: Boolean = true): List<String> {
    val cleaned = terms.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    return if (includeCurrent) listOf("") + cleaned else cleaned
}

internal fun academicTermLabel(term: String, currentTermHint: String = ""): String =
    if (term.isBlank()) {
        val hint = currentTermHint.trim()
        if (hint.isNotBlank()) "当前学期 · $hint" else "当前学期"
    } else term

@Composable internal fun AcademicTermPicker(
    terms: List<String>,
    selected: String,
    busy: Boolean,
    currentTermHint: String = "",
    includeCurrent: Boolean = true,
    onSelect: (String) -> Unit
) {
    val options = remember(terms, includeCurrent) { academicTermOptions(terms, includeCurrent) }
    if (options.isEmpty()) return
    val dark = LocalCampusDark.current
    val fill = CampusPalette.card(dark)
    val stroke = CampusPalette.cardBorder(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val shade = (if (dark) Color.White else Color.Black).copy(alpha = .10f)
    val canSwitch = !busy && options.size > 1
    val menu = remember { MutableTransitionState(false) }
    LaunchedEffect(canSwitch) { if (!canSwitch) menu.targetState = false }
    val shape = RoundedCornerShape(50)

    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(fill)
                .then(if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, shape) else Modifier)
                .campusClickable(enabled = canSwitch, role = Role.Button) { menu.targetState = !menu.targetState }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "学期",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = ink
            )
            Spacer(Modifier.width(12.dp))
            Text(
                academicTermLabel(selected, currentTermHint),
                Modifier.weight(1f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = muted,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (options.size > 1) {
                Spacer(Modifier.width(7.dp))
                CampusAnimatedMorphIcon(
                    CampusMorphPair.ChevronFlip,
                    menu.targetState,
                    muted,
                    Modifier.size(18.dp),
                    if (menu.targetState) "收起学期列表" else "切换学期"
                )
            }
        }
        CampusOverflowMenu(menu, belowTrigger = true, menuWidth = 236.dp) {
            Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, term ->
                    val source = rememberCampusPressSource()
                    val pressed by source.collectIsPressedAsState()
                    val isSelected = selected == term
                    val top = if (index == 0) 6.dp else 0.dp
                    val bottom = if (index == options.lastIndex) 6.dp else 0.dp
                    val interactive = canSwitch && menu.targetState && menu.isIdle
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 46.dp + top + bottom)
                            .background(if (pressed && interactive) shade else Color.Transparent)
                            .clickable(enabled = interactive, role = Role.Button, interactionSource = source, indication = null) {
                                menu.targetState = false
                                if (term != selected) onSelect(term)
                            }
                            .padding(top = top, bottom = bottom)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            academicTermLabel(term, currentTermHint),
                            Modifier.weight(1f),
                            fontSize = 15.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSelected) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Default.Check, "已选中", tint = ink, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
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
                AcademicTermPicker(
                    terms = mobile.terms + terms.map { it.text("id") },
                    selected = selected,
                    busy = mobile.busy,
                    currentTermHint = mobile.currentGradeTerm.ifBlank { s?.text("currentTerm").orEmpty() }
                ) { repo.query(MobileQuery.GRADES, it, campus) }
                AcademicRefreshStatus(mobile, MobileQuery.GRADES) { repo.query(MobileQuery.GRADES, selected, campus) }
            } else if (terms.isNotEmpty()) {
                AcademicTermPicker(
                    terms = terms.map { it.text("id") },
                    selected = report?.text("id").orEmpty(),
                    busy = false,
                    includeCurrent = false
                ) { offlineSelected = it }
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
