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
    fun scannerSpec()=tween<Float>(220,easing=FastOutSlowInEasing)
    fun previewFraction(progress:Float)=progress.coerceIn(0f,1f)
    // Exactly one page can carry ink at a time; the stationary backdrop never fades.
    fun outgoingAlpha(p:Float)=(1f-p.coerceIn(0f,1f)/handoff).coerceIn(0f,1f)
    fun incomingAlpha(p:Float)=((p.coerceIn(0f,1f)-handoff)/(1f-handoff)).coerceIn(0f,1f)
}

internal typealias PageFrame = @Composable (String, @Composable () -> Unit) -> Unit
internal val LocalPageFrame=staticCompositionLocalOf<PageFrame> { { _, content -> content() } }
