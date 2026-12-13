package com.campus.assistant

import androidx.compose.animation.*
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*

internal object PageMotion {
    const val distance=.85f
    fun offset(width:Int,positive:Boolean)= (width*distance).roundToInt() * if(positive) 1 else -1
    const val exitMs=130
    const val enterMs=190

    fun enter(forward:Boolean=true) =
        slideInHorizontally(tween(enterMs,delayMillis=exitMs)) { offset(it,forward) } +
            fadeIn(tween(enterMs,delayMillis=exitMs))

    fun exit(forward:Boolean=true) =
        slideOutHorizontally(tween(exitMs)) { offset(it,!forward) } +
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
