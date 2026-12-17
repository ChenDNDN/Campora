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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Size
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.school.*

/** Shared Email / Campora ID / QQ authentication panel for both first-launch onboarding and Account & Security. */
@Composable internal fun CampusAccountAuthPanel(
    repo: QqAccountRepository,
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    open: (String) -> Unit,
    openPrivacy: (() -> Unit)? = null,
    onAuthenticated: () -> Unit = {}
) {
    val state by repo.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val dark = LocalCampusDark.current
    val divider = CampusPalette.divider(dark)
    val fieldFill = if (dark) CampusPalette.darkControl else Color.White
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var registerMode by rememberSaveable { mutableStateOf(false) }
    var identifier by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf("") }
    var agreedConsent by rememberSaveable { mutableStateOf(false) }
    var confirmWithdraw by remember { mutableStateOf(false) }
    val busy = state.busy || state.cloudBusy

    LaunchedEffect(state.profile) {
        if (state.profile != null) {
            password = ""
            confirmPassword = ""
            onAuthenticated()
        }
    }

    fun submitEmail() {
        if (busy) return
        localError = ""
        val idClean = identifier.trim()
        if (registerMode) {
            if (!CamporaCloudCodec.isValidEmail(idClean)) { localError = "请输入有效的邮箱地址"; return }
            if (password.length !in 8..128) { localError = "密码长度需为 8 至 128 位"; return }
            if (password != confirmPassword) { localError = "两次输入的密码不一致"; return }
            focus.clearFocus(); keyboard?.hide()
            val pw = password
            repo.registerWithEmail(idClean, pw, nickname.trim()) {
                password = ""; confirmPassword = ""
                onAuthenticated()
            }
        } else {
            if (idClean.isEmpty() || password.isEmpty()) { localError = "请输入邮箱或 Campora ID 及密码"; return }
            focus.clearFocus(); keyboard?.hide()
            val pw = password
            repo.loginWithEmail(idClean, pw) {
                password = ""
                onAuthenticated()
            }
        }
    }

    fun launchQq() {
        if (busy) return
        localError = ""
        focus.clearFocus(); keyboard?.hide()
        if (!agreedConsent) {
            localError = "请先勾选同意《隐私政策》及《QQ互联SDK隐私保护声明》"
            return
        }
        if (state.consent) {
            activity?.let(repo::login)
        } else {
            repo.grantConsent { activity?.let(repo::login) }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Segmented capsule switch: Login / Register
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(CampusPalette.control(dark))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(false to "邮箱登录", true to "邮箱注册").forEach { (isReg, title) ->
                val selected = registerMode == isReg
                Box(
                    Modifier.weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) CampusPalette.card(dark) else Color.Transparent)
                        .campusClickable(enabled = !busy, role = Role.Tab) {
                            if (registerMode != isReg) {
                                registerMode = isReg
                                localError = ""
                                confirmPassword = ""
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        title,
                        fontSize = 14.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) ink else muted
                    )
                }
            }
        }

        // Form fields inside flagship capsule card
        Column(
            Modifier.fillMaxWidth()
                .settingsCapsule(panel, outline)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccountInputField(
                value = identifier,
                onChange = { identifier = it; localError = "" },
                label = if (registerMode) "邮箱地址" else "邮箱或 Campora ID",
                placeholder = if (registerMode) "name@example.com" else "邮箱或 8 位 Campora ID",
                enabled = !busy,
                password = false,
                keyboardType = if (registerMode) KeyboardType.Email else KeyboardType.Ascii,
                imeAction = ImeAction.Next,
                fill = fieldFill,
                outline = outline,
                ink = ink,
                muted = muted,
                onAction = { focus.moveFocus(FocusDirection.Down) }
            )
            AccountInputField(
                value = password,
                onChange = { password = it; localError = "" },
                label = if (registerMode) "设置密码（至少 8 位）" else "登录密码",
                placeholder = if (registerMode) "请输入 8 位以上密码" else "请输入密码",
                enabled = !busy,
                password = true,
                keyboardType = KeyboardType.Password,
                imeAction = if (registerMode) ImeAction.Next else ImeAction.Done,
                fill = fieldFill,
                outline = outline,
                ink = ink,
                muted = muted,
                onAction = {
                    if (registerMode) focus.moveFocus(FocusDirection.Down) else submitEmail()
                }
            )
            if (registerMode) {
                AccountInputField(
                    value = confirmPassword,
                    onChange = { confirmPassword = it; localError = "" },
                    label = "确认密码",
                    placeholder = "请再次输入密码",
                    enabled = !busy,
                    password = true,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                    fill = fieldFill,
                    outline = outline,
                    ink = ink,
                    muted = muted,
                    onAction = { focus.moveFocus(FocusDirection.Down) }
                )
                AccountInputField(
                    value = nickname,
                    onChange = { nickname = it; localError = "" },
                    label = "昵称（可选）",
                    placeholder = "留空将默认使用邮箱前缀",
                    enabled = !busy,
                    password = false,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    fill = fieldFill,
                    outline = outline,
                    ink = ink,
                    muted = muted,
                    onAction = ::submitEmail
                )
            }
            Spacer(Modifier.height(2.dp))
            CampusActionSpinnerButton(
                idleLabel = if (registerMode) "注册并生成 Campora ID" else "登录 Campora",
                busyLabel = if (registerMode) "注册中" else "登录中",
                busy = state.cloudBusy,
                succeeded = false,
                enabled = !busy && identifier.isNotBlank() && password.isNotEmpty() && (!registerMode || confirmPassword.isNotEmpty()),
                containerColor = CampusPalette.accent(dark),
                contentColor = CampusPalette.onAccent(dark),
                onClick = ::submitEmail
            )
            val feedback = localError.ifBlank { state.message }
            if (feedback.isNotBlank()) {
                Text(
                    feedback,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = if (localError.isNotBlank()) CampusDanger else muted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // Divider + QQ one-tap login/register CTA
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(Modifier.weight(1f), thickness = .5.dp, color = divider)
            Text("或", fontSize = 12.5.sp, color = muted)
            HorizontalDivider(Modifier.weight(1f), thickness = .5.dp, color = divider)
        }

        AccountActionButton(
            label = if (state.busy) "正在连接 QQ 授权…" else "使用 QQ 一键登录 / 注册",
            enabled = !busy && activity != null,
            onClick = ::launchQq
        )

        // Strict compliance consent checkbox (unchecked by default)
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(22.dp)
                    .clip(CircleShape)
                    .background(if (agreedConsent) CampusPalette.accent(dark) else Color.Transparent)
                    .border(
                        width = if (agreedConsent) 0.dp else 1.4.dp,
                        color = if (agreedConsent) Color.Transparent else muted.copy(alpha = 0.65f),
                        shape = CircleShape
                    )
                    .campusClickable(enabled = !busy, role = Role.Checkbox) {
                        agreedConsent = !agreedConsent
                        if (agreedConsent) localError = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                if (agreedConsent) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "已同意",
                        tint = CampusPalette.onAccent(dark),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val linkColor = CampusPalette.glassNavigationAccent(dark)
                Text("已阅读并同意", fontSize = 12.5.sp, color = muted)
                Text(
                    "《隐私政策》",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = linkColor,
                    modifier = Modifier.campusClickable(role = Role.Button) {
                        if (openPrivacy != null) openPrivacy() else open("https://campora.cn/privacy.html")
                    }
                )
                Text("及", fontSize = 12.5.sp, color = muted)
                Text(
                    "《QQ互联SDK声明》",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = linkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.campusClickable(role = Role.Button) { open(QQ_PRIVACY_URL) }
                )
            }
        }

        if (openPrivacy != null && state.consent) {
            AccountCard(panel, outline) {
                AccountActionRow("隐私政策", ink, muted, onClick = openPrivacy)
                HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                AccountActionRow("撤回 QQ 授权", ink, muted, enabled = !busy) {
                    confirmWithdraw = true
                }
            }
        }
    }

    if (confirmWithdraw) {
        SchoolConfirmationCard(
            title = "撤回 QQ 授权？",
            message = "撤回后将停止调用 QQ 登录服务，后续使用 QQ 登录时需重新勾选同意。",
            confirmLabel = "确认撤回",
            panel = panel,
            ink = ink,
            muted = muted,
            confirmInk = CampusDanger,
            onDismiss = { confirmWithdraw = false },
            onConfirm = {
                confirmWithdraw = false
                repo.logout(withdraw = true)
            }
        )
    }
}

