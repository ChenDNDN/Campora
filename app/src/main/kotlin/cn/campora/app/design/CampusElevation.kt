package cn.campora.app.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp

/** Semantic elevation, shared by all Campus surfaces. Distances are density-independent.
 *  Each lobe has an extent (2.5 sigma), y offset and peak alpha.
 *  Ring alpha is solved for source-over composition instead of naively summing opacity.
 */
internal enum class CampusElevation { Flat, Content, Floating, Menu, Modal }
internal data class ShadowLobe(val extent:Float,val y:Float,val alpha:Float)
internal object CampusShadows {
    const val opacityScale=.5f
    const val reachScale=1.5f
    private fun baselineLobes(level:CampusElevation):List<ShadowLobe> = when(level) {
        CampusElevation.Flat -> emptyList()
        CampusElevation.Content -> listOf(ShadowLobe(1.8f,.4f,.045f),ShadowLobe(3.5f,.6f,.035f),ShadowLobe(5f,1f,.025f))
        CampusElevation.Floating -> listOf(ShadowLobe(2.5f,.7f,.075f),ShadowLobe(6f,1f,.06f),ShadowLobe(8f,2f,.035f))
        CampusElevation.Menu -> listOf(ShadowLobe(3f,1f,.10f),ShadowLobe(8f,1.5f,.075f),ShadowLobe(11f,3f,.065f))
        CampusElevation.Modal -> listOf(ShadowLobe(4f,1.5f,.12f),ShadowLobe(13f,2f,.09f),ShadowLobe(19f,5f,.08f))
    }
    fun lobes(level:CampusElevation):List<ShadowLobe> = baselineLobes(level).map {
        ShadowLobe(it.extent*reachScale,it.y*reachScale,it.alpha*opacityScale)
    }
    fun ringAlpha(distance:Float,extent:Float,peak:Float):Float =
        (peak*exp(-.5f*(distance/(extent/2.5f))*(distance/(extent/2.5f)))).coerceIn(0f,.99f)
    fun incrementalAlpha(previous:Float,target:Float):Float =
        ((target-previous)/(1f-previous).coerceAtLeast(.001f)).coerceIn(0f,1f)
}
internal data class ShadowRing(val spread:Float,val y:Float,val alpha:Float)
internal fun Density.campusShadowRings(level:CampusElevation,dark:Boolean,strength:Float=1f):List<ShadowRing> =
    CampusShadows.lobes(level).flatMap { lobe ->
        var previous=0f
        (24 downTo 1).map { step ->
            val d=lobe.extent*step/24f
            val target=CampusShadows.ringAlpha(d,lobe.extent,lobe.alpha*strength*(if(dark) .42f else 1f))
            val alpha=CampusShadows.incrementalAlpha(previous,target)
            previous=target
            ShadowRing(d.dp.toPx(),lobe.y.dp.toPx(),alpha)
        }
    }
internal fun DrawScope.drawCampusRings(rings:List<ShadowRing>,origin:Offset,extent:Size,corner:Float) {
    if(extent.width<=0f || extent.height<=0f) return
    val r=corner.coerceAtMost(minOf(extent.width,extent.height)/2f)
    rings.forEach { ring ->
        drawRoundRect(Color.Black.copy(alpha=ring.alpha),
            topLeft=origin+Offset(-ring.spread,-ring.spread+ring.y),
            size=Size(extent.width+ring.spread*2,extent.height+ring.spread*2),
            cornerRadius=CornerRadius(r+ring.spread))
    }
}

/** Draw before clip/background. No allocated full-screen bitmap or per-frame RenderEffect.
 *  Dark surfaces keep the same geometry but use lower black alpha; existing outlines
 *  and tonal surfaces supply depth on pure black.
 */
@Composable internal fun Modifier.campusShadow(
    level:CampusElevation,corner:Dp,strength:Float=1f
):Modifier {
    if(level==CampusElevation.Flat || strength<=0f) return this
    val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
    return drawWithCache {
        val r=corner.toPx()
        val rings=campusShadowRings(level,dark,strength)
        onDrawBehind { drawCampusRings(rings,Offset.Zero,size,r) }
    }
}
