package cn.campora.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ChatGPT-style capsule geometry for Settings & My pages:
 *  - Small capsule (single row): 54dp height with 27dp corner = exact full pill.
 *  - Large capsule (two-line row / grouped container): 70dp+ height with 27dp corner. */
internal object SettingsCapsule {
    val smallHeight = 54.dp
    val largeHeight = 70.dp
    val corner = 27.dp
    val horizontal = 16.dp
    val vertical = 10.dp
    fun rowHeight(large: Boolean) = if (large) largeHeight else smallHeight
}

@Composable internal fun Modifier.settingsCapsule(panel: Color, outline: Color): Modifier {
    val dark = LocalCampusDark.current
    val shape = RoundedCornerShape(SettingsCapsule.corner)
    val stroke = CampusPalette.cardBorder(dark)
    return clip(shape).background(panel)
        .then(if (stroke.alpha > 0f) Modifier.border(.5.dp, stroke, shape) else Modifier)
}

@Composable internal fun SettingsCapsuleDivider(
    startIndent: Dp = SettingsCapsule.horizontal,
    endIndent: Dp = SettingsCapsule.horizontal
) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent, end = endIndent),
        thickness = .5.dp,
        color = CampusPalette.divider(LocalCampusDark.current)
    )
}

internal fun Modifier.settingsRowHeight(large: Boolean = false): Modifier =
    heightIn(min = SettingsCapsule.rowHeight(large))

internal val SchoolAuthButtonTextSize = 17.sp
internal fun Modifier.schoolAuthButtonSize(): Modifier = fillMaxWidth().settingsRowHeight()

/** Unified small hint note with a crisp transparent-background outlined exclamation circle matching the hint text style. */
@Composable internal fun CampusHintNote(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = CampusPalette.muted(LocalCampusDark.current),
    fontSize: TextUnit = 13.sp,
    lineHeight: TextUnit = 19.sp
) {
    val density = LocalDensity.current
    val iconSize = with(density) { (fontSize.toPx() * 1.04f).toDp() }.coerceIn(12.dp, 16.dp)
    val firstLineHeight = with(density) { lineHeight.toDp() }
    val topOffset = ((firstLineHeight - iconSize) / 2f).coerceAtLeast(0.dp)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(Modifier.padding(top = topOffset).size(iconSize)) {
            val stroke = 1.1.dp.toPx()
            val radius = (size.minDimension - stroke) / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawCircle(
                color = color,
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = stroke)
            )
            // Exclamation stem
            drawLine(
                color = color,
                start = Offset(cx, size.height * .27f),
                end = Offset(cx, size.height * .57f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            // Exclamation dot
            drawCircle(
                color = color,
                radius = stroke * .65f,
                center = Offset(cx, size.height * .73f)
            )
        }
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
