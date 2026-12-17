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
import cn.campora.app.design.CampusHintNote
import cn.campora.app.design.CampusOverflowMenu
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.SettingsGlyphs
import cn.campora.app.design.campusClickable
import cn.campora.app.design.rememberCampusPressSource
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

    fun nearestPending(rows: List<JSONObject>): JSONObject? =
        rows.filter { AcademicLogic.assignmentMatches(it.text("status"), "pending") }
            .minByOrNull { it.text("due").ifBlank { "9999" } }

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
    onOpenAssignmentWeb: ((String) -> Unit)? = null
) {
    val dark = LocalCampusDark.current
    val cardFill = CampusPalette.card(dark)
    val cardStroke = CampusPalette.cardBorder(dark)
    val controlFill = CampusPalette.control(dark)
    val divider = CampusPalette.divider(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val success = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)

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
    val nearest = remember(allRows) { AcademicAssignmentsLogic.nearestPending(allRows) }
    val busy = ucloud?.busy == true

    Page {
        item(key = "assignments-toolbar") {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        Modifier.weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(controlFill)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf("all" to "全部", "pending" to "待完成", "done" to "已完成").forEach { (id, label) ->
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
                    if (ucloud != null) {
                        Box(
                            Modifier.size(44.dp)
                                .clip(CircleShape)
                                .background(cardFill)
                                .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, CircleShape) else Modifier)
                                .campusClickable(enabled = !busy, role = Role.Button, onClick = onSyncUcloud),
                            contentAlignment = Alignment.Center
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(16.dp), color = ink, strokeWidth = 2.dp)
                            else Icon(Icons.Default.Refresh, "同步教学云作业", tint = ink, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onOpenUcloudWeb != null) {
                        Box(
                            Modifier.height(44.dp)
                                .clip(RoundedCornerShape(50))
                                .background(cardFill)
                                .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, RoundedCornerShape(50)) else Modifier)
                                .campusClickable(role = Role.Button, onClick = onOpenUcloudWeb)
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("教学云 ↗", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = ink, maxLines = 1)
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
                            if (pendingCount > 0) "待完成 $pendingCount 项 · 共 ${allRows.size} 项作业"
                            else "共 ${allRows.size} 项作业记录",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink
                        )
                        Text(
                            nearest?.let { "最近截止：${it.text("course")} · ${it.text("title")}" }
                                ?: "当前没有待提交作业",
                            fontSize = 12.5.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val badgeInk = if (pendingCount > 0) CampusDanger else success
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(badgeInk.copy(alpha = if (dark) .20f else .12f))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            if (pendingCount > 0) "$pendingCount 项待交" else "已清零",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeInk
                        )
                    }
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
                                                            if (downloadUrl.isNotBlank()) Modifier.campusClickable(role = Role.Button) { open(downloadUrl) }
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
