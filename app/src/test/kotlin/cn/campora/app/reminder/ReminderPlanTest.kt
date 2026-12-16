package cn.campora.app.reminder

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import cn.campora.app.data.*
import cn.campora.app.feature.scanner.*
import cn.campora.app.motion.*

class ReminderPlanTest {
    private val opt=ReminderOptions(enabled=true,quiet=false)
    private val monday=ReminderPlan.parseDateTime("2026-12-07 08:00")!!
    private fun at(min:Int)=monday+min*minuteMs
    private val lesson=ReminderEvent(ReminderKind.COURSE,"测试","测试教室",at(0),at(45),"first")
    private val second=lesson.copy(start=at(50),end=at(95),id="second")
    private val items=listOf(lesson,second)

    @Test fun transitionsAndWithdrawal() {
        fun card(t:Int)=ReminderPlan.course(items,at(t),opt)
        assertNull(card(-16))
        assertEquals(CoursePhase.BEFORE,card(-15)?.phase)
        assertEquals(CoursePhase.IN_CLASS,card(0)?.phase)
        assertEquals(20,card(9)?.progress(at(9)))
        assertEquals(CoursePhase.BREAK,card(45)?.phase)
        assertEquals("second",card(45)?.event?.id)
        assertEquals(CoursePhase.IN_CLASS,card(50)?.phase)
        assertNull(card(95))
        assertEquals(at(-15),ReminderPlan.next(items,at(-16),opt,null))
        assertEquals(at(14),ReminderPlan.next(items,at(9),opt,card(9)))
        assertNull(ReminderPlan.next(items,at(95),opt,null))
    }
    @Test fun refreshDuringBreakAndQuietHours() {
        val retained=items.filter { ReminderPlan.retain(it,at(46),opt) }
        assertEquals(CoursePhase.BREAK,ReminderPlan.course(retained,at(46),opt)?.phase)
        assertFalse(ReminderPlan.retain(lesson,at(90),opt))
        assertFalse(ReminderPlan.retain(lesson,at(46),opt.copy(breaks=false)))
        val quiet=opt.copy(quiet=true)
        assertEquals(at(-60),ReminderPlan.next(items,at(-510),quiet,null))
        assertEquals(at(-60),ReminderPlan.next(items,at(-80),quiet,null))
        assertNull(ReminderPlan.next(items,at(96),quiet,null))
        assertFalse(ReminderPlan.retain(lesson.copy(kind=ReminderKind.EXAM),at(46),opt))
    }
    @Test fun disabledAndLongBreaks() {
        assertNull(ReminderPlan.course(items,at(-2),opt.copy(before=false)))
        assertNull(ReminderPlan.course(items,at(15),opt.copy(live=false)))
        assertNull(ReminderPlan.course(items,at(46),opt.copy(breaks=false,before=false)))
        assertNull(ReminderPlan.course(listOf(lesson,second.copy(start=at(155),end=at(200))),at(46),opt))
        assertEquals(opt,ReminderOptions.read(JSONObject(opt.json())))
        assertEquals(lesson,ReminderEvent.decode(lesson.encode()))
    }
    @Test fun scheduleAndMissingDeadlines() {
        val data=JSONObject("""{"academicSchedule":{"termStart":"2026-12-07","weeks":2,"courses":[
            {"id":"first","day":1,"weeks":[1],"start":"08:00","end":"08:45","name":"测试","room":"测试教室"}]},
            "assignmentSnapshot":{"items":[{"status":"99","title":"未交","due":"2026-12-07 08:00"},
            {"status":"0","title":"已交","due":"2026-12-07 08:00"}]}}""")
        assertEquals(listOf(lesson),ReminderPlan.lessons(data))
        assertEquals(1,ReminderPlan.deadlines(data,ReminderKind.HOMEWORK).size)
        assertNull(ReminderPlan.parseDateTime("待定"))
        assertNull(ReminderPlan.parseDateTime("2026-12-07"))
        assertEquals(monday,ReminderPlan.parseDateTime("2026年12月7日 08:00-09:00"))
    }
    @Test fun pageTravelIsFifteenPercentOfViewport() {
        assertEquals(54,PageMotion.offset(1080,true))
        assertEquals(-54,PageMotion.offset(1080,false))
        assertEquals(72,PageMotion.offset(1440,true))
        assertEquals(-21,PageMotion.offset(411,false))
    }
    @Test fun barcodeRoundTrips() {
        for(format in listOf(BarcodeFormat.QR_CODE,BarcodeFormat.AZTEC,BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.CODE_128,BarcodeFormat.PDF_417,BarcodeFormat.ITF,BarcodeFormat.EAN_13)) {
            val value=if(format==BarcodeFormat.EAN_13) "5901234123457" else "12345678"
            val m=MultiFormatWriter().encode(value,format,420,320)
            val source=RGBLuminanceSource(m.width,m.height,IntArray(m.width*m.height) {
                if(m[it%m.width,it/m.width]) 0 else 0xffffff
            })
            assertTrue(format.name,ScanCodes.read(BinaryBitmap(HybridBinarizer(source))).any { it.text==value })
        }
    }
    @Test fun invertedAndLowContrast() {
        val m=MultiFormatWriter().encode("inverted",BarcodeFormat.QR_CODE,180,180)
        val source=RGBLuminanceSource(180,180,IntArray(180*180) {
            if(m[it%180,it/180]) 0x686868 else 0x212121
        })
        assertTrue(ScanCodes.read(BinaryBitmap(HybridBinarizer(ScanCodes.enhance(source).invert()))).any { it.text=="inverted" })
        assertTrue("inverted" in ScanCodes.photo(source))
    }
    @Test fun multiCodeImage() {
        val m=List(2) { MultiFormatWriter().encode("test$it",BarcodeFormat.QR_CODE,180,180) }
        val image=RGBLuminanceSource(360,180,IntArray(360*180) {
            if(m[it%360/180][it%180,it/360]) 0 else 0xffffff
        })
        assertEquals(setOf("test0","test1"),ScanCodes.read(BinaryBitmap(HybridBinarizer(image))).map { it.text }.toSet())
        assertEquals("Wi-Fi 配置",ScanCodes.label("WIFI:S:test;;"))
        assertEquals("联系人",ScanCodes.label("BEGIN:VCARD"))
        assertEquals("日历事件",ScanCodes.label("BEGIN:VEVENT"))
    }
}
