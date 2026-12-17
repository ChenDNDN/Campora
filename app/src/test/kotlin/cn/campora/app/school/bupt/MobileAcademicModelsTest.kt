package cn.campora.app.school.bupt

import cn.campora.app.*

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import cn.campora.app.data.*
import cn.campora.app.feature.academic.academicTermLabel
import cn.campora.app.feature.academic.academicTermOptions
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
            MobileAcademicModels.rooms(JSONArray("""[{"NODENAME":"1"}]"""), "shahe")
        }
        val placeholder = MobileAcademicModels.rooms(JSONArray("""[{"CLASSROOMS":{"array":false}}]"""), "shahe")
        assertEquals(0, placeholder.getJSONArray("periods").length())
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

    @Test fun academicTermOptionsAndLabelsDeduplicateAndFormatCurrentTerm() {
        assertEquals(
            listOf("", "2026-2027-1", "2025-2026-2"),
            academicTermOptions(listOf(" 2026-2027-1 ", "", "2025-2026-2", "2026-2027-1"), includeCurrent = true)
        )
        assertEquals(
            listOf("2025-2026-2"),
            academicTermOptions(listOf("", "2025-2026-2"), includeCurrent = false)
        )
        assertEquals("当前学期 · 2026-2027-1", academicTermLabel("", "2026-2027-1"))
        assertEquals("当前学期", academicTermLabel("", ""))
        assertEquals("2025-2026-2", academicTermLabel("2025-2026-2", "2026-2027-1"))
    }

    @Test fun roomsParserHandlesArrayFalseCustomNodesDelimitersAndConcatenatedErrors() {
        val raw = JSONArray(
            """[
              {"NODENAME":"晚自习","NODETIME":"21:00-22:00","CLASSROOMS":"N101、N102\nN103"},
              {"NODENAME":"1","NODETIME":"08:00-08:45","CLASSROOMS":{"array":false}}
            ]"""
        )
        val parsed = MobileAcademicModels.rooms(raw, "shahe")
        val periods = parsed.getJSONArray("periods")
        assertEquals(2, periods.length())
        assertEquals("第 1 节", periods.getJSONObject(0).text("name"))
        assertEquals(0, periods.getJSONObject(0).getJSONArray("rooms").length())
        assertEquals("晚自习", periods.getJSONObject(1).text("name"))
        assertEquals("21:00-22:00", periods.getJSONObject(1).text("time"))
        assertEquals(listOf("N101", "N102", "N103"), (0 until 3).map {
            periods.getJSONObject(1).getJSONArray("rooms").getString(it)
        })

        val err = assertThrows(IllegalStateException::class.java) {
            parseMobileResponse("""{"code":"1","Msg":"success","data":[{"CLASSROOMS":{"array":false}}]}{"Msg":"error!服务器内部错误~","code":"0"}""")
        }
        assertTrue(err.message.orEmpty().contains("服务器内部错误"))

        // Standalone array:false placeholder without NODENAME (e.g. late night) parses cleanly as 0 periods
        val emptyRooms = MobileAcademicModels.rooms(
            JSONArray("""[{"CLASSROOMS":{"array":false}}]"""),
            "shahe"
        )
        assertEquals(0, emptyRooms.getJSONArray("periods").length())
    }

    @Test fun mobileAcademicRoomsUsesPostCleanRefererAndRetriesTransientFailure(): Unit = runBlocking {
        val capturedRequestLine = java.util.concurrent.atomic.AtomicReference("")
        val capturedHeaders = java.util.concurrent.ConcurrentHashMap<String, String>()
        val attempts = java.util.concurrent.atomic.AtomicInteger(0)
        ServerSocket(0, 2, InetAddress.getLoopbackAddress()).use { server ->
            val worker = thread {
                repeat(2) { idx ->
                    server.accept().use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        capturedRequestLine.set(reader.readLine().orEmpty())
                        var contentLength = 0
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            val colon = line.indexOf(':')
                            if (colon > 0) {
                                val k = line.substring(0, colon).trim().lowercase()
                                val v = line.substring(colon + 1).trim()
                                capturedHeaders[k] = v
                                if (k == "content-length") contentLength = v.toIntOrNull() ?: 0
                            }
                        }
                        repeat(contentLength) { reader.read() }
                        attempts.incrementAndGet()
                        val body = if (idx == 0) {
                            """{"code":"1","Msg":"success","data":[{"CLASSROOMS":{"array":false}}]}{"Msg":"error!服务端内部错误~","code":"0"}"""
                        } else {
                            """{"code":"1","Msg":"success","data":[{"NODENAME":"1","NODETIME":"08:00-08:45","CLASSROOMS":"N103(230)"}]}"""
                        }
                        val out = sock.getOutputStream()
                        out.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.toByteArray().size}\r\n\r\n$body".toByteArray())
                        out.flush()
                    }
                }
            }
            val origin = "http://127.0.0.1:${server.localPort}"
            val api = MobileAcademic(origin = origin)
            api.restore("tok_test_rooms_123")
            val result = api.query(MobileQuery.ROOMS, "", "shahe") as JSONArray
            worker.join(3000)

            assertEquals(2, attempts.get())
            assertEquals(1, result.length())
            assertTrue(capturedRequestLine.get().startsWith("POST /bjyddx/todayClassrooms?campusId=04 "))
            assertEquals("$origin/sjd/", capturedHeaders["referer"])
            assertEquals("no-store", capturedHeaders["cache-control"])
            assertEquals("tok_test_rooms_123", capturedHeaders["token"])
        }
    }
}
