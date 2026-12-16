package cn.campora.app.motion

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import kotlin.math.abs
import kotlin.math.roundToInt

/** Shared timing policy; CampusMotionController owns the only route-progress animation. */
internal object PageMotion {
    const val distance=.05f
    // Symmetric 50/50 handoff so outgoing fade-out and incoming fade-in feel equally smooth.
    const val handoff=.50f
    const val stiffness=400f
    const val damping=1f
    const val settleThreshold=.01f
    const val scannerDurationMs=320
    fun offset(width:Int,positive:Boolean)= (width*distance).roundToInt() * if(positive) 1 else -1
    fun scalar()=spring<Float>(dampingRatio=damping,stiffness=stiffness,visibilityThreshold=settleThreshold)
    private val canonicalSpring by lazy {
        TargetBasedAnimation(
            animationSpec=scalar(),typeConverter=Float.VectorConverter,
            initialValue=0f,targetValue=1f
        )
    }
    fun springProgress(time:Float):Float {
        val t=time.coerceIn(0f,1f)
        if(t==0f || t==1f) return t
        return canonicalSpring.getValueFromNanos((canonicalSpring.durationNanos*t.toDouble()).toLong()).coerceIn(0f,1f)
    }
    fun timeProgress(time:Float,scanner:Boolean=false):Float {
        val t=time.coerceIn(0f,1f)
        return if(scanner) FastOutSlowInEasing.transform(t) else springProgress(t)
    }
    fun scannerRemainingDurationMs(current:Float,target:Float):Int =
        (scannerDurationMs*abs(target.coerceIn(0f,1f)-current.coerceIn(0f,1f))).roundToInt().coerceAtLeast(1)
    /** Both button navigation and gesture settling use the exact same forward curve:
     * critically-damped physical spring for normal pages, calm 320ms FastOutSlowIn fade for scanner. */
    fun routeSpec(scanner:Boolean=false,remainingFraction:Float=1f):FiniteAnimationSpec<Float> =
        if(scanner) tween(durationMillis=(scannerDurationMs*remainingFraction.coerceIn(0f,1f)).roundToInt().coerceAtLeast(1),easing=FastOutSlowInEasing)
        else scalar()
    fun previewFraction(progress:Float)=progress.coerceIn(0f,1f)
    // Exactly one page can carry ink at a time; the stationary backdrop never fades.
    fun outgoingAlpha(p:Float)=(1f-p.coerceIn(0f,1f)/handoff).coerceIn(0f,1f)
    fun incomingAlpha(p:Float)=((p.coerceIn(0f,1f)-handoff)/(1f-handoff)).coerceIn(0f,1f)
}

internal typealias PageFrame = @Composable (String, @Composable () -> Unit) -> Unit
internal val LocalPageFrame=staticCompositionLocalOf<PageFrame> { { _, content -> content() } }
