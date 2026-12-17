package cn.campora.app.school.bupt

import cn.campora.app.*

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import cn.campora.app.data.*
import cn.campora.app.school.*

class MobileAcademicModelsTest {
    @Test fun scheduleAndWeekZero() {
        val current=JSONArray("""[{"week":"0","topInfo":[{"semesterId":"2026-2027-1"}],"date":[{"mxrq":"2026-08-24","zc":"0","xqid":"1"}]}]""")
        val all=JSONArray("""[{"item":[[[{"courseName":"示例课程","classTime":"1030405","weekDay":"1","classWeekDetails":",1,2,3,","startTime":"09:50","endTIme":"12:15"}]]]}]""")
        val result=MobileAcademicModels.schedule(current,all)
        assertEquals("2026-08-31",result.text("termStart"))
        val c=result.getJSONArray("courses").getJSONObject(0)
        assertEquals(3,c.getInt("startSlot"))
        assertEquals(5,c.getInt("endSlot"))
        assertEquals(listOf(1,2,3),c.getJSONArray("weeks").ints())
    }
    @Test fun gradesKeepZeroAndText() {
        val raw=JSONArray("""[{"pjxfjd":null,"achievement":[{"courseName":"零分示例","fraction":0,"credit":0},{"courseName":"文字成绩","fraction":"通过"},{"courseName":"未公布","fraction":null}]}]""")
        val items=MobileAcademicModels.grades(raw,"2026-2027-1",null).getJSONArray("terms").getJSONObject(0).getJSONArray("items")
        assertEquals("0",items.getJSONObject(0).text("score"))
        assertEquals("0",items.getJSONObject(0).text("credit"))
        assertEquals("通过",items.getJSONObject(1).text("score"))
        assertEquals("未公布",items.getJSONObject(2).text("score"))
    }
    @Test fun examAndRoomsMapOnlyKnownFields() {
        val exams=MobileAcademicModels.exams(JSONArray("""[{"courseName":"合成考试","time":"2026-12-21 08:30-10:00","examinationPlace":"示例考场","token":"private"}]"""),"2026-2027-1")
        assertFalse(exams.toString().contains("private"))
        assertEquals("示例考场",exams.getJSONArray("items").getJSONObject(0).text("place"))
        val rooms=MobileAcademicModels.rooms(JSONArray("""[{"NODENAME":"4","CLASSROOMS":"示例-101(90),示例-102(80)"}]"""),"shahe")
        assertEquals(2,rooms.getJSONArray("periods").getJSONObject(0).getJSONArray("rooms").length())
    }
    @Test fun campusIdAndShaheClassroomPayloadMatchSchoolApi() {
        assertEquals("01", mobileCampusId("xitucheng"))
        assertEquals("04", mobileCampusId("shahe"))
        val shaheRaw = JSONArray(
            """[{"CLASSROOMS":"教学实验综合楼-N103(230),教学实验综合楼-S103(230),智慧教学楼-114(65)","NODETIME":"08:00-08:45","NODENAME":"1"}]"""
        )
        val parsed = MobileAcademicModels.rooms(shaheRaw, "shahe")
        assertEquals("shahe", parsed.text("campus"))
        val period = parsed.getJSONArray("periods").getJSONObject(0)
        assertEquals("第 1 节", period.text("name"))
        assertEquals(3, period.getJSONArray("rooms").length())
        assertEquals("教学实验综合楼-N103(230)", period.getJSONArray("rooms").getString(0))
        assertThrows(IllegalStateException::class.java) {
            MobileAcademicModels.rooms(JSONArray("""[{"CLASSROOMS":{"array":false}}]"""), "shahe")
        }
    }
    @Test fun liveProjectionIsAccountScopedAndDoesNotChangeBackup() {
        val backup=JSONObject().put("nickname","同学")
        val identity=SchoolIdentity("123456","测试",1,"bupt")
        val state=MobileAcademicState(account="123456",connected=true,schedule=JSONObject().put("mobileLive",true))
        assertTrue(scopedAcademicData(state,"bupt",identity,"shahe").has("academicSchedule"))
        assertFalse(backup.has("academicSchedule"))
        assertFalse(scopedAcademicData(state,"tust",identity,"shahe").has("academicSchedule"))
        assertFalse(scopedAcademicData(state,"bupt",identity.copy(studentId="654321"),"shahe").has("academicSchedule"))
    }
}
