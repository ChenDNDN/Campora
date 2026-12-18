package cn.campora.app.feature.account

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.school.SchoolConfirmationCard

internal enum class AuthFlowStep {
    WELCOME,
    EMAIL,
    VERIFY_CODE,
    SET_PASSWORD,
    ENTER_PASSWORD
}

private data class WelcomePhrase(
    val headline: String,
    val subtitle: String,
    val lightBg: Color,
    val lightAccent: Color,
    val darkBg: Color,
    val darkAccent: Color
)

private val welcomePhrases = listOf(
    WelcomePhrase(
        headline = "欢迎来到 Campora",
        subtitle = "原生极简校园助手",
        lightBg = Color(0xFFF3F7F5),
        lightAccent = Color(0xFF0E4F43),
        darkBg = Color(0xFF071310),
        darkAccent = Color(0xFF2EC492)
    ),
    WelcomePhrase(
        headline = "教务课表一键同步",
        subtitle = "单屏全显，课前准时提醒",
        lightBg = Color(0xFFF2F5FA),
        lightAccent = Color(0xFF1D4ED8),
        darkBg = Color(0xFF090E1A),
        darkAccent = Color(0xFF60A5FA)
    ),
    WelcomePhrase(
        headline = "空教室与校车随手查",
        subtitle = "多校区实时可用，出行更省心",
        lightBg = Color(0xFFFAF6F0),
        lightAccent = Color(0xFFB45309),
        darkBg = Color(0xFF140F07),
        darkAccent = Color(0xFFFBBF24)
    ),
    WelcomePhrase(
        headline = "课程作业与日程不错过",
        subtitle = "截止提醒、附件查看与本地备份",
        lightBg = Color(0xFFF7F2FA),
        lightAccent = Color(0xFF6D28D9),
        darkBg = Color(0xFF110A19),
        darkAccent = Color(0xFFA78BFA)
    )
)

@Composable
private fun QqPenguinGlyph(modifier: Modifier = Modifier, tint: Color) {
    Canvas(modifier.size(19.dp)) {
        val w = size.width
        val h = size.height
        // Head & body silhouette
        drawOval(
            color = tint,
            topLeft = Offset(w * 0.24f, h * 0.08f),
            size = Size(w * 0.52f, h * 0.44f)
        )
        drawOval(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.36f),
            size = Size(w * 0.68f, h * 0.54f)
        )
        // Classic scarf accent
        val scarf = Path().apply {
            moveTo(w * 0.22f, h * 0.42f)
            lineTo(w * 0.78f, h * 0.42f)
            lineTo(w * 0.74f, h * 0.51f)
            lineTo(w * 0.26f, h * 0.51f)
            close()
        }
        drawPath(scarf, Color(0xFFE53935))
        // White belly highlight
        drawOval(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(w * 0.30f, h * 0.52f),
            size = Size(w * 0.40f, h * 0.33f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthTopLeftBackButton(
    dark: Boolean,
    ink: Color,
    onClick: () -> Unit
) {
    val fill = if (dark) CampusPalette.darkCard else CampusPalette.lightCard
    val border = CampusPalette.cardBorder(dark)
    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .height(68.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Box(
            Modifier.size(CampusHeaderButtonSize)
                .align(Alignment.TopStart)
                .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, CampusHeaderButtonSize / 2, strength = .85f) else Modifier)
                .clip(CircleShape)
                .background(fill)
                .then(if (border.alpha > 0f) Modifier.border(.5.dp, border, CircleShape) else Modifier)
                .campusClickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "返回" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = ink,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun AuthPillButton(
    text: String,
    filled: Boolean,
    dark: Boolean,
    ink: Color,
    outline: Color,
    enabled: Boolean = true,
    busy: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val bg = if (filled) ink else Color.Transparent
    val fg = if (filled) CampusPalette.onAccent(dark) else ink
    val borderMod = if (filled) Modifier else Modifier.border(1.dp, outline.copy(alpha = if (dark) 0.55f else 0.75f), RoundedCornerShape(50))
    Box(
        Modifier.fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) bg else bg.copy(alpha = 0.55f))
            .then(borderMod)
            .campusClickable(enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = fg, strokeWidth = 2.dp)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                leadingIcon?.invoke()
                CampusCenteredButtonText(text, color = if (enabled) fg else fg.copy(alpha = 0.55f))
            }
        }
    }
}

