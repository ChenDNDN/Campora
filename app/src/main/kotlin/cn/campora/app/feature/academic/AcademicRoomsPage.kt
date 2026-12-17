package cn.campora.app.feature.academic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import cn.campora.app.data.objects
import cn.campora.app.data.text
import cn.campora.app.design.CampusHintNote
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.campusClickable
import cn.campora.app.feature.account.CampusDanger
import cn.campora.app.feature.home.CampusPillChip
import cn.campora.app.feature.home.External
import cn.campora.app.feature.home.LocalSchoolProvider
import cn.campora.app.feature.home.Page
import cn.campora.app.feature.home.campusName
import cn.campora.app.motion.CampusAnimatedMorphIcon
import cn.campora.app.motion.CampusMorphPair
import cn.campora.app.school.bupt.MobileAcademicRepository
import cn.campora.app.school.bupt.MobileAcademicState
import cn.campora.app.school.bupt.MobileQuery

internal data class RoomTag(
    val label: String,
    val capacity: String = ""
)

internal data class RoomBuildingGroup(
    val building: String,
    val rooms: List<RoomTag>
)

internal data class RoomPeriodSection(
    val key: String,
    val name: String,
    val time: String,
    val periodNum: Int?,
    val groups: List<RoomBuildingGroup>,
    val totalRooms: Int
)

internal object AcademicRoomsLogic {
    private val roomCapRegex = Regex("^(.+?)\\s*[（(](\\d{1,4})[)）]$")
    private val timeRegex = Regex("(\\d{1,2}:\\d{2})")
    private val numberRegex = Regex("\\d+")

    fun occupiedSlotsToday(data: JSONObject, today: LocalDate): Set<Int> {
        val schedule = data.optJSONObject("academicSchedule") ?: return emptySet()
        val start = runCatching { LocalDate.parse(schedule.text("termStart")) }.getOrNull() ?: return emptySet()
        val total = schedule.optInt("weeks", 1).coerceIn(1, 32)
        val week = AcademicLogic.week(start, today, total) ?: return emptySet()
        val dow = today.dayOfWeek.value
        val (courses, _) = visibleCourses(data, week)
        val out = linkedSetOf<Int>()
        courses.forEach { course ->
            if (course.optInt("day") == dow) {
                val s = course.optInt("startSlot", 0)
                val e = course.optInt("endSlot", s)
                if (s in 1..14 && e in s..14) {
                    for (slot in s..e) out.add(slot)
                }
            }
        }
        return out
    }

    fun hasTodaySchedule(data: JSONObject, today: LocalDate): Boolean {
        val schedule = data.optJSONObject("academicSchedule") ?: return false
        val start = runCatching { LocalDate.parse(schedule.text("termStart")) }.getOrNull() ?: return false
        val total = schedule.optInt("weeks", 1).coerceIn(1, 32)
        return AcademicLogic.week(start, today, total) != null
    }

    fun parsePeriodNumber(name: String): Int? = numberRegex.find(name)?.value?.toIntOrNull()

    fun isPeriodUpcoming(timeRange: String, nowTime: LocalTime, isToday: Boolean): Boolean {
        if (!isToday) return true
        val matches = timeRegex.findAll(timeRange).mapNotNull {
            runCatching { LocalTime.parse(it.groupValues[1].padStart(5, '0')) }.getOrNull()
        }.toList()
        val end = matches.lastOrNull() ?: return true
        return !nowTime.isAfter(end)
    }

    fun parseRoomTag(raw: String): Pair<String, RoomTag> {
        val clean = raw.trim()
        val capMatch = roomCapRegex.matchEntire(clean)
        val base = (capMatch?.groupValues?.get(1) ?: clean).trim()
        val cap = capMatch?.groupValues?.get(2).orEmpty()
        val dashIdx = base.indexOf('-')
        if (dashIdx > 0 && dashIdx < base.lastIndex) {
            val prefix = base.substring(0, dashIdx).trim()
            val roomCode = base.substring(dashIdx + 1).trim()
            val hasDescriptiveBuilding = prefix.any { Character.isLetter(it.code) }
            if (hasDescriptiveBuilding && prefix.isNotBlank() && roomCode.isNotBlank()) {
                return prefix to RoomTag(label = roomCode, capacity = cap)
            }
        }
        return "教学楼教室" to RoomTag(label = base, capacity = cap)
    }

