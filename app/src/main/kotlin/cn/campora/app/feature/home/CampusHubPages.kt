package cn.campora.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId
import java.time.ZonedDateTime
import cn.campora.app.data.QqProfile
import cn.campora.app.data.objects
import cn.campora.app.data.text
import cn.campora.app.design.CampusHintNote
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.SettingsCapsule
import cn.campora.app.design.SettingsGlyphs
import cn.campora.app.design.campusClickable
import cn.campora.app.design.campusProfileClickable
import cn.campora.app.design.rememberCampusPressSource
import cn.campora.app.navigation.BusinessGroup
import cn.campora.app.navigation.BusinessNavigation
import cn.campora.app.school.CampusSchools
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
    val nextBg = if (dark) Color(0xFF22362B) else Color(0xFFE7F6EE)
    val nextInk = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)

    var nowBeijing by remember { mutableStateOf(ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowBeijing = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"))
        }
    }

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
            Row(
                Modifier.fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CampusPalette.control(dark))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf("xitucheng" to "西土城 → 沙河", "shahe" to "沙河 → 西土城").forEach { (key, label) ->
                    val selected = from == key
                    Box(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) CampusPalette.card(dark) else Color.Transparent)
                            .campusClickable(role = Role.Tab) { from = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 13.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) ink else muted
                        )
                    }
                }
            }
        }
        item(key = "bus-next-overview") {
            Panel {
                Row(
                    Modifier.fillMaxWidth().height(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "发车地点 · $boardingPoint",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = muted
                    )
                    if (from == campus) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(CampusPalette.control(dark))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("常用校区", fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, color = muted)
                        }
                    }
                }
                HorizontalDivider(thickness = .5.dp, color = divider)
                if (nextBus != null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("今日下一班", fontSize = 12.5.sp, color = muted)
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
                                    fontSize = 13.sp,
                                    color = muted,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(nextBg)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                formatBusCountdown(nextBus.minutesRemaining),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = nextInk
                            )
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("今日班次已结束", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ink)
                            tomorrowFirst?.let { (time, count) ->
                                Text(
                                    "明日首班 $time · 大巴 $count 辆",
                                    fontSize = 13.sp,
                                    color = muted,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                )
                            }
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
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(if (isNext) nextBg else CampusPalette.control(dark))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    if (count > 1) "$time×$count" else time,
                                    fontSize = 12.sp,
                                    fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
                                    color = when {
                                        isNext -> nextInk
                                        passed -> muted.copy(alpha = .5f)
                                        else -> ink
                                    },
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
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
                Text("一周时刻表", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = ink)
                Text("共 ${trips.size} 个发车时段", fontSize = 12.5.sp, color = muted)
            }
            Spacer(Modifier.height(8.dp))
            BusWeekTable(trips, todayDow, nextBus?.time)
        }
        item(key = "bus-notice") {
            Panel {
                Text("乘车提醒", fontWeight = FontWeight.SemiBold, color = ink)
                CampusHintNote(
                    "教学用车优先，建议提前 5 分钟候车。寒暑假及法定节假日安排请以学校通知为准。",
                    color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, lineHeight = 20.sp
                )
                CampusHintNote(
                    "班车时刻仅供参考，临时调整请留意学校通知；校园服务热线 62281234。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp
                )
                External("https://hq.bupt.edu.cn/info/1010/1541.htm", "查看后勤部原通知", open)
            }
        }
    }
}

