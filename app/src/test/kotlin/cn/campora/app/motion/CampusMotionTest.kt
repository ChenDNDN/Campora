package cn.campora.app.motion

import org.junit.Assert.*
import org.junit.Test
import cn.campora.app.design.*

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

    @Test fun fadeThroughIsAnExactReverseWithoutContentOverlap() {
        val root=CampusMotionScene("home",CampusMainPage("home",1))
        val detail=root.copy(page=CampusMainPage("weather",2))
        val settings=root.copy(settings=listOf(""))
        val child=settings.copy(settings=listOf("","常规"))
        val pairs=listOf(root to detail,settings to child,root to settings)
        assertEquals(.50f,PageMotion.handoff,.00001f)
        assertEquals(1f,PageMotion.outgoingAlpha(0f),.00001f)
        assertEquals(0f,PageMotion.incomingAlpha(0f),.00001f)
        assertEquals(0f,PageMotion.outgoingAlpha(PageMotion.handoff),.00001f)
        assertEquals(0f,PageMotion.incomingAlpha(PageMotion.handoff),.00001f)
        assertEquals(1f,PageMotion.incomingAlpha(1f),.00001f)
        for((a,b) in pairs) {
            val push=CampusMotionLeg(a,b)
            val pop=CampusMotionLeg(b,a)
            val gesture=CampusMotionLeg(b,a,predictive=true)
            assertTrue(push.forward)
            assertFalse(pop.forward)
            assertEquals(0f,pop.contentAlpha(true,.50f),.00001f)
            assertEquals(0f,pop.contentAlpha(false,.50f),.00001f)
            for(i in 0..100) {
                val p=i/100f
                for(leg in listOf(push,pop,gesture)) {
                    assertEquals(0f,leg.pageAlpha(false,p)*leg.pageAlpha(true,p),.00001f)
                }
                for(upper in listOf(true,false)) {
                    assertEquals(push.pageAlpha(upper,p),pop.pageAlpha(upper,1f-p),.00001f)
                    assertEquals(push.pageOffset(upper,p),pop.pageOffset(upper,1f-p),.00001f)
                    assertEquals(pop.pageAlpha(upper,p),gesture.pageAlpha(upper,p),.00001f)
                    assertEquals(pop.pageOffset(upper,p),gesture.pageOffset(upper,p),.00001f)
                    assertTrue(kotlin.math.abs(pop.pageOffset(upper,p))<=1f)
                }
                for(plane in CampusPagePlane.entries) {
                    assertEquals(push.planeAlpha(plane,p),pop.planeAlpha(plane,1f-p),.00001f)
                    assertEquals(push.planeOffset(plane,p),pop.planeOffset(plane,1f-p),.00001f)
                    assertEquals(pop.planeAlpha(plane,p),gesture.planeAlpha(plane,p),.00001f)
                    assertEquals(pop.planeOffset(plane,p),gesture.planeOffset(plane,p),.00001f)
                }
                if(a.plane!=b.plane) {
                    assertEquals(0f,push.planeAlpha(a.plane,p)*push.planeAlpha(b.plane,p),.00001f)
                    assertEquals(0f,pop.planeAlpha(a.plane,p)*pop.planeAlpha(b.plane,p),.00001f)
                }
            }
        }
    }

    @Test fun buttonBackAndGestureSettleShareSameForwardCurveAndCalmScannerFade() {
        assertEquals(320,PageMotion.scannerDurationMs)
        assertEquals(320,PageMotion.scannerRemainingDurationMs(0f,1f))
        assertEquals(160,PageMotion.scannerRemainingDurationMs(0.5f,1f))
        assertEquals(1,PageMotion.scannerRemainingDurationMs(1f,1f))
        for(scanner in listOf(false,true)) {
            assertEquals(0f,PageMotion.timeProgress(0f,scanner),.00001f)
            assertEquals(1f,PageMotion.timeProgress(1f,scanner),.00001f)
            var prev=0f
            for(i in 1..100) {
                val cur=PageMotion.timeProgress(i/100f,scanner)
                assertTrue(cur>=prev-1e-5f)
                prev=cur
            }
        }
        val root=CampusMotionScene("home",CampusMainPage("home",1))
        val detail=root.copy(page=CampusMainPage("weather",2))
        val push=CampusMotionLeg(root,detail)
        val pop=CampusMotionLeg(detail,root)
        val gesture=CampusMotionLeg(detail,root,predictive=true)
        for(i in 0..100) {
            val p=i/100f
            // Equal 50/50 fade-out and fade-in windows for push, button pop, and gesture pop.
            assertEquals(push.contentAlpha(true,p),pop.contentAlpha(true,p),.0001f)
            assertEquals(push.contentAlpha(false,p),pop.contentAlpha(false,p),.0001f)
            assertEquals(pop.contentAlpha(true,p),gesture.contentAlpha(true,p),.0001f)
            assertEquals(pop.contentAlpha(false,p),gesture.contentAlpha(false,p),.0001f)
        }
    }

    @Test fun scannerIsAStationaryCoverIncludingPredictiveReturn() {
        val root=CampusMotionScene("home",CampusMainPage("home",1))
        val settings=root.copy(settings=listOf(""))
        for(base in listOf(root,settings)) {
            val scanner=base.copy(scanner=true)
            val enter=CampusMotionLeg(base,scanner)
            val exit=CampusMotionLeg(scanner,base)
            val gesture=CampusMotionLeg(scanner,base,predictive=true)
            for(i in 0..100) {
                val p=i/100f
                assertEquals(p,enter.planeAlpha(CampusPagePlane.Scanner,p),.00001f)
                assertEquals(1f-p,exit.planeAlpha(CampusPagePlane.Scanner,p),.00001f)
                assertEquals(1f-p,gesture.planeAlpha(CampusPagePlane.Scanner,p),.00001f)
                for(leg in listOf(enter,exit,gesture)) {
                    assertEquals(1f,leg.planeAlpha(base.plane,p),.00001f)
                    for(plane in CampusPagePlane.entries) {
                        assertEquals(0f,leg.planeOffset(plane,p),.00001f)
                    }
                    assertEquals(0f,leg.pageOffset(true,p),.00001f)
                    assertEquals(0f,leg.pageOffset(false,p),.00001f)
                }
            }
        }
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
