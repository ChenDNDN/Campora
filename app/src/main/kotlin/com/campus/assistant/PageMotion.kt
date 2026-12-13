package com.campus.assistant

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*

internal object PageMotion {
    const val exitMs=130
    const val enterMs=190

    fun enter(forward:Boolean=true) =
        slideInHorizontally(tween(enterMs,delayMillis=exitMs)) { if(forward) it/4 else -it/6 } +
            fadeIn(tween(enterMs,delayMillis=exitMs))

    fun exit(forward:Boolean=true) =
        slideOutHorizontally(tween(exitMs)) { if(forward) -it/6 else it/4 } +
            fadeOut(tween(exitMs))

    @Composable fun visibility(visible:Boolean):State<Float> =
        androidx.compose.animation.core.animateFloatAsState(
            targetValue=if(visible) 1f else 0f,
            animationSpec=if(visible) tween(enterMs,delayMillis=exitMs) else tween(exitMs),
            label="page visibility"
        )
}

// Each destination owns its header and sampled content so even detail-to-detail
// pushes move both together. The bottom navigation remains a shared overlay.
internal typealias PageFrame = @Composable (String, @Composable () -> Unit) -> Unit
internal val LocalPageFrame=staticCompositionLocalOf<PageFrame> { { _, content -> content() } }
