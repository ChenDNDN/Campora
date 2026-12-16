package cn.campora.app.feature.home

import cn.campora.app.school.bupt.BuptUcloudState
import cn.campora.app.school.bupt.MobileAcademicState
import cn.campora.app.school.bupt.UcloudAssignment
import cn.campora.app.school.bupt.UcloudCourse
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import cn.campora.app.data.*
import cn.campora.app.school.*

class CampusBusinessTest {
    private val identity=SchoolIdentity("123456","测试用户",1L,"bupt")
    private val live=MobileAcademicState(account="123456",connected=true,
        schedule=JSONObject().put("mobileLive",true).put("marker","live"),
        rooms=mapOf("shahe" to JSONObject().put("marker","shahe"),"xitucheng" to JSONObject().put("marker","xitucheng")))
    private fun context(school:CampusSchool=CampusSchools.bupt,who:SchoolIdentity?=identity,
        mobile:MobileAcademicState=live,qq:Boolean=false,campus:String="shahe")=
        CampusBusinessContext.resolve(school,campus,who,qq,"身份已记录",mobile)
    @Test fun schoolAndIdentityScopeRejectOtherAccountAndGuest() {
        val guest=context(CampusSchools.none)
        assertEquals(CampusStage.NO_SCHOOL,guest.stage)
        assertEquals(AccessGate.SELECT_SCHOOL,CampusBusinessPolicy.gate(guest,"schedule",false))
        assertEquals(AccessGate.SELECT_SCHOOL,CampusBusinessPolicy.gate(guest,"schedule/detail",false))
        assertEquals(AccessGate.OPEN,CampusBusinessPolicy.gate(guest,"services/detail",false))
        assertEquals(AccessGate.SELECT_SCHOOL,CampusBusinessPolicy.gate(guest,"official_academic",false))
        assertTrue(CampusBusinessPolicy.visibleGroups(guest,false).isEmpty())
        assertNull(guest.identity)
        val loading=context().copy(ready=false)
        assertEquals(AccessGate.LOADING,CampusBusinessPolicy.gate(loading,"schedule",false))
        assertTrue(CampusBusinessPolicy.visibleGroups(loading,false).isEmpty())
        assertEquals(0,CampusBusinessPolicy.data(loading,JSONObject(),false).length())
        val tust=context(CampusSchools.tust,identity.copy(schoolId="tust"),live,campus="tust_binhai")
        assertEquals(CampusStage.IDENTITY_RECORDED,tust.stage)
        assertEquals(AccessGate.UNSUPPORTED,CampusBusinessPolicy.gate(tust,"map",false))
        assertEquals(AccessGate.UNSUPPORTED,CampusBusinessPolicy.gate(tust,"schedule",false))
        assertEquals(AccessGate.UNSUPPORTED,CampusBusinessPolicy.gate(tust,"schedule/detail",false))
        assertFalse(tust.mobile.connected)
        val wrong=context(who=identity.copy(studentId="other"))
        assertEquals(CampusStage.IDENTITY_RECORDED,wrong.stage)
        assertEquals(AccessGate.CONNECT_ACADEMIC,CampusBusinessPolicy.gate(wrong,"grades",false))
    }
    @Test fun qqDoesNotGrantSchoolPermissionAndPublicServicesRemainAvailable() {
        val guest=context(who=null,qq=true)
        assertTrue(guest.qqSignedIn)
        assertEquals(CampusStage.SCHOOL_SELECTED,guest.stage)
        assertEquals(AccessGate.VERIFY_IDENTITY,CampusBusinessPolicy.gate(guest,"schedule",false))
        assertEquals(AccessGate.VERIFY_IDENTITY,CampusBusinessPolicy.gate(guest,"schedule/detail",false))
        assertEquals(AccessGate.OPEN,CampusBusinessPolicy.gate(context(),"schedule/detail",false))
        assertEquals(AccessGate.OPEN,CampusBusinessPolicy.gate(guest,"map",false))
        assertEquals(AccessGate.OPEN,CampusBusinessPolicy.gate(guest,"official_cloud",false))
        assertEquals(AccessGate.VERIFY_IDENTITY,CampusBusinessPolicy.gate(guest,"assignments",false))
        assertEquals(AccessGate.OPEN,CampusBusinessPolicy.gate(context(),"assignments",false))
        assertEquals(AccessGate.OPEN,CampusBusinessPolicy.gate(context(),"bupt_web/ucloud",false))
        assertEquals(AccessGate.UNSUPPORTED,CampusBusinessPolicy.gate(context(CampusSchools.tust,identity.copy(schoolId="tust"),live,campus="tust_binhai"),"bupt_web/ucloud",false))
        assertEquals(AccessGate.SELECT_CAMPUS,CampusBusinessPolicy.gate(context(campus=""),"rooms",false))
    }
    @Test fun archiveNeverAutoMergesIntoLiveOrLeaksAcrossSchool() {
        val backup=JSONObject().put("academicSchedule",JSONObject().put("marker","legacy").put("mobileLive",true))
            .put("assignmentSnapshot",JSONObject().put("marker","legacy")).put("tasks",JSONArray(listOf("removed")))
        assertTrue(CampusBusinessPolicy.hasArchive(backup))
        val online=CampusBusinessPolicy.data(context(),backup,false)
        assertEquals("live",online.getJSONObject("academicSchedule").text("marker"))
        assertFalse(online.has("assignmentSnapshot"))
        assertEquals("shahe",online.getJSONArray("classroomSnapshots").getJSONObject(0).text("marker"))
        val archive=CampusBusinessPolicy.data(context(),backup,true)
        assertEquals("legacy",archive.getJSONObject("academicSchedule").text("marker"))
        assertFalse(archive.getJSONObject("academicSchedule").has("mobileLive"))
        assertFalse(archive.has("tasks"))
        assertFalse(archive.has("classroomSnapshots"))
        assertFalse(CampusBusinessPolicy.visibleMobile(context(),true).connected)
        assertEquals(0,CampusBusinessPolicy.data(context(CampusSchools.none),backup,true).length())
        assertEquals(0,CampusBusinessPolicy.data(context(CampusSchools.tust),backup,true).length())
        assertEquals(0,CampusBusinessPolicy.data(context(who=identity.copy(studentId="other")),backup,false).length())
        assertEquals(0,CampusBusinessPolicy.reference(context(CampusSchools.tust),JSONObject().put("places",JSONArray())).length())
        assertTrue(backup.getJSONObject("academicSchedule").optBoolean("mobileLive"))
    }
    @Test fun onlyActualSchoolCapabilitiesAreListed() {
        val normal=CampusBusinessPolicy.visibleGroups(context(),false).flatMap { it.entries }.map { it.route }
        assertTrue("schedule" in normal && "map" in normal && "assignments" in normal)
        assertFalse("posts" in normal || "weather" in normal)
        val archive=CampusBusinessPolicy.visibleGroups(context(),true).flatMap { it.entries }.map { it.route }
        assertTrue("assignments" in archive && "posts" in archive)
        assertTrue(CampusBusinessPolicy.visibleGroups(context(CampusSchools.tust),true).isEmpty())
        val syncedUcloud=BuptUcloudState(
            account="123456",
            configured=true,
            courses=listOf(UcloudCourse("10","数据结构","张老师")),
            assignments=listOf(UcloudAssignment("99","10","数据结构","第一次实验","2026-12-20 23:59","99")),
            fetchedAt="2026-12-15T20:00:00+08:00"
        )
        val withUcloud=CampusBusinessContext.resolve(CampusSchools.bupt,"shahe",identity,false,"教学云会话已获取",live,syncedUcloud)
        val projected=CampusBusinessPolicy.data(withUcloud,JSONObject(),false)
        assertTrue(projected.has("assignmentSnapshot"))
        assertEquals(1,projected.getJSONObject("assignmentSnapshot").getJSONArray("items").length())
    }
    @Test fun navigationContextResetsOnlyWhenNeeded() {
        assertFalse(CampusNavigationPolicy.requiresReset("bupt" to null,"bupt" to "a",false,false))
        assertTrue(CampusNavigationPolicy.requiresReset("bupt" to "a","bupt" to null,false,false))
        assertTrue(CampusNavigationPolicy.requiresReset("bupt" to "a","bupt" to "b",false,false))
        assertTrue(CampusNavigationPolicy.requiresReset("bupt" to "a","none" to null,false,false))
        assertTrue(CampusNavigationPolicy.requiresReset("bupt" to "a","bupt" to "a",false,true))
        assertTrue(CampusNavigationPolicy.shouldPush("exams","grades"))
        assertFalse(CampusNavigationPolicy.shouldPush("grades","grades"))
        assertFalse(CampusNavigationPolicy.shouldPush("home","tasks"))
        assertEquals("home",CampusNavigationPolicy.backTab("my"))
    }
}
