package cn.campora.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import cn.campora.app.data.objects
import cn.campora.app.data.text
import cn.campora.app.design.*
import cn.campora.app.school.bupt.BusWeekTable
import cn.campora.app.school.bupt.busTrips
import cn.campora.app.school.bupt.formatBusCountdown
import cn.campora.app.school.bupt.nextBusTrip
import cn.campora.app.school.bupt.noticeRows
import cn.campora.app.school.bupt.parseBusMinutes

@Composable internal fun CampusMap(ref: JSONObject, campus: String) {
    var viewing by rememberSaveable(campus) { mutableStateOf(false) }
    val asset = if (campus == "xitucheng") "school/bupt/map_xitucheng.jpg" else "school/bupt/map_shahe.png"
    val title = campusName(campus) + "地图"
    Page {
        item { Heading("校园地图", campusName(campus) + " · 点击查看原图") }
        item {
            AsyncImage(
                model = "file:///android_asset/$asset",
                contentDescription = "放大查看$title",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(360.dp)
                    .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .campusClickable(role = Role.Button) { viewing = true }
            )
        }
        val places = ref.optJSONArray("places").objects().filter { it.text("campus") == campus }
        if (places.isNotEmpty()) item {
            Panel {
                places.forEachIndexed { idx, place ->
                    if (idx > 0) PanelDivider()
                    Line(place.text("name"), place.text("description"))
                }
            }
        }
    }
    if (viewing) MapLightbox(asset, title) { viewing = false }
}

@Composable internal fun Bus(ref: JSONObject, campus: String, open: (String) -> Unit) {
    var from by rememberSaveable(campus) { mutableStateOf(if (campus == "shahe") "shahe" else "xitucheng") }
    val appContext = LocalContext.current.applicationContext
    val fallbackSchedule by produceState<JSONObject?>(initialValue = null, ref) {
        if (ref.optJSONObject("busSchedule") == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.assets.open("school/bupt/campus_reference.json").bufferedReader().use {
                        JSONObject(it.readText()).optJSONObject("busSchedule")
                    }
                }.getOrNull()
            }
        }
    }
    val schedule = ref.optJSONObject("busSchedule") ?: fallbackSchedule
    val dark = LocalCampusDark.current
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val divider = CampusPalette.divider(dark)
    val nextInk = CampusPalette.success(dark)
    val nextBg = nextInk.copy(alpha = if (dark) 0.18f else 0.11f)

    val nowBeijing by rememberCampusMinuteClock()
    val todayDow = nowBeijing.dayOfWeek.value
    val nowMinutes = nowBeijing.hour * 60 + nowBeijing.minute
    val fromArray = schedule?.optJSONArray(from)
    val arrayLen = fromArray?.length() ?: -1
    val trips = remember(from, arrayLen, schedule != null) { noticeRows(fromArray) }
    val todayTrips = remember(from, arrayLen, todayDow, schedule != null) { busTrips(fromArray, todayDow) }
    val nextBus = remember(from, arrayLen, todayDow, nowMinutes, schedule != null) { nextBusTrip(fromArray, todayDow, nowMinutes) }
    val tomorrowDow = if (todayDow == 7) 1 else todayDow + 1
    val tomorrowFirst = remember(from, arrayLen, tomorrowDow, schedule != null) { busTrips(fromArray, tomorrowDow).firstOrNull() }
    val boardingPoint = if (from == "shahe") "学生活动中心南侧" else "教三楼西侧"

    Page {
        item(key = "bus-header") {
            CampusSegmentedControl(
                options = listOf("xitucheng" to "西土城 → 沙河", "shahe" to "沙河 → 西土城"),
                selectedOption = from,
                modifier = Modifier.fillMaxWidth(),
                onSelect = { from = it }
            )
        }
        item(key = "bus-next-overview") {
            Panel {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "发车点 · $boardingPoint",
                        style = CampusTypography.caption.copy(fontWeight = FontWeight.Medium),
                        color = muted
                    )
                    if (from == campus) {
                        CampusStatusBadge(text = "常用校区", tint = muted, containerColor = CampusPalette.control(dark))
                    }
                }
                HorizontalDivider(thickness = CampusSpacing.dividerThickness, color = divider)
                if (nextBus != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("下一班", style = CampusTypography.badge, color = muted)
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    nextBus.time,
                                    fontSize = 30.sp,
                                    lineHeight = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ink,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                )
                                Text(
                                    "大巴 ${nextBus.count} 辆",
                                    style = CampusTypography.caption,
                                    color = muted,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }
                        CampusStatusBadge(
                            text = formatBusCountdown(nextBus.minutesRemaining),
                            tint = nextInk,
                            containerColor = nextBg
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("今日班次已结束", style = CampusTypography.listTitleMedium.copy(fontWeight = FontWeight.SemiBold), color = ink)
                        tomorrowFirst?.let { (time, count) ->
                            Text(
                                "明日首班 $time · 大巴 $count 辆",
                                style = CampusTypography.caption.copy(fontFeatureSettings = "tnum"),
                                color = muted
                            )
                        }
                    }
                }
                if (todayTrips.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        todayTrips.forEach { (time, count) ->
                            val dep = parseBusMinutes(time) ?: 0
                            val isNext = nextBus?.time == time
                            val passed = dep < nowMinutes
                            Box(
                                Modifier.clip(CampusShapes.pill)
                                    .background(if (isNext) nextBg else CampusPalette.control(dark))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    if (count > 1) "$time×$count" else time,
                                    style = CampusTypography.badge.copy(
                                        fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = when {
                                        isNext -> nextInk
                                        passed -> muted.copy(alpha = .5f)
                                        else -> ink
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "bus-week-table-$from") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("一周时刻表", style = CampusTypography.listTitleMedium.copy(fontWeight = FontWeight.SemiBold), color = ink)
                Text("共 ${trips.size} 个时段", style = CampusTypography.badge, color = muted)
            }
            Spacer(Modifier.height(8.dp))
            BusWeekTable(trips, todayDow, nextBus?.time)
        }
        item(key = "bus-notice") {
            Panel {
                CampusHintNote(
                    "班车时刻表为离线参考数据，非实时车辆位置；节假日或临时调整请以学校通知为准，热线 62281234。",
                    color = muted
                )
                External("https://hq.bupt.edu.cn/info/1010/1541.htm", "查看后勤部原通知", open)
            }
        }
    }
}
