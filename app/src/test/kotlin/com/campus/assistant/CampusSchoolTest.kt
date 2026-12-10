package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
class CampusSchoolTest {
    @Test fun onlyBuptIsAvailable() {
        assertEquals(listOf("bupt"),CampusSchools.supported.map { it.id })
        assertNull(CampusSchools.find("other"))
        assertEquals(CampusSchools.bupt,CampusSchools.resolve("unknown"))
    }
    @Test fun campusesRequireAuthenticatedKnownSchool() {
        assertTrue(CampusSchools.availableCampuses("bupt",false).isEmpty())
        assertTrue(CampusSchools.availableCampuses("unknown",true).isEmpty())
        assertEquals(listOf("shahe" to "沙河校区","xitucheng" to "西土城路校区"),
            CampusSchools.availableCampuses("bupt",true))
    }
    @Test fun maskDoesNotExposeEntireId() {
        assertEquals("2026******",maskedSchoolId("2026123456"))
        assertEquals("****",maskedSchoolId("1234"))
        assertEquals("未认证",maskedSchoolId(""))
    }
}
