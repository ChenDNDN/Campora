package cn.campora.app.navigation

import org.junit.Assert.*
import org.junit.Test

class PersonalManagementNavigationTest {
    @Test fun schoolEntryAndAccountHaveIndependentRoots() {
        assertEquals(listOf("学校"),PersonalManagementNavigation.initialStack(PersonalManagementNavigation.section("my/school","bupt")!!))
        assertEquals(listOf("选择学校"),PersonalManagementNavigation.initialStack(PersonalManagementNavigation.section("my/school","none")!!))
        assertEquals(listOf("账户与安全"),PersonalManagementNavigation.initialStack(PersonalManagementNavigation.section("settings/account","bupt")!!))
        assertEquals(listOf("账户与安全"),PersonalManagementNavigation.initialStack("账户"))
        assertEquals(listOf(""),PersonalManagementNavigation.initialStack(PersonalManagementNavigation.section("settings","bupt")!!))
    }
    @Test fun directSchoolShortcutsReturnToActualCaller() {
        assertEquals(listOf("统一身份认证"),PersonalManagementNavigation.initialStack(PersonalManagementNavigation.section("my/auth","tust")!!))
        assertEquals(listOf("教务查询"),PersonalManagementNavigation.initialStack(PersonalManagementNavigation.section("my/academic","bupt")!!))
        assertEquals("学校",PersonalManagementNavigation.section("my/academic","tust"))
        assertEquals("选择学校",PersonalManagementNavigation.section("my/academic","none"))
        assertNull(PersonalManagementNavigation.section("settings/school","bupt"))
        assertNull(PersonalManagementNavigation.section("settings/academic","bupt"))
    }
    @Test fun selectionRetainsAuthOriginWithoutSettingsRoot() {
        assertEquals(SchoolSelectionDestination.Management(listOf("学校")),PersonalManagementNavigation.afterSchoolSelection(listOf("选择学校"),"bupt"))
        assertEquals(SchoolSelectionDestination.Management(listOf("学校","统一身份认证")),PersonalManagementNavigation.afterSchoolSelection(listOf("学校","统一身份认证","切换学校"),"tust"))
        assertEquals(SchoolSelectionDestination.Home,PersonalManagementNavigation.afterSchoolSelection(listOf("学校","切换学校"),"none"))
        assertEquals(SchoolSelectionDestination.Home,PersonalManagementNavigation.afterSchoolSelection(listOf("统一身份认证","切换学校"),"none"))
        assertEquals(SchoolSelectionDestination.Management(listOf("统一身份认证")),PersonalManagementNavigation.afterSchoolSelection(listOf("统一身份认证","切换学校"),"tust"))
        assertEquals(SchoolSelectionDestination.Management(listOf("学校")),PersonalManagementNavigation.afterSchoolSelection(listOf("学校","切换学校"),"bupt"))
    }
}
