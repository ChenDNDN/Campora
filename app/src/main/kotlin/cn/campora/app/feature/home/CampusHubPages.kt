package cn.campora.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import cn.campora.app.data.objects
import cn.campora.app.data.text
import cn.campora.app.design.*
import cn.campora.app.navigation.BusinessGroup
import cn.campora.app.navigation.BusinessNavigation

@Composable private fun destinationGlyph(route: String): ImageVector = when (route) {
    "schedule" -> SettingsGlyphs.clock
    "grades" -> SettingsGlyphs.identity
    "exams" -> SettingsGlyphs.academic
    "assignments" -> SettingsGlyphs.homework
    "rooms" -> SettingsGlyphs.classroom
    "official_academic" -> SettingsGlyphs.academic
    "official_cloud" -> SettingsGlyphs.database
    "map" -> SettingsGlyphs.map
    "bus" -> SettingsGlyphs.bus
    "library" -> SettingsGlyphs.terms
    "dining" -> SettingsGlyphs.location
    "weather" -> SettingsGlyphs.clock
    "notices" -> SettingsGlyphs.info
    "posts" -> SettingsGlyphs.exchange
    else -> SettingsGlyphs.info
}

/** Rebuilt More page using unified 27dp grouped list capsules, monochrome glyphs, and accurate internal/external arrows. */
@Composable internal fun MorePage(
    context: CampusBusinessContext,
    archive: Boolean,
    hasArchive: Boolean,
    go: (String) -> Unit
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val groups = CampusBusinessPolicy.visibleGroups(context, archive)
    Page {

    if (!context.ready) {
        item(key = "more-loading") {
            CampusListGroup {
                CampusListRow(title = "正在恢复学校状态", trailing = CampusRowTrailing.NONE)
            }
        }
    } else if (context.stage == CampusStage.NO_SCHOOL) {
        item(key = "more-select-school") {
            CampusListGroup {
                CampusListRow(
                    icon = SettingsGlyphs.campus,
                    title = "选择学校",
                    subtitle = "根据学校展示可用功能",
                    large = true,
                    onClick = { go("my/school") }
                )
            }
        }
    } else if (groups.isEmpty()) {
        item(key = "more-empty") {
            CampusListGroup {
                CampusListRow(
                    icon = SettingsGlyphs.shield,
                    title = "统一身份认证",
                    subtitle = "本校校园服务尚未接入",
                    large = true,
                    onClick = { go("my/auth") }
                )
            }
        }
    }

    if (archive) {
        item(key = "more-archive-banner") {
            CampusListGroup {
                CampusListRow(
                    icon = SettingsGlyphs.database,
                    title = "退出离线备份浏览",
                    subtitle = "当前与在线数据相互独立",
                    large = true,
                    onClick = { go("archive/exit") }
                )
            }
        }
    }

    items(groups, key = { it.route }) { group ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                group.title,
                Modifier.padding(start = 16.dp, top = 4.dp),
                style = CampusTypography.caption.copy(fontWeight = FontWeight.Medium),
                color = muted
            )
            CampusListGroup {
                group.entries.forEachIndexed { index, entry ->
                    if (index > 0) CampusDivider()
                    CampusListRow(
                        icon = destinationGlyph(entry.route),
                        title = entry.title,
                        trailing = if (entry.url != null) CampusRowTrailing.EXTERNAL else CampusRowTrailing.CHEVRON,
                        onClick = { go(entry.route) }
                    )
                }
            }
        }
    }

    if (context.ready && context.provider.supportsMobileAcademic && !archive) {
        item(key = "more-archive-entry") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "离线数据",
                    Modifier.padding(start = 16.dp, top = 4.dp),
                    style = CampusTypography.caption.copy(fontWeight = FontWeight.Medium),
                    color = muted
                )
                CampusListGroup {
                    CampusListRow(
                        icon = SettingsGlyphs.database,
                        title = if (hasArchive) "查看离线备份" else "导入离线备份",
                        onClick = { go("archive") }
                    )
                }
            }
        }
    }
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
            val label = when (gate) {
                AccessGate.LOADING -> "正在恢复学校状态"
                AccessGate.SELECT_SCHOOL -> "请先选择学校"
                AccessGate.VERIFY_IDENTITY -> "请先完成学校统一身份认证"
                AccessGate.CONNECT_ACADEMIC -> "请连接学校教务"
                AccessGate.SELECT_CAMPUS -> "请先选择常用校区"
                AccessGate.OFFLINE_BACKUP_ONLY -> "该功能目前仅支持离线备份"
                else -> "当前学校尚未接入此服务"
            }
            CampusListGroup {
                CampusListRow(title = label, trailing = CampusRowTrailing.NONE)
                CampusBusinessPolicy.recoveryRoute(gate)?.let { target ->
                    CampusDivider(startIndent = CampusSpacing.rowHorizontal)
                    CampusListRow(
                        title = when (gate) {
                            AccessGate.SELECT_SCHOOL -> "选择学校"
                            AccessGate.VERIFY_IDENTITY -> "统一身份认证"
                            AccessGate.CONNECT_ACADEMIC -> "教务查询"
                            AccessGate.SELECT_CAMPUS -> "选择常用校区"
                            else -> "查看或导入离线备份"
                        },
                        onClick = { go(target) }
                    )
                }
            }
        }
    }
}

