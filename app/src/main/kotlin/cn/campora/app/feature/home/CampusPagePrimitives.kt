package cn.campora.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import cn.campora.app.data.text
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.LocalCampusDark
import cn.campora.app.design.LocalPageBottom
import cn.campora.app.design.LocalPageTop
import cn.campora.app.design.campusClickable
import cn.campora.app.motion.rememberCampusListState

internal val LocalSchoolProvider = staticCompositionLocalOf<SchoolProvider> { SchoolProviders.resolve("none") }
internal val LocalArchiveViewing = staticCompositionLocalOf { false }
internal val LocalArchiveExit = staticCompositionLocalOf<() -> Unit> { {} }

internal fun campusName(value: String) = if (value == "xitucheng") "西土城路校区" else "沙河校区"
internal fun today(): LocalDate = LocalDate.now(ZoneId.of("Asia/Shanghai"))

@Composable internal fun Page(
    state: LazyListState = rememberCampusListState(),
    verticalSpacing: Dp = 12.dp,
    content: LazyListScope.() -> Unit
) {
    val archive = LocalArchiveViewing.current
    val exit = LocalArchiveExit.current
    val padding = PaddingValues(start = 20.dp, end = 20.dp, top = LocalPageTop.current, bottom = LocalPageBottom.current)
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(verticalSpacing)) {
        if (archive) item(key = "archive-scope-notice") {
            Box(Modifier.padding(bottom = if (verticalSpacing == 0.dp) 12.dp else 0.dp)) {
                Panel { Line("离线备份", "未验证所属账号 · 退出查看", { exit() }) }
            }
        }
        content()
    }
}

@Composable internal fun Heading(title: String, subtitle: String = "") {
    val daily = LocalDailyPage.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!daily) Text(title, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        if (subtitle.isNotBlank()) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}

@Composable internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val dark = LocalCampusDark.current
    val shape = RoundedCornerShape(24.dp)
    val stroke = CampusPalette.cardBorder(dark)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(CampusPalette.card(dark))
            .then(if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, shape) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable internal fun PanelDivider() {
    HorizontalDivider(thickness = .5.dp, color = CampusPalette.divider(LocalCampusDark.current))
}

@Composable internal fun CampusPillChip(
    selected: Boolean,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val dark = LocalCampusDark.current
    val shape = RoundedCornerShape(50)
    val bg = if (selected) CampusPalette.accent(dark) else CampusPalette.card(dark)
    val fg = if (selected) CampusPalette.onAccent(dark) else CampusPalette.ink(dark)
    val stroke = if (selected) Color.Transparent else CampusPalette.cardBorder(dark)
    Box(
        Modifier.heightIn(min = 36.dp).clip(shape).background(bg)
            .then(if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, shape) else Modifier)
            .campusClickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (enabled) fg else fg.copy(alpha = .45f),
            maxLines = 1
        )
    }
}

@Composable internal fun Line(title: String, subtitle: String = "", action: (() -> Unit)? = null) {
    val mod = if (action != null) Modifier.campusClickable(role = Role.Button, onClick = action) else Modifier
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).then(mod).padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            if (subtitle.isNotBlank()) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        if (action != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable internal fun External(url: String, label: String = "前往学校官方系统", open: (String) -> Unit) {
    val dark = LocalCampusDark.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(50))
            .background(CampusPalette.control(dark))
            .campusClickable(role = Role.Button) { open(url) }
            .padding(horizontal = 18.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = CampusPalette.ink(dark))
        Spacer(Modifier.width(5.dp))
        Text("↗", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = CampusPalette.muted(dark))
    }
}

@Composable internal fun CacheNotice(s: JSONObject?, route: String, open: (String) -> Unit) {
    Panel {
        val live = s?.optBoolean("mobileLive") == true
        Text(if (live) "学校移动教务 · 已查询" else if (s == null) "尚未获取数据" else "离线备份 · 未认证", fontWeight = FontWeight.SemiBold)
        Text(
            if (s == null) "北邮用户可在我的 › 学校 › 教务查询连接并同步，或导入本人离线备份。"
            else "获取时间：" + s.text("fetchedAt").ifBlank { "未提供" } + "。请以学校官方系统为准。",
            fontSize = 13.sp
        )
        if (!live) LocalSchoolProvider.current.academicPortals[route]?.let { External(it, open = open) }
    }
}
