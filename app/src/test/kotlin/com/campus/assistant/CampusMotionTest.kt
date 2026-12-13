package com.campus.assistant

import org.junit.Assert.*
import org.junit.Test

class CampusMotionTest {
    @Test fun noBounceAndReducedTravel() {
        assertEquals(.1f,PageMotion.distance,.00001f)
        assertEquals(400f,PageMotion.stiffness,.00001f)
        assertEquals(1f,PageMotion.damping,.00001f)
        assertEquals(108,PageMotion.offset(1080,true))
        assertEquals(-108,PageMotion.offset(1080,false))
    }

    @Test fun predictiveProgressIsBoundedAndReversible() {
        assertEquals(0f,PageMotion.previewFraction(-1f),.00001f)
        assertEquals(.5f,PageMotion.previewFraction(.5f),.00001f)
        assertEquals(1f,PageMotion.previewFraction(2f),.00001f)
    }

    @Test fun previousSceneUsesActualBackStack() {
        val root=CampusMotionScene("home",CampusMainPage("home",1))
        val detail=root.copy(page=CampusMainPage("weather",2))
        val settings=root.copy(settings=listOf("","常规","外观"))
        assertEquals(root,detail.back(root.page))
        assertEquals(settings.copy(settings=listOf("","常规")),settings.back(null))
        assertEquals(root,root.copy(settings=listOf("")).back(null))
        assertEquals(root,root.copy(scanner=true).back(null))
        assertEquals(settings,settings.copy(scanner=true).back(null))
        assertNull(root.back(null))
        assertEquals(CampusHeaderScene.Root,root.header)
        assertTrue(root.bottom)
        assertFalse(detail.bottom)
    }

    @Test fun pushPopShareReversibleOpaqueLowerLayer() {
        val root=CampusMotionScene("home",CampusMainPage("home",1))
        val detail=root.copy(page=CampusMainPage("weather",2))
        val push=CampusMotionLeg(root,detail)
        val pop=CampusMotionLeg(detail,root)
        assertTrue(push.forward)
        assertFalse(pop.forward)
        listOf(0f,.2f,.5f,.8f,1f).forEach { p ->
            assertEquals(1f,push.pageAlpha(false,p),.00001f)
            assertEquals(1f,pop.pageAlpha(false,p),.00001f)
            assertEquals(push.pageAlpha(true,p),pop.pageAlpha(true,1f-p),.00001f)
            assertEquals(push.pageOffset(true,p),pop.pageOffset(true,1f-p),.00001f)
            assertEquals(push.pageOffset(false,p),pop.pageOffset(false,1f-p),.00001f)
            assertEquals(p,push.fractionFor(0f,1f,p),.00001f)
        }
    }

    @Test fun tabStacksAreIndependentAndPreviewDoesNotPop() {
        val home=CampusRouteStack(listOf("home"))
        val daily=CampusRouteStack(listOf("schedule"))
        home.navigate("weather")
        home.navigate("notices")
        assertEquals(CampusMainPage("weather",2),home.previous)
        assertEquals("notices",home.page.route)
        assertEquals("schedule",daily.page.route)
        assertTrue(home.popBackStack())
        assertEquals("weather",home.page.route)
        home.reset("home")
        assertNull(home.previous)
    }
}
