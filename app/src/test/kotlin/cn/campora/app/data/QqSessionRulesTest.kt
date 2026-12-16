package cn.campora.app.data
import org.junit.Assert.*
import org.junit.Test
class QqSessionRulesTest {
    @Test fun expiryAndRemaining() {
        assertEquals(61_000L,QqSessionRules.expiry(1000L,60L))
        assertNull(QqSessionRules.expiry(1000L,0))
        assertNull(QqSessionRules.expiry(1000L,Long.MAX_VALUE))
        assertEquals(0L,QqSessionRules.remainingSeconds(61_000L,61_000L))
        assertEquals(59L,QqSessionRules.remainingSeconds(2000L,61_000L))
    }
    @Test fun onlyTrustedHttpsAvatars() {
        assertEquals("https://q.qlogo.cn/a",QqSessionRules.avatar("http://q.qlogo.cn/a"))
        assertNull(QqSessionRules.avatar("https://qlogo.cn.evil.example/a"))
        assertNull(QqSessionRules.avatar("https://user@qlogo.cn/a"))
        assertNull(QqSessionRules.avatar("file:///tmp/a"))
    }
    @Test fun prefersLargestAuthorizedAvatarAndRejectsUntrustedUrls() {
        val fields=mapOf("figureurl_qq" to "http://q.qlogo.cn/large",
            "figureurl_qq_2" to "https://q.qlogo.cn/100",
            "figureurl_qq_1" to "https://q.qlogo.cn/40")
        assertEquals("https://q.qlogo.cn/large",QqSessionRules.bestAvatar { fields[it].orEmpty() })
        assertEquals("https://q.qlogo.cn/640",QqSessionRules.bestAvatar {
            if(it=="figureurl_qq") "https://evil.example/large" else fields[it].orEmpty()
        })
        assertEquals("https://q.qlogo.cn/head?spec=640",QqSessionRules.avatar("http://q.qlogo.cn/head?spec=100"))
        assertNull(QqSessionRules.bestAvatar { "" })
    }
}
