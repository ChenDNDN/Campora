package com.campus.assistant

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import kotlin.math.roundToInt

/** Shared timing policy; CampusMotionController owns the only route-progress animation. */
internal object PageMotion {
    const val distance=.05f
    const val handoff=.42f
    const val stiffness=400f
    const val damping=1f
    const val settleThreshold=.01f
    fun offset(width:Int,positive:Boolean)= (width*distance).roundToInt() * if(positive) 1 else -1
    fun scalar()=spring<Float>(dampingRatio=damping,stiffness=stiffness,visibilityThreshold=settleThreshold)
    // Sample the original critically damped spring in both time directions.
    // Both specs have the same duration; uninterrupted pop is the exact push
    // trajectory in reverse. Interrupted/gesture settling still uses scalar().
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
    fun timeProgress(time:Float,forward:Boolean,scanner:Boolean=false):Float {
        fun canonical(t:Float)=if(scanner) FastOutSlowInEasing.transform(t) else springProgress(t)
        val t=time.coerceIn(0f,1f)
        return if(forward) canonical(t) else 1f-canonical(1f-t)
    }
    fun routeSpec(forward:Boolean,scanner:Boolean=false):FiniteAnimationSpec<Float> {
        val duration=if(scanner) 220 else ((canonicalSpring.durationNanos+999_999L)/1_000_000L).toInt().coerceAtLeast(1)
        return tween(durationMillis=duration,easing=Easing { timeProgress(it,forward,scanner) })
    }
    fun previewFraction(progress:Float)=progress.coerceIn(0f,1f)
    // Exactly one page can carry ink at a time; the stationary backdrop never fades.
    fun outgoingAlpha(p:Float)=(1f-p.coerceIn(0f,1f)/handoff).coerceIn(0f,1f)
    fun incomingAlpha(p:Float)=((p.coerceIn(0f,1f)-handoff)/(1f-handoff)).coerceIn(0f,1f)
}

internal typealias PageFrame = @Composable (String, @Composable () -> Unit) -> Unit
internal val LocalPageFrame=staticCompositionLocalOf<PageFrame> { { _, content -> content() } }
