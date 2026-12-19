package cn.campora.app.feature.account

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import cn.campora.app.motion.PageMotion

internal fun authStepForward(from: AuthFlowStep, to: AuthFlowStep): Boolean = when {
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
internal fun AuthStepMotionLayers(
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

    val showWelcomeLayer = settledStep == AuthFlowStep.WELCOME || (moving && (from == AuthFlowStep.WELCOME || to == AuthFlowStep.WELCOME))
    Box(outerMod) {
        // Keep WELCOME in one stable Compose group so starting/ending a transition never disposes or resets it.
        if (showWelcomeLayer) {
            key(AuthFlowStep.WELCOME) {
                Box(Modifier.fillMaxSize().zIndex(0f)) {
                    content(AuthFlowStep.WELCOME)
                }
            }
            if (welcomeTransition) {
                val otherStep = if (to == AuthFlowStep.WELCOME) from else to
                val otherAlpha = if (to == AuthFlowStep.WELCOME) 1f - p else p
                key(otherStep) {
                    Box(
                        Modifier.fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer { alpha = otherAlpha }
                    ) {
                        content(otherStep)
                    }
                }
            }
        } else if (!moving || from == to) {
            key(settledStep) {
                Box(Modifier.fillMaxSize()) { content(settledStep) }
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
