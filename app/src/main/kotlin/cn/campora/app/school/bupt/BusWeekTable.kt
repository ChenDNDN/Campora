package cn.campora.app.school.bupt

import cn.campora.app.*

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.campora.app.design.*

@Composable internal fun BusWeekTable(
    trips: List<NoticeTrip>,
    today: Int?,
    nextTime: String? = null
) {
    if (trips.isEmpty()) {
        Text("暂无班次数据，请核对原通知", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val dark = LocalCampusDark.current
    val cardFill = CampusPalette.card(dark)
    val cardStroke = CampusPalette.cardBorder(dark)
    val divider = CampusPalette.divider(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val accent = CampusPalette.accent(dark)
    val onAccent = CampusPalette.onAccent(dark)
    val nextBg = if (dark) Color(0xFF22362B) else Color(0xFFE7F6EE)
    val nextInk = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)
    val shape = RoundedCornerShape(24.dp)
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, 24.dp, strength = .7f) else Modifier)
            .clip(shape)
            .background(cardFill)
            .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, shape) else Modifier)
    ) {
        val timeWidth = 58.dp * fontScale
        val dayWidth = maxOf((maxWidth - timeWidth - .5.dp) / 7, 36.dp * fontScale)
        val rowHeight = 40.dp * fontScale
        val labels = listOf("一", "二", "三", "四", "五", "六", "日")
        val totalHeight = rowHeight * (trips.size + 1)
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(timeWidth)) {
                BusCell(
                    label = "发车",
                    header = true,
                    active = false,
                    isNext = false,
                    topLine = false,
                    ink = ink,
                    muted = muted,
                    accent = accent,
                    onAccent = onAccent,
                    nextBg = nextBg,
                    nextInk = nextInk,
                    divider = divider,
                    modifier = Modifier.fillMaxWidth().height(rowHeight)
                )
                trips.forEach { row ->
                    val rowIsNext = nextTime != null && row.time == nextTime
                    BusCell(
                        label = row.time,
                        header = false,
                        active = rowIsNext,
                        isNext = false,
                        topLine = true,
                        ink = if (rowIsNext) nextInk else ink,
                        muted = muted,
                        accent = accent,
                        onAccent = onAccent,
                        nextBg = nextBg,
                        nextInk = nextInk,
                        divider = divider,
                        modifier = Modifier.fillMaxWidth().height(rowHeight)
                    )
                }
            }
            Box(Modifier.width(.5.dp).height(totalHeight).background(divider))
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                labels.forEachIndexed { index, label ->
                    val active = index + 1 == today
                    Column(
                        Modifier.width(dayWidth)
                            .background(if (active) accent.copy(alpha = if (dark) .055f else .035f) else Color.Transparent)
                    ) {
                        BusCell(
                            label = "周$label",
                            header = true,
                            active = active,
                            isNext = false,
                            topLine = false,
                            ink = ink,
                            muted = muted,
                            accent = accent,
                            onAccent = onAccent,
                            nextBg = nextBg,
                            nextInk = nextInk,
                            divider = divider,
                            modifier = Modifier.fillMaxWidth().height(rowHeight)
                        )
                        trips.forEach { row ->
                            val count = row.counts[index]
                            val cellIsNext = active && count > 0 && nextTime != null && row.time == nextTime
                            BusCell(
                                label = if (count == 0) "—" else "${count}辆",
                                header = false,
                                active = active,
                                isNext = cellIsNext,
                                topLine = true,
                                ink = ink,
                                muted = muted,
                                accent = accent,
                                onAccent = onAccent,
                                nextBg = nextBg,
                                nextInk = nextInk,
                                divider = divider,
                                modifier = Modifier.fillMaxWidth().height(rowHeight)
                            )
                        }
                    }
                }
            }
        }
    }
    CampusHintNote(
        "车型均为大巴，“—”表示该时段无班车",
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = muted,
        modifier = Modifier.padding(top = 10.dp, start = 4.dp)
    )
}

@Composable private fun BusCell(
    label: String,
    header: Boolean,
    active: Boolean,
    isNext: Boolean,
    topLine: Boolean,
    ink: Color,
    muted: Color,
    accent: Color,
    onAccent: Color,
    nextBg: Color,
    nextInk: Color,
    divider: Color,
    modifier: Modifier
) {
    Box(modifier) {
        if (topLine) {
            Box(
                Modifier.align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(.5.dp)
                    .background(divider.copy(alpha = divider.alpha * .75f))
            )
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                header && active -> {
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(accent)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.SemiBold, color = onAccent)
                    }
                }
                isNext -> {
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp))
                            .background(nextBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 12.sp,
                            maxLines = 1,
                            fontWeight = FontWeight.Bold,
                            color = nextInk,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }
                else -> {
                    Text(
                        label,
                        fontSize = 12.sp,
                        maxLines = 1,
                        fontWeight = if (header || active) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            label == "—" -> muted.copy(alpha = .4f)
                            header -> muted
                            else -> ink
                        },
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}