/** Personal center: one unframed identity header, aligned grouped rows, no decorative badges. */
@Composable internal fun MyPage(profile: QqProfile?, business: CampusBusinessContext, archive: Boolean, go: (String) -> Unit) {
    val school = business.school
    val identity = business.identity
    val campus = business.campus
    val academicConnected = business.mobile.connected
    val scheme = MaterialTheme.colorScheme
    val dark = LocalCampusDark.current
    val context = LocalContext.current
    val selected = CampusSchools.isSelected(school.id)
    val verified = selected && identity?.schoolId == school.id
    val campusNameLabel = school.campuses.firstOrNull { it.first == campus }?.second.orEmpty()
    val success = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)
    val muted = scheme.onSurfaceVariant
    val avatarModel = remember(context, profile?.avatar) {
        profile?.avatar?.let { url ->
            ImageRequest.Builder(context).data(url).size(Size.ORIGINAL)
                .diskCachePolicy(CachePolicy.DISABLED).memoryCachePolicy(CachePolicy.DISABLED).build()
        }
    }
    Page {
        item(key = "my-account-header") {
            Row(
                Modifier.fillMaxWidth().campusProfileClickable { go(if (profile != null) "my/profile" else "settings/account") }
                    .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(SettingsGlyphs.account, null, Modifier.size(32.dp), tint = muted)
                    if (avatarModel != null) AsyncImage(
                        model = avatarModel,
                        contentDescription = "账户头像",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        profile?.nickname?.ifBlank { "Campora 用户" } ?: "登录 / 注册账户",
                        fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        when {
                            profile == null -> "使用邮箱或 QQ 生成 Campora ID"
                            profile.accountUid.isNotBlank() -> "Campora ID · ${profile.accountUid}"
                            profile.email.isNotBlank() -> profile.email
                            else -> "QQ 账户"
                        },
                        fontSize = 14.sp, lineHeight = 19.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item(key = "my-school-group") {
            MyGroup {
                MyRow(
                    SettingsGlyphs.campus,
                    if (!business.ready) "正在恢复学校信息" else if (selected) school.name else "选择学校",
                    subtitle = if (selected) campusNameLabel.ifBlank { "未选择常用校区" } else "管理校园身份与教务服务",
                    large = true,
                    onClick = { go("my/school") }
                )
                if (business.ready && selected) {
                    MyRowDivider()
                    MyRow(
                        SettingsGlyphs.shield,
                        "统一身份认证",
                        status = when {
                            !verified -> "未认证"
                            business.schoolSessionLabel == "会话已过期" -> "会话已过期"
                            business.schoolSessionLabel == "在线状态待确认" -> "状态待确认"
                            business.schoolSessionLabel == "身份已记录" -> "身份已记录"
                            else -> "已认证"
                        },
                        statusColor = if (verified && business.schoolSessionLabel !in setOf("会话已过期", "在线状态待确认", "身份已记录")) success else muted,
                        chevron = false,
                        onClick = { go("my/auth") }
                    )
                    if (business.provider.supportsMobileAcademic) {
                        MyRowDivider()
                        MyRow(
                            SettingsGlyphs.academic,
                            "教务查询",
                            status = if (academicConnected) "已连接" else "未连接",
                            statusColor = if (academicConnected) success else muted,
                            chevron = false,
                            onClick = { go("my/academic") }
                        )
                    }
                }
            }
        }
        if (archive) item(key = "my-tools-group") {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    "个人功能",
                    Modifier.padding(start = 16.dp, top = 10.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = muted
                )
                MyGroup {
                    MyRow(SettingsGlyphs.exchange, "失物招领与二手旧记录", onClick = { go("posts") })
                }
            }
        }
        item(key = "my-settings") {
            Box(Modifier.padding(top = 8.dp, bottom = 6.dp)) {
                MyGroup { MyRow(Icons.Outlined.Settings, "设置", onClick = { go("settings") }) }
            }
        }
    }
}

/** A common shape and shared icon/text guides for every group; no inset press dead zones. */
@Composable private fun MyGroup(content: @Composable ColumnScope.() -> Unit) {
    val dark = LocalCampusDark.current
    val shape = RoundedCornerShape(SettingsCapsule.corner)
    val fill = CampusPalette.card(dark)
    val stroke = CampusPalette.cardBorder(dark)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(fill)
            .then(if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, shape) else Modifier),
        content = content
    )
}

