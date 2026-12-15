package cn.campora.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object SettingsCapsule {
    val smallHeight=54.dp
    val largeHeight=70.dp
    val corner=24.dp
    val horizontal=16.dp
    val vertical=10.dp
    fun rowHeight(large:Boolean)=if(large) largeHeight else smallHeight
}

@Composable internal fun Modifier.settingsCapsule(panel:Color,outline:Color):Modifier {
    val dark=LocalCampusDark.current
    val shape=RoundedCornerShape(SettingsCapsule.corner)
    val stroke=CampusPalette.cardBorder(dark)
    return clip(shape).background(panel)
        .then(if(stroke.alpha>0f) Modifier.border(.5.dp,stroke,shape) else Modifier)
}

internal fun Modifier.settingsRowHeight(large:Boolean=false):Modifier =
    heightIn(min=SettingsCapsule.rowHeight(large))

internal val SchoolAuthButtonTextSize=17.sp
internal fun Modifier.schoolAuthButtonSize():Modifier=fillMaxWidth().settingsRowHeight()
