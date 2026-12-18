package cn.campora.app.feature.account

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
private fun QqPenguinGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val darkInk = Color(0xFF14181F)
        // Head & torso
        drawOval(color = darkInk, topLeft = Offset(w * 0.22f, h * 0.08f), size = Size(w * 0.56f, h * 0.44f))
        drawOval(color = darkInk, topLeft = Offset(w * 0.14f, h * 0.36f), size = Size(w * 0.72f, h * 0.52f))
        // Left & right flippers
        drawOval(color = darkInk, topLeft = Offset(w * 0.08f, h * 0.44f), size = Size(w * 0.18f, h * 0.30f))
        drawOval(color = darkInk, topLeft = Offset(w * 0.74f, h * 0.44f), size = Size(w * 0.18f, h * 0.30f))
        // Eyes
        drawOval(color = Color.White, topLeft = Offset(w * 0.33f, h * 0.19f), size = Size(w * 0.14f, h * 0.18f))
        drawOval(color = Color.White, topLeft = Offset(w * 0.53f, h * 0.19f), size = Size(w * 0.14f, h * 0.18f))
        drawCircle(color = darkInk, radius = w * 0.036f, center = Offset(w * 0.41f, h * 0.28f))
        drawCircle(color = darkInk, radius = w * 0.036f, center = Offset(w * 0.59f, h * 0.28f))
        // Beak
        drawOval(color = Color(0xFFFFA726), topLeft = Offset(w * 0.37f, h * 0.33f), size = Size(w * 0.26f, h * 0.10f))
        // White belly
        drawOval(color = Color.White, topLeft = Offset(w * 0.27f, h * 0.49f), size = Size(w * 0.46f, h * 0.34f))
        // Classic red scarf + tail
        val scarf = Path().apply {
            moveTo(w * 0.22f, h * 0.42f)
            lineTo(w * 0.78f, h * 0.42f)
            lineTo(w * 0.74f, h * 0.51f)
            lineTo(w * 0.26f, h * 0.51f)
            close()
        }
        drawPath(scarf, Color(0xFFE53935))
        drawRect(color = Color(0xFFE53935), topLeft = Offset(w * 0.27f, h * 0.50f), size = Size(w * 0.12f, h * 0.17f))
        // Feet
        drawOval(color = Color(0xFFFFA726), topLeft = Offset(w * 0.24f, h * 0.84f), size = Size(w * 0.20f, h * 0.09f))
        drawOval(color = Color(0xFFFFA726), topLeft = Offset(w * 0.56f, h * 0.84f), size = Size(w * 0.20f, h * 0.09f))
    }
}

@Composable
private fun AuthStatusHint(message: String, isError: Boolean, accent: Color) {
    val color = if (isError) CampusDanger else accent
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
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
        Modifier.fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) QqBrandBlue else QqBrandBlue.copy(alpha = 0.55f))
            .campusClickable(enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    QqPenguinGlyph()
                }
                Text(
                    "使用 QQ 账户继续",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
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
    val bg = when {
        filled -> ink
        else -> CampusPalette.control(dark)
    }
    val fg = if (filled) CampusPalette.onAccent(dark) else ink
    val borderColor = if (filled) Color.Transparent else CampusPalette.cardBorder(dark)
    Box(
        Modifier.fillMaxWidth()
            .height(48.dp)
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
            // Welcome screen blocks system back gesture: user must authenticate or tap Skip.
            AuthFlowStep.WELCOME -> Unit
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
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    // Incoming opaque screen fades in over outgoing opaque screen, then outgoing clears -> zero home bleed.
                    fadeIn(tween(220)) togetherWith fadeOut(tween(40, delayMillis = 200))
                },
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

                    Column(
                        Modifier.fillMaxSize()
                            .background(bg)
                            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 24.dp)
                    ) {
                        Spacer(Modifier.height(68.dp))
                        Box(
                            Modifier.weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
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

                                when (currentStep) {
                                    AuthFlowStep.EMAIL -> {
                                        OutlinedTextField(
                                            value = email,
                                            onValueChange = { email = it; localError = "" },
                                            label = { Text("电子邮件") },
                                            placeholder = { Text("name@example.com") },
                                            singleLine = true,
                                            enabled = !busy,
                                            isError = statusMessage.isNotBlank() && statusIsError,
                                            shape = fieldShape,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Email,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(onDone = { submitEmailContinue() }),
                                            modifier = Modifier.fillMaxWidth()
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
                                                onClick = onSkip
                                            )
                                        }
                                        AuthOrDivider(outline, muted)
                                        AuthQqBarButton(enabled = !busy, onClick = ::triggerQqClick)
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
                                            isError = statusMessage.isNotBlank() && statusIsError,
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
                                                onClick = onSkip
                                            )
                                        }
                                        AuthOrDivider(outline, muted)
                                        AuthQqBarButton(enabled = !busy, onClick = ::triggerQqClick)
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
                                            isError = statusMessage.isNotBlank() && statusIsError,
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
                                            isError = statusMessage.isNotBlank() && statusIsError,
                                            shape = fieldShape,
                                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(onDone = { submitSetPassword() }),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (statusMessage.isNotBlank()) {
                                            AuthStatusHint(statusMessage, statusIsError, accent)
                                        }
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
                                            isError = statusMessage.isNotBlank() && statusIsError,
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
                        }
                        Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp)) {
                            AuthLegalFooter(muted, open)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = step != AuthFlowStep.WELCOME,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(180))
            ) {
                AuthTopLeftBackButton(dark = dark, ink = ink, onClick = ::handleBack)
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
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
                    },
                    onClick = onEmailClick
                )
                Box(
                    Modifier.fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .campusClickable(enabled = !busy, role = Role.Button, onClick = onSkip),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "跳过",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = muted
                    )
                }
            }
        }
    }
}
