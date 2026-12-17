package cn.campora.app.data

import cn.campora.app.feature.home.CampusBusinessContext
import cn.campora.app.feature.home.SchoolProviders
import cn.campora.app.school.CampusSchools
import cn.campora.app.school.SchoolIdentity
import cn.campora.app.school.bupt.BuptUcloudClient
import cn.campora.app.school.bupt.BuptUcloudState
import cn.campora.app.school.bupt.MobileAcademicModels
import cn.campora.app.school.bupt.MobileAcademicState
import cn.campora.app.school.bupt.UcloudAssignment
import cn.campora.app.school.bupt.UcloudCourse
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupExportBehaviorTest {

    private fun sampleMobileSchedule(): JSONObject {
        val monday = LocalDate.of(2026, 12, 7)
        val current = JSONObject()
            .put("semesterId", "2026-2027-1")
            .put(
                "date",
                JSONArray().put(JSONObject().put("mxrq", monday.toString()).put("zc", "1"))
            )
        val all = JSONObject().put(
            "courses",
            JSONArray().put(
                JSONObject()
                    .put("courseName", "计算机网络")
                    .put("weekDay", "1")
                    .put("classTime", "10102")
                    .put("classWeekDetails", "1,2")
                    .put("teacherName", "张老师")
                    .put("buildingName", "教三楼")
                    .put("classroomName", "301")
            )
        )
        return MobileAcademicModels.schedule(current, all)
    }

    private fun sampleMobileGrades(): JSONObject {
        val raw = JSONObject().put(
            "achievement",
            JSONArray().put(
                JSONObject()
                    .put("courseName", "高等数学")
                    .put("fraction", "95")
                    .put("credit", "5.0")
                    .put("gradePoint", "4.0")
            )
        )
        return MobileAcademicModels.grades(raw, "2026-2027-1", null)
    }

    private fun sampleMobileExams(): JSONObject {
        val raw = JSONArray().put(
            JSONObject()
                .put("courseName", "计算机网络")
                .put("time", "2026-12-20 09:00")
                .put("examinationPlace", "沙河 S1-201")
        )
        return MobileAcademicModels.exams(raw, "2026-2027-1")
    }

    @Test
    fun exportsLiveBusinessDataSatisfyingBackupCodecDecodeAndStripsSensitiveFields() {
        val identity = SchoolIdentity("2023210001", "李华", 1_700_000_000_000L, "bupt")
        val schedule = sampleMobileSchedule()
            .put("password", "secret_pwd")
            .put("ssoCookies", JSONArray())
        val grades = sampleMobileGrades()
        val exams = sampleMobileExams().put("token", "secret_tok")
        val roomsShahe = MobileAcademicModels.rooms(
            JSONObject().put("nodeName", "第1节").put("classrooms", "S1-101,S1-102"),
            "shahe"
        )
        val ucloudState = BuptUcloudState(
            account = identity.studentId,
            fetchedAt = "2026-12-17T10:00:00+08:00",
            courses = listOf(UcloudCourse("c1", "计算机网络", "张老师")),
            assignments = listOf(
                UcloudAssignment("hw1", "c1", "计算机网络", "实验一", "2026-12-25 23:59", "99")
            )
        )
        val mobile = MobileAcademicState(
            account = identity.studentId,
            connected = true,
            schedule = schedule,
            grades = grades,
            exams = exams,
            rooms = mapOf("shahe" to roomsShahe)
        )
        val context = CampusBusinessContext(
            provider = SchoolProviders.resolve("bupt"),
            campus = "shahe",
            identity = identity,
            qqSignedIn = false,
            schoolSessionLabel = "已验证",
            mobile = mobile,
            ucloud = ucloudState,
            ready = true
        )

        val payload = CampusBackupBuilder.build(context, JSONObject(), archive = false)
        assertTrue(CampusBackupBuilder.hasExportableContent(payload))

        val encodedBytes = BackupCodec.encodeValidated(payload)
        val rawJsonText = encodedBytes.toString(Charsets.UTF_8)
        assertFalse(rawJsonText.contains("secret_pwd"))
        assertFalse(rawJsonText.contains("secret_tok"))
        assertFalse(rawJsonText.contains("ssoCookies"))
        assertFalse(rawJsonText.contains("mobileLive"))

        val decoded = BackupCodec.decode(encodedBytes)
        assertEquals("****0001", decoded.getJSONObject("examSnapshot").getString("accountLabel"))
        assertEquals("****0001", decoded.getJSONObject("gradeSnapshot").getString("accountLabel"))
        assertEquals("****0001", decoded.getJSONObject("assignmentSnapshot").getString("accountLabel"))
        assertEquals(1, decoded.getJSONObject("academicSchedule").getJSONArray("courses").length())
        assertEquals(1, decoded.getJSONArray("classroomSnapshots").length())
    }

    @Test
    fun emptyDataIsRejectedWithoutGeneratingValidBackup() {
        val emptyContext = CampusBusinessContext(
            provider = SchoolProviders.resolve("bupt"),
            campus = "shahe",
            identity = null,
            qqSignedIn = false,
            schoolSessionLabel = "未认证",
            mobile = MobileAcademicState(),
            ready = true
        )
        val emptyPayload = CampusBackupBuilder.build(emptyContext, JSONObject(), archive = false)
        assertFalse(CampusBackupBuilder.hasExportableContent(emptyPayload))
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.encodeValidated(emptyPayload)
        }
    }

    @Test
    fun exportIsolatesAccountsAndSchoolsAcrossStoredBackups() {
        val storedA = JSONObject()
            .put("academicSchedule", sampleMobileSchedule())
            .put(
                "examSnapshot",
                sampleMobileExams()
                    .put("source", "bupt-mobile-exams")
                    .put("accountLabel", "****1111")
            )

        // Student B (2023222222) logged in without live queries must NOT receive Student A's stored backup
        val studentBContext = CampusBusinessContext(
            provider = SchoolProviders.resolve("bupt"),
            campus = "shahe",
            identity = SchoolIdentity("2023222222", "王五", 1_700_000_000_000L, "bupt"),
            qqSignedIn = false,
            schoolSessionLabel = "已验证",
            mobile = MobileAcademicState(account = "2023222222"),
            ready = true
        )
        val leakCheckB = CampusBackupBuilder.build(studentBContext, storedA, archive = false)
        assertFalse(CampusBackupBuilder.hasExportableContent(leakCheckB))

        // Switching school to TUST must NOT export BUPT backup
        val tustContext = CampusBusinessContext(
            provider = SchoolProviders.resolve("tust"),
            campus = CampusSchools.selectedCampus(CampusSchools.tust, "binhai"),
            identity = SchoolIdentity("tust01", "赵六", 1_700_000_000_000L, "tust"),
            qqSignedIn = false,
            schoolSessionLabel = "已验证",
            mobile = MobileAcademicState(),
            ready = true
        )
        val leakCheckTust = CampusBackupBuilder.build(tustContext, storedA, archive = false)
        assertFalse(CampusBackupBuilder.hasExportableContent(leakCheckTust))

        // Same Student A (2023111111) CAN re-export matching offline backup
        val studentAContext = studentBContext.copy(
            identity = SchoolIdentity("2023111111", "张三", 1_700_000_000_000L, "bupt"),
            mobile = MobileAcademicState(account = "2023111111")
        )
        val ownExport = CampusBackupBuilder.build(studentAContext, storedA, archive = false)
        assertTrue(CampusBackupBuilder.hasExportableContent(ownExport))
        BackupCodec.decode(BackupCodec.encodeValidated(ownExport))
    }

    @Test
    fun corruptedAndUnmaskedBackupsFailDecodeSafely() {
        assertThrows(Exception::class.java) {
            BackupCodec.decode("{not_valid_json".toByteArray())
        }
        val badLabel = JSONObject()
            .put("app", "cn.campora.app")
            .put("schemaVersion", 1)
            .put(
                "data",
                JSONObject().put(
                    "assignmentSnapshot",
                    BuptUcloudClient.toAssignmentSnapshotJson(emptyList()).put("accountLabel", "2023210001")
                )
            )
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode(badLabel.toString().toByteArray())
        }
    }
}
