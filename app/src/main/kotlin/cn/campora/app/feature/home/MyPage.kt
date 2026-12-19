package cn.campora.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import cn.campora.app.data.QqProfile
import cn.campora.app.design.*
import cn.campora.app.school.CampusSchools

/** Personal center: unframed identity header (no title, no card, no chevron) + unified grouped rows. */
@Composable internal fun MyPage(
    profile: QqProfile?,
    business: CampusBusinessContext,
    archive: Boolean,
    go: (String) -> Unit
) {
    val school = business.school
    val identity = business.identity
    val campus = business.campus
    val academicConnected = business.mobile.connected
    val scheme = MaterialTheme.colorScheme
    val dark = LocalCampusDark.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val selected = CampusSchools.isSelected(school.id)
    val verified = selected && identity?.schoolId == school.id
    val campusNameLabel = school.campuses.firstOrNull { it.first == campus }?.second.orEmpty()
    val success = CampusPalette.success(dark)
    val muted = scheme.onSurfaceVariant

    // Decode avatar at exact display pixel size; keep memory cache keyed by URL, no persistent disk cache.
    val avatarSizePx = with(density) { 64.dp.roundToPx() }.coerceAtLeast(64)
    val avatarModel = remember(context, profile?.avatar, avatarSizePx) {
        profile?.avatar?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(avatarSizePx, avatarSizePx)
                .memoryCacheKey("campora-avatar:$url@$avatarSizePx")
                .diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build()
        }
    }

    Page {
        item(key = "my-account-header") {
            Row(
                Modifier.fillMaxWidth()
                    .campusProfileClickable { go(if (profile != null) "my/profile" else "settings/account") }
                    .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(64.dp)
                        .clip(CircleShape)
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
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        profile?.nickname?.ifBlank { "Campora 用户" } ?: "登录 / 注册账户",
                        style = CampusTypography.pageTitle.copy(fontSize = CampusTypography.coreValue.fontSize.times(1.09f), fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        when {
                            profile == null -> "使用邮箱或 QQ 生成 Campora ID"
                            profile.accountUid.isNotBlank() -> "Campora ID · ${profile.accountUid}"
                            profile.email.isNotBlank() -> profile.email
                            else -> "QQ 账户"
                        },
                        style = CampusTypography.secondaryBody,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item(key = "my-school-group") {
            CampusListGroup {
                CampusListRow(
                    icon = SettingsGlyphs.campus,
                    title = if (!business.ready) "正在恢复学校信息" else if (selected) school.name else "选择学校",
                    subtitle = if (selected) campusNameLabel.ifBlank { "未选择常用校区" } else "管理校园身份与教务服务",
                    large = true,
                    onClick = { go("my/school") }
                )
                if (business.ready && selected) {
                    CampusDivider()
                    val authHealthy = verified && business.schoolSessionLabel !in setOf("会话已过期", "在线状态待确认", "身份已记录")
                    CampusListRow(
                        icon = SettingsGlyphs.shield,
                        title = "统一身份认证",
                        status = when {
                            !verified -> "未认证"
                            business.schoolSessionLabel == "会话已过期" -> "会话已过期"
                            business.schoolSessionLabel == "在线状态待确认" -> "状态待确认"
                            business.schoolSessionLabel == "身份已记录" -> "身份已记录"
                            else -> "已认证"
                        },
                        statusColor = if (authHealthy) success else muted,
                        trailing = CampusRowTrailing.NONE,
                        onClick = { go("my/auth") }
                    )
                    if (business.provider.supportsMobileAcademic) {
                        CampusDivider()
                        CampusListRow(
                            icon = SettingsGlyphs.academic,
                            title = "教务查询",
                            status = if (academicConnected) "已连接" else "未连接",
                            statusColor = if (academicConnected) success else muted,
                            trailing = CampusRowTrailing.NONE,
                            onClick = { go("my/academic") }
                        )
                    }
                }
            }
        }
        if (archive) item(key = "my-tools-group") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "个人功能",
                    Modifier.padding(start = 16.dp, top = 8.dp),
                    style = CampusTypography.caption.copy(fontWeight = FontWeight.Medium),
                    color = muted
                )
                CampusListGroup {
                    CampusListRow(
                        icon = SettingsGlyphs.exchange,
                        title = "失物招领与二手旧记录",
                        onClick = { go("posts") }
                    )
                }
            }
        }
        item(key = "my-settings") {
            Box(Modifier.padding(top = 8.dp, bottom = 6.dp)) {
                CampusListGroup {
                    CampusListRow(
                        icon = Icons.Outlined.Settings,
                        title = "设置",
                        onClick = { go("settings") }
                    )
                }
            }
        }
    }
}
