package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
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