@Composable
private fun AuthOrDivider(outline: Color, muted: Color) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(Modifier.weight(1f), thickness = .6.dp, color = outline)
        Text("或", fontSize = 12.5.sp, color = muted)
        HorizontalDivider(Modifier.weight(1f), thickness = .6.dp, color = outline)
    }
}

@Composable
private fun AuthLegalFooter(
    muted: Color,
    open: (String) -> Unit
) {
    val text = remember(muted) {
        buildAnnotatedString {
            withLink(
                LinkAnnotation.Clickable(
                    tag = "terms",
                    styles = TextLinkStyles(SpanStyle(color = muted, textDecoration = TextDecoration.Underline))
                ) { open("https://campora.cn/terms") }
            ) { append("使用条款") }
            append("  ·  ")
            withLink(
                LinkAnnotation.Clickable(
                    tag = "privacy",
                    styles = TextLinkStyles(SpanStyle(color = muted, textDecoration = TextDecoration.Underline))
                ) { open("https://campora.cn/privacy") }
            ) { append("隐私政策") }
        }
    }
    Text(
        text = text,
        fontSize = 12.5.sp,
        color = muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    )
}

/**
 * Full-screen onboarding & multi-step authentication flow inspired by ChatGPT Android:
 * Welcome (animated hero + bottom sheet: QQ / Email / Skip) ->
 * Email -> Verification Code (new / passwordless) or Password (existing) -> Set Password (optional skip).
 */
@Composable
internal fun CampusAccountOnboardingScreen(
    repo: QqAccountRepository,
    appIcon: AppIconOption,
    open: (String) -> Unit,
    onSkip: () -> Unit,
    onAuthenticated: () -> Unit
) {
    CampusAuthFlowHost(
        repo = repo,
        appIcon = appIcon,
        startAtWelcome = true,
        open = open,
        onSkip = onSkip,
        onAuthenticated = onAuthenticated
    )
}

/** Shared Email / Code / Password / QQ authentication flow used both in onboarding and Account & Security. */
@Composable
internal fun CampusAccountAuthPanel(
    repo: QqAccountRepository,
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    open: (String) -> Unit,
    openPrivacy: (() -> Unit)? = null,
    appIcon: AppIconOption = AppIconOption.DARK,
    onAuthenticated: () -> Unit = {}
) {
    CampusAuthFlowHost(
        repo = repo,
        appIcon = appIcon,
        startAtWelcome = false,
        open = open,
        openPrivacy = openPrivacy,
        onSkip = null,
        onAuthenticated = onAuthenticated,
        embedded = true
    )
}

