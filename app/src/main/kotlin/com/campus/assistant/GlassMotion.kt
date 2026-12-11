package com.campus.assistant

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class GlassRenderingTier { GEOMETRIC, HARDWARE_BLUR, SHADER }
internal fun glassRenderingTier(api:Int)=when {
    api>=33 -> GlassRenderingTier.SHADER
    api>=31 -> GlassRenderingTier.HARDWARE_BLUR
    else -> GlassRenderingTier.GEOMETRIC
}

internal object GlassMotion {
    // Position and velocity are measured in tab slots, independent of density.
    fun rubberBand(raw:Float,last:Int):Float {
        val bound=raw.coerceIn(0f,last.toFloat())
        val excess=raw-bound
        return bound+excess*.24f/(1f+abs(excess))
    }
    fun target(position:Float,velocity:Float,last:Int):Int =
        (position+velocity.coerceIn(-7f,7f)*.14f).roundToInt().coerceIn(0,last)

    fun tension(position:Float,last:Int):Float {
        val p=position.coerceIn(0f,last.toFloat())
        return sin((p-floor(p))*PI).toFloat().coerceIn(0f,1f)
    }

    fun crossedCenters(previous:Float,current:Float,last:Int):Int =
        (0..last).count { i ->
            (previous<i && current>=i) || (previous>i && current<=i)
        }

    fun capsuleArea(width:Float,height:Float):Float =
        width*height-(1f-PI.toFloat()/4f)*height*height

    // For a capsule with width >= height, solve the quadratic for its height
    // rather than merely conserving the area of its bounding rectangle.
    fun conservedHeight(baseWidth:Float,baseHeight:Float,width:Float):Float {
        val c=1f-PI.toFloat()/4f
        val area=capsuleArea(baseWidth,baseHeight)
        return 2f*area/(width+sqrt((width*width-4f*c*area).coerceAtLeast(0f)))
    }
}