@Composable internal fun BusinessCategory(group: BusinessGroup, go: (String) -> Unit) = Page {
    item { Heading(group.title) }
    item {
        CampusListGroup {
            group.entries.forEachIndexed { i, d ->
                if (i > 0) CampusDivider()
                CampusListRow(
                    icon = destinationGlyph(d.route),
                    title = d.title,
                    trailing = if (d.url != null) CampusRowTrailing.EXTERNAL else CampusRowTrailing.CHEVRON,
                    onClick = { go(d.route) }
                )
            }
        }
    }
}

@Composable internal fun Notices(
    ref: JSONObject,
    open: (String) -> Unit,
    go: (String) -> Unit = {},
    buptAuthenticated: Boolean = false
) = Page {
    item {
        Heading("校园通知", "内置参考通知，非实时列表")
        Spacer(Modifier.height(10.dp))
        if (buptAuthenticated) {
            CampusButton(text = "免密查看北邮官方通知") { go("bupt_web/notices") }
            Spacer(Modifier.height(8.dp))
        }
        External("https://my.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154", "浏览器打开官方通知", open)
    }
    val notices = ref.optJSONArray("notices").objects()
    if (notices.isEmpty()) item { Text("没有内置参考通知", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    else item {
        CampusListGroup {
            notices.forEachIndexed { idx, n ->
                if (idx > 0) CampusDivider(startIndent = CampusSpacing.rowHorizontal)
                CampusListRow(
                    title = n.text("title"),
                    subtitle = "${n.text("department")} · ${n.text("date")}",
                    large = true,
                    trailing = CampusRowTrailing.EXTERNAL,
                    onClick = { open(n.text("url")) }
                )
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
                CampusHintNote("仅展示历史备份，不提供实时天气。")
            }
        }
    }
}

@Composable internal fun PersonalRecords(data: JSONObject, record: String) = Page {
    item { Heading(BusinessNavigation.titles.getValue(record), "离线记录，仅可阅读和备份") }
    val rows = data.optJSONArray(record).objects()
    if (rows.isEmpty()) item { Text("暂无记录", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    items(rows) { r ->
        Panel {
            Text(r.text("title").ifBlank { "未命名记录" }, style = CampusTypography.listTitleMedium.copy(fontWeight = FontWeight.Medium))
            listOf("course", "due", "date", "place", "description", "note", "url").forEach { k ->
                r.text(k).takeIf { it.isNotBlank() }?.let { Text(it, style = CampusTypography.caption) }
            }
        }
    }
}