@Composable
private fun CampusAuthFlowHost(
    repo: QqAccountRepository,
    appIcon: AppIconOption,
    startAtWelcome: Boolean,
    open: (String) -> Unit,
    openPrivacy: (() -> Unit)? = null,
    onSkip: (() -> Unit)?,
    onAuthenticated: () -> Unit,
    embedded: Boolean = false
) {
    val state by repo.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val dark = LocalCampusDark.current
    val bg = CampusPalette.background(dark)
    val panel = CampusPalette.panel(dark)
    val outline = CampusPalette.divider(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val accent = CampusPalette.glassNavigationAccent(dark)
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    var step by rememberSaveable { mutableStateOf(if (startAtWelcome) AuthFlowStep.WELCOME else AuthFlowStep.EMAIL) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var verifyForLogin by rememberSaveable { mutableStateOf(false) }
    var signupToken by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }
    var resendSeconds by rememberSaveable { mutableIntStateOf(0) }

    var showQqConsent by remember { mutableStateOf(false) }
    var confirmDiscardSetPassword by remember { mutableStateOf(false) }
    var confirmSkipPassword by remember { mutableStateOf(false) }

    val busy = state.busy || state.cloudBusy

    LaunchedEffect(state.profile) {
        if (state.profile != null) {
            password = ""
            confirmPassword = ""
            code = ""
            signupToken = ""
            onAuthenticated()
        }
    }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1_000L)
            resendSeconds -= 1
        }
    }

    fun triggerQqClick() {
        if (busy) return
        localError = ""
        focus.clearFocus()
        keyboard?.hide()
        showQqConsent = true
    }

    fun submitEmailContinue() {
        if (busy) return
        localError = ""
        val clean = email.trim().lowercase()
        if (!CamporaCloudCodec.isValidEmail(clean)) {
            localError = "请输入有效的电子邮件地址"
            return
        }
        email = clean
        focus.clearFocus()
        keyboard?.hide()
        repo.startEmailAuth(clean) { res ->
            when (res.mode) {
                EmailAuthStartMode.PASSWORD -> {
                    password = ""
                    step = AuthFlowStep.ENTER_PASSWORD
                }
                EmailAuthStartMode.VERIFY_REGISTER -> {
                    code = ""
                    verifyForLogin = false
                    resendSeconds = res.cooldownSeconds
                    step = AuthFlowStep.VERIFY_CODE
                }
                EmailAuthStartMode.VERIFY_LOGIN -> {
                    code = ""
                    verifyForLogin = true
                    resendSeconds = res.cooldownSeconds
                    step = AuthFlowStep.VERIFY_CODE
                }
            }
        }
    }

    fun submitCodeContinue() {
        if (busy) return
        localError = ""
        val cleanCode = code.trim()
        if (cleanCode.length < 4) {
            localError = "请输入收件箱中的验证码"
            return
        }
        focus.clearFocus()
        keyboard?.hide()
        repo.verifyEmailCode(
            email = email,
            code = cleanCode,
            onVerifiedLogin = onAuthenticated,
            onRequireSetPassword = { verifiedEmail, token ->
                email = verifiedEmail
                signupToken = token
                password = ""
                confirmPassword = ""
                step = AuthFlowStep.SET_PASSWORD
            }
        )
    }

    fun submitSetPassword() {
        if (busy) return
        localError = ""
        val policy = CamporaCloudCodec.evaluatePassword(password, email)
        if (!policy.ok) {
            localError = when {
                !policy.validLength -> "密码长度需为 8 至 64 位"
                !policy.hasTwoCategories -> "密码需至少包含字母、数字、符号中的两种"
                else -> "密码过于简单或与邮箱相同，请换一个"
            }
            return
        }
        if (password != confirmPassword) {
            localError = "两次输入的密码不一致"
            return
        }
        focus.clearFocus()
        keyboard?.hide()
        repo.completeEmailSignup(email, signupToken, password) {
            password = ""
            confirmPassword = ""
            signupToken = ""
            onAuthenticated()
        }
    }

    fun submitLoginPassword() {
        if (busy) return
        localError = ""
        if (password.isEmpty()) {
            localError = "请输入密码"
            return
        }
        focus.clearFocus()
        keyboard?.hide()
        repo.loginWithEmail(email, password) {
            password = ""
            onAuthenticated()
        }
    }

    fun handleBack() {
        localError = ""
        when (step) {
            AuthFlowStep.WELCOME -> onSkip?.invoke()
            AuthFlowStep.EMAIL -> if (startAtWelcome) step = AuthFlowStep.WELCOME else onSkip?.invoke()
            AuthFlowStep.VERIFY_CODE, AuthFlowStep.ENTER_PASSWORD -> {
                password = ""
                code = ""
                step = AuthFlowStep.EMAIL
            }
            AuthFlowStep.SET_PASSWORD -> confirmDiscardSetPassword = true
        }
    }

    if (!embedded) {
        BackHandler(enabled = true) { handleBack() }
    } else if (step != AuthFlowStep.EMAIL) {
        BackHandler(enabled = true) { handleBack() }
    }

    val content: @Composable () -> Unit = {
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "authStep"
        ) { currentStep ->
            if (currentStep == AuthFlowStep.WELCOME) {
                WelcomeAnimatedScreen(
                    appIcon = appIcon,
                    dark = dark,
                    panel = panel,
                    outline = outline,
                    ink = ink,
                    muted = muted,
                    busy = busy,
                    onQqClick = ::triggerQqClick,
                    onEmailClick = { localError = ""; step = AuthFlowStep.EMAIL },
                    onSkip = { onSkip?.invoke() }
                )
            } else {
                val fieldShape = RoundedCornerShape(14.dp)
                val statusMessage = localError.ifBlank { state.message }
                val statusIsError = localError.isNotBlank() || (
                    state.message.isNotBlank() &&
                        !state.message.contains("正在") &&
                        !state.message.contains("成功") &&
                        !state.message.contains("已发送")
                    )

                Box(
                    if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize().background(bg).imePadding()
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .then(if (!embedded) Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding() else Modifier)
                            .padding(horizontal = if (embedded) 0.dp else 24.dp)
                            .padding(top = if (embedded) 6.dp else 78.dp, bottom = if (embedded) 8.dp else 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(appIcon.artworkRes),
                            contentDescription = "Campora 图标",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(.5.dp, outline, RoundedCornerShape(14.dp))
                        )

                        val headingText = when (currentStep) {
                            AuthFlowStep.EMAIL -> "登录或注册"
                            AuthFlowStep.VERIFY_CODE -> "查看你的收件箱"
                            AuthFlowStep.SET_PASSWORD -> "设置密码"
                            AuthFlowStep.ENTER_PASSWORD -> "输入密码"
                            AuthFlowStep.WELCOME -> ""
                        }
                        val subText = when (currentStep) {
                            AuthFlowStep.EMAIL -> "输入电子邮件地址即可登录或生成专属 Campora ID，支持与 QQ 随时绑定。"
                            AuthFlowStep.VERIFY_CODE -> "输入我们刚刚向 $email 发送的验证码。"
                            AuthFlowStep.SET_PASSWORD -> "为 $email 设置安全密码，保护你的 Campora ID。"
                            AuthFlowStep.ENTER_PASSWORD -> "请输入 $email 对应的登录密码。"
                            AuthFlowStep.WELCOME -> ""
                        }
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                headingText,
                                fontSize = 25.sp,
                                lineHeight = 31.sp,
                                fontWeight = FontWeight.Bold,
                                color = ink,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                subText,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }

                        if (statusMessage.isNotBlank()) {
                            Text(
                                statusMessage,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = if (statusIsError) CampusDanger else accent,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                            )
                        }

                        when (currentStep) {
                            AuthFlowStep.EMAIL -> {
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it; localError = "" },
                                    label = { Text("电子邮件") },
                                    placeholder = { Text("name@example.com") },
                                    singleLine = true,
                                    enabled = !busy,
                                    shape = fieldShape,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submitEmailContinue() }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                AuthPillButton(
                                    text = "继续",
                                    filled = true,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    busy = busy,
                                    onClick = ::submitEmailContinue
                                )
                                if (onSkip != null) {
                                    AuthPillButton(
                                        text = "跳过",
                                        filled = false,
                                        dark = dark,
                                        ink = ink,
                                        outline = outline,
                                        enabled = !busy,
                                        onClick = onSkip
                                    )
                                }
                                AuthOrDivider(outline, muted)
                                AuthPillButton(
                                    text = "使用 QQ 账户继续",
                                    filled = false,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    enabled = !busy,
                                    leadingIcon = { QqPenguinGlyph(tint = ink) },
                                    onClick = ::triggerQqClick
                                )
                                AuthLegalFooter(muted, open)
                            }

                            AuthFlowStep.VERIFY_CODE -> {
                                OutlinedTextField(
                                    value = code,
                                    onValueChange = { raw ->
                                        code = raw.filter { it.isDigit() }.take(8)
                                        localError = ""
                                    },
                                    label = { Text("验证码") },
                                    singleLine = true,
                                    enabled = !busy,
                                    shape = fieldShape,
                                    trailingIcon = {
                                        TextButton(
                                            enabled = !busy && resendSeconds == 0,
                                            onClick = {
                                                repo.startEmailAuth(email, preferCode = verifyForLogin) { res ->
                                                    resendSeconds = res.cooldownSeconds
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                if (resendSeconds > 0) "${resendSeconds}s" else "重新发送",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (resendSeconds > 0) muted else ink
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submitCodeContinue() }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                AuthPillButton(
                                    text = "继续",
                                    filled = true,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    busy = busy,
                                    onClick = ::submitCodeContinue
                                )
                                if (onSkip != null) {
                                    AuthPillButton(
                                        text = "跳过",
                                        filled = false,
                                        dark = dark,
                                        ink = ink,
                                        outline = outline,
                                        enabled = !busy,
                                        onClick = onSkip
                                    )
                                }
                                AuthOrDivider(outline, muted)
                                AuthPillButton(
                                    text = "使用 QQ 账户继续",
                                    filled = false,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    enabled = !busy,
                                    leadingIcon = { QqPenguinGlyph(tint = ink) },
                                    onClick = ::triggerQqClick
                                )
                                AuthLegalFooter(muted, open)
                            }

                            AuthFlowStep.SET_PASSWORD -> {
                                val policy = CamporaCloudCodec.evaluatePassword(password, email)
                                val matches = password.isNotEmpty() && password == confirmPassword
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it; localError = "" },
                                    label = { Text("设置密码") },
                                    singleLine = true,
                                    enabled = !busy,
                                    shape = fieldShape,
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Text(if (passwordVisible) "隐藏" else "显示", fontSize = 12.5.sp, color = muted)
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it; localError = "" },
                                    label = { Text("确认密码") },
                                    singleLine = true,
                                    enabled = !busy,
                                    shape = fieldShape,
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitSetPassword() }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Column(
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(panel)
                                        .border(.5.dp, outline, RoundedCornerShape(14.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    PasswordRuleLine("8 至 64 位字符", policy.validLength, accent, muted)
                                    PasswordRuleLine("包含字母、数字、符号中的至少 2 种", policy.hasTwoCategories, accent, muted)
                                    PasswordRuleLine("非弱密码或与邮箱相同", policy.notWeakOrEmail && password.isNotEmpty(), accent, muted)
                                    PasswordRuleLine("两次输入密码一致", matches, accent, muted)
                                }
                                AuthPillButton(
                                    text = "注册账户",
                                    filled = true,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    enabled = policy.ok && matches,
                                    busy = busy,
                                    onClick = ::submitSetPassword
                                )
                                AuthOrDivider(outline, muted)
                                AuthPillButton(
                                    text = "稍后设置密码",
                                    filled = false,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    enabled = !busy,
                                    onClick = { confirmSkipPassword = true }
                                )
                            }

                            AuthFlowStep.ENTER_PASSWORD -> {
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it; localError = "" },
                                    label = { Text("密码") },
                                    singleLine = true,
                                    enabled = !busy,
                                    shape = fieldShape,
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Text(if (passwordVisible) "隐藏" else "显示", fontSize = 12.5.sp, color = muted)
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitLoginPassword() }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                AuthPillButton(
                                    text = "登录",
                                    filled = true,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    busy = busy,
                                    onClick = ::submitLoginPassword
                                )
                                AuthOrDivider(outline, muted)
                                AuthPillButton(
                                    text = "使用 QQ 账户继续",
                                    filled = false,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    enabled = !busy,
                                    leadingIcon = { QqPenguinGlyph(tint = ink) },
                                    onClick = ::triggerQqClick
                                )
                                AuthPillButton(
                                    text = "改用邮箱验证码登录",
                                    filled = false,
                                    dark = dark,
                                    ink = ink,
                                    outline = outline,
                                    enabled = !busy,
                                    onClick = {
                                        repo.startEmailAuth(email, preferCode = true) { res ->
                                            code = ""
                                            verifyForLogin = true
                                            resendSeconds = res.cooldownSeconds
                                            step = AuthFlowStep.VERIFY_CODE
                                        }
                                    }
                                )
                                AuthLegalFooter(muted, open)
                            }
                            AuthFlowStep.WELCOME -> Unit
                        }
                    }

                    if (!embedded) {
                        AuthTopLeftBackButton(dark = dark, ink = ink, onClick = ::handleBack)
                    } else if (currentStep != AuthFlowStep.EMAIL) {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = ::handleBack, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = ink, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("上一步", fontSize = 13.5.sp, color = ink)
                            }
                        }
                    }
                }
            }
        }
    }

    content()

    if (showQqConsent) {
        QqConsentDialog(
            panel = panel,
            ink = ink,
            muted = muted,
            onOpenPolicy = { openPrivacy?.invoke() ?: open(QQ_PRIVACY_URL) },
            onDismiss = { showQqConsent = false },
            onConfirm = {
                showQqConsent = false
                repo.grantConsent {
                    activity?.let(repo::login) ?: Unit
                }
            }
        )
    }

    if (confirmDiscardSetPassword) {
        SchoolConfirmationCard(
            title = "此时退出不会保存进度",
            message = "返回后当前邮箱验证进度将被放弃，下次需重新获取验证码。",
            confirmLabel = "确定退出",
            panel = panel,
            ink = ink,
            muted = muted,
            confirmInk = CampusDanger,
            onDismiss = { confirmDiscardSetPassword = false },
            onConfirm = {
                confirmDiscardSetPassword = false
                password = ""
                confirmPassword = ""
                signupToken = ""
                step = AuthFlowStep.EMAIL
            }
        )
    }

    if (confirmSkipPassword) {
        SchoolConfirmationCard(
            title = "稍后设置密码？",
            message = "将立即为你生成 Campora ID 并登录；后续可在「我的 → 账户与安全」随时设置密码，下次使用邮箱登录时可通过验证码验证。",
            confirmLabel = "确认注册",
            panel = panel,
            ink = ink,
            muted = muted,
            confirmInk = ink,
            onDismiss = { confirmSkipPassword = false },
            onConfirm = {
                confirmSkipPassword = false
                repo.completeEmailSignup(email, signupToken, "") {
                    password = ""
                    confirmPassword = ""
                    signupToken = ""
                    onAuthenticated()
                }
            }
        )
    }
}

