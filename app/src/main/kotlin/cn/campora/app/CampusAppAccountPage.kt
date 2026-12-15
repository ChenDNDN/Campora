package cn.campora.app

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size

/** Independent app account (Apple Account / ChatGPT grouped card layout). School identity is never read here. */
@Composable internal fun CampusAppAccountPage(
    repo: QqAccountRepository,
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    open: (String) -> Unit,
    openPrivacy: () -> Unit
) {
    val state by repo.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val context = LocalContext.current
    val dark = LocalCampusDark.current
    val divider = CampusPalette.divider(dark)
    val badgeBg = CampusPalette.control(dark)
    var consentDialog by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    val profile = state.profile
    fun login() {
        if (state.consent) activity?.let(repo::login) else consentDialog = true
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // Hero identity header
        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(84.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
                    .border(.5.dp, divider, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(SettingsGlyphs.account, null, tint = muted, modifier = Modifier.size(40.dp))
                if (profile?.avatar != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(profile.avatar)
                            .size(Size.ORIGINAL)
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .memoryCachePolicy(CachePolicy.DISABLED)
                            .build(),
                        contentDescription = "QQ 头像",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            Text(
                profile?.nickname?.ifBlank { "QQ 账户" } ?: "Campora 账户",
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
                textAlign = TextAlign.Center
            )
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(badgeBg)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    when {
                        profile == null -> "未登录 · 本机访客"
                        state.cloudSynced -> "QQ 已授权 · 已同步至 Campora 云端"
                        state.cloudBusy -> "QQ 已授权 · 正在同步云端"
                        else -> "QQ 已授权 · 仅本机（待同步）"
                    },
                    fontSize = 12.5.sp,
                    color = if (profile != null && state.cloudSynced) {
                        if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)
                    } else muted,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (profile == null) {
            // Retain Tencent brand blue (#12B7F5) for primary QQ login CTA
            AccountActionButton("使用 QQ 登录", enabled = !state.busy && !state.cloudBusy && activity != null, onClick = ::login)
            AccountCard(panel, outline) {
                AccountInfoRow("独立账户登录", "暂未开放", ink, muted, mutedTitle = true)
                HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                AccountInfoRow("数据存储", "本机加密 · Campora 云端", ink, muted)
                HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                AccountActionRow("隐私政策", ink, muted, onClick = openPrivacy)
                if (state.consent) {
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    AccountActionRow("撤回 QQ SDK 授权", ink, muted, enabled = !state.busy && !state.cloudBusy) { confirmation = "withdraw" }
                }
            }
        } else {
            val actionBusy = state.busy || state.cloudBusy
            AccountCard(panel, outline) {
                AccountInfoRow("登录方式", "QQ", ink, muted)
                HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                AccountInfoRow("数据存储", if (state.cloudSynced) "本机加密 · Campora 云端" else "仅本机加密 · 待同步", ink, muted)
                state.cloudUserId?.let { uid ->
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    AccountInfoRow("云端账户 ID", "#$uid", ink, muted)
                }
            }
            AccountCard(panel, outline) {
                if (!state.cloudSynced) {
                    AccountActionRow("立即同步至云端", ink, muted, enabled = !actionBusy) { repo.syncCloudNow() }
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                }
                AccountActionRow("切换 QQ 账户", ink, muted, enabled = !actionBusy && activity != null) { confirmation = "switch" }
                HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                AccountActionRow("隐私政策", ink, muted, onClick = openPrivacy)
                if (state.consent) {
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    AccountActionRow("撤回 QQ SDK 授权", ink, muted, enabled = !actionBusy) { confirmation = "withdraw" }
                }
            }
            // Restrained Apple/ChatGPT style destructive card
            AccountCard(panel, outline) {
                Box(
                    Modifier.fillMaxWidth()
                        .settingsRowHeight()
                        .campusClickable(enabled = !actionBusy, role = Role.Button) { confirmation = "logout" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "退出登录",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (actionBusy) CampusDanger.copy(alpha = .5f) else CampusDanger
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                Box(
                    Modifier.fillMaxWidth()
                        .settingsRowHeight()
                        .campusClickable(enabled = !actionBusy, role = Role.Button) { confirmation = "delete_cloud" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "注销云端账户",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (actionBusy) CampusDanger.copy(alpha = .5f) else CampusDanger
                    )
                }
            }
        }

        if (state.busy || state.cloudBusy) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(24.dp), strokeWidth = 2.dp)
        }
        if (state.message.isNotBlank()) {
            Text(
                state.message,
                color = muted,
                fontSize = 13.5.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        Text(
            "应用账户与学校统一身份认证相互独立；登录 QQ 后将同步基础资料至 Campora 云端，你可随时退出登录或彻底注销云端账户。",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = muted,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    if (consentDialog) {
        AlertDialog(
            onDismissRequest = { consentDialog = false },
            title = { Text("QQ 登录授权") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(QQ_PRIVACY_SUMMARY)
                    TextButton(
                        interactionSource = rememberCampusPressSource(),
                        onClick = { open(QQ_PRIVACY_URL) }
                    ) { Text("阅读 QQ互联SDK隐私保护声明") }
                }
            },
            confirmButton = {
                TextButton(
                    interactionSource = rememberCampusPressSource(),
                    onClick = {
                        consentDialog = false
                        if (repo.grantConsent()) activity?.let(repo::login)
                    }
                ) { Text("同意并登录") }
            },
            dismissButton = {
                TextButton(
                    interactionSource = rememberCampusPressSource(),
                    onClick = { consentDialog = false }
                ) { Text("不同意") }
            }
        )
    }
    if (confirmation.isNotEmpty()) {
        val action = confirmation
        SchoolConfirmationCard(
            title = when (action) {
                "switch" -> "切换 QQ 账户？"
                "withdraw" -> "撤回 QQ SDK 授权？"
                "delete_cloud" -> "注销 Campora 云端账户？"
                else -> "退出 QQ 登录？"
            },
            message = when (action) {
                "switch" -> "将清除本机当前 QQ 会话，再打开 QQ 授权页面。取消新授权后仍为未登录。"
                "withdraw" -> "将退出 QQ 登录，删除本机登录资料并停止调用 QQ SDK。"
                "delete_cloud" -> "将永久删除 Campora 服务器上保存的你的 QQ OpenID、昵称、头像与登录记录，并退出本机 QQ 登录。学校统一身份认证与本地数据不受影响。"
                else -> "将清除本机 QQ 登录资料并注销本次云端会话，不影响学校统一身份认证，也不会退出手机 QQ。"
            },
            confirmLabel = when (action) {
                "switch" -> "切换账户"
                "withdraw" -> "撤回授权"
                "delete_cloud" -> "确认注销"
                else -> "退出登录"
            },
            panel = panel,
            ink = ink,
            muted = muted,
            confirmInk = CampusDanger,
            onDismiss = { confirmation = "" },
            onConfirm = {
                confirmation = ""
                if (action == "delete_cloud") {
                    repo.deleteCloudAccount()
                } else if (repo.logout(withdraw = action == "withdraw") && action == "switch") {
                    activity?.let(repo::login)
                }
            }
        )
    }
}

@Composable private fun AccountInfoRow(
    label: String,
    value: String,
    ink: Color,
    muted: Color,
    mutedTitle: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .padding(horizontal = SettingsCapsule.horizontal, vertical = SettingsCapsule.vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = if (mutedTitle) muted else ink)
        Text(value, fontSize = 15.sp, color = muted)
    }
}

@Composable private fun AccountActionRow(
    label: String,
    ink: Color,
    muted: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .campusClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = SettingsCapsule.horizontal, vertical = SettingsCapsule.vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = if (enabled) ink else muted)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = muted, modifier = Modifier.size(20.dp))
    }
}

internal val CampusDanger = Color(0xFFDF3232)
@Composable internal fun AccountActionButton(
    label: String,
    enabled: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        interactionSource = rememberCampusPressSource(),
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.schoolAuthButtonSize(),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (destructive) CampusDanger else Color(0xFF12B7F5),
            contentColor = Color.White,
            disabledContainerColor = (if (destructive) CampusDanger else Color(0xFF12B7F5)).copy(alpha = .5f),
            disabledContentColor = Color.White.copy(alpha = .7f)
        )
    ) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}
