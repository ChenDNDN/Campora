package com.campus.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal object SettingsCapsule {
    val smallHeight=54.dp
    val largeHeight=70.dp
    val corner=27.dp
    val horizontal=16.dp
    val vertical=10.dp
    fun rowHeight(large:Boolean)=if(large) largeHeight else smallHeight
}

@Composable internal fun Modifier.settingsCapsule(panel:Color,outline:Color):Modifier {
    if(LocalCampusDesign.current==CampusDesignTheme.LIQUID_GLASS) {
        val shape=androidx.compose.material3.MaterialTheme.shapes.large
        return clip(shape).background(androidx.compose.material3.MaterialTheme.colorScheme.surface).campusGlassOutline(shape)
    }
    val shape=RoundedCornerShape(SettingsCapsule.corner)
    return campusShadow(CampusElevation.Content,SettingsCapsule.corner)
        .clip(shape).background(panel).border(1.dp,outline,shape)
}

internal fun Modifier.settingsRowHeight(large:Boolean=false):Modifier =
    heightIn(min=SettingsCapsule.rowHeight(large))

internal val SchoolAuthButtonTextSize=17.sp
internal fun Modifier.schoolAuthButtonSize():Modifier=fillMaxWidth().settingsRowHeight()
