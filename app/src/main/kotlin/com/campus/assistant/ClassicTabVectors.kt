package com.campus.assistant

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Same 24-unit silhouettes and stroke geometry as BottomGlyph. Glasmio needs
 * ImageVectors for its two optical icon recordings; selected holes are cut out. */
internal object ClassicTabVectors {
    private val cache=mutableMapOf<Pair<String,Boolean>,ImageVector>()
    fun get(route:String,selected:Boolean):ImageVector=cache.getOrPut(route to selected) {
        val ink=SolidColor(Color.Black)
        ImageVector.Builder("Campus-${route}-${selected}",26.dp,26.dp,24f,24f).apply {
            fun outline(width:Float=1.9f,draw:PathBuilder.()->Unit) {
                path(stroke=ink,strokeLineWidth=width,strokeLineCap=StrokeCap.Round,
                    strokeLineJoin=StrokeJoin.Round,pathBuilder=draw)
            }
            when(route) {
                "home" -> path(fill=if(selected) ink else null,stroke=ink,strokeLineWidth=1.9f,
                    strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round) {
                    moveTo(3f,10f);lineTo(11f,3.1f);quadTo(12f,2.3f,13f,3.1f)
                    lineTo(21f,10f);lineTo(21f,19f);quadTo(21f,21f,19f,21f)
                    lineTo(15f,21f);lineTo(15f,15f);quadTo(15f,14f,14f,14f)
                    lineTo(10f,14f);quadTo(9f,14f,9f,15f);lineTo(9f,21f)
                    lineTo(5f,21f);quadTo(3f,21f,3f,19f);close()
                }
                "schedule" -> {
                    if(selected) path(fill=ink,pathFillType=PathFillType.EvenOdd) {
                        roundRect(2.05f,3.55f,21.95f,22.45f,3.95f)
                        roundRect(4.25f,8.75f,19.75f,10.25f,.75f)
                        for(x in listOf(7.5f,12f,16.5f)) for(y in listOf(13f,17f))
                            roundRect(x-1.25f,y-1.1f,x+1.25f,y+1.1f,.5f)
                    } else {
                        outline { roundRect(3f,4.5f,21f,21.5f,3f) }
                        outline(1.5f) { moveTo(5f,9.5f);lineTo(19f,9.5f) }
                        path(fill=ink) {
                            for(x in listOf(7.5f,12f,16.5f)) for(y in listOf(13f,17f))
                                roundRect(x-1.25f,y-1.1f,x+1.25f,y+1.1f,.5f)
                        }
                    }
                    outline(2f) { moveTo(8f,2.5f);lineTo(8f,6.5f);moveTo(16f,2.5f);lineTo(16f,6.5f) }
                }
                else -> path(fill=if(selected) ink else null,stroke=if(selected) null else ink,
                    strokeLineWidth=1.9f) {
                    for(x in listOf(6.8f,17.2f)) for(y in listOf(6.8f,17.2f)) {
                        val radius=if(selected) 4.45f else 3.5f
                        val k=radius*.55228475f
                        moveTo(x+radius,y)
                        curveTo(x+radius,y+k,x+k,y+radius,x,y+radius)
                        curveTo(x-k,y+radius,x-radius,y+k,x-radius,y)
                        curveTo(x-radius,y-k,x-k,y-radius,x,y-radius)
                        curveTo(x+k,y-radius,x+radius,y-k,x+radius,y);close()
                    }
                }
            }
        }.build()
    }
    private fun PathBuilder.roundRect(l:Float,t:Float,r:Float,b:Float,radius:Float) {
        moveTo(l+radius,t);lineTo(r-radius,t);quadTo(r,t,r,t+radius)
        lineTo(r,b-radius);quadTo(r,b,r-radius,b);lineTo(l+radius,b)
        quadTo(l,b,l,b-radius);lineTo(l,t+radius);quadTo(l,t,l+radius,t);close()
    }
}
