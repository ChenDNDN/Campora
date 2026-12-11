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
    @Test fun groupsKeepEachCodeOnceAndShareFirstPrefix() {
        assertEquals(schoolErrorCatalog.keys,schoolErrorGroups.values.flatten().map { it.key }.toSet())
        assertEquals(schoolErrorCatalog.size,schoolErrorGroups.values.sumOf { it.size })
        assertTrue(schoolErrorGroups.getValue("TUST").any { it.key=="TUST-06" })
        assertTrue(schoolErrorGroups.getValue("TUST").any { it.key=="TUST-NET-DNS" })
        assertTrue(schoolErrorGroups.getValue("CAS").any { it.key=="CAS-NET-DNS" })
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
    @Test fun presentationSectionsCoverEachCodeExactlyOnce() {
        val codes=schoolErrorSections.flatMap { it.codes }
        assertEquals(schoolErrorCatalog.keys,codes.toSet())
        assertEquals(schoolErrorCatalog.size,codes.size)
        assertEquals(6,schoolErrorSections.size)
        assertTrue(codes.all { schoolErrorAdvice(it).isNotBlank() })
    }
}