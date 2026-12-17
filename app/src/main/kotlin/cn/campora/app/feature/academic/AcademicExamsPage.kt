package cn.campora.app.feature.academic

import cn.campora.app.feature.home.CampusPillChip
import cn.campora.app.feature.home.Page

import cn.campora.app.school.bupt.MobileAcademicRepository
import cn.campora.app.school.bupt.MobileAcademicState
import cn.campora.app.school.bupt.MobileQuery
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.feature.account.*

internal enum class ExamPhase { UPCOMING, TODAY, PAST, UNDATED }

internal data class ExamDisplayItem(
    val name: String,
    val time: String,
    val place: String,
    val teacher: String,
    val date: LocalDate?,
    val phase: ExamPhase,
    val daysDelta: Long?
) {
    val badgeLabel: String
        get() = when (phase) {
            ExamPhase.TODAY -> "今天"
            ExamPhase.UPCOMING -> when (daysDelta) {
                1L -> "明天"
                null -> "待考"
                else -> "还有 ${daysDelta} 天"
            }
            ExamPhase.PAST -> "已结束"
            ExamPhase.UNDATED -> "待公布"
        }
}

internal object AcademicExamsLogic {
    private val dateRegex = Regex("(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})")

    fun parseDate(rawTime: String): LocalDate? {
        val m = dateRegex.find(rawTime) ?: return null
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val d = m.groupValues[3].toIntOrNull() ?: return null
        return runCatching { LocalDate.of(y, mo, d) }.getOrNull()
    }

    fun buildItems(rows: List<JSONObject>, today: LocalDate): List<ExamDisplayItem> =
        rows.map { row ->
            val name = row.text("name").ifBlank { "未命名考试" }
            val time = row.text("time").ifBlank { "待公布" }
            val place = row.text("place")
            val teacher = row.text("teacher")
            val date = parseDate(time)
            val delta = date?.let { ChronoUnit.DAYS.between(today, it) }
            val phase = when {
                delta == null -> ExamPhase.UNDATED
                delta == 0L -> ExamPhase.TODAY
                delta > 0L -> ExamPhase.UPCOMING
                else -> ExamPhase.PAST
            }
            ExamDisplayItem(name, time, place, teacher, date, phase, delta)
        }.sortedWith(
            compareBy<ExamDisplayItem>(
                {
                    when (it.phase) {
                        ExamPhase.TODAY -> 0
                        ExamPhase.UPCOMING -> 1
                        ExamPhase.UNDATED -> 2
                        ExamPhase.PAST -> 3
                    }
                },
                {
                    when (it.phase) {
                        ExamPhase.UPCOMING -> it.daysDelta ?: Long.MAX_VALUE
                        ExamPhase.PAST -> -(it.daysDelta ?: Long.MIN_VALUE)
                        else -> 0L
                    }
                },
                { it.time },
                { it.name }
            )
        )

    fun filter(items: List<ExamDisplayItem>, mode: String): List<ExamDisplayItem> = when (mode) {
        "upcoming" -> items.filter { it.phase == ExamPhase.TODAY || it.phase == ExamPhase.UPCOMING || it.phase == ExamPhase.UNDATED }
        "past" -> items.filter { it.phase == ExamPhase.PAST }
        else -> items
    }
}

