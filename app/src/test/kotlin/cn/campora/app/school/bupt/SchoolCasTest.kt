package cn.campora.app.school.bupt

import cn.campora.app.*
import org.junit.Assert.*
import org.junit.Test
import cn.campora.app.school.*
class SchoolCasTest {
    @Test fun readsOnlySuccessfulServerIdentity() {
        val xml="""<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationSuccess><cas:user>20260001</cas:user><cas:attributes><cas:uid>20260001</cas:uid><cas:name>测试用户</cas:name></cas:attributes></cas:authenticationSuccess></cas:serviceResponse>"""
        assertEquals(SchoolIdentity("20260001","测试用户",42L),SchoolCas.parse(xml.toByteArray(),42L))
    }
    @Test fun rejectsFailureAndMissingName() {
        val fail="""<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationFailure>INVALID_TICKET</cas:authenticationFailure></cas:serviceResponse>"""
        val missing="""<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"><cas:authenticationSuccess><cas:user>20260001</cas:user></cas:authenticationSuccess></cas:serviceResponse>"""
        assertTrue(runCatching { SchoolCas.parse(fail.toByteArray(),0) }.isFailure)
        assertTrue(runCatching { SchoolCas.parse(missing.toByteArray(),0) }.isFailure)
    }
    @Test fun rejectsDoctype() {
        assertTrue(runCatching { SchoolCas.parse("""<!DOCTYPE x [<!ENTITY e SYSTEM "file:///etc/passwd">]><x>&e;</x>""".toByteArray(),0) }.isFailure)
    }
}
