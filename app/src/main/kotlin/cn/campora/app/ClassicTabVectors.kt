package cn.campora.app

import androidx.compose.ui.graphics.vector.ImageVector

/** Same 24-unit silhouettes and stroke geometry as BottomGlyph, compiled from src/main/res/ui/drawable/. */
internal object ClassicTabVectors {
    fun get(route: String): ImageVector = when (route) {
        "home" -> CamporaUiVectors.uiIcTabHome
        "schedule" -> CamporaUiVectors.uiIcTabSchedule
        "my" -> CamporaUiVectors.uiIcTabMy
        else -> CamporaUiVectors.uiIcTabServices
    }
}
