package cn.campora.app.design
import org.junit.Assert.*
import org.junit.Test
class CampusElevationTest {
    @Test fun levelsAndGaussianAreMonotone() {
        assertTrue(CampusShadows.lobes(CampusElevation.Flat).isEmpty())
        val levels=CampusElevation.entries.drop(1)
        assertTrue(levels.zipWithNext().all { (a,b) ->
            CampusShadows.lobes(a).maxOf { it.extent+it.y } < CampusShadows.lobes(b).maxOf { it.extent+it.y }
        })
        assertTrue(CampusShadows.ringAlpha(1f,8f,.1f)>CampusShadows.ringAlpha(6f,8f,.1f))
    }
    @Test fun sourceOverIncrementReachesTarget() {
        val previous=.03f
        val target=.09f
        val next=CampusShadows.incrementalAlpha(previous,target)
        assertEquals(target,previous+(1-previous)*next,.00001f)
    }
}
