package cn.campora.app.feature.account

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.campora.app.data.*
import cn.campora.app.design.*
import cn.campora.app.motion.PageMotion
import cn.campora.app.school.SchoolConfirmationCard
import kotlinx.coroutines.delay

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
    showTopBackButton: Boolean = true,
    active: Boolean = true,
    onRegisterBackHandler: ((() -> Unit) -> Unit)? = null,
    onStepChange: ((AuthFlowStep) -> Unit)? = null,
    onWelcomeFormProgress: ((Float) -> Unit)? = null,
    onHoldForSuccess: ((Boolean) -> Unit)? = null,
    onSkip: () -> Unit,
    onAuthenticated: () -> Unit
) {
    CampusAuthFlowHost(
        repo = repo,
        appIcon = appIcon,
        startAtWelcome = startAtWelcome,
        showTopBackButton = showTopBackButton,
        active = active,
        onRegisterBackHandler = onRegisterBackHandler,
        onStepChange = onStepChange,
        onWelcomeFormProgress = onWelcomeFormProgress,
        onHoldForSuccess = onHoldForSuccess,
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
    showTopBackButton: Boolean,
    active: Boolean = true,
    onRegisterBackHandler: ((() -> Unit) -> Unit)? = null,
    onStepChange: ((AuthFlowStep) -> Unit)? = null,
    onWelcomeFormProgress: ((Float) -> Unit)? = null,
    onHoldForSuccess: ((Boolean) -> Unit)? = null,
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
    val accent = CampusPalette.link(dark)
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val confirmPasswordFocus = remember { FocusRequester() }
    val welcomeTypewriterState = remember { WelcomeTypewriterState() }

    var step by rememberSaveable { mutableStateOf(if (startAtWelcome) AuthFlowStep.WELCOME else AuthFlowStep.EMAIL) }
    var verifyReturnStep by rememberSaveable { mutableStateOf(AuthFlowStep.EMAIL) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var verifyForLogin by rememberSaveable { mutableStateOf(false) }
    var signupToken by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    // Reset password visibility every time the user leaves or enters a password step.
    var loginPasswordVisible by remember(step) { mutableStateOf(false) }
    var setPasswordVisible by remember(step) { mutableStateOf(false) }
    var confirmPasswordVisible by remember(step) { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }
    var resendSeconds by rememberSaveable { mutableIntStateOf(0) }
    // Guards async callbacks so returning/cancelling cannot re-open a step the user already left.
    var authAttemptGen by remember { mutableIntStateOf(0) }

    var showQqConsent by remember { mutableStateOf(false) }
    var qqAuthStarted by remember { mutableStateOf(false) }
    var qqSucceeded by remember { mutableStateOf(false) }
    var qqFailed by remember { mutableStateOf(false) }
    var emailAuthStarted by remember { mutableStateOf(false) }
    var emailSucceeded by remember { mutableStateOf(false) }
    var emailFailed by remember { mutableStateOf(false) }
    var confirmDiscardSetPassword by remember { mutableStateOf(false) }
    var confirmSkipPassword by remember { mutableStateOf(false) }

    val qqBusy = state.busy
    val emailBusy = state.cloudBusy
    val busy = qqBusy || emailBusy || qqSucceeded || qqFailed || emailSucceeded || emailFailed

    LaunchedEffect(state.profile) {
        if (state.profile != null) {
            password = ""
            confirmPassword = ""
            code = ""
            signupToken = ""
            when {
                emailAuthStarted -> emailSucceeded = true
                qqAuthStarted -> qqSucceeded = true
                !qqSucceeded && !emailSucceeded -> {
                    onHoldForSuccess?.invoke(false)
                    onAuthenticated()
                }
            }
        }
    }

    // Separate effect keyed only on qqSucceeded/emailSucceeded so state.busy changes never cancel the 700ms hold (360ms draw + 340ms hold).
    LaunchedEffect(qqSucceeded, emailSucceeded) {
        if (qqSucceeded || emailSucceeded) {
            delay(700L)
            onHoldForSuccess?.invoke(false)
            onAuthenticated()
        }
    }

    LaunchedEffect(state.cloudBusy, state.profile) {
        if (emailAuthStarted && !state.cloudBusy && state.profile == null && !emailSucceeded) {
            emailAuthStarted = false
            if (state.message.isNotBlank()) {
                emailFailed = true
            } else {
                onHoldForSuccess?.invoke(false)
            }
        }
    }

    LaunchedEffect(emailFailed) {
        if (emailFailed) {
            delay(950L)
            emailFailed = false
            onHoldForSuccess?.invoke(false)
        }
    }

    LaunchedEffect(state.busy, state.profile) {
        if (qqAuthStarted && !state.busy && state.profile == null && !qqSucceeded) {
            qqAuthStarted = false
            val isCancel = state.message.contains("取消")
            if (!isCancel && state.message.isNotBlank()) {
                qqFailed = true
            } else {
                onHoldForSuccess?.invoke(false)
            }
        }
    }

    LaunchedEffect(qqFailed) {
        if (qqFailed) {
            // 360ms circle-to-X draw + damped shake + hold before returning calmly to idle.
            delay(950L)
            qqFailed = false
            onHoldForSuccess?.invoke(false)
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
        val gen = ++authAttemptGen
        repo.startEmailAuth(clean) { res ->
            if (!active || gen != authAttemptGen || step != AuthFlowStep.EMAIL) return@startEmailAuth
            when (res.mode) {
                EmailAuthStartMode.PASSWORD -> {
                    password = ""
                    step = AuthFlowStep.ENTER_PASSWORD
                }
                EmailAuthStartMode.VERIFY_REGISTER -> {
                    code = ""
                    verifyForLogin = false
                    verifyReturnStep = AuthFlowStep.EMAIL
                    resendSeconds = res.cooldownSeconds
                    step = AuthFlowStep.VERIFY_CODE
                }
                EmailAuthStartMode.VERIFY_LOGIN -> {
                    code = ""
                    verifyForLogin = true
                    verifyReturnStep = AuthFlowStep.EMAIL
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
        val gen = ++authAttemptGen
        repo.verifyEmailCode(
            email = email,
            code = cleanCode,
            onVerifiedLogin = {
                if (active && gen == authAttemptGen) onAuthenticated()
            },
            onRequireSetPassword = { verifiedEmail, token ->
                if (!active || gen != authAttemptGen || step != AuthFlowStep.VERIFY_CODE) return@verifyEmailCode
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
                !policy.hasTwoCategories -> "密码需至少包含字母、数字、符号中的 2 种"
                else -> "不能为常见弱密码或与邮箱相同"
            }
            return
        }
        if (password != confirmPassword) {
            localError = "两次输入的密码不一致"
            return
        }
        focus.clearFocus()
        keyboard?.hide()
        val gen = ++authAttemptGen
        emailAuthStarted = true
        emailSucceeded = false
        emailFailed = false
        onHoldForSuccess?.invoke(true)
        repo.completeEmailSignup(email, signupToken, password) {
            if (!active || gen != authAttemptGen) return@completeEmailSignup
            password = ""
            confirmPassword = ""
            signupToken = ""
            emailSucceeded = true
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
        val gen = ++authAttemptGen
        emailAuthStarted = true
        emailSucceeded = false
        emailFailed = false
        onHoldForSuccess?.invoke(true)
        repo.loginWithEmail(email, password) {
            if (!active || gen != authAttemptGen) return@loginWithEmail
            password = ""
            emailSucceeded = true
        }
    }

    fun handleBack() {
        authAttemptGen++
        localError = ""
        focus.clearFocus()
        keyboard?.hide()
        when (step) {
            AuthFlowStep.WELCOME -> activity?.finish()
            AuthFlowStep.EMAIL -> if (startAtWelcome) step = AuthFlowStep.WELCOME else onSkip?.invoke()
            AuthFlowStep.VERIFY_CODE -> {
                code = ""
                step = verifyReturnStep
            }
            AuthFlowStep.ENTER_PASSWORD -> {
                password = ""
                step = AuthFlowStep.EMAIL
            }
            AuthFlowStep.SET_PASSWORD -> confirmDiscardSetPassword = true
        }
    }

    BackHandler(enabled = active) { handleBack() }
    SideEffect { onRegisterBackHandler?.invoke(::handleBack) }
    LaunchedEffect(step) { onStepChange?.invoke(step) }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().blockChromeTouches())
        AuthStepMotionLayers(
            targetStep = step,
            bg = bg,
            onWelcomeFormProgress = onWelcomeFormProgress
        ) { currentStep ->
            if (currentStep == AuthFlowStep.WELCOME) {
                WelcomeAnimatedScreen(
                    appIcon = appIcon,
                    dark = dark,
                    panel = panel,
                    qqBusy = qqBusy,
                    qqSucceeded = qqSucceeded,
                    qqFailed = qqFailed,
                    emailBusy = emailBusy,
                    active = (step == AuthFlowStep.WELCOME && active),
                    typewriterState = welcomeTypewriterState,
                    onQqClick = ::triggerQqClick,
                    onEmailClick = {
                        authAttemptGen++
                        localError = ""
                        step = AuthFlowStep.EMAIL
                    },
                    onSkip = {
                        authAttemptGen++
                        onSkip?.invoke()
                    }
                )
            } else {
                val statusMessage = localError.ifBlank { state.message }
                val statusIsError = localError.isNotBlank() || (
                    state.message.isNotBlank() &&
                        !state.message.contains("正在") &&
                        !state.message.contains("成功") &&
                        !state.message.contains("已发送")
                    )
                val headerHeight = 78.dp
                val safeTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
                val safeBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
                val topSpace = maxOf(safeTop + headerHeight, MainChromeMetrics.topBlurDp.dp)
                val scrollState = rememberScrollState()

                Box(Modifier.fillMaxSize().background(bg).imePadding()) {
                    Box(Modifier.fillMaxSize().blockChromeTouches())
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
                                        .border(0.5.dp, outline, RoundedCornerShape(14.dp))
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
                                        style = CampusTypography.pageTitle.copy(fontWeight = FontWeight.Bold),
                                        color = ink,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        subText,
                                        style = CampusTypography.secondaryBody,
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
                                            enabled = !emailBusy,
                                            readOnly = qqBusy,
                                            isError = statusMessage.isNotBlank() && statusIsError,
                                            dark = dark,
                                            outline = outline,
                                            ink = ink,
                                            muted = muted,
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Done,
                                            onAction = ::submitEmailContinue
                                        )
                                        AuthPillButton(
                                            text = "继续",
                                            filled = true,
                                            interactive = !busy,
                                            busy = emailBusy,
                                            onClick = ::submitEmailContinue
                                        )
                                        if (startAtWelcome && onSkip != null) {
                                            AuthPillButton(
                                                text = "跳过",
                                                filled = false,
                                                enabled = !emailBusy,
                                                interactive = !busy,
                                                ghostOutlined = true,
                                                onClick = {
                                                    authAttemptGen++
                                                    onSkip()
                                                }
                                            )
                                        }
                                        AuthOrDivider(outline, muted)
                                        AuthQqBarButton(enabled = !emailBusy, busy = qqBusy, succeeded = qqSucceeded, failed = qqFailed, onClick = ::triggerQqClick)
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
                                            enabled = !emailBusy,
                                            readOnly = qqBusy,
                                            isError = statusMessage.isNotBlank() && statusIsError,
                                            dark = dark,
                                            outline = outline,
                                            ink = ink,
                                            muted = muted,
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Done,
                                            trailingIcon = {
                                                TextButton(
                                                    enabled = !emailBusy && resendSeconds == 0,
                                                    onClick = {
                                                        if (busy) return@TextButton
                                                        val gen = ++authAttemptGen
                                                        repo.startEmailAuth(email, preferCode = verifyForLogin) { res ->
                                                            if (active && gen == authAttemptGen && step == AuthFlowStep.VERIFY_CODE) {
                                                                resendSeconds = res.cooldownSeconds
                                                            }
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 14.dp)
                                                ) {
                                                    Text(
                                                        if (resendSeconds > 0) "${resendSeconds}s" else "重新发送",
                                                        style = CampusTypography.caption.copy(fontWeight = FontWeight.Medium),
                                                        color = if (resendSeconds > 0) muted else ink
                                                    )
                                                }
                                            },
                                            onAction = ::submitCodeContinue
                                        )
                                        AuthPillButton(
                                            text = "继续",
                                            filled = true,
                                            interactive = !busy,
                                            busy = emailBusy,
                                            onClick = ::submitCodeContinue
                                        )
                                        if (startAtWelcome && onSkip != null) {
                                            AuthPillButton(
                                                text = "跳过",
                                                filled = false,
                                                enabled = !emailBusy,
                                                interactive = !busy,
                                                ghostOutlined = true,
                                                onClick = {
                                                    authAttemptGen++
                                                    onSkip()
                                                }
                                            )
                                        }
                                        AuthOrDivider(outline, muted)
                                        AuthQqBarButton(enabled = !emailBusy, busy = qqBusy, succeeded = qqSucceeded, failed = qqFailed, onClick = ::triggerQqClick)
                                    }

                                    AuthFlowStep.SET_PASSWORD -> {
                                        val policy = CamporaCloudCodec.evaluatePassword(password, email)
                                        val matches = password.isNotEmpty() && password == confirmPassword
                                        AuthCapsuleField(
                                            value = password,
                                            onChange = { password = it; localError = "" },
                                            label = "设置密码",
                                            placeholder = "8–64 位，包含两类字符",
                                            enabled = !emailBusy,
                                            readOnly = qqBusy,
                                            isError = statusMessage.isNotBlank() && statusIsError,
                                            dark = dark,
                                            outline = outline,
                                            ink = ink,
                                            muted = muted,
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Next,
                                            visualTransformation = if (setPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                TextButton(
                                                    onClick = { if (!busy) setPasswordVisible = !setPasswordVisible },
                                                    contentPadding = PaddingValues(horizontal = 14.dp)
                                                ) {
                                                    Text(if (setPasswordVisible) "隐藏" else "显示", style = CampusTypography.caption, color = muted)
                                                }
                                            },
                                            onAction = { confirmPasswordFocus.requestFocus() }
                                        )
                                        AuthCapsuleField(
                                            value = confirmPassword,
                                            onChange = { confirmPassword = it; localError = "" },
                                            label = "确认密码",
                                            modifier = Modifier.focusRequester(confirmPasswordFocus),
                                            placeholder = "请再次输入密码",
                                            enabled = !emailBusy,
                                            readOnly = qqBusy,
                                            isError = statusMessage.isNotBlank() && statusIsError,
                                            dark = dark,
                                            outline = outline,
                                            ink = ink,
                                            muted = muted,
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done,
                                            visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                TextButton(
                                                    onClick = { if (!busy) confirmPasswordVisible = !confirmPasswordVisible },
                                                    contentPadding = PaddingValues(horizontal = 14.dp)
                                                ) {
                                                    Text(if (confirmPasswordVisible) "隐藏" else "显示", style = CampusTypography.caption, color = muted)
                                                }
                                            },
                                            onAction = ::submitSetPassword
                                        )
                                        Column(
                                            Modifier.fillMaxWidth()
                                                .settingsCapsule(panel)
                                                .padding(horizontal = 18.dp, vertical = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            PasswordRuleLine("8 至 64 位字符", policy.validLength, accent, muted)
                                            PasswordRuleLine("包含字母、数字、符号中的至少 2 种", policy.hasTwoCategories, accent, muted)
                                            PasswordRuleLine("不能为常见弱密码或与邮箱相同", policy.notWeakOrEmail && password.isNotEmpty(), accent, muted)
                                            PasswordRuleLine("两次输入密码一致", matches, accent, muted)
                                        }
                                        AuthPillButton(
                                            text = "注册账户",
                                            filled = true,
                                            enabled = policy.ok && matches,
                                            interactive = !busy,
                                            busy = emailBusy,
                                            succeeded = emailSucceeded,
                                            failed = emailFailed,
                                            onClick = ::submitSetPassword
                                        )
                                        AuthOrDivider(outline, muted)
                                        AuthPillButton(
                                            text = "稍后设置密码",
                                            filled = false,
                                            enabled = !emailBusy,
                                            interactive = !busy,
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
                                            enabled = !emailBusy,
                                            readOnly = qqBusy,
                                            isError = statusMessage.isNotBlank() && statusIsError,
                                            dark = dark,
                                            outline = outline,
                                            ink = ink,
                                            muted = muted,
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done,
                                            visualTransformation = if (loginPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                TextButton(
                                                    onClick = { if (!busy) loginPasswordVisible = !loginPasswordVisible },
                                                    contentPadding = PaddingValues(horizontal = 14.dp)
                                                ) {
                                                    Text(if (loginPasswordVisible) "隐藏" else "显示", style = CampusTypography.caption, color = muted)
                                                }
                                            },
                                            onAction = ::submitLoginPassword
                                        )
                                        AuthPillButton(
                                            text = "登录",
                                            filled = true,
                                            interactive = !busy,
                                            busy = emailBusy,
                                            succeeded = emailSucceeded,
                                            failed = emailFailed,
                                            onClick = ::submitLoginPassword
                                        )
                                        AuthOrDivider(outline, muted)
                                        AuthQqBarButton(enabled = !emailBusy, busy = qqBusy, succeeded = qqSucceeded, failed = qqFailed, onClick = ::triggerQqClick)
                                        AuthPillButton(
                                            text = "改用邮箱验证码登录",
                                            filled = false,
                                            enabled = !emailBusy,
                                            interactive = !busy,
                                            ghostOutlined = true,
                                            onClick = {
                                                if (busy) return@AuthPillButton
                                                val gen = ++authAttemptGen
                                                repo.startEmailAuth(email, preferCode = true) { res ->
                                                    if (!active || gen != authAttemptGen || step != AuthFlowStep.ENTER_PASSWORD) return@startEmailAuth
                                                    code = ""
                                                    verifyForLogin = true
                                                    verifyReturnStep = AuthFlowStep.ENTER_PASSWORD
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
                    CampusPageHeaderBackdrop(headerHeight) {}
                    // Floating bottom pill toast: never occupies form Column space so the layout stays completely static.
                    var floatingText by remember { mutableStateOf("") }
                    var floatingIsError by remember { mutableStateOf(false) }
                    LaunchedEffect(statusMessage, statusIsError) {
                        if (statusMessage.isNotBlank()) {
                            floatingText = statusMessage
                            floatingIsError = statusIsError
                            if (!statusIsError) {
                                delay(3_200L)
                                if (floatingText == statusMessage) floatingText = ""
                            }
                        } else {
                            floatingText = ""
                        }
                    }
                    AnimatedVisibility(
                        visible = floatingText.isNotBlank(),
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = safeBottom + 16.dp)
                    ) {
                        val toastFill = if (dark) CampusPalette.darkPopup else CampusPalette.lightCard
                        val toastBorder = if (dark) CampusPalette.cardBorder(true) else CampusPalette.divider(false)
                        Box(
                            Modifier.fillMaxWidth()
                                .then(if (!dark) Modifier.campusShadow(CampusElevation.Content, 18.dp, strength = 0.8f) else Modifier)
                                .clip(RoundedCornerShape(18.dp))
                                .background(toastFill)
                                .border(CampusSpacing.dividerThickness, toastBorder, RoundedCornerShape(18.dp))
                                .campusClickable {
                                    floatingText = ""
                                    localError = ""
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            AuthStatusHint(floatingText, floatingIsError, accent)
                        }
                    }
                }
            }
        }

        if (showTopBackButton) {
            AnimatedVisibility(
                visible = step != AuthFlowStep.WELCOME,
                enter = fadeIn(tween(PageMotion.scannerDurationMs, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(PageMotion.scannerDurationMs, easing = FastOutSlowInEasing))
            ) {
                CampusHeaderBackDisc(dark = dark, ink = ink, onClick = ::handleBack)
            }
        }
    }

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
                    activity?.let { act ->
                        qqAuthStarted = true
                        qqSucceeded = false
                        qqFailed = false
                        onHoldForSuccess?.invoke(true)
                        repo.login(act)
                    } ?: Unit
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
                authAttemptGen++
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
                val gen = ++authAttemptGen
                repo.completeEmailSignup(email, signupToken, "") {
                    if (!active || gen != authAttemptGen) return@completeEmailSignup
                    password = ""
                    confirmPassword = ""
                    signupToken = ""
                    onAuthenticated()
                }
            }
        )
    }
}
