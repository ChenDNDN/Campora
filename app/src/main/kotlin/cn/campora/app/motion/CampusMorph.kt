package cn.campora.app.motion

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Fixed, authored pairs in a 24-unit grid. Each contour contains a move and
// equally many cubic segments on both ends. No SVG parser or JS runtime.
internal class CampusMorphStroke(private val from:FloatArray,private val to:FloatArray) {
    init {
        require(from.size==to.size && from.size>=8 && (from.size-2)%6==0)
        require(from.all { it.isFinite() } && to.all { it.isFinite() })
    }
    val coordinateCount get()=from.size
    fun coordinate(index:Int,progress:Float):Float {
        val t=if(progress.isFinite()) progress.coerceIn(0f,1f) else 0f
        return when(t) {
            0f -> from[index]
            1f -> to[index]
            else -> from[index]+(to[index]-from[index])*t
        }
    }
}
private fun line(x1:Float,y1:Float,x2:Float,y2:Float)=floatArrayOf(
    x1,y1,x1+(x2-x1)/3f,y1+(y2-y1)/3f,
    x1+(x2-x1)*2f/3f,y1+(y2-y1)*2f/3f,x2,y2
)
private fun lineMorph(x1:Float,y1:Float,x2:Float,y2:Float,
    a1:Float,b1:Float,a2:Float,b2:Float)=CampusMorphStroke(line(x1,y1,x2,y2),line(a1,b1,a2,b2))
private fun diagonalCubics():FloatArray {
    val result=FloatArray(26)
    result[0]=6f;result[1]=6f
    for(i in 0 until 12) {
        val coordinate=6f+12f*(i+1)/12f
        result[2+i*2]=coordinate;result[3+i*2]=coordinate
    }
    return result
}

internal enum class CampusMorphPair(val strokes:List<CampusMorphStroke>) {
    MenuClose(listOf(
        lineMorph(3.36f,7.68f,20.64f,7.68f,5f,5f,19f,19f),
        lineMorph(3.36f,15.6f,14.16f,15.6f,5f,19f,19f,5f)
    )),
    PlusMinus(listOf(
        lineMorph(5f,12f,19f,12f,5f,12f,19f,12f),
        lineMorph(12f,5f,12f,19f,12f,12f,12f,12f)
    )),
    SearchClose(listOf(
        CampusMorphStroke(floatArrayOf(
            10f,4.5f,13.038f,4.5f,15.5f,6.962f,15.5f,10f,
            15.5f,13.038f,13.038f,15.5f,10f,15.5f,
            6.962f,15.5f,4.5f,13.038f,4.5f,10f,
            4.5f,6.962f,6.962f,4.5f,10f,4.5f
        ),diagonalCubics()),
        lineMorph(14f,14f,20f,20f,6f,18f,18f,6f)
    )),
    ChevronFlip(listOf(
        lineMorph(7f,10f,12f,15f,7f,14f,12f,9f),
        lineMorph(12f,15f,17f,10f,12f,9f,17f,14f)
    ))
}

/** Draw-phase progress read; the parent owns click target and haptics.
 * A reusable Path is reset per contour, with no per-frame path parsing. */
@Composable internal fun CampusMorphIcon(pair:CampusMorphPair,progress:()->Float,
    color:Color,modifier:Modifier=Modifier,description:String?=null) {
    val path=remember { Path() }
    Canvas(if(description==null) modifier else modifier.semantics { contentDescription=description }) {
        val t=progress()
        val sx=size.width/24f
        val sy=size.height/24f
        val stroke=Stroke(width=2.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round)
        pair.strokes.forEach { contour ->
            path.reset()
            path.moveTo(contour.coordinate(0,t)*sx,contour.coordinate(1,t)*sy)
            for(i in 2 until contour.coordinateCount step 6) {
                path.cubicTo(contour.coordinate(i,t)*sx,contour.coordinate(i+1,t)*sy,
                    contour.coordinate(i+2,t)*sx,contour.coordinate(i+3,t)*sy,
                    contour.coordinate(i+4,t)*sx,contour.coordinate(i+5,t)*sy)
            }
            drawPath(path,color,style=stroke)
        }
    }
}

@Composable internal fun CampusAnimatedMorphIcon(pair:CampusMorphPair,active:Boolean,
    color:Color,modifier:Modifier=Modifier,description:String?=null) {
    val progress=animateFloatAsState(if(active) 1f else 0f,
        animationSpec=spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=700f),
        label="campus morph")
    CampusMorphIcon(pair,{progress.value},color,modifier,description)
}
