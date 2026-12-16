package cn.campora.app.navigation
import org.junit.Assert.*
import org.junit.Test
import cn.campora.app.design.*
import cn.campora.app.feature.home.*
class BusinessNavigationTest {
    @Test fun routesAreUniqueAndShortcutsResolve() {
        assertEquals(BusinessNavigation.destinations.size,BusinessNavigation.destinations.map { it.route }.toSet().size)
        assertTrue(BusinessNavigation.shortcuts.all { BusinessNavigation.isInternal(it) })
        assertTrue(BusinessNavigation.isTab("my"))
        assertTrue(BusinessNavigation.isInternal("my"))
        assertEquals(BusinessNavigation.tabs.map { it.route },destinations.map { it.route })
        assertEquals(setOf("home","schedule","services","my"),BusinessNavigation.tabs.map { it.route }.toSet())
        assertTrue(BusinessNavigation.groups.flatMap { it.entries }.all { it.url!=null || BusinessNavigation.isInternal(it.route) })
    }
    @Test fun dailyTabsAreOrderedAndSeparateFromFullScreenRoutes() {
        assertEquals(listOf("课程表","空教室","班车","作业","考试"),dailyDestinations.map { it.label })
        assertEquals(listOf("schedule","rooms","bus","assignments","exams"),dailyDestinations.map { it.route })
        assertEquals("日常",BusinessNavigation.tabs.first { it.route=="schedule" }.title)
        assertEquals("日常",destinations.first { it.route=="schedule" }.label)
        assertTrue(dailyDestinations.all { BusinessNavigation.isInternal(it.route) })
        assertEquals("schedule/detail",CampusNavigationPolicy.detailRoute("schedule"))
        assertEquals("services/detail",CampusNavigationPolicy.detailRoute("services"))
        assertEquals("rooms",CampusNavigationPolicy.detailRoute("rooms"))
        assertTrue(BusinessNavigation.isInternal("schedule/detail"))
        assertTrue(BusinessNavigation.isInternal("services/detail"))
        assertFalse(BusinessNavigation.isTab("schedule/detail"))
        assertTrue(CampusNavigationPolicy.showsMainChrome("schedule","schedule"))
        assertTrue(CampusNavigationPolicy.showsMainChrome("home","home"))
        assertFalse(CampusNavigationPolicy.showsMainChrome("home","schedule/detail"))
        assertFalse(CampusNavigationPolicy.showsMainChrome("schedule","course/{courseId}"))
        assertFalse(CampusNavigationPolicy.showsMainChrome("services","exams"))
    }
    @Test fun classicChromeBlocksOnlyTheSolidBand() {
        assertEquals(112,MainChromeMetrics.topBlurDp)
        assertEquals(124,MainChromeMetrics.classicBottomBlurDp)
        assertEquals(62,MainChromeMetrics.classicBottomSolidDp)
        assertEquals(62,MainChromeMetrics.classicTabSlotDp)
        assertTrue(MainChromeMetrics.classicTabSlotDp>48)
        assertTrue(MainChromeMetrics.classicBottomBlurDp>MainChromeMetrics.classicBottomSolidDp)
        assertEquals(10,MainChromeMetrics.topSolidExtraDp)
    }
    @Test fun dailyHeaderAlignsTextNotTheUnderline() {
        assertEquals(.25f,DailyHeaderMetrics.underlineGapFraction,.0001f)
        assertEquals(13,DailyHeaderMetrics.labelTop(48,22))
        assertEquals(8,DailyHeaderMetrics.labelTop(48,32))
        assertEquals(24,DailyHeaderMetrics.labelTop(48,22)+22/2)
    }
    @Test fun removedPersonalRoutesHaveNoEntries() {
        for(route in listOf("tasks","materials","reservations")) {
            assertFalse(BusinessNavigation.isInternal(route))
            assertFalse(BusinessNavigation.titles.containsKey(route))
            assertFalse(BusinessNavigation.shortcuts.contains(route))
        }
        assertTrue(BusinessNavigation.isInternal("posts"))
    }
    @Test fun removedGlobalSearchAndExternalRoutes() {
        assertFalse(BusinessNavigation.isInternal("search"))
        assertFalse(BusinessNavigation.titles.containsKey("search"))
        assertEquals("https://ucloud.bupt.edu.cn/",BusinessNavigation.external("official_cloud"))
        assertFalse(BusinessNavigation.isInternal("official_cloud"))
    }
}