@Composable internal fun AcademicExamsPage(
    data: JSONObject,
    mobile: MobileAcademicState?,
    repo: MobileAcademicRepository?,
    campus: String,
    open: (String) -> Unit
) {
    val dark = LocalCampusDark.current
    val cardFill = CampusPalette.card(dark)
    val cardStroke = CampusPalette.cardBorder(dark)
    val divider = CampusPalette.divider(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val accent = CampusPalette.accent(dark)
    val onAccent = CampusPalette.onAccent(dark)
    val success = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)
    val warn = if (dark) Color(0xFFFFB347) else Color(0xFFC26A00)

    val online = mobile?.connected == true && repo != null
    val selectedTerm = mobile?.examTerm.orEmpty()
    val snapshot = if (online && selectedTerm.isNotBlank()) mobile?.examReports?.get(selectedTerm) else data.optJSONObject("examSnapshot")
    val rawRows = snapshot?.optJSONArray("items").objects()
    val todayDate = remember { LocalDate.now(ZoneId.of("Asia/Shanghai")) }
    val allItems = remember(rawRows, todayDate) { AcademicExamsLogic.buildItems(rawRows, todayDate) }
    var filterMode by rememberSaveable { mutableStateOf("all") }
    val visibleItems = remember(allItems, filterMode) { AcademicExamsLogic.filter(allItems, filterMode) }
    val upcomingCount = remember(allItems) { allItems.count { it.phase == ExamPhase.TODAY || it.phase == ExamPhase.UPCOMING } }
    val nearestUpcoming = remember(allItems) { allItems.firstOrNull { it.phase == ExamPhase.TODAY || it.phase == ExamPhase.UPCOMING } }
    val refreshing = mobile != null && MobileQuery.EXAMS in mobile.activeQueries

    Page {
        // Timetable-style top capsule toolbar
        item(key = "exam-toolbar") {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Segmented capsule filter matching Schedule's "周 / 日" capsule
                    Row(
                        Modifier.weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(CampusPalette.control(dark))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf("all" to "全部", "upcoming" to "待考", "past" to "已结束").forEach { (id, label) ->
                            val active = filterMode == id
                            Box(
                                Modifier.weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) cardFill else Color.Transparent)
                                    .campusClickable(role = Role.Tab) { filterMode = id },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (active) ink else muted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (online && mobile != null && repo != null) {
                        Box(
                            Modifier.size(44.dp)
                                .clip(CircleShape)
                                .background(cardFill)
                                .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, CircleShape) else Modifier)
                                .campusClickable(enabled = !mobile.busy, role = Role.Button) {
                                    repo.query(MobileQuery.EXAMS, selectedTerm, campus)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (refreshing) CircularProgressIndicator(Modifier.size(16.dp), color = ink, strokeWidth = 2.dp)
                            else Icon(Icons.Default.Refresh, "刷新考试安排", tint = ink, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (online && mobile != null && repo != null && mobile.terms.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        (listOf("") + mobile.terms.filter { it.isNotBlank() }.distinct()).forEach { term ->
                            CampusPillChip(
                                selected = selectedTerm == term,
                                label = term.ifBlank { "当前学期" },
                                enabled = !mobile.busy
                            ) { repo.query(MobileQuery.EXAMS, term, campus) }
                        }
                    }
                }
            }
        }

        // Compact overview card when exams exist
        if (allItems.isNotEmpty()) {
            item(key = "exam-summary") {
                val summaryShape = RoundedCornerShape(24.dp)
                Row(
                    Modifier.fillMaxWidth()
                        .clip(summaryShape)
                        .background(cardFill)
                        .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, summaryShape) else Modifier)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            if (upcomingCount > 0) "待考 $upcomingCount 场 · 共 ${allItems.size} 场" else "共 ${allItems.size} 场考试安排",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink
                        )
                        Text(
                            nearestUpcoming?.let { "下一场：${it.name}" } ?: "本学期已公布的考试均已结束或待定",
                            fontSize = 12.5.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    nearestUpcoming?.let { next ->
                        val urgent = next.phase == ExamPhase.TODAY || (next.daysDelta ?: 99L) <= 3L
                        val pillColor = if (urgent) warn else success
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(pillColor.copy(alpha = if (dark) .20f else .12f))
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(next.badgeLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pillColor)
                        }
                    }
                }
            }
        }

        // Main unified 24dp flagship card matching AcademicTimetable
        item(key = "exam-card") {
            val containerShape = RoundedCornerShape(24.dp)
            Column(
                Modifier.fillMaxWidth()
                    .clip(containerShape)
                    .background(cardFill)
                    .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, containerShape) else Modifier)
            ) {
                if (visibleItems.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            when {
                                snapshot == null -> "尚未获取考试安排"
                                allItems.isEmpty() -> "当前学期暂无考试安排"
                                else -> "当前筛选下暂无考试"
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ink
                        )
                        Text(
                            if (online) "点击右上角刷新按钮从学校移动教务重新同步" else "完成教务连接或导入备份后在此展示考试日程",
                            fontSize = 13.sp,
                            color = muted
                        )
                    }
                } else {
                    visibleItems.forEachIndexed { idx, exam ->
                        if (idx > 0) {
                            HorizontalDivider(
                                Modifier.padding(horizontal = 18.dp),
                                thickness = .5.dp,
                                color = divider
                            )
                        }
                        val stripeColor = courseColor(exam.name)
                        val badgeColor = when (exam.phase) {
                            ExamPhase.TODAY -> CampusDanger
                            ExamPhase.UPCOMING -> if ((exam.daysDelta ?: 99L) <= 3L) warn else success
                            ExamPhase.PAST, ExamPhase.UNDATED -> muted
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // 3dp vertical color accent stripe matching AcademicTimetable blocks
                            Box(
                                Modifier.padding(top = 2.dp)
                                    .width(3.dp)
                                    .height(if (exam.place.isNotBlank() || exam.teacher.isNotBlank()) 52.dp else 36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (exam.phase == ExamPhase.PAST) muted.copy(alpha = .45f) else stripeColor)
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        exam.name,
                                        Modifier.weight(1f),
                                        fontSize = 15.5.sp,
                                        lineHeight = 21.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (exam.phase == ExamPhase.PAST) muted else ink
                                    )
                                    Box(
                                        Modifier.clip(RoundedCornerShape(50))
                                            .background(badgeColor.copy(alpha = if (dark) .18f else .11f))
                                            .padding(horizontal = 9.dp, vertical = 3.dp)
                                    ) {
                                        Text(exam.badgeLabel, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = badgeColor)
                                    }
                                }
                                ExamMetaLine(SettingsGlyphs.clock, exam.time, muted)
                                if (exam.place.isNotBlank()) {
                                    ExamMetaLine(SettingsGlyphs.location, exam.place, muted)
                                }
                                if (exam.teacher.isNotBlank()) {
                                    ExamMetaLine(SettingsGlyphs.account, exam.teacher, muted)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact footer note matching Schedule (with outlined exclamation circle)
        item(key = "exam-footer") {
            val fetched = snapshot?.text("fetchedAt").orEmpty().ifBlank { "尚未同步" }
            val termTag = snapshot?.text("termId").orEmpty()
            val statusNote = when {
                mobile != null && MobileQuery.EXAMS in mobile.failedQueries -> "最近一次刷新失败 · "
                else -> ""
            }
            val meta = buildList {
                add(if (online) "学校移动教务" else "离线备份考试")
                if (termTag.isNotBlank()) add(termTag)
                add("获取时间：$fetched")
            }.joinToString(" · ")
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CampusHintNote(
                    text = "${statusNote}$meta\n考试时间与考场安排仅供参考，请以学校官方教务系统为准。",
                    color = muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Text(
                    "在浏览器打开学校教务系统 ↗",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = CampusPalette.glassNavigationAccent(dark),
                    modifier = Modifier.padding(start = 20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .campusClickable(role = Role.Button) { open("https://jwgl.bupt.edu.cn/") }
                        .padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable private fun ExamMetaLine(icon: ImageVector, text: String, muted: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = muted, modifier = Modifier.size(14.dp))
        Text(text, fontSize = 13.sp, lineHeight = 18.sp, color = muted)
    }
}
