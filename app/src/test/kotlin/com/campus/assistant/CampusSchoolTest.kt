package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
class CampusSchoolTest {
    @Test fun schoolsAreGroupedAndSorted() {
        assertEquals(listOf("bupt","tust"),CampusSchools.supported.map { it.id })
        assertEquals(listOf('B','T'),CampusSchools.groups.keys.toList())
        val a=CampusSchool("a","北测试","",firstPinyin="bei",firstStrokes=5)
        val z=CampusSchool("z","贝测试","",firstPinyin="bei",firstStrokes=4)
        assertEquals(listOf("z","a"),CampusSchools.sorted(listOf(a,z)).map { it.id })
        assertNull(CampusSchools.find("other"))
        assertEquals(CampusSchools.bupt,CampusSchools.resolve("unknown"))
    }
    @Test fun campusesRequireAuthenticatedKnownSchool() {
        assertTrue(CampusSchools.availableCampuses("bupt",false).isEmpty())
        assertTrue(CampusSchools.availableCampuses("unknown",true).isEmpty())
        assertEquals(listOf("shahe" to "沙河校区","xitucheng" to "西土城路校区"),
            CampusSchools.availableCampuses("bupt",true))
    }
    @Test fun tustCampusesAreIndependent() {
        assertTrue(CampusSchools.availableCampuses("tust",false).isEmpty())
        assertEquals(listOf("tust_binhai" to "滨海校区","tust_hexi" to "河西校区"),
            CampusSchools.availableCampuses("tust",true))
        assertEquals("tust_hexi",CampusSchools.selectedCampus(CampusSchools.tust,"tust_hexi"))
        assertEquals("",CampusSchools.selectedCampus(CampusSchools.tust,"shahe"))
        assertEquals("",CampusSchools.selectedCampus(CampusSchools.bupt,"tust_hexi"))
    }
    @Test fun maskDoesNotExposeEntireId() {
        assertEquals("2026******",maskedSchoolId("2026123456"))
        assertEquals("****",maskedSchoolId("1234"))
        assertEquals("未认证",maskedSchoolId(""))
    }
}
