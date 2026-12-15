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

@Composable internal fun BusWeekTable(trips: List<NoticeTrip>, today: Int?) {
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
    val shape = RoundedCornerShape(24.dp)
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(cardFill)
            .then(if (cardStroke.alpha > 0f) Modifier.border(.5.dp, cardStroke, shape) else Modifier)
    ) {
        val timeWidth = 56.dp * fontScale
        val dayWidth = maxOf((maxWidth - timeWidth - .5.dp) / 7, 36.dp * fontScale)
        val rowHeight = 38.dp * fontScale
        val labels = listOf("一", "二", "三", "四", "五", "六", "日")
        val totalHeight = rowHeight * (trips.size + 1)
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.width(timeWidth)) {
                BusCell("发车", true, false, false, ink, muted, accent, onAccent, divider, Modifier.fillMaxWidth().height(rowHeight))
                trips.forEach { row ->
                    BusCell(row.time, false, false, true, ink, muted, accent, onAccent, divider, Modifier.fillMaxWidth().height(rowHeight))
                }
            }
            Box(Modifier.width(.5.dp).height(totalHeight).background(divider))
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                labels.forEachIndexed { index, label ->
                    val active = index + 1 == today
                    Column(
                        Modifier.width(dayWidth)
                            .background(if (active) accent.copy(alpha = if (dark) .05f else .035f) else Color.Transparent)
                    ) {
                        BusCell("周$label", true, active, false, ink, muted, accent, onAccent, divider, Modifier.fillMaxWidth().height(rowHeight))
                        trips.forEach { row ->
                            val count = row.counts[index]
                            BusCell(
                                if (count == 0) "—" else "${count}辆",
                                false, active, true, ink, muted, accent, onAccent, divider,
                                Modifier.fillMaxWidth().height(rowHeight)
                            )
                        }
                    }
                }
            }
        }
    }
    Text(
        "车型为大巴，— 表示该时段无班车",
        fontSize = 12.sp,
        color = muted,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
    )
}

@Composable private fun BusCell(
    label: String,
    header: Boolean,
    active: Boolean,
    topLine: Boolean,
    ink: Color,
    muted: Color,
    accent: Color,
    onAccent: Color,
    divider: Color,
    modifier: Modifier
) {
    Box(modifier) {
        if (topLine) Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(.5.dp).background(divider.copy(alpha = divider.alpha * .75f)))
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (header && active) {
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(accent)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.SemiBold, color = onAccent)
                }
            } else {
                Text(
                    label,
                    fontSize = 12.sp,
                    maxLines = 1,
                    fontWeight = if (header || active) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        label == "—" -> muted.copy(alpha = .45f)
                        header -> muted
                        else -> ink
                    }
                )
            }
        }
    }
}