@Composable
private fun PasswordRuleLine(label: String, met: Boolean, accent: Color, muted: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            Icons.Default.Check,
            contentDescription = null,
            tint = if (met) accent else muted.copy(alpha = 0.45f),
            modifier = Modifier.size(14.dp)
        )
        Text(
            label,
            fontSize = 12.sp,
            color = if (met) accent else muted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeAnimatedScreen(
    appIcon: AppIconOption,
    dark: Boolean,
    panel: Color,
    outline: Color,
    ink: Color,
    muted: Color,
    busy: Boolean,
    onQqClick: () -> Unit,
    onEmailClick: () -> Unit,
    onSkip: () -> Unit
) {
    var phraseIndex by remember { mutableIntStateOf(0) }
    var visibleChars by remember { mutableIntStateOf(0) }
    val phrase = welcomePhrases[phraseIndex]
    val onTypeTick = rememberCampusTickFeedback()

    LaunchedEffect(phraseIndex) {
        visibleChars = 0
        val target = phrase.headline.length
        for (i in 1..target) {
            delay(72L)
            visibleChars = i
            onTypeTick()
        }
        delay(2_200L)
        for (i in (target - 1) downTo 0) {
            delay(32L)
            visibleChars = i
        }
        delay(180L)
        phraseIndex = (phraseIndex + 1) % welcomePhrases.size
    }

    val heroBg by animateColorAsState(
        targetValue = if (dark) phrase.darkBg else phrase.lightBg,
        animationSpec = tween(700),
        label = "welcomeBg"
    )
    val heroAccent by animateColorAsState(
        targetValue = if (dark) phrase.darkAccent else phrase.lightAccent,
        animationSpec = tween(700),
        label = "welcomeAccent"
    )
    val dotPulse by rememberInfiniteTransition(label = "dotPulse").animateFloat(
        initialValue = 0.85f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "dotScale"
    )

    Column(
        Modifier.fillMaxSize()
            .background(heroBg)
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
    ) {
        // Animated typewriter hero area (top half, matching reference GIF)
        Column(
            Modifier.weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 18.dp)
            ) {
                Image(
                    painter = painterResource(appIcon.artworkRes),
                    contentDescription = "Campora",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .border(.5.dp, outline, RoundedCornerShape(11.dp))
                )
                Text(
                    "Campora",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = heroAccent
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = phrase.headline.take(visibleChars),
                    fontSize = 31.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    color = heroAccent
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size((18.dp * dotPulse))
                        .clip(CircleShape)
                        .background(heroAccent)
                )
            }
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = phrase.subtitle,
                transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(250)) },
                label = "welcomeSub"
            ) { sub ->
                Text(
                    sub,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = heroAccent.copy(alpha = 0.78f)
                )
            }
        }

        // Bottom rounded action sheet matching the exact 3-button layout requested:
        // Top: QQ | Middle: Email | Bottom: Skip
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(panel)
                .border(
                    width = .5.dp,
                    color = outline,
                    shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AuthPillButton(
                text = "使用 QQ 账户继续",
                filled = true,
                dark = dark,
                ink = ink,
                outline = outline,
                enabled = !busy,
                busy = busy,
                leadingIcon = {
                    QqPenguinGlyph(tint = CampusPalette.onAccent(dark))
                },
                onClick = onQqClick
            )
            AuthPillButton(
                text = "使用电子邮件继续",
                filled = false,
                dark = dark,
                ink = ink,
                outline = outline,
                enabled = !busy,
                leadingIcon = {
                    Icon(Icons.Outlined.Email, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
                },
                onClick = onEmailClick
            )
            AuthPillButton(
                text = "跳过",
                filled = false,
                dark = dark,
                ink = ink,
                outline = outline,
                enabled = !busy,
                onClick = onSkip
            )
        }
    }
}