/** Full-screen first-launch account onboarding overlay with a clear top-right Skip pill. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CampusAccountOnboardingScreen(
    repo: QqAccountRepository,
    appIcon: AppIconOption,
    open: (String) -> Unit,
    onSkip: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val dark = LocalCampusDark.current
    val bg = CampusPalette.background(dark)
    val panel = CampusPalette.panel(dark)
    val outline = CampusPalette.divider(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val scroll = rememberScrollState()

    Box(Modifier.fillMaxSize().background(bg).imePadding()) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 64.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(appIcon.artworkRes),
                    contentDescription = "Campora 应用图标",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(76.dp)
                        .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, 20.dp, strength = .85f) else Modifier)
                        .clip(RoundedCornerShape(20.dp))
                        .border(.5.dp, outline, RoundedCornerShape(20.dp))
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "欢迎使用 Campora",
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    "使用邮箱或 QQ 注册即可生成专属 Campora ID，随时支持双向绑定与管理。",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            CampusAccountAuthPanel(
                repo = repo,
                panel = panel,
                outline = outline,
                ink = ink,
                muted = muted,
                open = open,
                openPrivacy = null,
                onAuthenticated = onAuthenticated
            )

            CampusHintNote(
                "Campora 账户与学校统一身份认证相互独立，跳过登录不影响本地课表与校园服务。",
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = muted,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        // Top-right Skip pill button
        Box(
            Modifier.align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 12.dp, end = 16.dp)
                .height(36.dp)
                .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, 18.dp, strength = .85f) else Modifier)
                .clip(RoundedCornerShape(50))
                .background(CampusPalette.card(dark))
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, RoundedCornerShape(50)) else Modifier
                    }
                )
                .campusClickable(role = Role.Button, onClick = onSkip)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("跳过", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ink)
        }
    }
}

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
                    if (state.hasPassword) {
                        HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                        AccountActionRow("修改登录密码", ink, muted, enabled = !actionBusy) {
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
                    AccountActionRow("隐私政策", ink, muted, onClick = openPrivacy)
                    if (state.consent) {
                        HorizontalDivider(Modifier.padding(horizontal = SettingsCapsule.horizontal), thickness = .5.dp, color = divider)
                        AccountActionRow("撤回 QQ 授权", ink, muted, enabled = !actionBusy) { confirmation = "withdraw" }
                    }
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
                "withdraw" -> "撤回 QQ 授权？"
                "delete_cloud" -> "注销 Campora 账户？"
                else -> "退出当前账户？"
            },
            message = when (action) {
                "unbind_email" -> "解绑后将无法使用邮箱和密码登录，但你的 Campora ID 与 QQ 登录会完整保留。"
                "unbind_qq" -> "解绑后将无法使用该 QQ 登录，但你的 Campora ID 与邮箱密码登录会完整保留。"
                "revoke_others" -> "其他设备上的登录将立即失效，需要重新登录才能继续使用。"
                "withdraw" -> "将退出登录、清理本机登录资料并停止调用 QQ 登录服务。"
                "delete_cloud" -> "注销后你的 Campora 账户、头像和资料将被永久删除且无法恢复，学校认证与本地课表不受影响。"
                else -> "退出后需要重新登录 Campora 账户，学校认证与本地课表不受影响。"
            },
            confirmLabel = when (action) {
                "unbind_email" -> "确认解绑"
                "unbind_qq" -> "确认解绑"
                "revoke_others" -> "退出其他设备"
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
                when (action) {
                    "unbind_email" -> repo.unbindEmail()
                    "unbind_qq" -> repo.unbindQq()
                    "revoke_others" -> repo.revokeOtherSessions()
                    "delete_cloud" -> repo.deleteCloudAccount()
                    else -> repo.logout(withdraw = action == "withdraw")
                }
            }
        )
    }
}

@Composable internal fun AccountSectionGroup(
    title: String,
    muted: Color,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            color = muted.copy(alpha = 0.85f),
            modifier = Modifier.padding(start = 16.dp)
        )
        content()
    }
}

@Composable private fun ChangePasswordDialog(
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = if (dark) CampusPalette.darkControl else Color.White
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun submit() {
        if (currentPw.isEmpty()) { error = "请输入当前密码"; return }
        if (newPw.length !in 8..128) { error = "新密码长度需为 8 至 128 位"; return }
        if (newPw == currentPw) { error = "新密码不能与当前密码相同"; return }
        if (newPw != confirmPw) { error = "两次输入的新密码不一致"; return }
        error = ""
        onConfirm(currentPw, newPw)
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp)
                .campusShadow(CampusElevation.Modal, 28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(panel)
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, RoundedCornerShape(28.dp)) else Modifier
                    }
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("修改登录密码", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text("修改密码后将自动退出其他设备上的登录会话。", fontSize = 13.sp, lineHeight = 19.sp, color = muted)
            AccountInputField(currentPw, { currentPw = it; error = "" }, "当前密码", "请输入当前密码", !busy, true, KeyboardType.Password, ImeAction.Next, fill, outline, ink, muted) {}
            AccountInputField(newPw, { newPw = it; error = "" }, "新密码（至少 8 位）", "请输入新密码", !busy, true, KeyboardType.Password, ImeAction.Next, fill, outline, ink, muted) {}
            AccountInputField(confirmPw, { confirmPw = it; error = "" }, "确认新密码", "请再次输入新密码", !busy, true, KeyboardType.Password, ImeAction.Done, fill, outline, ink, muted, ::submit)
            if (error.isNotBlank()) Text(error, fontSize = 13.sp, color = CampusDanger)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("取消", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.accent(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = ::submit),
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = CampusPalette.onAccent(dark), strokeWidth = 2.dp)
                    else Text("确认修改", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                }
            }
        }
    }
}

@Composable private fun QqConsentDialog(
    panel: Color,
    ink: Color,
    muted: Color,
    onOpenPolicy: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val dark = LocalCampusDark.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp)
                .campusShadow(CampusElevation.Modal, 28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(panel)
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, RoundedCornerShape(28.dp)) else Modifier
                    }
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("QQ 授权说明", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text(QQ_PRIVACY_SUMMARY, fontSize = 13.5.sp, lineHeight = 20.sp, color = muted)
            TextButton(
                interactionSource = rememberCampusPressSource(),
                onClick = onOpenPolicy,
                contentPadding = PaddingValues(0.dp)
            ) {
                Text("阅读 QQ互联SDK隐私保护声明", color = CampusPalette.glassNavigationAccent(dark))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("暂不同意", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink)
                }
                Box(
                    Modifier.weight(1f).height(46.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF12B7F5))
                        .campusClickable(role = Role.Button, onClick = onConfirm),
                    contentAlignment = Alignment.Center
                ) {
                    Text("同意并继续", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

@Composable private fun BindEmailDialog(
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = if (dark) CampusPalette.darkControl else Color.White
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun submit() {
        val clean = email.trim()
        if (!CamporaCloudCodec.isValidEmail(clean)) { error = "请输入有效的邮箱地址"; return }
        if (password.length !in 8..128) { error = "密码长度需为 8 至 128 位"; return }
        if (password != confirm) { error = "两次输入的密码不一致"; return }
        error = ""
        onConfirm(clean, password)
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp)
                .campusShadow(CampusElevation.Modal, 28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(panel)
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, RoundedCornerShape(28.dp)) else Modifier
                    }
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("绑定邮箱并设置密码", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            Text("绑定后可使用「邮箱或 Campora ID + 密码」登录当前账户。", fontSize = 13.sp, lineHeight = 19.sp, color = muted)
            AccountInputField(email, { email = it; error = "" }, "邮箱地址", "name@example.com", !busy, false, KeyboardType.Email, ImeAction.Next, fill, outline, ink, muted) {}
            AccountInputField(password, { password = it; error = "" }, "设置密码（至少 8 位）", "请输入密码", !busy, true, KeyboardType.Password, ImeAction.Next, fill, outline, ink, muted) {}
            AccountInputField(confirm, { confirm = it; error = "" }, "确认密码", "请再次输入密码", !busy, true, KeyboardType.Password, ImeAction.Done, fill, outline, ink, muted, ::submit)
            if (error.isNotBlank()) Text(error, fontSize = 13.sp, color = CampusDanger)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("取消", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.accent(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = ::submit),
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = CampusPalette.onAccent(dark), strokeWidth = 2.dp)
                    else Text("确认绑定", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                }
            }
        }
    }
}

@Composable internal fun EditNicknameDialog(
    initial: String,
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val dark = LocalCampusDark.current
    val fill = if (dark) CampusPalette.darkControl else Color.White
    var nickname by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }

    fun submit() {
        val clean = nickname.trim()
        if (clean.isEmpty() || clean.length > 64) { error = "昵称不能为空且不超过 64 个字符"; return }
        error = ""
        onConfirm(clean)
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp)
                .campusShadow(CampusElevation.Modal, 28.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(panel)
                .then(
                    CampusPalette.cardBorder(dark).let { stroke ->
                        if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, RoundedCornerShape(28.dp)) else Modifier
                    }
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("修改昵称", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = ink)
            AccountInputField(nickname, { nickname = it; error = "" }, "新昵称", "请输入昵称", !busy, false, KeyboardType.Text, ImeAction.Done, fill, outline, ink, muted, ::submit)
            if (error.isNotBlank()) Text(error, fontSize = 13.sp, color = CampusDanger)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.control(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Text("取消", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                        .background(CampusPalette.accent(dark))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = ::submit),
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = CampusPalette.onAccent(dark), strokeWidth = 2.dp)
                    else Text("保存", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CampusPalette.onAccent(dark))
                }
            }
        }
    }
}

@Composable private fun AccountInputField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    enabled: Boolean,
    password: Boolean,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    fill: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    onAction: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = muted, modifier = Modifier.padding(start = 6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            enabled = enabled,
            placeholder = { Text(placeholder, fontSize = 15.sp, color = muted.copy(alpha = .7f)) },
            modifier = Modifier.fillMaxWidth(),
            textStyle = LocalTextStyle.current.copy(fontSize = 15.5.sp),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = fill,
                unfocusedContainerColor = fill,
                disabledContainerColor = fill,
                focusedBorderColor = ink.copy(alpha = .55f),
                unfocusedBorderColor = outline,
                disabledBorderColor = outline,
                focusedTextColor = ink,
                unfocusedTextColor = ink,
                disabledTextColor = muted,
                cursorColor = ink
            ),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onAction() }, onNext = { onAction() })
        )
    }
}

internal val CampusDanger = Color(0xFFDF3232)

@Composable internal fun AccountActionButton(
    label: String,
    enabled: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val fill = if (destructive) CampusDanger else Color(0xFF12B7F5)
    Box(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .clip(RoundedCornerShape(50))
            .background(if (enabled) fill else fill.copy(alpha = .45f))
            .campusClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable internal fun AccountInfoRow(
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
        Text(value, fontSize = 14.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable internal fun AccountActionValueRow(
    label: String,
    value: String,
    valueColor: Color,
    ink: Color,
    muted: Color,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .settingsRowHeight()
            .campusClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = SettingsCapsule.horizontal, vertical = SettingsCapsule.vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 16.sp, color = if (enabled) ink else ink.copy(alpha = .65f))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            Modifier.weight(1f),
            fontSize = 14.sp,
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showChevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                "操作",
                tint = muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable internal fun AccountActionRow(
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
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            "进入",
            tint = muted,
            modifier = Modifier.size(20.dp)
        )
    }
}
