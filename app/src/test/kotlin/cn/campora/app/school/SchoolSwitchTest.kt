package cn.campora.app.school
import org.junit.Assert.*
import org.junit.Test
class SchoolSwitchTest {
    @Test fun noSchoolCanBeSelectedOrCleared() {
        assertTrue(canSwitchSchool("none","tust",false,false))
        assertTrue(canSwitchSchool("bupt","none",false,false))
        assertFalse(canSwitchSchool("bupt","none",true,false))
        assertTrue(canSwitchSchool("bupt","none",true,true))
    }
    @Test fun reselectCurrentSchoolDoesNotRequireLogout() {
        assertTrue(canSwitchSchool("bupt","bupt",true,false))
    }
    @Test fun refusesUnsupportedSchools() {
        assertFalse(canSwitchSchool("bupt","unknown",true,true))
        assertFalse(canSwitchSchool("bupt","unknown",false,true))
    }
    @Test fun authenticatedSwitchRequiresConfirmation() {
        assertFalse(canSwitchSchool("other","bupt",true,false))
        assertTrue(canSwitchSchool("other","bupt",true,true))
        assertTrue(canSwitchSchool("other","bupt",false,false))
    }
}
