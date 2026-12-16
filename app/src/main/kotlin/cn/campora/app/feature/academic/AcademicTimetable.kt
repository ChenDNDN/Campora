package cn.campora.app.feature.academic

import cn.campora.app.school.bupt.MobileAcademicModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import cn.campora.app.data.*
import cn.campora.app.design.*

internal data class TimetableInterval(val id: String, val start: Int, val end: Int, val lane: Int, val lanes: Int)

internal object TimetableLayout {
    fun minute(text: String): Int? = runCatching { LocalTime.parse(text).let { it.hour * 60 + it.minute } }.getOrNull()

    /** Greedy lane assignment by connected overlap group. Adjacent classes do not overlap. */
    fun intervals(entries: List<Triple<String, Int, Int>>): List<TimetableInterval> {
        val sorted = entries.filter { it.second < it.third }.sortedWith(compareBy({ it.second }, { it.third }, { it.first }))
        val output = mutableListOf<TimetableInterval>()
        val group = mutableListOf<TimetableInterval>()
        val laneEnds = mutableListOf<Int>()
        var groupEnd = -1
        fun flush() {
            output.addAll(group.map { it.copy(lanes = laneEnds.size) })
            group.clear(); laneEnds.clear()
        }
        sorted.forEach { (id, start, end) ->
            if (start >= groupEnd) { flush(); groupEnd = -1 }
            var lane = laneEnds.indexOfFirst { it <= start }
            if (lane < 0) { lane = laneEnds.size; laneEnds.add(end) } else laneEnds[lane] = end
            group.add(TimetableInterval(id, start, end, lane, 1))
            groupEnd = maxOf(groupEnd, end)
        }
        flush()
        return output
    }

    private val periods = MobileAcademicModels.slots.map { (start, end) -> minute(start)!! to minute(end)!! }

    // Compress breaks to the boundary between adjacent equal-height lesson rows.
    fun pointerRow(minute: Int): Float? {
        if (minute !in periods.first().first..periods.last().second) return null
        periods.forEachIndexed { i, (start, end) ->
            if (minute <= end) return i + (minute - start).coerceAtLeast(0).toFloat() / (end - start)
        }
        return null
    }

    fun todayMinute(date: LocalDate?, now: ZonedDateTime, start: Int, end: Int): Int? {
        val minute = now.hour * 60 + now.minute
        return minute.takeIf { date == now.toLocalDate() && it in start..end }
    }
}

private val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
private val classColors = listOf(
    Color(0xFF4A86E8), Color(0xFF34A885), Color(0xFFD68938),
    Color(0xFF8E6CD8), Color(0xFFD65E82), Color(0xFF3B97AB)
)
private val pointerFormat = DateTimeFormatter.ofPattern("HH:mm")

internal fun courseColor(name: String) = classColors[(name.hashCode() and Int.MAX_VALUE) % classColors.size]

