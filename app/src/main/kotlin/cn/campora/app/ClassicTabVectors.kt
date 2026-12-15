package cn.campora.app

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource

/** Same 24-unit silhouettes and stroke geometry as BottomGlyph, sourced from res/ui/drawable/. */
internal object ClassicTabVectors {
    @DrawableRes
    fun resId(route: String): Int = when (route) {
        "home" -> R.drawable.ui_ic_tab_home
        "schedule" -> R.drawable.ui_ic_tab_schedule
        "my" -> R.drawable.ui_ic_tab_my
        else -> R.drawable.ui_ic_tab_services
    }

    @Composable
    fun get(route: String): ImageVector = ImageVector.vectorResource(resId(route))
}
