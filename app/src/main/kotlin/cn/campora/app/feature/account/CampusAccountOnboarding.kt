package cn.campora.app.feature.account

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import cn.campora.app.motion.PageMotion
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import cn.campora.app.R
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
        lightBg = Color(0xFFF2F6FA),
        lightAccent = Color(0xFF2563EB),
        darkBg = Color(0xFF09111B),
        darkAccent = Color(0xFF60A5FA)
    ),
    WelcomePhrase(
        headline = "空教室与校车随手查",
        subtitle = "多校区实时可用，出行更省心",
        lightBg = Color(0xFFF6F3FA),
        lightAccent = Color(0xFF6D5BD0),
        darkBg = Color(0xFF110D1B),
        darkAccent = Color(0xFFA78BFA)
    ),
    WelcomePhrase(
        headline = "作业日程不错过",
        subtitle = "截止提醒、附件查看与本地备份",
        lightBg = Color(0xFFFAF4F0),
        lightAccent = Color(0xFFC25E28),
        darkBg = Color(0xFF18100A),
        darkAccent = Color(0xFFF59E0B)
    )
)

private val QqBrandBlue = Color(0xFF12B7F5)

@Composable
private fun QqSymbolGlyph(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.brand_qq_symbol),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(22.dp)
    )
}

@Composable
private fun AuthCapsuleField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    enabled: Boolean,
    isError: Boolean,
    dark: Boolean,
    outline: Color,
    ink: Color,
    muted: Color,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    onAction: () -> Unit
) {
    val fill = if (dark) CampusPalette.darkControl else Color.White
    val borderColor = when {
        isError -> CampusDanger
        else -> outline
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.padding(start = 20.dp), fontSize = 16.sp, color = muted)
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            enabled = enabled,
            isError = isError,
            placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder, fontSize = 16.sp, color = muted.copy(alpha = 0.65f)) }) else null,
            trailingIcon = trailingIcon,
            modifier = Modifier.fillMaxWidth().settingsRowHeight().semantics { contentDescription = label },
            textStyle = LocalTextStyle.current.copy(fontSize = 16.sp),
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = fill,
                unfocusedContainerColor = fill,
                disabledContainerColor = fill,
                errorContainerColor = fill,
                focusedBorderColor = muted,
                unfocusedBorderColor = borderColor,
                disabledBorderColor = outline,
                errorBorderColor = CampusDanger,
                focusedTextColor = ink,
                unfocusedTextColor = ink,
                disabledTextColor = muted,
                errorTextColor = ink,
                cursorColor = ink
            ),
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onAction() }, onNext = { onAction() })
        )
    }
}

@Composable
private fun AuthStatusHint(message: String, isError: Boolean, accent: Color) {
    val color = if (isError) CampusDanger else accent
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            Modifier.size(16.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.14f))
                .border(1.dp, color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "i",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = color,
                lineHeight = 11.sp
            )
        }
        Text(
            message,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            color = color
        )
    }
}