@Composable private fun MyRowDivider() {
    val dark = LocalCampusDark.current
    HorizontalDivider(
        Modifier.padding(start = 54.dp, end = 16.dp),
        thickness = .5.dp,
        color = CampusPalette.divider(dark)
    )
}

@Composable private fun MyRow(
    icon: ImageVector,
    label: String,
    subtitle: String = "",
    status: String = "",
    statusColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    large: Boolean = false,
    chevron: Boolean = true,
    onClick: () -> Unit
) {
    val dark = LocalCampusDark.current
    val scheme = MaterialTheme.colorScheme
    val source = rememberCampusPressSource()
    val pressed by source.collectIsPressedAsState()
    val shade = if (dark) Color.White.copy(alpha = .09f) else Color.Black.copy(alpha = .065f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (large) 74.dp else 56.dp)
            .background(if (pressed) shade else Color.Transparent)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (large) 14.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = scheme.onSurface, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                label,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = if (large) FontWeight.SemiBold else FontWeight.Normal,
                color = scheme.onSurface
            )
            if (subtitle.isNotBlank()) Text(subtitle, fontSize = 13.sp, lineHeight = 17.sp, color = scheme.onSurfaceVariant)
        }
        if (status.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(status, fontSize = 13.sp, color = statusColor)
        }
        if (chevron) {
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = scheme.onSurfaceVariant.copy(alpha = .65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable internal fun MorePage(context: CampusBusinessContext, archive: Boolean, hasArchive: Boolean, go: (String) -> Unit) = Page {
    item { Heading("功能", if (context.stage == CampusStage.NO_SCHOOL) "选择学校后查看可用服务" else context.school.name) }
    val groups = CampusBusinessPolicy.visibleGroups(context, archive)
    if (!context.ready) item { Panel { Text("正在恢复学校状态") } }
    else if (context.stage == CampusStage.NO_SCHOOL) item { Panel { Line("选择学校", "根据学校显示可用功能", { go("my/school") }) } }
    else if (groups.isEmpty()) item {
        Panel {
            Text("本校校园服务尚未接入")
            Line("学校统一身份认证", action = { go("my/auth") })
        }
    }
    if (archive) item { Panel { Line("正在查看离线备份", "与在线数据独立", { go("archive/exit") }) } }
    items(groups, key = { it.route }) { group ->
        Panel {
            Text(group.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            group.entries.forEachIndexed { index, entry ->
                if (index > 0) PanelDivider()
                Line(
                    entry.title,
                    when {
                        entry.url != null -> "学校官方网页"
                        context.provider.capabilities[entry.route] == ServiceKind.OFFLINE_BACKUP -> "离线备份记录"
                        else -> ""
                    },
                    { go(entry.route) }
                )
            }
        }
    }
    if (context.ready && context.provider.supportsMobileAcademic && !archive) item {
        Panel { Line(if (hasArchive) "查看离线备份" else "导入离线备份", "不与在线教务混合", { go("archive") }) }
    }
}

@Composable internal fun GatedBusiness(
    context: CampusBusinessContext,
    route: String,
    archive: Boolean,
    go: (String) -> Unit,
    content: @Composable () -> Unit
) {
    val gate = CampusBusinessPolicy.gate(context, route, archive)
    if (gate == AccessGate.OPEN) {
        CompositionLocalProvider(
            LocalSchoolProvider provides context.provider,
            LocalArchiveViewing provides archive,
            LocalArchiveExit provides { go("archive/exit") }
        ) { content() }
    } else Page {
        item { Heading(if (route == "schedule") "课程表" else BusinessNavigation.titles[route] ?: "校园服务") }
        item {
            Panel {
                val label = when (gate) {
                    AccessGate.LOADING -> "正在恢复学校状态"
                    AccessGate.SELECT_SCHOOL -> "请先选择学校"
                    AccessGate.VERIFY_IDENTITY -> "请先完成学校统一身份认证"
                    AccessGate.CONNECT_ACADEMIC -> "请连接学校教务"
                    AccessGate.SELECT_CAMPUS -> "请先选择常用校区"
                    AccessGate.OFFLINE_BACKUP_ONLY -> "该功能目前仅支持离线备份"
                    else -> "当前学校尚未接入此服务"
                }
                Text(label, fontWeight = FontWeight.SemiBold)
                CampusBusinessPolicy.recoveryRoute(gate)?.let { target ->
                    Line(
                        when (gate) {
                            AccessGate.SELECT_SCHOOL -> "选择学校"
                            AccessGate.VERIFY_IDENTITY -> "统一身份认证"
                            AccessGate.CONNECT_ACADEMIC -> "教务查询"
                            AccessGate.SELECT_CAMPUS -> "选择常用校区"
                            else -> "查看或导入离线备份"
                        },
                        action = { go(target) }
                    )
                }
                if (gate == AccessGate.OFFLINE_BACKUP_ONLY && route == "assignments")
                    Line("前往官方教学云", action = { go("official_cloud") })
            }
        }
    }
}

@Composable internal fun BusinessCategory(group: BusinessGroup, go: (String) -> Unit) = Page {
    item { Heading(group.title, "功能 / ${group.title}") }
    item {
        Panel {
            group.entries.forEachIndexed { i, d ->
                if (i > 0) PanelDivider()
                Line(d.title, if (d.url != null) "官方网页 · 浏览器打开" else "", { go(d.route) })
            }
        }
    }
}

@Composable internal fun Notices(ref: JSONObject, open: (String) -> Unit, go: (String) -> Unit = {}, buptAuthenticated: Boolean = false) = Page {
    item {
        Heading("校园通知", "内置参考通知，不是实时通知列表")
        Spacer(Modifier.height(10.dp))
        if (buptAuthenticated) {
            val dark = LocalCampusDark.current
            Box(
                Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(50))
                    .background(CampusPalette.accent(dark))
                    .campusClickable(role = Role.Button) { go("bupt_web/notices") }
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("免密查看北邮官方通知", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
            }
            Spacer(Modifier.height(8.dp))
        }
        External("https://my.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154", "浏览器打开官方通知", open)
    }
    val notices = ref.optJSONArray("notices").objects()
    if (notices.isEmpty()) item { Text("没有内置参考通知", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    else item {
        Panel {
            notices.forEachIndexed { idx, n ->
                if (idx > 0) PanelDivider()
                Line(n.text("title"), n.text("department") + " · " + n.text("date"), action = { open(n.text("url")) })
            }
        }
    }
}

@Composable internal fun Weather(data: JSONObject, campus: String) {
    val s = data.optJSONArray("weatherSnapshots").objects().find { it.text("campus") == campus }
    Page {
        item {
            Heading("天气缓存", campusName(campus))
            Panel {
                if (s == null) Text("备份未提供天气记录")
                else {
                    Text("${s.text("temperature")} ℃", fontSize = 32.sp)
                    Text("湿度 ${s.text("humidity")}% · ${s.text("windText")}")
                    Text("观测时间：${s.text("observedAt")}")
                }
                Text("仅展示历史备份，不提供实时天气。")
            }
        }
    }
}

@Composable internal fun PersonalRecords(data: JSONObject, record: String) = Page {
    item { Heading(BusinessNavigation.titles.getValue(record), "个人中心 · 离线记录，仅可阅读和备份") }
    val rows = data.optJSONArray(record).objects()
    if (rows.isEmpty()) item { Text("暂无记录", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    items(rows) { r ->
        Panel {
            Text(r.text("title").ifBlank { "未命名记录" }, fontWeight = FontWeight.Medium)
            listOf("course", "due", "date", "place", "description", "note", "url").forEach { k ->
                r.text(k).takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 13.sp) }
            }
        }
    }
}
