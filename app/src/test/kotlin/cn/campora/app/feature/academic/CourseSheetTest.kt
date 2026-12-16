package cn.campora.app.feature.academic

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import cn.campora.app.design.*
import cn.campora.app.navigation.*

class CourseSheetTest {
    @Test fun keepsSeparateTeachingWeeks() {
        assertEquals("第1–3、5、7–8周",CourseSheetInfo.weeks(listOf(1,3,3,2,5,8,7)))
        assertEquals("第9周",CourseSheetInfo.weeks(listOf(9)))
        assertEquals("周次未提供",CourseSheetInfo.weeks(emptyList()))
    }
    @Test fun lessonTimesAndMissingData() {
        assertEquals("时间未提供",CourseSheetInfo.time(JSONObject()))
        val course=JSONObject("""{"day":7,"startSlot":3,"endSlot":3,"start":"09:50","end":"10:35"}""")
        assertEquals("周日   ·   09:50 – 10:35   ·   第 3 节",CourseSheetInfo.time(course))
        assertTrue(CourseSheetInfo.time(course.put("endSlot",5)).endsWith("第 3–5 节"))
        assertEquals(.30f,CourseSheetInfo.fraction,0f)
    }
    @Test fun servicesKeepTheirRoute() {
        assertEquals("功能",BusinessNavigation.titles["services"])
        assertEquals("功能",destinations.single { it.route=="services" }.label)
        assertTrue(BusinessNavigation.isInternal("course/lesson"))
    }
}
