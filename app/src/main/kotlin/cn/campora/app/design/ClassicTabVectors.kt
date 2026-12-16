package cn.campora.app.design

import android.content.res.Resources
import androidx.annotation.XmlRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import cn.campora.app.R

/** Same 24-unit silhouettes and stroke geometry as BottomGlyph, loaded from res/ui/xml/. */
internal object ClassicTabVectors {
    @XmlRes
    fun resId(route: String): Int = when (route) {
        "home" -> R.xml.ui_ic_tab_home
        "schedule" -> R.xml.ui_ic_tab_schedule
        "my" -> R.xml.ui_ic_tab_my
        else -> R.xml.ui_ic_tab_services
    }

    @Composable
    fun get(route: String): ImageVector = UiGlyphLoader.get(resId(route))

    fun get(resources: Resources, route: String): ImageVector = UiGlyphLoader.load(resources, resId(route))
}
