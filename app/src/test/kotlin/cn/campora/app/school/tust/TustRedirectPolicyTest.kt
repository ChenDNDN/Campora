package cn.campora.app.school.tust

import cn.campora.app.*

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class TustRedirectPolicyTest {
    @Test fun sameOriginLegacyRedirectIsUpgraded() {
        val result=TustRedirectPolicy.secureTarget("http://id.tust.edu.cn/personalInfo/personalMobile/index.html?x=1".toHttpUrl())
        assertEquals("https://id.tust.edu.cn/personalInfo/personalMobile/index.html?x=1",result.toString())
        assertTrue(TustRedirectPolicy.allowed(result!!))
    }
    @Test fun otherOriginsPortsAndUserInfoRejected() {
        listOf("https://ehall.tust.edu.cn/","https://id.tust.edu.cn.example.com/","https://id.tust.edu.cn:8443/",
            "http://id.tust.edu.cn:8080/","https://name@id.tust.edu.cn/").forEach {
            assertNull(TustRedirectPolicy.secureTarget(it.toHttpUrl()))
        }
    }
}
