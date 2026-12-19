package cn.campora.app.feature.academic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import cn.campora.app.data.objects
import cn.campora.app.data.text
import cn.campora.app.design.CampusButton
import cn.campora.app.design.CampusButtonStyle
import cn.campora.app.design.CampusClock
import cn.campora.app.design.CampusHintNote
import cn.campora.app.design.CampusOverflowMenu
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.CampusRefreshButton
import cn.campora.app.design.CampusSegmentedControl
import cn.campora.app.design.CampusShapes
import cn.campora.app.design.CampusSpacing
import cn.campora.app.design.CampusTypography
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.SettingsGlyphs
import cn.campora.app.design.campusClickable
import cn.campora.app.design.rememberCampusMinuteClock
import cn.campora.app.design.rememberCampusPressSource
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import cn.campora.app.feature.account.CampusDanger
import cn.campora.app.feature.home.Page
import cn.campora.app.motion.CampusAnimatedMorphIcon
import cn.campora.app.motion.CampusMorphPair
import cn.campora.app.school.bupt.BuptUcloudClient
import cn.campora.app.school.bupt.BuptUcloudState
import cn.campora.app.school.bupt.UcloudAssignment
import cn.campora.app.school.bupt.UcloudCourse
import cn.campora.app.school.bupt.UcloudResource

internal object AcademicAssignmentsLogic {
    fun courseOptions(ucloudCourses: List<UcloudCourse>, rows: List<JSONObject>): List<String> {
        val fromUcloud = ucloudCourses.map { it.name.trim() }.filter { it.isNotBlank() }
        val fromItems = rows.map { it.text("course").trim() }.filter { it.isNotBlank() }
        return (fromUcloud + fromItems).distinct()
    }

    fun filterRows(rows: List<JSONObject>, statusFilter: String, selectedCourse: String): List<JSONObject> =
        rows.filter { row ->
            AcademicLogic.assignmentMatches(row.text("status"), statusFilter) &&
                (selectedCourse.isBlank() || row.text("course") == selectedCourse)
        }

    fun statusMeta(rawStatus: String): Pair<String, Boolean> = when (rawStatus.trim()) {
        "99", "" -> "未提交" to true
        "2" -> "已驳回" to true
        "0" -> "已提交" to false
        "1" -> "已批改" to false
        else -> "状态未提供" to false
    }

    private val dueDateRegex = Regex("(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})(?:[T\\s]+(\\d{1,2}):(\\d{2}))?")

    fun parseDueDateTime(raw: String): LocalDateTime? {
        val m = dueDateRegex.find(raw.trim()) ?: return null
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val d = m.groupValues[3].toIntOrNull() ?: return null
        val hh = m.groupValues[4].toIntOrNull() ?: 23
        val mm = m.groupValues[5].toIntOrNull() ?: 59
        return runCatching { LocalDateTime.of(LocalDate.of(y, mo, d), LocalTime.of(hh.coerceIn(0, 23), mm.coerceIn(0, 59))) }.getOrNull()
    }

    /** Picks the most actionable pending assignment: soonest upcoming, else latest overdue, else undated. */
    fun nearestPending(
        rows: List<JSONObject>,
        now: LocalDateTime = CampusClock.now().toLocalDateTime()
    ): Pair<JSONObject, Boolean>? {
        val pending = rows.filter { AcademicLogic.assignmentMatches(it.text("status"), "pending") }
        if (pending.isEmpty()) return null
        val dated = pending.mapNotNull { row -> parseDueDateTime(row.text("due"))?.let { row to it } }
        val upcoming = dated.filter { !it.second.isBefore(now) }.minByOrNull { it.second }
        if (upcoming != null) return upcoming.first to false
        val overdue = dated.filter { it.second.isBefore(now) }.maxByOrNull { it.second }
        if (overdue != null) return overdue.first to true
        return pending.first() to false
    }

    fun mergeResources(
        detailLinks: List<UcloudResource>,
        detailNames: List<String>,
        item: UcloudAssignment?
    ): List<UcloudResource> {
        if (detailLinks.isNotEmpty()) return detailLinks
        if (detailNames.isNotEmpty()) return detailNames.map { UcloudResource("", it) }
        if (item == null) return emptyList()
        if (item.resourceLinks.isNotEmpty()) return item.resourceLinks
        return item.resources.map { UcloudResource("", it) }
    }
}

