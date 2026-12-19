package cn.campora.app.feature.account

import androidx.compose.animation.core.Animatable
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
    onWelcomeFormProgress: ((Float) -> Unit)? = null,
    content: @Composable (AuthFlowStep) -> Unit
) {
    var settledStep by remember { mutableStateOf(targetStep) }
    var activeLeg by remember { mutableStateOf<Pair<AuthFlowStep, AuthFlowStep>?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(targetStep) {
        val currentLeg = activeLeg
        if (currentLeg != null && targetStep == currentLeg.first) {
            // Reversing mid-flight: preserve exact visual position instead of snapping back to 0.
            val remaining = (1f - progress.value).coerceIn(0f, 1f)
            activeLeg = currentLeg.second to currentLeg.first
            progress.snapTo(remaining)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = PageMotion.scalar()
            )
            settledStep = targetStep
            activeLeg = null
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val from = if (currentLeg != null) currentLeg.second else settledStep
        if (from == targetStep) {
            activeLeg = null
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        activeLeg = from to targetStep
        progress.animateTo(
            targetValue = 1f,
            animationSpec = PageMotion.scalar()
        )
        settledStep = targetStep
        activeLeg = null
        progress.snapTo(1f)
    }

    val moving = activeLeg != null || settledStep != targetStep
    val from = activeLeg?.first ?: settledStep
    val to = activeLeg?.second ?: targetStep
    val p = if (activeLeg == null && settledStep != targetStep) 0f else progress.value.coerceIn(0f, 1f)
    val welcomeTransition = moving && (from == AuthFlowStep.WELCOME || to == AuthFlowStep.WELCOME)
    val forward = authStepForward(from, to)

    val liveWelcomeFormProgress = when {
        !moving -> if (settledStep == AuthFlowStep.WELCOME) 0f else 1f
        from == AuthFlowStep.WELCOME -> p
        to == AuthFlowStep.WELCOME -> 1f - p
        else -> 1f
    }
    SideEffect { onWelcomeFormProgress?.invoke(liveWelcomeFormProgress) }

    // Always keep an opaque backdrop behind all auth steps so 50/50 crossfade (including WELCOME <-> EMAIL) never leaks Home.
    val outerMod = Modifier.fillMaxSize().clipToBounds().background(bg)

    val showWelcomeLayer = settledStep == AuthFlowStep.WELCOME || (moving && (from == AuthFlowStep.WELCOME || to == AuthFlowStep.WELCOME))
    Box(outerMod) {
        // Keep WELCOME in one stable Compose group so starting/ending a transition never disposes or resets it.
        // WELCOME behaves as an A-class root: stationary fade-out/in while form step B slides 5% + fades.
        if (showWelcomeLayer) {
            val welcomeAlpha = if (!welcomeTransition) {
                1f
            } else if (forward) {
                PageMotion.outgoingAlpha(p)
            } else {
                PageMotion.incomingAlpha(p)
            }
            key(AuthFlowStep.WELCOME) {
                Box(
                    Modifier.fillMaxSize()
                        .zIndex(0f)
                        .graphicsLayer { alpha = welcomeAlpha }
                ) {
                    content(AuthFlowStep.WELCOME)
                }
            }
            if (welcomeTransition) {
                val otherStep = if (to == AuthFlowStep.WELCOME) from else to
                val otherAlpha = if (forward) PageMotion.incomingAlpha(p) else PageMotion.outgoingAlpha(p)
                val otherOffset = if (forward) 1f - p else p
                key(otherStep) {
                    Box(
                        Modifier.fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                translationX = size.width * PageMotion.distance * otherOffset
                                alpha = otherAlpha
                            }
                            .background(bg)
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
