package cn.campora.app.design

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.campora.app.data.*

internal object CampusOverflowMetrics {
    val iconSize=24.dp
    val iconGap=16.dp
    val horizontal=24.dp
    val edge=8.dp
    val pitch=48.dp
    // Native GlasmioMenu owns 10dp content inset on each side.
    val nativeInset=10.dp
    // Glasmio 0.1.6 menu row layout: 16dp gutter, 20dp icon slot, 12dp gap.
    val nativeRowHorizontal=16.dp
    val nativeIconSlot=20.dp
    val nativeIconGap=12.dp
    // Center the larger glyph in the native slot, then shift it toward the
    // leading edge to maintain the established gap to the label.
    val nativeIconOffset=nativeIconGap+(nativeIconSlot-iconSize)/2-iconGap
    val nativeWidthAdjustment=nativeInset*2+nativeRowHorizontal*2+nativeIconSlot+nativeIconGap-(horizontal*2+iconSize+iconGap)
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

