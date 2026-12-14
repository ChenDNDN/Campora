package com.campus.assistant

import org.junit.Assert.*
import org.junit.Test

class CampusMotionTest {
    @Test fun noBounceAndReducedTravel() {
        assertEquals(.05f,PageMotion.distance,.00001f)
        assertEquals(400f,PageMotion.stiffness,.00001f)
        assertEquals(1f,PageMotion.damping,.00001f)
        assertEquals(54,PageMotion.offset(1080,true))
        assertEquals(-54,PageMotion.offset(1080,false))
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

    @Test fun fadeThroughNeverOverlapsContentInEitherDirection() {
        val root=CampusMotionScene("home",CampusMainPage("home",1))
        val detail=root.copy(page=CampusMainPage("weather",2))
        val settings=root.copy(settings=listOf(""))
        val scanner=root.copy(scanner=true)
        val push=CampusMotionLeg(root,detail)
        val pop=CampusMotionLeg(detail,root)
        assertTrue(push.forward)
        assertFalse(pop.forward)
        assertEquals(.42f,PageMotion.handoff,.00001f)
        assertEquals(1f,PageMotion.outgoingAlpha(0f),.00001f)
        assertEquals(0f,PageMotion.incomingAlpha(0f),.00001f)
        assertEquals(0f,PageMotion.outgoingAlpha(PageMotion.handoff),.00001f)
        assertEquals(0f,PageMotion.incomingAlpha(PageMotion.handoff),.00001f)
        assertEquals(1f,PageMotion.incomingAlpha(1f),.00001f)
        for(i in 0..100) {
            val p=i/100f
            for(leg in listOf(push,pop)) {
                assertEquals(0f,leg.pageAlpha(false,p)*leg.pageAlpha(true,p),.00001f)
                assertEquals(p,leg.fractionFor(0f,1f,p),.00001f)
            }
            for(leg in listOf(CampusMotionLeg(root,settings),CampusMotionLeg(settings,root),
                CampusMotionLeg(root,scanner),CampusMotionLeg(scanner,root))) {
                assertEquals(0f,leg.planeAlpha(leg.from.plane,p)*leg.planeAlpha(leg.to.plane,p),.00001f)
            }
        }
        assertEquals(1f,push.pageAlpha(false,0f),.00001f)
        assertEquals(1f,push.pageAlpha(true,1f),.00001f)
        assertEquals(1f,pop.pageAlpha(true,0f),.00001f)
        assertEquals(1f,pop.pageAlpha(false,1f),.00001f)
    }

    @Test fun predictivePagesStayOpaqueAndTravelToTheEdge() {
        val root=CampusMotionScene("home",CampusMainPage("home",1))
        val detail=root.copy(page=CampusMainPage("weather",2))
        val settings=root.copy(settings=listOf(""))
        val pop=CampusMotionLeg(detail,root,predictive=true)
        val cross=CampusMotionLeg(settings,root,predictive=true)
        for(p in listOf(0f,.25f,.5f,1f)) {
            assertEquals(1f,pop.pageAlpha(true,p),.00001f)
            assertEquals(1f,pop.pageAlpha(false,p),.00001f)
            assertEquals(p,pop.pageOffset(true,p)*PageMotion.distance,.00001f)
            assertEquals(1f,cross.planeAlpha(CampusPagePlane.Settings,p),.00001f)
            assertEquals(1f,cross.planeAlpha(CampusPagePlane.Main,p),.00001f)
            assertEquals(p,cross.planeOffset(CampusPagePlane.Settings,p),.00001f)
        }
        val ordinaryScanner=CampusMotionLeg(root,root.copy(scanner=true))
        assertEquals(0f,ordinaryScanner.planeOffset(CampusPagePlane.Scanner,.5f),.00001f)
    }

    @Test fun menuActionWaitsForRealCloseAndRunsOnlyOnce() {
        val queue=CampusOverflowActionQueue()
        var calls=0
        assertFalse(queue.offer(false) { calls++ })
        assertTrue(queue.offer(true) { calls++ })
        assertFalse(queue.offer(true) { calls+=10 })
        queue.dispatch(false)
        assertEquals(0,calls)
        assertTrue(queue.awaitingAction)
        queue.dispatch(true)
        queue.dispatch(true)
        assertEquals(1,calls)
        assertFalse(queue.awaitingAction)
        assertTrue(queue.offer(true) { calls++ })
        queue.discard()
        queue.dispatch(true)
        assertEquals(1,calls)
        assertFalse(queue.awaitingAction)
        val returned=CampusOverflowSelection()
        assertFalse(returned.isOpenOrClosing)
        assertFalse(returned.select { calls++ })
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
