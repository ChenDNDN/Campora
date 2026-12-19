package cn.campora.app.school.bupt

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import kotlin.concurrent.thread
import cn.campora.app.feature.academic.AcademicAssignmentsLogic
import cn.campora.app.school.*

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
        assertTrue(BuptWebSessionBridge.isAllowedHost("mymob.bupt.edu.cn"))
        assertEquals("https://mymob.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154", BuptWebSessionBridge.OFFICIAL_NOTICES_URL)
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

    @Test fun ucloudPlusCookieExtractionJwtFallbackAndDownloadOauthKey() {
        val jwtPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
            """{"user_id":"1430436570924810294","exp":1899999999}""".toByteArray(Charsets.UTF_8)
        )
        val fakeJwt = "hdr.$jwtPayload.sig"
        val pair = BuptWebSessionBridge.parseUcloudCookiePair("other=1; iClass-token=$fakeJwt; iClass-uuid=1430436570924810294")
        assertEquals(fakeJwt to "1430436570924810294", pair)

        // Missing iClass-uuid falls back cleanly to JWT user_id
        val fallbackPair = BuptWebSessionBridge.parseUcloudCookiePair("iClass-token=$fakeJwt")
        assertEquals(fakeJwt to "1430436570924810294", fallbackPair)

        val (expMs, jwtUid) = BuptWebSessionBridge.decodeJwtMeta(fakeJwt)
        assertEquals(1899999999_000L, expMs)
        assertEquals("1430436570924810294", jwtUid)

        val (_, bearerUid) = BuptWebSessionBridge.decodeJwtMeta("bearer $fakeJwt")
        assertEquals("1430436570924810294", bearerUid)

        // Exact md5(resourceId + salt) matching ucloud_plus
        val resId = "99887766"
        val expectedMd5 = MessageDigest.getInstance("MD5")
            .digest((resId + "gZTwLteBkHIxHhXFMcQvUMjosqYWPuzTcQwYKpFidkFcradHFm").toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "https://apiucloud.bupt.edu.cn/blade-source/resource/download?resourceId=99887766&oauthKey=$expectedMd5",
            BuptUcloudClient.resourceDownloadUrl(resId)
        )
    }

    @Test fun ucloudClientSendsBladeAuthOnlyAndIncludesUserIdInWorkListPayload(): Unit = runBlocking {
        var sawAuthHeader = false
        var bladeAuth = ""
        var listBody = ""
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val worker = thread {
                server.accept().use { sock ->
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                    reader.readLine()
                    var len = 0
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        val idx = line.indexOf(':')
                        if (idx > 0) {
                            val k = line.substring(0, idx).trim().lowercase()
                            val v = line.substring(idx + 1).trim()
                            if (k == "authorization") sawAuthHeader = true
                            if (k == "blade-auth") bladeAuth = v
                            if (k == "content-length") len = v.toIntOrNull() ?: 0
                        }
                    }
                    val buf = CharArray(len)
                    var read = 0
                    while (read < len) {
                        val n = reader.read(buf, read, len - read)
                        if (n <= 0) break
                        read += n
                    }
                    listBody = String(buf)
                    val body = """{"success":true,"code":200,"data":{"pages":1,"records":[{"id":"5001","siteId":"site-1","assignmentTitle":"Lab 1","assignmentEndTime":"2026-12-20 23:59","assignmentStatus":"99","assignmentResource":[{"resourceId":"res-9","resourceName":"guide.pdf"}]}]}}"""
                    val out = sock.getOutputStream()
                    out.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.toByteArray().size}\r\n\r\n$body".toByteArray())
                    out.flush()
                }
            }
            val client = BuptUcloudClient(base = "http://127.0.0.1:${server.localPort}")
            val session = TeachingSession(
                identity = SchoolIdentity("2026211038", "测试", 1_700_000_000_000L, "bupt"),
                access = "tok_blade_ucloud",
                refresh = "",
                expiresAt = 1_900_000_000_000L,
                userId = "1430436570924810294"
            )
            val works = client.listCourseAssignments(session, UcloudCourse("site-1", "编译原理", "陈老师"))
            worker.join(2000)

            assertFalse(sawAuthHeader)
            assertEquals("tok_blade_ucloud", bladeAuth)
            val payload = JSONObject(listBody)
            assertEquals("site-1", payload.getString("siteId"))
            assertEquals("1430436570924810294", payload.getString("userId"))
            assertEquals(1, works.size)
            assertEquals("res-9", works[0].resourceLinks.single().id)
            assertEquals("guide.pdf", works[0].resourceLinks.single().name)
        }
    }

    @Test fun assignmentUiLogicFiltersCoursesStatusesAndNearestDue() {
        val now = java.time.LocalDateTime.of(2026, 12, 18, 12, 0)
        val rows = listOf(
            JSONObject().put("id", "a0").put("course", "高等数学").put("title", "过期").put("due", "2026-12-01 23:59").put("status", "99"),
            JSONObject().put("id", "a1").put("course", "编译原理").put("title", "词法分析").put("due", "2026-12-22 23:59").put("status", "99"),
            JSONObject().put("id", "a2").put("course", "操作系统").put("title", "实验一").put("due", "2026-12-19 23:59").put("status", "99"),
            JSONObject().put("id", "a3").put("course", "操作系统").put("title", "预习").put("due", "2026-12-10 23:59").put("status", "1")
        )
        assertEquals(listOf("高等数学", "编译原理", "操作系统"), AcademicAssignmentsLogic.courseOptions(emptyList(), rows))
        // Soonest upcoming (a2) takes precedence over overdue (a0) and later upcoming (a1).
        val nearest = AcademicAssignmentsLogic.nearestPending(rows, now)
        assertEquals("a2", nearest?.first?.optString("id"))
        assertEquals(false, nearest?.second)
        // When only overdue pending items remain, mark overdue=true.
        val overdueOnly = AcademicAssignmentsLogic.nearestPending(listOf(rows.first()), now)
        assertEquals("a0", overdueOnly?.first?.optString("id"))
        assertEquals(true, overdueOnly?.second)
        assertEquals(1, AcademicAssignmentsLogic.filterRows(rows, "pending", "操作系统").size)
        assertEquals("未提交" to true, AcademicAssignmentsLogic.statusMeta("99"))
        assertEquals("已批改" to false, AcademicAssignmentsLogic.statusMeta("1"))
    }
}