    fun groupRoomsByBuilding(rawRooms: List<String>, query: String): List<RoomBuildingGroup> {
        val needle = query.trim()
        val grouped = linkedMapOf<String, MutableList<RoomTag>>()
        rawRooms.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@forEach
            val (building, tag) = parseRoomTag(trimmed)
            val matched = needle.isEmpty() ||
                trimmed.contains(needle, ignoreCase = true) ||
                building.contains(needle, ignoreCase = true) ||
                tag.label.contains(needle, ignoreCase = true)
            if (matched) {
                grouped.getOrPut(building) { mutableListOf() }.add(tag)
            }
        }
        return grouped.entries.map { (building, tags) -> RoomBuildingGroup(building, tags) }
    }

    fun buildSections(
        snapshot: JSONObject?,
        query: String,
        avoidBusy: Boolean,
        occupiedSlots: Set<Int>,
        upcomingOnly: Boolean,
        today: LocalDate,
        nowTime: LocalTime
    ): List<RoomPeriodSection> {
        if (snapshot == null) return emptyList()
        val snapshotDate = runCatching { LocalDate.parse(snapshot.text("date")) }.getOrNull()
        val isToday = snapshotDate == today
        return snapshot.optJSONArray("periods").objects().mapIndexedNotNull { idx, period ->
            val name = period.text("name").ifBlank { "第 ${idx + 1} 节" }
            val time = period.text("time")
            val num = parsePeriodNumber(name)
            if (avoidBusy && num != null && num in occupiedSlots) return@mapIndexedNotNull null
            if (upcomingOnly && !isPeriodUpcoming(time, nowTime, isToday)) return@mapIndexedNotNull null
            val rawArr = period.optJSONArray("rooms") ?: return@mapIndexedNotNull null
            val rawList = (0 until rawArr.length()).map { rawArr.optString(it) }
            val groups = groupRoomsByBuilding(rawList, query)
            val count = groups.sumOf { it.rooms.size }
            if (count == 0) return@mapIndexedNotNull null
            RoomPeriodSection(
                key = "${name}|${time}|$idx",
                name = name,
                time = time,
                periodNum = num,
                groups = groups,
                totalRooms = count
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Rooms(
    data: JSONObject,
    campus: String,
    open: (String) -> Unit,
    mobile: MobileAcademicState? = null,
    repo: MobileAcademicRepository? = null
) {
    val dark = LocalCampusDark.current
    val cardFill = CampusPalette.card(dark)
    val cardStroke = CampusPalette.cardBorder(dark)
    val controlFill = CampusPalette.control(dark)
    val divider = CampusPalette.divider(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val success = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)

    val zone = ZoneId.of("Asia/Shanghai")
    val now by produceState(ZonedDateTime.now(zone)) {
        while (true) {
            value = ZonedDateTime.now(zone)
            delay(30_000L)
        }
    }
    val todayDate = now.toLocalDate()
    val nowTime = now.toLocalTime()

    val online = mobile != null && repo != null && mobile.connected && mobile.account != null
    var selectedCampus by rememberSaveable(campus) {
        mutableStateOf(if (campus in setOf("shahe", "xitucheng")) campus else "shahe")
    }
    val snapshot = if (online) {
        mobile.rooms[selectedCampus]
            ?: data.optJSONArray("classroomSnapshots").objects().find { it.text("campus") == selectedCampus }
    } else {
        data.optJSONArray("classroomSnapshots").objects().find { it.text("campus") == selectedCampus }
    }

    var autoQueriedCampuses by remember(mobile?.account, mobile?.connected) { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(selectedCampus, online, mobile?.busy) {
        if (online && mobile.rooms[selectedCampus] == null && !mobile.busy && selectedCampus !in autoQueriedCampuses) {
            autoQueriedCampuses = autoQueriedCampuses + selectedCampus
            repo.query(MobileQuery.ROOMS, "", selectedCampus)
        }
    }

    val occupiedSlots = remember(data, todayDate) { AcademicRoomsLogic.occupiedSlotsToday(data, todayDate) }
    val hasTodayCourseTable = remember(data, todayDate) { AcademicRoomsLogic.hasTodaySchedule(data, todayDate) }

    var query by rememberSaveable { mutableStateOf("") }
    var upcomingOnly by rememberSaveable { mutableStateOf(true) }
    var avoidBusy by rememberSaveable(hasTodayCourseTable) { mutableStateOf(hasTodayCourseTable) }

    val sections = remember(snapshot, query, avoidBusy, occupiedSlots, upcomingOnly, todayDate, nowTime) {
        AcademicRoomsLogic.buildSections(
            snapshot = snapshot,
            query = query,
            avoidBusy = avoidBusy && hasTodayCourseTable,
            occupiedSlots = occupiedSlots,
            upcomingOnly = upcomingOnly,
            today = todayDate,
            nowTime = nowTime
        )
    }
    val totalRooms = remember(sections) { sections.sumOf { it.totalRooms } }
    val refreshing = mobile != null && MobileQuery.ROOMS in mobile.activeQueries
    val focusManager = LocalFocusManager.current

    var expandedKeys by rememberSaveable(selectedCampus) { mutableStateOf<List<String>>(emptyList()) }
    var userCollapsedAll by rememberSaveable(selectedCampus) { mutableStateOf(false) }
    LaunchedEffect(sections, userCollapsedAll) {
        if (!userCollapsedAll && sections.isNotEmpty() && expandedKeys.none { k -> sections.any { it.key == k } }) {
            expandedKeys = listOf(sections.first().key)
        }
    }

    Page {
        item(key = "rooms-toolbar") {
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
                        listOf("shahe" to "沙河校区", "xitucheng" to "西土城路校区").forEach { (id, label) ->
                            val active = selectedCampus == id
                            Box(
                                Modifier.weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) cardFill else Color.Transparent)
                                    .campusClickable(role = Role.Tab) {
                                        selectedCampus = id
                                        userCollapsedAll = false
                                    },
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
                    if (online) {
                        Box(
                            Modifier.size(44.dp)
                                .clip(CircleShape)
                                .background(cardFill)
                                .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, CircleShape) else Modifier)
                                .campusClickable(enabled = !mobile.busy, role = Role.Button) {
                                    repo.query(MobileQuery.ROOMS, "", selectedCampus)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (refreshing) CircularProgressIndicator(Modifier.size(16.dp), color = ink, strokeWidth = 2.dp)
                            else Icon(Icons.Default.Refresh, "刷新空闲教室", tint = ink, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Capsule search bar matching Campora's search field aesthetics
                Row(
                    Modifier.fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(cardFill)
                        .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, RoundedCornerShape(50)) else Modifier)
                        .padding(horizontal = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Search, null, tint = muted, modifier = Modifier.size(19.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(color = ink, fontSize = 15.sp),
                        cursorBrush = SolidColor(ink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) Text("搜索教学楼或教室号", fontSize = 15.sp, color = muted)
                                inner()
                            }
                        }
                    )
                    if (query.isNotEmpty()) {
                        Box(
                            Modifier.size(24.dp)
                                .clip(CircleShape)
                                .background(controlFill)
                                .campusClickable(role = Role.Button) { query = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, "清空搜索", tint = muted, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CampusPillChip(
                        selected = upcomingOnly,
                        label = "仅看当前起"
                    ) {
                        upcomingOnly = !upcomingOnly
                        userCollapsedAll = false
                    }
                    CampusPillChip(
                        selected = avoidBusy && hasTodayCourseTable,
                        label = if (hasTodayCourseTable && occupiedSlots.isNotEmpty()) "避开我有课（${occupiedSlots.size}节）" else "避开我有课",
                        enabled = hasTodayCourseTable
                    ) {
                        avoidBusy = !avoidBusy
                        userCollapsedAll = false
                    }
                }
            }
        }

        if (online && MobileQuery.ROOMS in mobile.failedQueries && mobile.status.isNotBlank() && mobile.status != "刷新中") {
            item(key = "rooms-error") {
                val shape = RoundedCornerShape(18.dp)
                Box(
                    Modifier.fillMaxWidth()
                        .clip(shape)
                        .background(CampusDanger.copy(alpha = if (dark) .16f else .10f))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(mobile.status, fontSize = 13.sp, lineHeight = 18.sp, color = CampusDanger)
                }
            }
        }

        if (snapshot != null) {
            item(key = "rooms-summary") {
                val summaryShape = RoundedCornerShape(24.dp)
                val dateText = snapshot.text("date")
                val isToday = snapshot.optBoolean("mobileLive") && dateText == todayDate.toString()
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
                            if (sections.isNotEmpty()) "${sections.size} 个时段可用 · 空余 $totalRooms 间"
                            else "当前筛选下暂无空教室",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink
                        )
                        Text(
                            listOfNotNull(
                                campusName(selectedCampus),
                                dateText.takeIf { it.isNotBlank() },
                                if (avoidBusy && hasTodayCourseTable && occupiedSlots.isNotEmpty()) "已过滤有课时段" else null
                            ).joinToString(" · "),
                            fontSize = 12.5.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val badgeInk = if (isToday) success else muted
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(badgeInk.copy(alpha = if (dark) .20f else .12f))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            if (isToday) "今日" else "参考",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeInk
                        )
                    }
                }
            }
        }

        if (sections.isEmpty()) {
            item(key = "rooms-empty") {
                val containerShape = RoundedCornerShape(24.dp)
                Column(
                    Modifier.fillMaxWidth()
                        .clip(containerShape)
                        .background(cardFill)
                        .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, containerShape) else Modifier)
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val hasAnyPeriod = (snapshot?.optJSONArray("periods")?.length() ?: 0) > 0
                    Text(
                        when {
                            snapshot == null -> "尚未获取${campusName(selectedCampus)}空闲教室"
                            query.isNotBlank() -> "未找到匹配“$query”的教室"
                            hasAnyPeriod -> "当前时段筛选下暂无可用教室"
                            else -> "${campusName(selectedCampus)}今日暂无空闲教室"
                        },
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink
                    )
                    Text(
                        when {
                            snapshot == null && online -> "点击右上角刷新按钮从学校移动教务获取"
                            snapshot == null -> "连接移动教务或导入离线备份后在此查看"
                            hasAnyPeriod && (upcomingOnly || avoidBusy) -> "可关闭「仅看当前起」或「避开我有课」查看全天时段"
                            else -> "请以学校官方教务系统实时安排为准"
                        },
                        fontSize = 13.sp,
                        color = muted
                    )
                    if (snapshot == null && !online) {
                        LocalSchoolProvider.current.academicPortals["rooms"]?.let { url ->
                            Spacer(Modifier.height(4.dp))
                            External(url, open = open)
                        }
                    }
                }
            }
        } else {
            sections.forEach { section ->
                item(key = "rooms-period-${selectedCampus}-${section.key}") {
                    val expanded = query.isNotBlank() || section.key in expandedKeys
                    val containerShape = RoundedCornerShape(24.dp)
                    val accentBar = section.periodNum?.let { courseColor("period-$it") } ?: success
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(containerShape)
                            .background(cardFill)
                            .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, containerShape) else Modifier)
                    ) {
                        Row(
                            Modifier.fillMaxWidth()
                                .campusClickable(role = Role.Button) {
                                    if (query.isBlank()) {
                                        val next = if (section.key in expandedKeys) {
                                            expandedKeys - section.key
                                        } else {
                                            expandedKeys + section.key
                                        }
                                        expandedKeys = next
                                        userCollapsedAll = next.isEmpty()
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                Modifier.size(width = 3.dp, height = 30.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accentBar)
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    section.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ink
                                )
                                if (section.time.isNotBlank()) {
                                    Text(
                                        section.time,
                                        fontSize = 12.5.sp,
                                        color = muted
                                    )
                                }
                            }
                            Box(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(success.copy(alpha = if (dark) .18f else .11f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "空余 ${section.totalRooms} 间",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = success
                                )
                            }
                            if (query.isBlank()) {
                                CampusAnimatedMorphIcon(
                                    CampusMorphPair.ChevronFlip,
                                    expanded,
                                    muted,
                                    Modifier.size(18.dp),
                                    if (expanded) "收起" else "展开"
                                )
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
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(thickness = .5.dp, color = divider)
                                section.groups.forEach { group ->
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (section.groups.size > 1 || group.building != "教学楼教室") {
                                            Text(
                                                "${group.building} · ${group.rooms.size} 间",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = muted
                                            )
                                        }
                                        FlowRow(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            group.rooms.forEach { room ->
                                                Row(
                                                    Modifier.clip(RoundedCornerShape(12.dp))
                                                        .background(controlFill)
                                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        room.label,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = ink
                                                    )
                                                    if (room.capacity.isNotBlank()) {
                                                        Text(
                                                            room.capacity,
                                                            fontSize = 11.sp,
                                                            color = muted
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "rooms-footer") {
            val fetched = snapshot?.text("fetchedAt").orEmpty().ifBlank { "尚未同步" }
            val meta = listOf(
                if (online) "学校移动教务" else "离线参考数据",
                campusName(selectedCampus),
                "获取时间：$fetched"
            ).joinToString(" · ")
            CampusHintNote(
                text = "$meta\n空闲教室数据仅供参考，请以学校官方教务系统为准。",
                color = muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
