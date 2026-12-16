package cn.campora.app.school
import org.junit.Assert.*
import org.junit.Test
class SchoolAuthDiagnosticsTest {
    @Test fun codesAreCataloguedAndDoNotLeakDetails() {
        assertEquals("TUST-06",schoolErrorCode("TUST-06：不支持的方式"))
        assertEquals("TUST-NET-DNS",schoolErrorCode(schoolNetworkMessage("TUST-NET",java.net.UnknownHostException("secret"))))
        assertNull(schoolErrorCode("验证码已发送，请查看对应验证渠道。"))
        assertEquals("APP-AUTH-OTHER",schoolErrorCode("private payload"))
    }
    @Test fun groupsKeepEachCodeOnceAndShareFirstPrefix() {
        assertEquals(schoolErrorCatalog.keys,schoolErrorGroups.values.flatten().map { it.key }.toSet())
        assertEquals(schoolErrorCatalog.size,schoolErrorGroups.values.sumOf { it.size })
        assertTrue(schoolErrorGroups.getValue("TUST").any { it.key=="TUST-06" })
        assertTrue(schoolErrorGroups.getValue("TUST").any { it.key=="TUST-NET-DNS" })
        assertTrue(schoolErrorGroups.getValue("BUPT").any { it.key=="BUPT-CAS-NET-DNS" })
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
        assertEquals(7,schoolErrorSections.size)
        assertTrue(codes.all { schoolErrorAdvice(it).isNotBlank() })
    }
    @Test fun canonicalSchoolPrefixesAndLegacyAliases() {
        assertEquals("BUPT-LOGIN-01",schoolErrorCode("LOGIN-01：HTTP"))
        assertEquals("BUPT-CAS-04",schoolErrorCode("CAS-04：票据拒绝"))
        assertEquals("BUPT-NET-DNS",schoolErrorCode(schoolNetworkMessage("AUTH-NET",java.net.UnknownHostException("secret"))))
        assertEquals("BUPT-CAS-NET-DNS",schoolErrorCode(schoolNetworkMessage("BUPT-CAS-NET",java.net.UnknownHostException("secret"))))
        assertEquals("APP-STORE-01",schoolErrorCode("STORE-01：保存失败"))
        assertEquals("BUPT-LOGIN-02：表单变化",canonicalSchoolMessage("LOGIN-02：表单变化"))
        assertEquals("TUST-06",schoolErrorCode("TUST-06：不支持"))
        assertEquals(setOf('A','B','T'),schoolErrorIndex.keys)
        schoolErrorIndex.forEach { (letter,index) ->
            assertEquals(letter,schoolErrorSections[index-1].codes.first().first())
            assertTrue(schoolErrorSections.take(index-1).none { it.codes.first().first()==letter })
        }
    }
}