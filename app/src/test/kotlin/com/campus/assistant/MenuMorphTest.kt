package com.campus.assistant

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.*
import org.junit.Test

class MenuMorphTest {
    @Test fun popupIsIndependentAndAnchoredBelowButton() {
        val p=CampusPopupAnchor(23,6).calculatePosition(
            IntRect(320,50,368,98),IntSize(384,800),LayoutDirection.Ltr,IntSize(190,290))
        assertEquals(IntOffset(201,81),p)
    }
    @Test fun popupFlipsAboveWhenThereIsNotEnoughSpace() {
        val p=CampusPopupAnchor(23,6).calculatePosition(
            IntRect(320,700,368,748),IntSize(384,800),LayoutDirection.Ltr,IntSize(190,290))
        assertEquals(427,p.y)
    }
    @Test fun shadowDefaultsAreLighterAndWider() {
        val menu=CampusShadows.lobes(CampusElevation.Menu)
        assertEquals(.05f,menu.first().alpha,.00001f)
        assertEquals(4.5f,menu.first().extent,.00001f)
        assertEquals(21f,menu.maxOf { it.extent+it.y },.00001f)
    }
}
