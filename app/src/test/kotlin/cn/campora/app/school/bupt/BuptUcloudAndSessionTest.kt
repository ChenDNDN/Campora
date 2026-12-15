package cn.campora.app.school.bupt

import cn.campora.app.PersistedSsoCookie
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BuptUcloudAndSessionTest {
    @Test fun schoolSpecificKotlinFilesAreSeparatedBySchoolCode() {
        val buptDir = File("src/main/kotlin/cn/campora/app/school/bupt")
        val tustDir = File("src/main/kotlin/cn/campora/app/school/tust")
        assertTrue(buptDir.isDirectory)
        assertTrue(tustDir.isDirectory)
        val buptFiles = buptDir.listFiles()?.map { it.name }?.toSet().orEmpty()
        val tustFiles = tustDir.listFiles()?.map { it.name }?.toSet().orEmpty()
        assertTrue(
            buptFiles.containsAll(
                setOf(
                    "BuptCas.kt",
                    "BuptTeachingCloud.kt",
                    "BuptWebSessionBridge.kt",
                    "BuptWebViewerPage.kt",
                    "BuptUcloudClient.kt",
                    "BuptUcloudRepository.kt",
                    "MobileAcademic.kt",
                    "MobileAcademicModels.kt",
                    "MobileAcademicRepository.kt",
                    "MobileAcademicPage.kt",
                    "BusSchedule.kt",
                    "BusWeekTable.kt"
                )
            )
        )
        assertEquals(setOf("TustLogin.kt", "TustChallenge.kt", "TustRedirectPolicy.kt"), tustFiles)
    }

    @Test fun webSessionBridgeAllowsOnlyBuptHostsAndFormatsCookies() {
        assertTrue(BuptWebSessionBridge.isAllowedHost("bupt.edu.cn"))
        assertTrue(BuptWebSessionBridge.isAllowedHost("auth.bupt.edu.cn"))
        assertTrue(BuptWebSessionBridge.isAllowedHost("ucloud.bupt.edu.cn"))
        assertTrue(BuptWebSessionBridge.isAllowedHost("my.bupt.edu.cn"))
        assertFalse(BuptWebSessionBridge.isAllowedHost("evilbupt.edu.cn"))
        assertFalse(BuptWebSessionBridge.isAllowedHost("bupt.edu.cn.evil.com"))
        assertFalse(BuptWebSessionBridge.isAllowedHost(""))
        assertFalse(BuptWebSessionBridge.isAllowedHost(null))

        val now = 1_765_000_000_000L
        val valid = PersistedSsoCookie("CASTGC", "TGT-123", "auth.bupt.edu.cn", "/authserver", now + 3_600_000L)
        val expired = PersistedSsoCookie("CASTGC", "TGT-old", "auth.bupt.edu.cn", "/authserver", now - 1_000L)
        assertTrue(valid.isValid(now))
        assertFalse(expired.isValid(now))

        val roundTrip = PersistedSsoCookie.fromJson(valid.toJson())
        assertEquals(valid, roundTrip)
        val header = BuptWebSessionBridge.formatSetCookieHeader(valid)
        assertTrue(header.startsWith("CASTGC=TGT-123; Domain=auth.bupt.edu.cn; Path=/authserver;"))
        assertTrue(header.contains("Secure"))
        assertTrue(header.contains("HttpOnly"))
    }

    @Test fun ucloudClientParsesCoursesAssignmentsAndDetailsCleanly() {
        val coursesJson = JSONObject(
            """
            {
              "success": true,
              "code": 200,
              "data": {
                "records": [
                  { "id": "1001", "siteName": "计算机网络", "teachers": [{"name": "张老师"}, {"name": "李老师"}] },
                  { "siteId": "1002", "siteName": "操作系统", "teacherNames": "王老师" }
                ]
              }
            }
            """.trimIndent()
        )
        val courses = BuptUcloudClient.parseCoursesJson(coursesJson)
        assertEquals(2, courses.size)
        assertEquals("1001", courses[0].id)
        assertEquals("计算机网络", courses[0].name)
        assertEquals("张老师、李老师", courses[0].teachers)
        assertEquals("王老师", courses[1].teachers)

        val worksJson = JSONObject(
            """
            {
              "success": true,
              "code": 200,
              "data": {
                "pages": 1,
                "records": [
                  {
                    "id": "5001",
                    "siteId": "1001",
                    "assignmentTitle": "实验二：TCP 抓包分析",
                    "assignmentContent": "<p>请提交 <b>PDF</b> 报告</p>",
                    "assignmentEndTime": "2026-12-20 23:59",
                    "assignmentStatus": "99",
                    "chapterName": "传输层",
                    "assignmentResource": [{"resourceName": "实验指导书.pdf"}]
                  }
                ]
              }
            }
            """.trimIndent()
        )
        val (works, pages) = BuptUcloudClient.parseWorksPageJson(worksJson, courses[0])
        assertEquals(1, pages)
        assertEquals(1, works.size)
        assertEquals("5001", works[0].id)
        assertEquals("计算机网络", works[0].course)
        assertEquals("请提交 PDF 报告", works[0].content)
        assertEquals("99", works[0].status)
        assertEquals(listOf("实验指导书.pdf"), works[0].resources)

        val detailJson = JSONObject(
            """
            {
              "success": true,
              "code": 200,
              "data": {
                "assignmentContent": "<div>详细要求内容</div>",
                "assignmentComment": "完成良好",
                "assignmentScore": 95,
                "assignmentResource": [{"resourceName": "模板.docx"}]
              }
            }
            """.trimIndent()
        )
        val detail = BuptUcloudClient.parseDetailJson("5001", detailJson)
        assertEquals("详细要求内容", detail.content)
        assertEquals("完成良好", detail.comment)
        assertEquals("95", detail.score)
        assertEquals(listOf("模板.docx"), detail.resources)

        val snap = BuptUcloudClient.toAssignmentSnapshotJson(works, "2026-12-15T20:30:00+08:00")
        assertEquals("assignments", snap.getString("kind"))
        assertEquals("bupt-ucloud", snap.getString("source"))
        assertTrue(snap.getBoolean("mobileLive"))
        assertEquals(1, snap.getJSONArray("items").length())
    }
}
