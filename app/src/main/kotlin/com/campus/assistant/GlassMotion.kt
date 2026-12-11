package com.campus.assistant

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.min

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

/** Shared pixel-space geometry: Haze, shader, and Canvas have identical bounds. */
internal data class GlassGeometry(
    val x:Float,val y:Float,val width:Float,val height:Float,
    val slot:Float,val tension:Float
)
internal fun glassGeometry(width:Float,height:Float,density:Float,position:Float,
                           last:Int,press:Float):GlassGeometry {
    val inset=5f*density
    val slot=((width-2f*inset)/(last+1)).coerceAtLeast(1f)
    val baseWidth=(slot-6f*density).coerceAtLeast(1f)
    val baseHeight=min((height-16f*density).coerceAtLeast(1f),baseWidth)
    val tension=GlassMotion.tension(position,last)
    val stretched=baseWidth*(1f+.28f*tension)
    val scale=1f+.10f*press.coerceIn(-.25f,1.2f)
    val h=GlassMotion.conservedHeight(baseWidth,baseHeight,stretched)
    return GlassGeometry(inset+(position+.5f)*slot,height/2f,
        stretched*scale,h*scale,slot,tension)
}

internal data class GlassOptics(
    val refractionStrength:Float,
    val dispersion:Float,
    val blurDp:Float,
    val tintAlpha:Float
) {
    companion object {
        fun forTheme(dark:Boolean)=if(dark)
            GlassOptics(.84f,.65f,7f,.065f)
        else GlassOptics(1f,.85f,5f,.035f)
    }
}
