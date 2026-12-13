package com.campus.assistant

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collect

/** One motion policy for page and fixed chrome. No delayed entry or blank handoff. */
internal object PageMotion {
    const val distance=.10f
    const val stiffness=400f
    const val damping=1f
    const val settleThreshold=.01f
    fun offset(width:Int,positive:Boolean)= (width*distance).roundToInt() * if(positive) 1 else -1
    fun scalar()=spring<Float>(dampingRatio=damping,stiffness=stiffness,visibilityThreshold=settleThreshold)
    fun displacement()=spring<IntOffset>(dampingRatio=damping,stiffness=stiffness,visibilityThreshold=IntOffset(1,1))
    fun <T> colorMotion()=spring<T>(dampingRatio=damping,stiffness=stiffness)

    // Push: keep the lower, outgoing page opaque. Pop: keep the lower,
    // incoming page opaque. Only the upper page fades, never both to zero.
    fun enter(forward:Boolean=true):EnterTransition =
        slideInHorizontally(displacement()) { offset(it,forward) } +
            (if(forward) fadeIn(scalar()) else EnterTransition.None)

    fun exit(forward:Boolean=true):ExitTransition =
        slideOutHorizontally(displacement()) { offset(it,!forward) } +
            (if(forward) ExitTransition.None else fadeOut(scalar()))

    @Composable fun visibility(visible:Boolean):State<Float> =
        animateFloatAsState(if(visible) 1f else 0f,scalar(),label="page position")

    fun previewFraction(progress:Float)=progress.coerceIn(0f,1f)*.35f
}

/** Settings and detail gesture preview is reversible. Navigation is committed only
 * when the system completes the gesture. The screen remains mounted on cancellation. */
@OptIn(androidx.activity.ExperimentalActivityApi::class)
@Composable internal fun CampusBackPreview(enabled:Boolean,progress:Animatable<Float,AnimationVector1D>,onCommit:()->Unit) {
    val latest by rememberUpdatedState(onCommit)
    androidx.activity.compose.PredictiveBackHandler(enabled=enabled) { events ->
        try {
            events.collect { event ->
                progress.snapTo(PageMotion.previewFraction(event.progress))
            }
            latest()
        } catch(cancelled:kotlinx.coroutines.CancellationException) {
            throw cancelled
        } finally {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                progress.animateTo(0f,PageMotion.scalar())
            }
        }
    }
}

// The sampled content moves; fixed top buttons and bottom navigation do not.
internal typealias PageFrame = @Composable (String, @Composable () -> Unit) -> Unit
internal val LocalPageFrame=staticCompositionLocalOf<PageFrame> { { _, content -> content() } }
