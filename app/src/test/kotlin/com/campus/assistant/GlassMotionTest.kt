package com.campus.assistant

import org.junit.Assert.*
import org.junit.Test

class GlassMotionTest {
    @Test fun tierBoundaries() {
        assertEquals(GlassRenderingTier.GEOMETRIC,glassRenderingTier(26))
        assertEquals(GlassRenderingTier.GEOMETRIC,glassRenderingTier(30))
        assertEquals(GlassRenderingTier.HARDWARE_BLUR,glassRenderingTier(31))
        assertEquals(GlassRenderingTier.HARDWARE_BLUR,glassRenderingTier(32))
        assertEquals(GlassRenderingTier.SHADER,glassRenderingTier(33))
        assertEquals(GlassRenderingTier.SHADER,glassRenderingTier(36))
    }
    @Test fun rubberBandAndSnap() {
        assertTrue(GlassMotion.rubberBand(-3f,2) in -.24f..0f)
        assertTrue(GlassMotion.rubberBand(5f,2) in 2f..2.24f)
        assertEquals(1.25f,GlassMotion.rubberBand(1.25f,2),.0001f)
        assertEquals(1,GlassMotion.target(.38f,2f,2))
        assertEquals(0,GlassMotion.target(.4f,-5f,2))
        assertEquals(2,GlassMotion.target(2.3f,9f,2))
    }
    @Test fun centerCrossingAndArea() {
        assertEquals(1,GlassMotion.crossedCenters(.5f,1.1f,2))
        assertEquals(2,GlassMotion.crossedCenters(2.1f,.9f,2))
        assertEquals(0,GlassMotion.crossedCenters(.2f,.8f,2))
        assertEquals(0f,GlassMotion.tension(1f,2),.0001f)
        assertEquals(1f,GlassMotion.tension(1.5f,2),.0001f)
        val width=100f
        val height=52f
        val stretched=width*1.28f
        val squeezed=GlassMotion.conservedHeight(width,height,stretched)
        assertTrue(squeezed<height)
        assertEquals(GlassMotion.capsuleArea(width,height),
            GlassMotion.capsuleArea(stretched,squeezed),.002f)
    }
    @Test fun glassGeometryPressAndOptics() {
        val resting=glassGeometry(320f,62f,1f,1f,2,0f)
        val pressed=glassGeometry(320f,62f,1f,1f,2,1f)
        assertEquals(resting.width*1.1f,pressed.width,.001f)
        assertEquals(resting.height*1.1f,pressed.height,.001f)
        assertEquals(resting.x,pressed.x,.001f)
        assertTrue(pressed.height<62f)
        val middle=glassGeometry(320f,62f,1f,1.5f,2,0f)
        assertEquals(GlassMotion.capsuleArea(resting.width,resting.height),
            GlassMotion.capsuleArea(middle.width,middle.height),.002f)
        assertTrue(GlassOptics.forTheme(true).refractionStrength<GlassOptics.forTheme(false).refractionStrength)
    }
}
