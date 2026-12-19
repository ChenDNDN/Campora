package cn.campora.app.feature.account

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.campora.app.design.AppIconOption
import cn.campora.app.design.CampusPalette
import cn.campora.app.design.blockChromeTouches
import cn.campora.app.design.rememberCampusTickFeedback
import kotlinx.coroutines.delay

internal data class WelcomePhrase(
    val headline: String,
    val subtitle: String
)

internal val welcomePhrases = listOf(
    WelcomePhrase(
        headline = "欢迎来到 Campora",
        subtitle = "原生极简校园助手"
    ),
    WelcomePhrase(
        headline = "教务课表一键同步",
        subtitle = "单屏全显，课前准时提醒"
    ),
    WelcomePhrase(
        headline = "空教室与校车随手查",
        subtitle = "多校区课表与时刻表随手查"
    ),
    WelcomePhrase(
        headline = "作业日程不错过",
        subtitle = "截止提醒、附件查看与本地备份"
    )
)

internal enum class WelcomeTypePhase { TYPING, HOLDING, DELETING, GAP }

@Stable
internal class WelcomeTypewriterState(initialFullLength: Int = 0) {
    var phraseIndex by mutableIntStateOf(0)
    var visibleChars by mutableIntStateOf(initialFullLength)
    var phase by mutableStateOf(WelcomeTypePhase.TYPING)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WelcomeAnimatedScreen(
    appIcon: AppIconOption,
    dark: Boolean,
    panel: Color,
    qqBusy: Boolean,
    qqSucceeded: Boolean = false,
    qqFailed: Boolean = false,
    emailBusy: Boolean,
    active: Boolean = true,
    typewriterState: WelcomeTypewriterState = remember { WelcomeTypewriterState() },
    onQqClick: () -> Unit,
    onEmailClick: () -> Unit,
    onSkip: () -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var isResumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                isResumed = false
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val running = active && isResumed && animatorsEnabled
    var cursorVisible by remember { mutableStateOf(true) }
    val phrase = welcomePhrases[typewriterState.phraseIndex]
    val onTypeTick = rememberCampusTickFeedback()
    val isTypingOrDeleting = typewriterState.phase == WelcomeTypePhase.TYPING || typewriterState.phase == WelcomeTypePhase.DELETING

    // Resume from the exact character & phase when returning from Email or background; freeze while inactive.
    LaunchedEffect(running, animatorsEnabled) {
        if (!animatorsEnabled) {
            typewriterState.visibleChars = welcomePhrases[typewriterState.phraseIndex].headline.length
            typewriterState.phase = WelcomeTypePhase.HOLDING
            return@LaunchedEffect
        }
        if (!running) return@LaunchedEffect
        while (true) {
            val currentPhrase = welcomePhrases[typewriterState.phraseIndex]
            val target = currentPhrase.headline.length
            when (typewriterState.phase) {
                WelcomeTypePhase.TYPING -> {
                    while (typewriterState.visibleChars < target) {
                        delay(72L)
                        typewriterState.visibleChars += 1
                        onTypeTick()
                    }
                    typewriterState.phase = WelcomeTypePhase.HOLDING
                }
                WelcomeTypePhase.HOLDING -> {
                    delay(2_200L)
                    typewriterState.phase = WelcomeTypePhase.DELETING
                }
                WelcomeTypePhase.DELETING -> {
                    while (typewriterState.visibleChars > 0) {
                        delay(32L)
                        typewriterState.visibleChars -= 1
                    }
                    typewriterState.phase = WelcomeTypePhase.GAP
                }
                WelcomeTypePhase.GAP -> {
                    delay(180L)
                    typewriterState.phraseIndex = (typewriterState.phraseIndex + 1) % welcomePhrases.size
                    typewriterState.phase = WelcomeTypePhase.TYPING
                }
            }
        }
    }

    // Authentic input caret: solid while typing/deleting or paused, crisp 530ms step blink while waiting.
    LaunchedEffect(isTypingOrDeleting, running) {
        if (!running || isTypingOrDeleting) {
            cursorVisible = true
            return@LaunchedEffect
        }
        cursorVisible = true
        while (true) {
            delay(530L)
            cursorVisible = !cursorVisible
        }
    }

    val heroBg = if (dark) CampusPalette.brandDarkBg else CampusPalette.brandLightBg
    val heroAccent = if (dark) CampusPalette.brandDarkPrimary else CampusPalette.brandLightPrimary
    val heroSubAccent = if (dark) {
        CampusPalette.brandDarkSecondary.copy(alpha = 0.80f)
    } else {
        CampusPalette.brandLightSecondary
    }

    Box(Modifier.fillMaxSize().background(heroBg)) {
        // Consume unhandled touches on hero/grid so taps never bleed through to underlying App buttons.
        Box(Modifier.fillMaxSize().blockChromeTouches())

        // Subtle 24dp notebook grid tinted softly in brand green.
        Canvas(Modifier.fillMaxSize()) {
            val stepPx = 24.dp.toPx()
            val gridColor = if (dark) {
                CampusPalette.brandDarkPrimary.copy(alpha = 0.08f)
            } else {
                CampusPalette.brandLightPrimary.copy(alpha = 0.055f)
            }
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
                            .border(0.5.dp, heroAccent.copy(alpha = 0.16f), RoundedCornerShape(11.dp))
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
                        text = phrase.headline.take(typewriterState.visibleChars),
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = 27.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = heroAccent,
                        maxLines = 1
                    )
                    if (typewriterState.visibleChars > 0) Spacer(Modifier.width(3.dp))
                    Box(
                        Modifier.width(2.5.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (cursorVisible) heroAccent else Color.Transparent)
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
                        color = heroSubAccent
                    )
                }
            }

            // Bottom rounded action sheet harmonizing with warm paper / deep moss green brand surface.
            val sheetBorder = if (dark) CampusPalette.cardBorder(true) else Color(0xFFE4DFD4)
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(panel)
                    .border(0.5.dp, sheetBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuthQqBarButton(enabled = !emailBusy, busy = qqBusy, succeeded = qqSucceeded, failed = qqFailed, onClick = onQqClick)
                AuthPillButton(
                    text = "使用电子邮件继续",
                    filled = false,
                    enabled = !emailBusy,
                    interactive = !(qqBusy || emailBusy || qqSucceeded || qqFailed),
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Email,
                            contentDescription = null,
                            tint = CampusPalette.ink(dark),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = onEmailClick
                )
                AuthPillButton(
                    text = "跳过",
                    filled = false,
                    enabled = !emailBusy,
                    interactive = !(qqBusy || emailBusy || qqSucceeded || qqFailed),
                    ghostOutlined = true,
                    onClick = onSkip
                )
            }
        }
    }
}
