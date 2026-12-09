package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
class BusinessNavigationTest {
    @Test fun routesAreUniqueAndShortcutsResolve() {
        assertEquals(BusinessNavigation.destinations.size,BusinessNavigation.destinations.map { it.route }.toSet().size)
        assertTrue(BusinessNavigation.shortcuts.all { BusinessNavigation.isInternal(it) })
        assertEquals(setOf("home","schedule","services"),BusinessNavigation.tabs.map { it.route }.toSet())
        assertTrue(BusinessNavigation.groups.flatMap { it.entries }.all { it.url!=null || BusinessNavigation.isInternal(it.route) })
    }
    @Test fun searchFindsKeywordsAndCategories() {
        assertTrue(BusinessNavigation.search("绩点").any { it.route=="grades" })
        assertTrue(BusinessNavigation.search("校园生活 班车").any { it.route=="bus" })
        assertTrue(BusinessNavigation.search("失物").any { it.route=="posts" })
        assertEquals("https://ucloud.bupt.edu.cn/",BusinessNavigation.external("official_cloud"))
        assertFalse(BusinessNavigation.isInternal("official_cloud"))
    }
}