@Composable private fun AssignmentMetaLine(icon: ImageVector, text: String, muted: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = muted, modifier = Modifier.size(14.dp))
        Text(
            text,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable private fun AssignmentCoursePicker(
    courses: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    if (courses.isEmpty()) return
    val dark = LocalCampusDark.current
    val fill = CampusPalette.card(dark)
    val stroke = CampusPalette.cardBorder(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val shade = (if (dark) Color.White else Color.Black).copy(alpha = .10f)
    val options = remember(courses) { listOf("") + courses }
    val menu = remember { MutableTransitionState(false) }
    val shape = RoundedCornerShape(50)

    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(fill)
                .then(if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, shape) else Modifier)
                .campusClickable(role = Role.Button) { menu.targetState = !menu.targetState }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("课程", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ink)
            Spacer(Modifier.width(12.dp))
            Text(
                selected.ifBlank { "全部课程" },
                Modifier.weight(1f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = muted,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(7.dp))
            CampusAnimatedMorphIcon(
                CampusMorphPair.ChevronFlip,
                menu.targetState,
                muted,
                Modifier.size(18.dp),
                if (menu.targetState) "收起课程列表" else "筛选课程"
            )
        }
        CampusOverflowMenu(menu, belowTrigger = true, menuWidth = 248.dp) {
            Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, name ->
                    val source = rememberCampusPressSource()
                    val pressed by source.collectIsPressedAsState()
                    val isSelected = selected == name
                    val top = if (index == 0) 6.dp else 0.dp
                    val bottom = if (index == options.lastIndex) 6.dp else 0.dp
                    val interactive = menu.targetState && menu.isIdle
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 46.dp + top + bottom)
                            .background(if (pressed && interactive) shade else Color.Transparent)
                            .clickable(enabled = interactive, role = Role.Button, interactionSource = source, indication = null) {
                                menu.targetState = false
                                if (name != selected) onSelect(name)
                            }
                            .padding(top = top, bottom = bottom)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            name.ifBlank { "全部课程" },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun AcademicAssignmentsPage(
    data: JSONObject,
    ucloud: BuptUcloudState?,
    open: (String) -> Unit,
    onSyncUcloud: () -> Unit = {},
    onLoadDetail: (String) -> Unit = {},
    onOpenUcloudWeb: (() -> Unit)? = null,
    onOpenAssignmentWeb: ((String) -> Unit)? = null,
    onDownloadAttachment: ((url: String, fileName: String) -> Unit)? = null
) {
    val dark = LocalCampusDark.current
    val cardFill = CampusPalette.card(dark)
    val cardStroke = CampusPalette.cardBorder(dark)
    val controlFill = CampusPalette.control(dark)
    val divider = CampusPalette.divider(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val success = CampusPalette.success(dark)
    val now by rememberCampusMinuteClock()
    val nowLocal = now.toLocalDateTime()

    val snapshot = data.optJSONObject("assignmentSnapshot")
    val allRows = snapshot?.optJSONArray("items").objects()
    var filterMode by rememberSaveable { mutableStateOf("all") }
    var selectedCourse by rememberSaveable { mutableStateOf("") }
    val courseOptions = remember(ucloud?.courses, allRows) {
        AcademicAssignmentsLogic.courseOptions(ucloud?.courses.orEmpty(), allRows)
    }
    LaunchedEffect(courseOptions) {
        if (selectedCourse.isNotBlank() && selectedCourse !in courseOptions) selectedCourse = ""
    }
    val visibleRows = remember(allRows, filterMode, selectedCourse) {
        AcademicAssignmentsLogic.filterRows(allRows, filterMode, selectedCourse)
    }
    val pendingCount = remember(allRows) {
        allRows.count { AcademicLogic.assignmentMatches(it.text("status"), "pending") }
    }
    val nearest = remember(allRows, nowLocal) { AcademicAssignmentsLogic.nearestPending(allRows, nowLocal) }
    val busy = ucloud?.busy == true

    Page {
        item(key = "assignments-toolbar") {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CampusSegmentedControl(
                        options = listOf("all" to "全部", "pending" to "待完成", "done" to "已完成"),
                        selectedOption = filterMode,
                        modifier = Modifier.weight(1f),
                        onSelect = { filterMode = it }
                    )
                    if (ucloud != null) {
                        CampusRefreshButton(
                            busy = busy,
                            contentDescription = "同步作业",
                            onClick = onSyncUcloud
                        )
                    }
                    if (onOpenUcloudWeb != null) {
                        Box(
                            Modifier.height(CampusSpacing.segmentedHeight)
                                .clip(CampusShapes.pill)
                                .background(cardFill)
                                .then(if (cardStroke.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, cardStroke, CampusShapes.pill) else Modifier)
                                .campusClickable(role = Role.Button, onClick = onOpenUcloudWeb)
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("教学云", style = CampusTypography.caption.copy(fontWeight = FontWeight.Medium), color = ink, maxLines = 1)
                        }
                    }
                }

                AssignmentCoursePicker(courseOptions, selectedCourse) { selectedCourse = it }
            }
        }

        val status = ucloud?.status.orEmpty()
        val showStatus = status.isNotBlank() && !busy && !status.startsWith("已同步") && !status.startsWith("已恢复缓存")
        if (showStatus) {
            item(key = "assignments-status") {
                val shape = RoundedCornerShape(18.dp)
                val isError = status.contains("失败") || status.contains("过期") || status.contains("不可用")
                val tint = if (isError) CampusDanger else muted
                Row(
                    Modifier.fillMaxWidth()
                        .clip(shape)
                        .background(tint.copy(alpha = if (dark) .16f else .10f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(status, Modifier.weight(1f), fontSize = 13.sp, lineHeight = 18.sp, color = tint)
                    if (isError && onOpenUcloudWeb != null) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(cardFill)
                                .campusClickable(role = Role.Button, onClick = onOpenUcloudWeb)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("打开网页", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ink)
                        }
                    }
                }
            }
        }

        if (allRows.isNotEmpty()) {
            item(key = "assignments-summary") {
                val summaryShape = CampusShapes.contentCard
                Column(
                    Modifier.fillMaxWidth()
                        .clip(summaryShape)
                        .background(cardFill)
                        .then(if (cardStroke.alpha > 0f) Modifier.border(CampusSpacing.dividerThickness, cardStroke, summaryShape) else Modifier)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        if (pendingCount > 0) "待交 $pendingCount 项" else "暂无待交作业",
                        style = CampusTypography.listTitleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ink
                    )
                    Text(
                        when {
                            nearest == null -> "共 ${allRows.size} 项作业记录"
                            nearest.second -> "已截止 · ${nearest.first.text("course")} ${nearest.first.text("title")}"
                            else -> "最近截止 · ${nearest.first.text("course")} ${nearest.first.text("title")}"
                        },
                        style = CampusTypography.caption,
                        color = if (nearest?.second == true) CampusPalette.danger(dark) else muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item(key = "assignments-card") {
            val containerShape = RoundedCornerShape(24.dp)
            Column(
                Modifier.fillMaxWidth()
                    .clip(containerShape)
                    .background(cardFill)
                    .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, containerShape) else Modifier)
            ) {
                if (visibleRows.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            when {
                                busy -> "正在同步教学云课程与作业…"
                                snapshot == null -> "尚未同步教学云作业"
                                allRows.isEmpty() -> "当前课程暂无作业"
                                else -> "当前筛选下暂无作业"
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = ink
                        )
                        Text(
                            when {
                                ucloud != null -> "点击右上角刷新按钮同步全部课程作业，或打开教学云网页"
                                else -> "完成学校认证或导入离线备份后在此查看作业"
                            },
                            fontSize = 13.sp,
                            color = muted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    visibleRows.forEachIndexed { idx, row ->
                        if (idx > 0) {
                            HorizontalDivider(
                                Modifier.padding(horizontal = 18.dp),
                                thickness = .5.dp,
                                color = divider
                            )
                        }
                        val itemId = row.text("id")
                        val courseName = row.text("course")
                        val chapter = row.text("chapter")
                        val dueText = row.text("due").ifBlank { "未公布" }
                        val rawStatus = row.text("status")
                        val (statusLabel, isPending) = AcademicAssignmentsLogic.statusMeta(rawStatus)
                        val badgeColor = when (rawStatus.trim()) {
                            "99", "", "2" -> CampusDanger
                            "0", "1" -> success
                            else -> muted
                        }
                        val stripeColor = if (isPending) courseColor(courseName) else muted.copy(alpha = .45f)
                        var expanded by rememberSaveable(itemId.ifBlank { "$idx-$courseName" }) { mutableStateOf(false) }
                        val liveDetail = if (itemId.isNotBlank()) ucloud?.details?.get(itemId) else null
                        val loadingDetail = itemId.isNotBlank() && ucloud?.loadingDetailIds?.contains(itemId) == true
                        val parsedItem = remember(row) { UcloudAssignment.fromSnapshotItem(row) }
                        val resourceList = AcademicAssignmentsLogic.mergeResources(
                            liveDetail?.resourceLinks.orEmpty(),
                            liveDetail?.resources.orEmpty(),
                            parsedItem
                        )

                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .campusClickable(role = Role.Button) {
                                        expanded = !expanded
                                        if (expanded && itemId.isNotBlank() && ucloud != null) {
                                            onLoadDetail(itemId)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    Modifier.padding(top = 2.dp)
                                        .width(3.dp)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(stripeColor)
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            row.text("title"),
                                            Modifier.weight(1f),
                                            fontSize = 15.5.sp,
                                            lineHeight = 21.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ink
                                        )
                                        Box(
                                            Modifier.clip(RoundedCornerShape(50))
                                                .background(badgeColor.copy(alpha = if (dark) .18f else .11f))
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Text(statusLabel, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = badgeColor)
                                        }
                                    }
                                    val courseMeta = if (chapter.isNotBlank()) "$courseName · $chapter" else courseName
                                    if (courseMeta.isNotBlank()) {
                                        AssignmentMetaLine(SettingsGlyphs.academic, courseMeta, muted)
                                    }
                                    AssignmentMetaLine(SettingsGlyphs.clock, "截止：$dueText", muted)

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            if (expanded) "收起详情" else "查看详情",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isPending) ink else muted
                                        )
                                        if (loadingDetail) {
                                            CircularProgressIndicator(Modifier.size(12.dp), color = ink, strokeWidth = 1.6.dp)
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = expanded,
                                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) + expandVertically(
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                ),
                                exit = fadeOut(tween(130, easing = FastOutSlowInEasing)) + shrinkVertically(
                                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                                )
                            ) {
                                Column(
                                    Modifier.fillMaxWidth()
                                        .padding(start = 31.dp, end = 16.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val bodyText = liveDetail?.content?.takeIf { it.isNotBlank() }
                                        ?: row.text("content").ifBlank {
                                            if (ucloud != null) "暂无文字要求，可点击下方直达教学云原页"
                                            else "离线备份中未提供文字详情"
                                        }
                                    SelectionContainer {
                                        Text(bodyText, fontSize = 13.5.sp, lineHeight = 20.sp, color = muted)
                                    }
                                    if (!liveDetail?.score.isNullOrBlank()) {
                                        Text(
                                            "得分：${liveDetail.score}",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = success
                                        )
                                    }
                                    if (!liveDetail?.comment.isNullOrBlank()) {
                                        Text(
                                            "评语：${liveDetail.comment}",
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp,
                                            color = muted
                                        )
                                    }
                                    if (resourceList.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            resourceList.forEach { res ->
                                                val downloadUrl = remember(res.id) {
                                                    if (res.id.isNotBlank()) BuptUcloudClient.resourceDownloadUrl(res.id) else ""
                                                }
                                                Row(
                                                    Modifier.clip(RoundedCornerShape(12.dp))
                                                        .background(controlFill)
                                                        .then(
                                                            if (downloadUrl.isNotBlank()) Modifier.campusClickable(role = Role.Button) {
                                                                if (onDownloadAttachment != null) onDownloadAttachment(downloadUrl, res.name)
                                                                else open(downloadUrl)
                                                            }
                                                            else Modifier
                                                        )
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(SettingsGlyphs.download, null, tint = muted, modifier = Modifier.size(13.dp))
                                                    Text(
                                                        if (downloadUrl.isNotBlank()) "${res.name} ↓" else res.name,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = ink,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (onOpenAssignmentWeb != null && itemId.isNotBlank()) {
                                        Row(
                                            Modifier.clip(RoundedCornerShape(50))
                                                .background(controlFill)
                                                .campusClickable(role = Role.Button) { onOpenAssignmentWeb(itemId) }
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("在教学云查看 / 提交 ↗", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ink)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "assignments-footer") {
            val fetched = snapshot?.text("fetchedAt").orEmpty().ifBlank { "尚未同步" }
            val meta = listOfNotNull(
                if (ucloud != null) "北邮教学云" else "离线备份作业",
                if (ucloud != null && ucloud.courses.isNotEmpty()) "${ucloud.courses.size} 门课程" else null,
                "获取时间：$fetched"
            ).joinToString(" · ")
            CampusHintNote(
                text = "$meta\n作业状态与截止时间仅供参考，请以学校官方教学云为准。",
                color = muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
