package cn.campora.app.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** 56x34dp monochrome switch; parent row owns toggle semantics and feedback. */
@Composable internal fun CampusToggle(checked:Boolean) {
    val dark=MaterialTheme.colorScheme.background==CampusPalette.darkBackground
    val p by animateFloatAsState(if(checked) 1f else 0f,tween(180),label="switch")
    val offTrack=if(dark) Color(0xFF303030) else Color(0xFFF1F1F1)
    val onTrack=if(dark) Color.White else Color(0xFF111111)
    val offBorder=if(dark) Color(0xFF626262) else Color(0xFFBDBDBD)
    val thumb=if(dark) Color(0xFF202020) else Color.White
    Canvas(Modifier.size(56.dp,34.dp)) {
        val t=p.coerceIn(0f,1f)
        val r=size.height/2
        drawRoundRect(lerp(offTrack,onTrack,t),cornerRadius=CornerRadius(r))
        val line=2.dp.toPx()
        drawRoundRect(offBorder.copy(alpha=1f-t),topLeft=Offset(line/2,line/2),
            size=Size(size.width-line,size.height-line),cornerRadius=CornerRadius(r-line/2),style=Stroke(line))
        val cx=17.dp.toPx()+(size.width-34.dp.toPx())*t
        val radius=(9.dp+4.dp*t).toPx()
        drawCircle(thumb,radius,Offset(cx,r))
    }
}