@Composable internal fun AcademicTimetable(
    courses: List<JSONObject>,
    termStart: LocalDate?,
    week: Int,
    daily: Boolean,
    day: Int,
    now: ZonedDateTime,
    onCourse: (String) -> Unit
) {
    val dark = LocalCampusDark.current
    val cardFill = CampusPalette.card(dark)
    val cardStroke = CampusPalette.cardBorder(dark)
    val divider = CampusPalette.divider(dark)
    val guideLine = divider.copy(alpha = divider.alpha * .75f)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val accent = CampusPalette.accent(dark)
    val onAccent = CampusPalette.onAccent(dark)
    val pointer = if (dark) Color(0xFFFF453A) else Color(0xFFFF3B30)
    val slots = MobileAcademicModels.slots
    val density = androidx.compose.ui.platform.LocalDensity.current
    val rowHeight = with(density) { maxOf(40.dp, 32.sp.toDp()).roundToPx().toDp() }
    val height = rowHeight * slots.size
    val headerHeight = 42.dp
    val rail = with(density) { maxOf(34.dp, 28.sp.toDp()) }
    val todayColumn = (1..7).firstOrNull { d -> termStart?.let { AcademicLogic.courseDate(it, week, d) } == now.toLocalDate() }
    val pointerRow = TimetableLayout.pointerRow(now.hour * 60 + now.minute)
    val scroll = key(week) { rememberScrollState(initial = if ((todayColumn ?: 0) > 5) Int.MAX_VALUE else 0) }
    val containerShape = RoundedCornerShape(24.dp)

    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .clip(containerShape)
                .background(cardFill)
                .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, containerShape) else Modifier)
        ) {
            val colWidth = if (daily) (maxWidth - rail - .5.dp).coerceAtLeast(70.dp) else ((maxWidth - rail - .5.dp) / 5).coerceAtLeast(50.dp)
            Row(Modifier.fillMaxWidth()) {
                // Left period rail (no heavy boxes, just crisp numbers + horizontal hairlines)
                Column(Modifier.width(rail)) {
                    Box(Modifier.fillMaxWidth().height(headerHeight), contentAlignment = Alignment.Center) {
                        Text("节", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = muted)
                    }
                    Box(Modifier.fillMaxWidth().height(.5.dp).background(divider))
                    slots.forEachIndexed { i, (begin, end) ->
                        Box(Modifier.fillMaxWidth().height(rowHeight)) {
                            if (i > 0) Box(Modifier.fillMaxWidth().height(.5.dp).background(guideLine))
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text((i + 1).toString(), fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold, color = ink)
                                Text(begin, fontSize = 7.5.sp, lineHeight = 9.sp, color = muted)
                                Text(end, fontSize = 7.5.sp, lineHeight = 9.sp, color = muted.copy(alpha = .75f))
                            }
                        }
                    }
                }
                // Subtle vertical rail separator
                Box(Modifier.width(.5.dp).height(headerHeight + .5.dp + height).background(divider))
                // Days area
                Row(if (daily) Modifier.weight(1f) else Modifier.weight(1f).horizontalScroll(scroll)) {
                    val days = if (daily) listOf(day.coerceIn(1, 7)) else (1..7).toList()
                    days.forEach { d ->
                        val date = termStart?.let { AcademicLogic.courseDate(it, week, d) }
                        val isToday = d == todayColumn
                        val dayCourses = courses.filter { it.optInt("day") == d }
                        val intervals = TimetableLayout.intervals(dayCourses.mapNotNull { c ->
                            val begin = c.optInt("startSlot") - 1
                            val end = c.optInt("endSlot")
                            if (begin !in slots.indices || end !in (begin + 1)..slots.size) return@mapNotNull null
                            Triple(c.text("id"), begin, end)
                        })
                        Column(Modifier.width(colWidth)) {
                            // Crisp Apple Calendar-style day header with pill badge for today
                            Column(
                                Modifier.fillMaxWidth().height(headerHeight),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    "周" + dayLabels[d - 1],
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isToday) ink else muted
                                )
                                date?.let {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        Modifier.clip(RoundedCornerShape(50))
                                            .background(if (isToday) accent else Color.Transparent)
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "${it.monthValue}/${it.dayOfMonth}",
                                            fontSize = 10.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isToday) onAccent else muted
                                        )
                                    }
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(.5.dp).background(divider))
                            // Day canvas: horizontal guide hairlines only, no heavy vertical boxes
                            Box(
                                Modifier.width(colWidth).height(height).clipToBounds()
                                    .background(if (isToday) accent.copy(alpha = if (dark) .04f else .025f) else Color.Transparent)
                            ) {
                                for (i in 1 until slots.size) {
                                    Box(Modifier.offset(y = rowHeight * i).fillMaxWidth().height(.5.dp).background(guideLine))
                                }
                                intervals.forEach { block ->
                                    val c = dayCourses.first { it.text("id") == block.id }
                                    val width = colWidth / block.lanes
                                    val color = courseColor(c.text("name"))
                                    val blockFill = color.copy(alpha = if (dark) .24f else .15f).compositeOver(cardFill)
                                    val blockShape = RoundedCornerShape(8.dp)
                                    val span = (block.end - block.start).coerceAtLeast(1)
                                    val compact = !daily && span == 1
                                    Box(
                                        Modifier.zIndex(1f)
                                            .offset(x = width * block.lane + 1.dp, y = rowHeight * block.start + 1.dp)
                                            .width((width - 2.dp).coerceAtLeast(1.dp))
                                            .height((rowHeight * span - 2.dp).coerceAtLeast(1.dp))
                                            .clip(blockShape)
                                            .background(blockFill)
                                            .campusClickable { onCourse(block.id) }
                                    ) {
                                        // 2.5dp left color accent stripe
                                        Box(
                                            Modifier.align(Alignment.CenterStart)
                                                .padding(vertical = 2.5.dp, horizontal = 2.dp)
                                                .width(2.5.dp).fillMaxHeight()
                                                .clip(RoundedCornerShape(50))
                                                .background(color)
                                        )
                                        Column(
                                            Modifier.fillMaxSize().padding(start = 6.5.dp, end = 2.5.dp, top = 2.dp, bottom = 2.dp),
                                            verticalArrangement = Arrangement.spacedBy(1.dp)
                                        ) {
                                            Text(
                                                c.text("name"),
                                                fontSize = if (daily) 14.sp else if (compact) 9.sp else 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ink,
                                                lineHeight = if (daily) 17.sp else if (compact) 10.sp else 11.5.sp
                                            )
                                            val room = c.text("room")
                                            if (room.isNotBlank()) {
                                                Text(
                                                    room,
                                                    fontSize = if (daily) 11.5.sp else if (compact) 8.sp else 8.5.sp,
                                                    color = muted,
                                                    lineHeight = if (daily) 14.sp else if (compact) 9.sp else 10.sp
                                                )
                                            }
                                            if (daily) {
                                                Text(
                                                    c.text("start") + " – " + c.text("end"),
                                                    fontSize = 10.5.sp,
                                                    color = muted,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                if (isToday && pointerRow != null) {
                                    val y = (rowHeight * pointerRow).coerceIn(0.dp, height - 1.5.dp)
                                    Box(Modifier.zIndex(2f).offset(y = y).fillMaxWidth().height(1.5.dp).background(pointer))
                                    Box(
                                        Modifier.zIndex(3f).offset(y = (y - 2.5.dp).coerceIn(0.dp, height - 6.dp))
                                            .size(6.dp).clip(CircleShape).background(pointer)
                                    )
                                    val labelY = if (y < 18.dp) y + 3.dp else y - 17.dp
                                    Text(
                                        now.toLocalTime().format(pointerFormat),
                                        Modifier.zIndex(4f).offset(x = 4.dp, y = labelY)
                                            .clip(RoundedCornerShape(50))
                                            .background(pointer)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 9.sp,
                                        lineHeight = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (courses.isEmpty()) {
            Text("该周没有课程记录", fontSize = 13.sp, color = muted, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
        }
    }
}
