package cn.campora.app.design

import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.campora.app.data.*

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
internal val SchoolAuthButtonContentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp)
internal fun Modifier.schoolAuthButtonSize(): Modifier = fillMaxWidth().settingsRowHeight()

@Composable internal fun CampusCenteredButtonText(
    text: String,
    fontSize: TextUnit = SchoolAuthButtonTextSize,
    fontWeight: FontWeight = FontWeight.Medium,
    color: Color = Color.Unspecified
) {
    Text(
        text = text,
        color = color,
        fontSize = fontSize,
        lineHeight = fontSize,
        fontWeight = fontWeight,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = LocalTextStyle.current.copy(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both
            )
        )
    )
}

/** The shared info glyph follows the first line, including when a note wraps. */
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
        // The 24-unit glyph has a 20-unit circle. Keep its visible diameter aligned with the text.
        Box(Modifier.padding(top = topOffset).size(iconSize), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = SettingsGlyphs.info,
                contentDescription = null,
                tint = color,
                modifier = Modifier.requiredSize(iconSize * 1.2f)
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
