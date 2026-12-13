package com.campus.assistant

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import kotlin.math.roundToInt

/** Shared timing policy; CampusMotionController owns the only route-progress animation. */
internal object PageMotion {
    const val distance=.10f
    const val stiffness=400f
    const val damping=1f
    const val settleThreshold=.01f
    fun offset(width:Int,positive:Boolean)= (width*distance).roundToInt() * if(positive) 1 else -1
    fun scalar()=spring<Float>(dampingRatio=damping,stiffness=stiffness,visibilityThreshold=settleThreshold)
    fun scannerSpec()=tween<Float>(220,easing=FastOutSlowInEasing)
    fun previewFraction(progress:Float)=progress.coerceIn(0f,1f)
}

internal typealias PageFrame = @Composable (String, @Composable () -> Unit) -> Unit
internal val LocalPageFrame=staticCompositionLocalOf<PageFrame> { { _, content -> content() } }
