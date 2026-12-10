package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
class SchoolAuthDiagnosticsTest {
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