package cn.campora.app.reminder

import cn.campora.app.feature.home.CampusBusinessContext
import cn.campora.app.feature.home.CampusBusinessPolicy
import cn.campora.app.feature.home.SchoolProviders
import cn.campora.app.school.SchoolIdentity
import cn.campora.app.school.bupt.BuptUcloudState
import cn.campora.app.school.bupt.MobileAcademicState
import cn.campora.app.school.bupt.UcloudAssignment
import cn.campora.app.school.bupt.UcloudCourse
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderDecouplingBehaviorTest {

    private val identityA = SchoolIdentity("2023210001", "张三", 1_700_000_000_000L, "bupt")
    private val baseNow = ReminderPlan.parseDateTime("2026-12-07 07:30")!!

    private fun sampleSchedule() = JSONObject(
        """
        {
          "termStart": "2026-12-07",
          "weeks": 2,
          "courses": [
            { "id": "c_math", "day": 1, "weeks": [1], "start": "08:00", "end": "08:45", "name": "高数", "room": "N101" }
          ]
        }
        """.trimIndent()
    )

    private fun sampleExams() = JSONObject(
        """
        {
          "kind": "exams",
          "items": [
            { "name": "高数期末", "time": "2026-12-10 09:00", "place": "N101" }
          ]
        }
        """.trimIndent()
    )

    private fun sampleUcloud() = BuptUcloudState(
        account = identityA.studentId,
        fetchedAt = "2026-12-07T07:00:00+08:00",
        courses = listOf(UcloudCourse("u1", "算法设计", "王老师")),
        assignments = listOf(
            UcloudAssignment("hw_pending", "u1", "算法设计", "未提交作业", "2026-12-08 23:59", "99"),
            UcloudAssignment("hw_done", "u1", "算法设计", "已提交作业", "2026-12-08 23:59", "0"),
            UcloudAssignment("hw_graded", "u1", "算法设计", "已批改作业", "2026-12-08 23:59", "1")
        )
    )

    @Test
    fun ucloudHomeworkSchedulesWithoutMobileAcademicConnectionAndFiltersSubmitted() {
        val business = CampusBusinessContext(
            provider = SchoolProviders.resolve("bupt"),
            campus = "shahe",
            identity = identityA,
            qqSignedIn = false,
            schoolSessionLabel = "已验证",
            mobile = MobileAcademicState(account = identityA.studentId, connected = false),
            ucloud = sampleUcloud(),
            ready = true
        )
        val data = CampusBusinessPolicy.data(business, JSONObject(), archive = false)
        val opt = ReminderOptions(enabled = true, before = true, exams = true, homework = true, bus = true)
        val plan = ReminderSyncPolicy.plan(opt, business, data, archive = false)

        assertTrue(plan.scope.isNotEmpty())
        assertTrue(plan.spec.homeworkAvailable)
        assertEquals(false, plan.spec.scheduleAvailable)
        assertEquals(false, plan.spec.examsAvailable)
        assertEquals("shahe", plan.spec.busCampus)
        assertTrue("教学云作业" in plan.sourceLabels)

        val events = ReminderPlan.planEvents(opt, plan.scope, plan.spec, plan.input, emptyList(), baseNow)
        assertEquals(1, events.size)
        assertEquals(ReminderKind.HOMEWORK, events.single().kind)
        assertEquals("未提交作业", events.single().title)
        assertEquals("hw_pending", events.single().id)
    }

    @Test
    fun disconnectingMobileClearsCoursesAndExamsWhilePreservingUcloudHomeworkAndBus() {
        val connectedBusiness = CampusBusinessContext(
            provider = SchoolProviders.resolve("bupt"),
            campus = "shahe",
            identity = identityA,
            qqSignedIn = false,
            schoolSessionLabel = "已验证",
            mobile = MobileAcademicState(
                account = identityA.studentId,
                connected = true,
                schedule = sampleSchedule(),
                exams = sampleExams()
            ),
            ucloud = sampleUcloud(),
            ready = true
        )
        val opt = ReminderOptions(enabled = true, before = true, exams = true, homework = true, bus = true)
        val connectedData = CampusBusinessPolicy.data(connectedBusiness, JSONObject(), archive = false)
        val connectedPlan = ReminderSyncPolicy.plan(opt, connectedBusiness, connectedData, archive = false)
        val initialEvents = ReminderPlan.planEvents(opt, connectedPlan.scope, connectedPlan.spec, connectedPlan.input, emptyList(), baseNow)
        assertTrue(initialEvents.any { it.kind == ReminderKind.COURSE })
        assertTrue(initialEvents.any { it.kind == ReminderKind.EXAM })
        assertTrue(initialEvents.any { it.kind == ReminderKind.HOMEWORK })

        // Disconnect mobile academic explicitly (busy = false, connected = false) while ucloud & campus stay valid
        val disconnectedBusiness = connectedBusiness.copy(
            mobile = MobileAcademicState(account = identityA.studentId, connected = false, busy = false)
        )
        val disconnectedData = CampusBusinessPolicy.data(disconnectedBusiness, JSONObject(), archive = false)
        val disconnectedPlan = ReminderSyncPolicy.plan(opt, disconnectedBusiness, disconnectedData, archive = false)
        val afterEvents = ReminderPlan.planEvents(opt, disconnectedPlan.scope, disconnectedPlan.spec, disconnectedPlan.input, initialEvents, baseNow)

        assertTrue(afterEvents.none { it.kind == ReminderKind.COURSE })
        assertTrue(afterEvents.none { it.kind == ReminderKind.EXAM })
        assertEquals(1, afterEvents.count { it.kind == ReminderKind.HOMEWORK })
        assertEquals("shahe", disconnectedPlan.spec.busCampus)
    }

    @Test
    fun switchingSchoolOrLoggingOutClearsAllIdentityAndBusReminders() {
        val ucloudData = JSONObject().put("assignmentSnapshot", sampleUcloud().snapshot)
        val opt = ReminderOptions(enabled = true, before = true, exams = true, homework = true, bus = true)

        // School logout -> identity == null on BUPT clears course/exam/homework scope (bus still respects BUPT campus)
        val loggedOutBupt = CampusBusinessContext(
            provider = SchoolProviders.resolve("bupt"),
            campus = "shahe",
            identity = null,
            qqSignedIn = false,
            schoolSessionLabel = "未认证",
            mobile = MobileAcademicState(),
            ready = true
        )
        val loggedOutPlan = ReminderSyncPolicy.plan(opt, loggedOutBupt, ucloudData, archive = false)
        assertEquals("", loggedOutPlan.scope)
        val loggedOutEvents = ReminderPlan.planEvents(opt, loggedOutPlan.scope, loggedOutPlan.spec, loggedOutPlan.input, emptyList(), baseNow)
        assertTrue(loggedOutEvents.isEmpty())

        // Switching to TUST clears everything including busCampus
        val tustBusiness = CampusBusinessContext(
            provider = SchoolProviders.resolve("tust"),
            campus = "binhai",
            identity = SchoolIdentity("tust01", "李四", 1_700_000_000_000L, "tust"),
            qqSignedIn = false,
            schoolSessionLabel = "已验证",
            mobile = MobileAcademicState(),
            ready = true
        )
        val tustPlan = ReminderSyncPolicy.plan(opt, tustBusiness, ucloudData, archive = false)
        assertEquals("", tustPlan.scope)
        assertEquals("", tustPlan.spec.busCampus)
        assertTrue(ReminderPlan.planEvents(opt, tustPlan.scope, tustPlan.spec, tustPlan.input, emptyList(), baseNow).isEmpty())
    }
}
