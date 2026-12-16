package cn.campora.app.motion

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.*
import org.junit.Test
import cn.campora.app.design.*

class MenuMorphTest {
    @Test fun popupOverlaysTriggerAtTopRight() {
        val p=CampusPopupAnchor(23).calculatePosition(
            IntRect(320,50,368,98),IntSize(384,800),LayoutDirection.Ltr,IntSize(190,290))
        assertEquals(IntOffset(201,27),p)
    }
    @Test fun popupAlignsToTriggerBottomWhenThereIsNotEnoughSpace() {
        val p=CampusPopupAnchor(23).calculatePosition(
            IntRect(320,700,368,748),IntSize(384,800),LayoutDirection.Ltr,IntSize(190,290))
        assertEquals(481,p.y)
    }
    @Test fun settingsPopupOpensBelowTrigger() {
        val p=CampusPopupAnchor(23,4).calculatePosition(
            IntRect(320,50,368,98),IntSize(384,800),LayoutDirection.Ltr,IntSize(300,290))
        assertEquals(IntOffset(91,79),p)
    }
    @Test fun settingsPopupFlipsAboveWhenSpaceIsTight() {
        val p=CampusPopupAnchor(23,4).calculatePosition(
            IntRect(320,700,368,748),IntSize(384,800),LayoutDirection.Ltr,IntSize(300,290))
        assertEquals(IntOffset(91,429),p)
    }
    @Test fun shadowDefaultsAreLighterAndWider() {
        val menu=CampusShadows.lobes(CampusElevation.Menu)
        assertEquals(.05f,menu.first().alpha,.00001f)
        assertEquals(4.5f,menu.first().extent,.00001f)
        assertEquals(21f,menu.maxOf { it.extent+it.y },.00001f)
    }
}
