package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
class SchoolAuthDiagnosticsTest {
    @Test fun codesAreCataloguedAndDoNotLeakDetails() {
        assertEquals("TUST-06",schoolErrorCode("TUST-06：不支持的方式"))
        assertEquals("TUST-NET-DNS",schoolErrorCode(schoolNetworkMessage("TUST-NET",java.net.UnknownHostException("secret"))))
        assertNull(schoolErrorCode("验证码已发送，请查看对应验证渠道。"))
        assertEquals("AUTH-OTHER",schoolErrorCode("private payload"))
    }
    @Test fun messagesDoNotLeakExceptionContents() {
        val m=schoolNetworkMessage("LOGIN-NET",java.net.UnknownHostException("sensitive-value"))
        assertTrue(m.contains("DNS"))
        assertFalse(m.contains("sensitive-value"))
    }
    @Test fun tlsDoesNotLeakDetails() {
        assertTrue(schoolNetworkMessage("AUTH-NET",javax.net.ssl.SSLException("secret")).contains("TLS"))
        assertFalse(schoolNetworkMessage("AUTH-NET",javax.net.ssl.SSLException("secret")).contains("secret"))
    }
}