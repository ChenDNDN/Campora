package cn.campora.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CamporaCloudApiTest {
    @Test
    fun parseAuthResultValidatesAndNormalizesAvatar() {
        val raw = """
            {
              "token": "tok_abc123456",
              "expires_at": 1800000000,
              "user": {
                "id": 42,
                "qq_openid": "OPENID_123",
                "nickname": "CamporaUser",
                "avatar_url": "http://thirdqq.qlogo.cn/g?b=oidb&k=test"
              }
            }
        """.trimIndent()
        val res = CamporaCloudCodec.parseAuthResult(raw)
        assertEquals("tok_abc123456", res.token)
        assertEquals(1800000000L, res.expiresAtSec)
        assertEquals(42L, res.userId)
        assertEquals("OPENID_123", res.openId)
        assertEquals("CamporaUser", res.nickname)
        assertEquals("https://thirdqq.qlogo.cn/g?b=oidb&k=test", res.avatarUrl)
    }

    @Test
    fun parseAppVersionChecksUpdateAndRejectsNonHttpsDownloadUrl() {
        val raw = """
            {
              "latestVersionName": "1.4.0",
              "latestVersionCode": 98,
              "minSupportedVersionCode": 95,
              "forceUpdate": true,
              "releaseNotes": "新版本发布",
              "downloadUrl": "http://insecure.example.com/app.apk"
            }
        """.trimIndent()
        val info = CamporaCloudCodec.parseAppVersion(raw)
        assertEquals("1.4.0", info.latestVersionName)
        assertEquals("https://github.com/ChenDNDN/Campora/releases/latest", info.downloadUrl)
        assertTrue(info.hasUpdate(97))
        assertFalse(info.hasUpdate(98))
        assertTrue(info.requiresForceUpdate(94))
        assertFalse(info.requiresForceUpdate(95))
    }

    @Test
    fun parseNoticesSkipsInvalidEntriesAndRespectsDismissal() {
        val raw = """
            {
              "items": [
                {"id": "n1", "title": "维护通知", "content": "今晚 23:00 维护", "level": "warn", "published_at": 1700000100},
                {"id": "", "title": "无效", "content": "缺少 id"},
                {"id": "n2", "title": "", "content": ""}
              ]
            }
        """.trimIndent()
        val notices = CamporaCloudCodec.parseNotices(raw)
        assertEquals(1, notices.size)
        assertEquals("n1", notices[0].id)
        val meta = CamporaCloudMetaState(notices = notices, dismissedNoticeIds = setOf("n1"))
        assertTrue(meta.visibleNotices.isEmpty())
    }

    @Test
    fun parseEmailAndCamporaIdAuthResultAndFriendlyErrors() {
        val raw = """
            {
              "token": "tok_email_987654",
              "expires_at": 1800001000,
              "user": {
                "id": 7,
                "account_uid": "CMP-8F3K-92AQ",
                "email": "student@campora.cn",
                "qq_bound": false,
                "qq_openid": "",
                "nickname": "CamporaStudent",
                "avatar_url": "",
                "has_password": true
              }
            }
        """.trimIndent()
        val res = CamporaCloudCodec.parseAuthResult(raw)
        assertEquals("CMP-8F3K-92AQ", res.accountUid)
        assertEquals("student@campora.cn", res.email)
        assertFalse(res.qqBound)
        assertTrue(res.hasPassword)
        assertTrue(CamporaCloudCodec.isValidEmail("student@campora.cn"))
        assertFalse(CamporaCloudCodec.isValidEmail("not-an-email"))
        assertEquals(
            "该邮箱已绑定其他 Campora 账户",
            CamporaCloudCodec.friendlyError(CamporaCloudApiException(409, "email_already_bound"), "fallback")
        )
        assertEquals(
            "请至少保留邮箱或 QQ 中的一种登录方式",
            CamporaCloudCodec.friendlyError(CamporaCloudApiException(400, "cannot_unbind_last_method"), "fallback")
        )
    }

    @Test
    fun safeHttpsUrlRejectsInsecureSchemesAndCredentials() {
        assertEquals("https://api.campora.cn/health", CamporaCloudCodec.safeHttpsUrl("https://api.campora.cn/health"))
        assertNull(CamporaCloudCodec.safeHttpsUrl("http://api.campora.cn/health"))
        assertNull(CamporaCloudCodec.safeHttpsUrl("https://user:pass@api.campora.cn"))
        assertNull(CamporaCloudCodec.safeHttpsUrl("javascript:alert(1)"))
    }

    @Test
    fun pinnedNoticesCannotBeDismissedWhileNormalStayHidden() {
        val pinned = CamporaCloudNotice(id = "pin-1", title = "置顶公告", content = "正文", pinned = true)
        val normal = CamporaCloudNotice(id = "norm-1", title = "普通公告", content = "正文", pinned = false)
        val state = CamporaCloudMetaState(
            notices = listOf(pinned, normal),
            dismissedNoticeIds = setOf("pin-1", "norm-1")
        )
        assertEquals(listOf("pin-1"), state.visibleNotices.map { it.id })
    }
}