@Composable
private fun AuthQqBarButton(
    enabled: Boolean = true,
    busy: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        Modifier.schoolAuthButtonSize()
            .clip(RoundedCornerShape(50))
            .background(if (enabled) QqBrandBlue else QqBrandBlue.copy(alpha = 0.55f))
            .campusClickable(enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QqSymbolGlyph()
                CampusCenteredButtonText(
                    "使用 QQ 账户继续",
                    fontSize = SchoolAuthButtonTextSize,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }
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
    ghostOutlined: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val bg = when {
        filled -> ink
        ghostOutlined -> if (dark) CampusPalette.darkBackground else Color.White
        else -> CampusPalette.control(dark)
    }
    val fg = when {
        filled -> CampusPalette.onAccent(dark)
        ghostOutlined -> CampusPalette.muted(dark)
        else -> ink
    }
    val borderColor = when {
        filled -> Color.Transparent
        ghostOutlined -> outline
        else -> CampusPalette.cardBorder(dark)
    }
    Box(
        Modifier.schoolAuthButtonSize()
            .clip(RoundedCornerShape(50))
            .background(if (enabled) bg else bg.copy(alpha = 0.55f))
            .then(if (borderColor.alpha > 0f) Modifier.border(.5.dp, borderColor, RoundedCornerShape(50)) else Modifier)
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
                CampusCenteredButtonText(
                    text,
                    fontSize = SchoolAuthButtonTextSize,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) fg else fg.copy(alpha = 0.55f)
                )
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
    startAtWelcome: Boolean = true,
    onSkip: () -> Unit,
    onAuthenticated: () -> Unit
) {
    CampusAuthFlowHost(
        repo = repo,
        appIcon = appIcon,
        startAtWelcome = startAtWelcome,
        open = open,
        onSkip = onSkip,
        onAuthenticated = onAuthenticated
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CampusAuthFlowHost(
    repo: QqAccountRepository,
    appIcon: AppIconOption,
    startAtWelcome: Boolean,
    open: (String) -> Unit,
    openPrivacy: (() -> Unit)? = null,
    onSkip: (() -> Unit)?,
    onAuthenticated: () -> Unit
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
            // Back gesture on Welcome screen exits the app.
            AuthFlowStep.WELCOME -> activity?.finish()
            AuthFlowStep.EMAIL -> if (startAtWelcome) step = AuthFlowStep.WELCOME else onSkip?.invoke()
            AuthFlowStep.VERIFY_CODE, AuthFlowStep.ENTER_PASSWORD -> {
                password = ""
                code = ""
                step = AuthFlowStep.EMAIL
            }
            AuthFlowStep.SET_PASSWORD -> confirmDiscardSetPassword = true
        }
    }

    BackHandler(enabled = true) { handleBack() }

    val content: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) {
            AuthStepMotionLayers(targetStep = step, bg = bg) { currentStep ->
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
                    val statusMessage = localError.ifBlank { state.message }
                    val statusIsError = localError.isNotBlank() || (
                        state.message.isNotBlank() &&
                            !state.message.contains("正在") &&
                            !state.message.contains("成功") &&
                            !state.message.contains("已发送")
                        )
                    val safeTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
                    val safeBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
                    val topSpace = maxOf(safeTop + 68.dp, MainChromeMetrics.topBlurDp.dp)
                    val scrollState = rememberScrollState()

                    // Scrollable container with Settings-matched top spatial blur; legal footer scrolls with content (never glued above IME).
                    Box(Modifier.fillMaxSize().background(bg).imePadding()) {
                        BoxWithConstraints(
                            Modifier.fillMaxSize()
                                .spatialBlur(1f, top = true, bottomEnabled = false, topHeight = topSpace)
                                .background(bg)
                        ) {
                            val minContentHeight = (maxHeight - topSpace - safeBottom - 36.dp).coerceAtLeast(0.dp)
                            Column(
                                Modifier.fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .padding(
                                        start = 24.dp,
                                        end = 24.dp,
                                        top = topSpace + 12.dp,
                                        bottom = safeBottom + 24.dp
                                    )
                                    .heightIn(min = minContentHeight),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Spacer(Modifier.height(0.dp))
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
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

                                    when (currentStep) {
                                        AuthFlowStep.EMAIL -> {
                                            AuthCapsuleField(
                                                value = email,
                                                onChange = { email = it; localError = "" },
                                                label = "电子邮件",
                                                placeholder = "name@example.com",
                                                enabled = !busy,
                                                isError = statusMessage.isNotBlank() && statusIsError,
                                                dark = dark,
                                                outline = outline,
                                                ink = ink,
                                                muted = muted,
                                                keyboardType = KeyboardType.Email,
                                                imeAction = ImeAction.Done,
                                                onAction = ::submitEmailContinue
                                            )
                                            if (statusMessage.isNotBlank()) {
                                                AuthStatusHint(statusMessage, statusIsError, accent)
                                            }
                                            AuthPillButton(
                                                text = "继续",
                                                filled = true,
                                                dark = dark,
                                                ink = ink,
                                                outline = outline,
                                                busy = busy,
                                                onClick = ::submitEmailContinue
                                            )
                                            if (startAtWelcome && onSkip != null) {
                                                AuthPillButton(
                                                    text = "跳过",
                                                    filled = false,
                                                    dark = dark,
                                                    ink = ink,
                                                    outline = outline,
                                                    enabled = !busy,
                                                    ghostOutlined = true,
                                                    onClick = onSkip
                                                )
                                            }
                                            AuthOrDivider(outline, muted)
                                            AuthQqBarButton(enabled = !busy, onClick = ::triggerQqClick)
                                        }

                                        AuthFlowStep.VERIFY_CODE -> {
                                            AuthCapsuleField(
                                                value = code,
                                                onChange = { raw ->
                                                    code = raw.filter { it.isDigit() }.take(8)
                                                    localError = ""
                                                },
                                                label = "验证码",
                                                placeholder = "请输入 6 位验证码",
                                                enabled = !busy,
                                                isError = statusMessage.isNotBlank() && statusIsError,
                                                dark = dark,
                                                outline = outline,
                                                ink = ink,
                                                muted = muted,
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Done,
                                                trailingIcon = {
                                                    TextButton(
                                                        enabled = !busy && resendSeconds == 0,
                                                        onClick = {
                                                            repo.startEmailAuth(email, preferCode = verifyForLogin) { res ->
                                                                resendSeconds = res.cooldownSeconds
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 14.dp)
                                                    ) {
                                                        Text(
                                                            if (resendSeconds > 0) "${resendSeconds}s" else "重新发送",
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = if (resendSeconds > 0) muted else ink
                                                        )
                                                    }
                                                },
                                                onAction = ::submitCodeContinue
                                            )
                                            if (statusMessage.isNotBlank()) {
                                                AuthStatusHint(statusMessage, statusIsError, accent)
                                            }
                                            AuthPillButton(
                                                text = "继续",
                                                filled = true,
                                                dark = dark,
                                                ink = ink,
                                                outline = outline,
                                                busy = busy,
                                                onClick = ::submitCodeContinue
                                            )
                                            if (startAtWelcome && onSkip != null) {
                                                AuthPillButton(
                                                    text = "跳过",
                                                    filled = false,
                                                    dark = dark,
                                                    ink = ink,
                                                    outline = outline,
                                                    enabled = !busy,
                                                    ghostOutlined = true,
                                                    onClick = onSkip
                                                )
                                            }
                                            AuthOrDivider(outline, muted)
                                            AuthQqBarButton(enabled = !busy, onClick = ::triggerQqClick)
                                        }

                                        AuthFlowStep.SET_PASSWORD -> {
                                            val policy = CamporaCloudCodec.evaluatePassword(password, email)
                                            val matches = password.isNotEmpty() && password == confirmPassword
                                            AuthCapsuleField(
                                                value = password,
                                                onChange = { password = it; localError = "" },
                                                label = "设置密码",
                                                placeholder = "8–64 位，包含两类字符",
                                                enabled = !busy,
                                                isError = statusMessage.isNotBlank() && statusIsError,
                                                dark = dark,
                                                outline = outline,
                                                ink = ink,
                                                muted = muted,
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Next,
                                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                trailingIcon = {
                                                    TextButton(
                                                        onClick = { passwordVisible = !passwordVisible },
                                                        contentPadding = PaddingValues(horizontal = 14.dp)
                                                    ) {
                                                        Text(if (passwordVisible) "隐藏" else "显示", fontSize = 13.sp, color = muted)
                                                    }
                                                },
                                                onAction = {}
                                            )
                                            AuthCapsuleField(
                                                value = confirmPassword,
                                                onChange = { confirmPassword = it; localError = "" },
                                                label = "确认密码",
                                                placeholder = "请再次输入密码",
                                                enabled = !busy,
                                                isError = statusMessage.isNotBlank() && statusIsError,
                                                dark = dark,
                                                outline = outline,
                                                ink = ink,
                                                muted = muted,
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Done,
                                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                onAction = ::submitSetPassword
                                            )
                                            if (statusMessage.isNotBlank()) {
                                                AuthStatusHint(statusMessage, statusIsError, accent)
                                            }
                                            Column(
                                                Modifier.fillMaxWidth()
                                                    .settingsCapsule(panel, outline)
                                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                ghostOutlined = true,
                                                onClick = { confirmSkipPassword = true }
                                            )
                                        }

                                        AuthFlowStep.ENTER_PASSWORD -> {
                                            AuthCapsuleField(
                                                value = password,
                                                onChange = { password = it; localError = "" },
                                                label = "密码",
                                                placeholder = "请输入登录密码",
                                                enabled = !busy,
                                                isError = statusMessage.isNotBlank() && statusIsError,
                                                dark = dark,
                                                outline = outline,
                                                ink = ink,
                                                muted = muted,
                                                keyboardType = KeyboardType.Password,
                                                imeAction = ImeAction.Done,
                                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                trailingIcon = {
                                                    TextButton(
                                                        onClick = { passwordVisible = !passwordVisible },
                                                        contentPadding = PaddingValues(horizontal = 14.dp)
                                                    ) {
                                                        Text(if (passwordVisible) "隐藏" else "显示", fontSize = 13.sp, color = muted)
                                                    }
                                                },
                                                onAction = ::submitLoginPassword
                                            )
                                            if (statusMessage.isNotBlank()) {
                                                AuthStatusHint(statusMessage, statusIsError, accent)
                                            }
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
                                            AuthQqBarButton(enabled = !busy, onClick = ::triggerQqClick)
                                            AuthPillButton(
                                                text = "改用邮箱验证码登录",
                                                filled = false,
                                                dark = dark,
                                                ink = ink,
                                                outline = outline,
                                                enabled = !busy,
                                                ghostOutlined = true,
                                                onClick = {
                                                    repo.startEmailAuth(email, preferCode = true) { res ->
                                                        code = ""
                                                        verifyForLogin = true
                                                        resendSeconds = res.cooldownSeconds
                                                        step = AuthFlowStep.VERIFY_CODE
                                                    }
                                                }
                                            )
                                        }
                                        AuthFlowStep.WELCOME -> Unit
                                    }
                                }
                                Box(Modifier.fillMaxWidth().padding(top = 20.dp)) {
                                    AuthLegalFooter(muted, open)
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = step != AuthFlowStep.WELCOME,
                enter = fadeIn(tween(PageMotion.scannerDurationMs, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(PageMotion.scannerDurationMs, easing = FastOutSlowInEasing))
            ) {
                CampusHeaderBackDisc(dark = dark, ink = ink, onClick = ::handleBack)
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

    Box(
        Modifier.fillMaxSize()
            .background(heroBg)
    ) {
        // Subtle 24dp notebook grid texture
        Canvas(Modifier.fillMaxSize()) {
            val stepPx = 24.dp.toPx()
            val gridColor = if (dark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
            var x = stepPx
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += stepPx
            }
            var y = stepPx
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += stepPx
            }
        }

        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
        ) {
            // Animated typewriter hero area (top half)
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

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = phrase.headline.take(visibleChars),
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = 27.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = heroAccent,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.requiredSize((16.dp * dotPulse))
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

            // Bottom rounded action sheet aligned with Campora design system:
            // Top: QQ Blue Bar | Middle: Email | Bottom: Skip
            val sheetBorder = CampusPalette.cardBorder(dark)
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(panel)
                    .then(
                        if (sheetBorder.alpha > 0f) {
                            Modifier.border(.5.dp, sheetBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        } else {
                            Modifier
                        }
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuthQqBarButton(enabled = !busy, busy = busy, onClick = onQqClick)
                AuthPillButton(
                    text = "使用电子邮件继续",
                    filled = false,
                    dark = dark,
                    ink = ink,
                    outline = outline,
                    enabled = !busy,
                    leadingIcon = {
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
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
                    ghostOutlined = true,
                    onClick = onSkip
                )
            }
        }
    }
}

private fun authStepForward(from: AuthFlowStep, to: AuthFlowStep): Boolean = when {
    from == AuthFlowStep.WELCOME -> true
    to == AuthFlowStep.WELCOME -> false
    from == AuthFlowStep.EMAIL -> true
    to == AuthFlowStep.EMAIL -> false
    from == AuthFlowStep.VERIFY_CODE && to == AuthFlowStep.SET_PASSWORD -> true
    from == AuthFlowStep.SET_PASSWORD && to == AuthFlowStep.VERIFY_CODE -> false
    from == AuthFlowStep.ENTER_PASSWORD && to == AuthFlowStep.VERIFY_CODE -> true
    from == AuthFlowStep.VERIFY_CODE && to == AuthFlowStep.ENTER_PASSWORD -> false
    else -> to.ordinal >= from.ordinal
}

@Composable
private fun AuthStepMotionLayers(
    targetStep: AuthFlowStep,
    bg: Color,
    content: @Composable (AuthFlowStep) -> Unit
) {
    var settledStep by remember { mutableStateOf(targetStep) }
    var activeLeg by remember { mutableStateOf<Pair<AuthFlowStep, AuthFlowStep>?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(targetStep) {
        val from = settledStep
        if (from == targetStep) {
            activeLeg = null
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        try {
            progress.snapTo(0f)
            activeLeg = from to targetStep
            val welcomeTransition = from == AuthFlowStep.WELCOME || targetStep == AuthFlowStep.WELCOME
            progress.animateTo(
                targetValue = 1f,
                animationSpec = if (welcomeTransition) {
                    tween(PageMotion.scannerDurationMs, easing = FastOutSlowInEasing)
                } else {
                    PageMotion.scalar()
                }
            )
        } finally {
            settledStep = targetStep
            activeLeg = null
            progress.snapTo(1f)
        }
    }

    val moving = activeLeg != null || settledStep != targetStep
    val from = activeLeg?.first ?: settledStep
    val to = activeLeg?.second ?: targetStep
    val p = if (activeLeg == null && settledStep != targetStep) 0f else progress.value.coerceIn(0f, 1f)
    val welcomeTransition = moving && (from == AuthFlowStep.WELCOME || to == AuthFlowStep.WELCOME)
    val forward = authStepForward(from, to)

    // Non-welcome transitions carry an opaque backdrop so 50/50 crossfade never leaks Home frames.
    val outerMod = Modifier.fillMaxSize().clipToBounds().then(
        if (!welcomeTransition && from != AuthFlowStep.WELCOME && to != AuthFlowStep.WELCOME) {
            Modifier.background(bg)
        } else {
            Modifier
        }
    )

    Box(outerMod) {
        if (!moving || from == to) {
            key(settledStep) {
                Box(Modifier.fillMaxSize()) { content(settledStep) }
            }
        } else if (welcomeTransition) {
            // Welcome exception: Welcome stays completely stationary (offset = 0, alpha = 1) with fade-only overlay.
            val otherStep = if (to == AuthFlowStep.WELCOME) from else to
            val otherAlpha = if (to == AuthFlowStep.WELCOME) 1f - p else p
            key(AuthFlowStep.WELCOME) {
                Box(Modifier.fillMaxSize().zIndex(0f)) {
                    content(AuthFlowStep.WELCOME)
                }
            }
            key(otherStep) {
                Box(
                    Modifier.fillMaxSize()
                        .zIndex(1f)
                        .graphicsLayer { alpha = otherAlpha }
                ) {
                    content(otherStep)
                }
            }
        } else {
            // Unified CampusMotion (PageMotion) 5% horizontal slide + 50/50 fade-through.
            listOf(from, to).forEach { layer ->
                key(layer) {
                    val isTo = layer == to
                    val upper = if (forward) isTo else !isTo
                    Box(
                        Modifier.fillMaxSize()
                            .zIndex(if (upper) 1f else 0f)
                            .graphicsLayer {
                                val offsetFraction = if (upper) {
                                    if (forward) 1f - p else p
                                } else {
                                    if (forward) -p else p - 1f
                                }
                                translationX = size.width * PageMotion.distance * offsetFraction
                                alpha = if (isTo) PageMotion.incomingAlpha(p) else PageMotion.outgoingAlpha(p)
                            }
                            .background(bg)
                    ) {
                        content(layer)
                    }
                }
            }
        }
    }
}
