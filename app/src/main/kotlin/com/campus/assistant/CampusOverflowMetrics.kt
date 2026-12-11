package com.campus.assistant

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.LocalGlassDimensions

internal object CampusOverflowMetrics {
    val iconSize=24.dp
    val iconGap=14.dp
    val horizontal=16.dp
    val edge=10.dp
    val pitch=60.dp
}
@Composable internal fun campusOverflowPitch():Dp =
    CampusOverflowMetrics.pitch*LocalDensity.current.fontScale.coerceAtLeast(1f)

/** Match the actual text style used in FloatingMenuRow. The longest title or
 * subtitle determines width, not a fixed screen-dependent card width. */
@Composable internal fun campusOverflowWidth(labels:List<String>,subtitle:String=""):Dp {
    val measure=rememberTextMeasurer()
    val density=LocalDensity.current
    val maxTitle=labels.maxOfOrNull { title ->
        measure.measure(title,style=TextStyle(fontSize=17.sp,fontWeight=FontWeight.Medium),
            maxLines=1,softWrap=false).size.width
    } ?: 0
    val sub=if(subtitle.isBlank()) 0 else measure.measure(subtitle,
        style=TextStyle(fontSize=14.sp),maxLines=1,softWrap=false).size.width
    return with(density) { maxOf(maxTitle,sub).toDp() }+
        CampusOverflowMetrics.iconSize+CampusOverflowMetrics.iconGap+CampusOverflowMetrics.horizontal*2+8.dp
}

/** Inset, closed contour; use identical shape as the underlying material.
 * The stock Glasmio navigation bar remains untouched (it owns its moving rim). */
@Composable internal fun Modifier.campusGlassOutline(shape:Shape=CircleShape):Modifier {
    val dark=LocalCampusDark.current
    return border(0.75.dp,if(dark) Color.White.copy(alpha=.23f) else Color.Black.copy(alpha=.15f),shape)
}
@Composable internal fun Modifier.campusGlassCardOutline():Modifier =
    campusGlassOutline(ContinuousRoundedRectangle(LocalGlassDimensions.current.regularCornerRadius))
@Composable internal fun Modifier.campusGlassGroupOutline():Modifier =
    campusGlassOutline(ContinuousRoundedRectangle(26.dp))

/** Keep classic components unchanged; filled Material buttons in the glass
 * theme use the same closed rim as the app's custom glass surfaces. */
@Composable internal fun Modifier.campusGlassOutlineIfActive(shape:Shape=CircleShape):Modifier =
    if(LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS) campusGlassOutline(shape) else this
