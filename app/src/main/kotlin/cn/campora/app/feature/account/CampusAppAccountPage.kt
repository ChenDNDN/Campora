package cn.campora.app.feature.account

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.school.*

/** Account & Security page (账户与安全): Campora ID + Login methods + Sessions & Security + Danger zone. */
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
    val scope = rememberCoroutineScope()
    val dark = LocalCampusDark.current
    val divider = CampusPalette.divider(dark)
    val badgeBg = CampusPalette.control(dark)
    val successColor = if (dark) Color(0xFF7DD7A0) else Color(0xFF187449)
    var bindEmailDialog by remember { mutableStateOf(false) }
    var changePasswordDialog by remember { mutableStateOf(false) }
    var bindQqConsentDialog by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    var copiedUid by remember { mutableStateOf(false) }
    val profile = state.profile
    val sessionsState = state.sessionsState
    LaunchedEffect(profile?.accountUid, state.cloudSynced) {
        if (profile != null) {
            if (!state.cloudSynced && !state.cloudBusy) {
                repo.syncCloudNow(silent = true)
            } else if (state.cloudSynced) {
                repo.refreshSessions()
            }
        }
    }

    fun copyCamporaId(uid: String) {
        if (uid.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Campora ID", uid))
        copiedUid = true
        scope.launch {
            delay(1800)
            copiedUid = false
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (profile == null) {
            Column(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(76.dp)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .border(.5.dp, divider, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(SettingsGlyphs.account, null, tint = muted, modifier = Modifier.size(36.dp))
                }
                Text(
                    "Campora 账户",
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
                        "未登录 · 本机访客",
                        fontSize = 12.5.sp,
                        color = muted,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            CampusAccountAuthPanel(
                repo = repo,
                panel = panel,
                outline = outline,
                ink = ink,
                muted = muted,
                open = open,
                openPrivacy = openPrivacy
            )
        } else {
            val actionBusy = state.busy || state.cloudBusy
            val canUnbindEmail = state.email.isNotBlank() && state.qqBound
            val canUnbindQq = state.qqBound && state.email.isNotBlank() && state.hasPassword

            // Top read-only Campora ID card with one-tap copy (cloud sync runs automatically in background)
            AccountCard(panel, outline) {
                Row(
                    Modifier.fillMaxWidth()
                        .padding(horizontal = SettingsCapsule.horizontal, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "CAMPORA ID",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            color = muted
                        )
                        Text(
                            if (state.accountUid.isNotBlank()) state.accountUid else "正在获取…",
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (state.accountUid.isNotBlank()) ink else muted
                        )
                    }
                    if (state.accountUid.isNotBlank()) {
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(badgeBg)
                                .border(.5.dp, divider, RoundedCornerShape(50))
                                .campusClickable(role = Role.Button) { copyCamporaId(state.accountUid) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (copiedUid) {
                                Icon(Icons.Default.Check, null, tint = successColor, modifier = Modifier.size(14.dp))
                            }
                            Text(
                                if (copiedUid) "已复制" else "复制",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (copiedUid) successColor else ink
                            )
                        }
                    }
                }
                if (!state.cloudSynced && !state.cloudBusy) {
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    AccountActionValueRow(
                        label = "云端同步暂未完成",
                        value = "点击重试",
                        valueColor = ink,
                        ink = muted,
                        muted = muted,
                        enabled = !actionBusy,
                        showChevron = true,
                        onClick = {
                            repo.syncCloudNow(silent = false)
                        }
                    )
                }
            }

            // Section 1: Login methods
            AccountSectionGroup("登录方式", muted) {
                AccountCard(panel, outline) {
                    AccountActionValueRow(
                        label = "邮箱登录",
                        value = if (state.email.isNotBlank()) state.email else "未绑定 · 去绑定",
                        valueColor = if (state.email.isNotBlank()) successColor else muted,
                        ink = ink,
                        muted = muted,
                        enabled = !actionBusy && (state.email.isBlank() || canUnbindEmail),
                        showChevron = state.email.isBlank() || canUnbindEmail,
                        onClick = {
                            if (state.email.isBlank()) bindEmailDialog = true
                            else if (canUnbindEmail) confirmation = "unbind_email"
                        }
                    )
                    if (state.hasPassword || state.email.isNotBlank()) {
                        HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                        AccountActionRow(
                            if (state.hasPassword) "修改登录密码" else "设置登录密码",
                            ink,
                            muted,
                            enabled = !actionBusy
                        ) {
                            changePasswordDialog = true
                        }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    AccountActionValueRow(
                        label = "QQ 账户",
                        value = if (state.qqBound) "已绑定" else "未绑定 · 去绑定",
                        valueColor = if (state.qqBound) successColor else muted,
                        ink = ink,
                        muted = muted,
                        enabled = !actionBusy && ((!state.qqBound && activity != null) || canUnbindQq),
                        showChevron = !state.qqBound || canUnbindQq,
                        onClick = {
                            if (!state.qqBound) {
                                if (state.consent) activity?.let(repo::bindQq) else bindQqConsentDialog = true
                            } else if (canUnbindQq) {
                                confirmation = "unbind_qq"
                            }
                        }
                    )
                }
            }

            // Section 2: Sessions & Security
            AccountSectionGroup("会话与安全", muted) {
                AccountCard(panel, outline) {
                    AccountActionValueRow(
                        label = "当前活跃设备",
                        value = when (sessionsState) {
                            CloudSessionsState.Idle -> when {
                                state.cloudBusy -> "正在同步…"
                                state.cloudSynced -> "尚未加载 · 点击获取"
                                else -> "暂不可用 · 点击重试"
                            }
                            CloudSessionsState.Loading -> "正在获取…"
                            is CloudSessionsState.Loaded -> "${sessionsState.activeCount} 台设备"
                            is CloudSessionsState.Failed -> "获取失败 · 点击重试"
                            is CloudSessionsState.SessionExpired -> "会话已失效"
                        },
                        valueColor = when (sessionsState) {
                            is CloudSessionsState.Failed, is CloudSessionsState.SessionExpired -> CampusDanger
                            else -> muted
                        },
                        ink = ink,
                        muted = muted,
                        enabled = !actionBusy && sessionsState !is CloudSessionsState.Loading,
                        showChevron = sessionsState is CloudSessionsState.Failed ||
                            sessionsState is CloudSessionsState.SessionExpired ||
                            (sessionsState is CloudSessionsState.Idle && !state.cloudBusy),
                        onClick = {
                            if (sessionsState is CloudSessionsState.SessionExpired || !state.cloudSynced) {
                                repo.syncCloudNow(silent = false)
                            } else {
                                repo.refreshSessions()
                            }
                        }
                    )
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                    val loadedOtherCount = (sessionsState as? CloudSessionsState.Loaded)?.otherCount
                    AccountActionValueRow(
                        label = "退出其他设备",
                        value = when (sessionsState) {
                            CloudSessionsState.Idle -> if (state.cloudBusy) "正在同步…" else "暂不可用"
                            CloudSessionsState.Loading -> "正在获取…"
                            is CloudSessionsState.Loaded -> if (sessionsState.otherCount > 0) "共 ${sessionsState.otherCount} 台" else "仅当前设备"
                            is CloudSessionsState.Failed -> "获取失败"
                            is CloudSessionsState.SessionExpired -> "会话已失效"
                        },
                        valueColor = if ((loadedOtherCount ?: 0) > 0) ink else muted,
                        ink = ink,
                        muted = muted,
                        enabled = !actionBusy && state.cloudSynced && (loadedOtherCount ?: 0) > 0,
                        showChevron = (loadedOtherCount ?: 0) > 0,
                        onClick = { confirmation = "revoke_others" }
                    )
                    HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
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
                }
            }

            // Standalone high-risk card: Delete Account
            AccountCard(panel, outline) {
                Box(
                    Modifier.fillMaxWidth()
                        .settingsRowHeight()
                        .campusClickable(enabled = !actionBusy, role = Role.Button) { confirmation = "delete_cloud" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "注销账户",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (actionBusy) CampusDanger.copy(alpha = .5f) else CampusDanger
                    )
                }
            }
        }

        if (profile != null && (state.busy || state.cloudBusy)) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(24.dp), strokeWidth = 2.dp)
        }
        if (profile != null && state.message.isNotBlank()) {
            Text(
                state.message,
                color = muted,
                fontSize = 13.5.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        CampusHintNote(
            "Campora 账户与学校认证互不影响；同时绑定邮箱和 QQ 后，任一方式都可登录，至少保留一种即可。",
            color = muted,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    if (bindEmailDialog) {
        BindEmailDialog(
            panel = panel,
            outline = outline,
            ink = ink,
            muted = muted,
            busy = state.cloudBusy,
            onDismiss = { bindEmailDialog = false },
            onConfirm = { email, pw ->
                repo.bindEmail(email, pw) { ok ->
                    if (ok) bindEmailDialog = false
                }
            }
        )
    }

    if (changePasswordDialog) {
        ChangePasswordDialog(
            panel = panel,
            outline = outline,
            ink = ink,
            muted = muted,
            busy = state.cloudBusy,
            hasCurrentPassword = state.hasPassword,
            emailHint = state.email,
            onDismiss = { changePasswordDialog = false },
            onConfirm = { currentPw, newPw ->
                repo.changePassword(currentPw, newPw) { ok ->
                    if (ok) {
                        changePasswordDialog = false
                    }
                }
            }
        )
    }

    if (bindQqConsentDialog) {
        QqConsentDialog(
            panel = panel,
            ink = ink,
            muted = muted,
            onOpenPolicy = { open(QQ_PRIVACY_URL) },
            onDismiss = { bindQqConsentDialog = false },
            onConfirm = {
                bindQqConsentDialog = false
                repo.grantConsent { activity?.let(repo::bindQq) }
            }
        )
    }

    if (confirmation.isNotEmpty()) {
        val action = confirmation
        SchoolConfirmationCard(
            title = when (action) {
                "unbind_email" -> "解绑邮箱登录？"
                "unbind_qq" -> "解绑 QQ 账户？"
                "revoke_others" -> "退出其他所有设备？"
                "delete_cloud" -> "注销 Campora 账户？"
                else -> "退出当前账户？"
            },
            message = when (action) {
                "unbind_email" -> "解绑后将无法使用邮箱和密码登录，但你的 Campora ID 与 QQ 登录会完整保留。"
                "unbind_qq" -> "解绑后将无法使用该 QQ 登录，但你的 Campora ID 与邮箱密码登录会完整保留。"
                "revoke_others" -> "其他设备上的登录将立即失效，需要重新登录才能继续使用。"
                "delete_cloud" -> "注销后你的 Campora 账户、头像和资料将被永久删除且无法恢复，学校认证与本地课表不受影响。"
                else -> "退出后需要重新登录 Campora 账户，学校认证与本地课表不受影响。"
            },
            confirmLabel = when (action) {
                "unbind_email" -> "确认解绑"
                "unbind_qq" -> "确认解绑"
                "revoke_others" -> "退出其他设备"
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
                when (action) {
                    "unbind_email" -> repo.unbindEmail()
                    "unbind_qq" -> repo.unbindQq()
                    "revoke_others" -> repo.revokeOtherSessions()
                    "delete_cloud" -> repo.deleteCloudAccount()
                    else -> repo.logout(withdraw = false)
                }
            }
        )
    }
}

