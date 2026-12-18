package cn.campora.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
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
        assertEquals("https://github.com/ChenDNDN/Campora-Android/releases/latest", info.downloadUrl)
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
            dismissedNoticeIds = setOf(pinned.dismissKey, normal.dismissKey)
        )
        assertEquals(listOf("pin-1"), state.visibleNotices.map { it.id })
    }

    @Test
    fun dismissedNoticeReappearsAfterOfflineOrRepublishWithNewPublishedAt(): Unit = runBlocking {
        var nowMs = 1_000L
        var batches = listOf(
            CamporaCloudNotice(id = "norm-1", title = "提示", content = "V1", pinned = false, publishedAtSec = 100L)
        )
        val gateway = object : CamporaCloudGateway {
            private fun unused(): Nothing = error("unused")
            override suspend fun registerWithEmail(email: String, password: String, nickname: String) = unused()
            override suspend fun loginWithEmail(identifier: String, password: String) = unused()
            override suspend fun startEmailAuth(email: String, preferCode: Boolean) = unused()
            override suspend fun verifyEmailCode(email: String, code: String) = unused()
            override suspend fun completeEmailSignup(email: String, signupToken: String, password: String) = unused()
            override suspend fun syncQqLogin(accessToken: String) = unused()
            override suspend fun bindEmail(token: String, email: String, password: String) = unused()
            override suspend fun bindQq(token: String, accessToken: String) = unused()
            override suspend fun unbindEmail(token: String) = unused()
            override suspend fun unbindQq(token: String) = unused()
            override suspend fun updateNickname(token: String, nickname: String) = unused()
            override suspend fun uploadAvatar(token: String, imageBase64: String) = unused()
            override suspend fun deleteAvatar(token: String) = unused()
            override suspend fun restoreQqAvatar(token: String) = unused()
            override suspend fun changePassword(token: String, currentPassword: String, newPassword: String) = unused()
            override suspend fun fetchSessions(token: String) = unused()
            override suspend fun revokeOtherSessions(token: String) = unused()
            override suspend fun fetchMe(token: String) = unused()
            override suspend fun logoutCloud(token: String) = false
            override suspend fun deleteCloudAccount(token: String) = unused()
            override suspend fun fetchAppVersion() = Result.failure<CamporaAppVersionInfo>(IllegalStateException("skip"))
            override suspend fun fetchNotices(): Result<List<CamporaCloudNotice>> = Result.success(batches)
        }
        val repo = CamporaCloudRepository(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            client = gateway,
            clockMs = { nowMs }
        )

        // 1. Dismiss initial notice -> hidden while same publishedAtSec stays online
        repo.refreshNoticesIfStale(minIntervalMs = 0L)
        repo.dismissNotice("norm-1")
        assertTrue(repo.state.value.visibleNotices.isEmpty())

        // 2. Same publishedAtSec stays hidden on next refresh
        nowMs += 35_000L
        repo.refreshNoticesIfStale(minIntervalMs = 30_000L)
        assertTrue(repo.state.value.visibleNotices.isEmpty())

        // 3. Admin toggles offline -> online (server bumps publishedAtSec to 200) -> visible again even without intermediate fetch
        nowMs += 35_000L
        batches = listOf(
            CamporaCloudNotice(id = "norm-1", title = "提示", content = "V1", pinned = false, publishedAtSec = 200L)
        )
        repo.refreshNoticesIfStale(minIntervalMs = 30_000L)
        assertEquals(listOf("norm-1"), repo.state.value.visibleNotices.map { it.id })

        // 4. Dismissed again, then fetched while offline -> stale dismiss key pruned -> re-enabled -> visible again
        repo.dismissNotice("norm-1")
        assertTrue(repo.state.value.visibleNotices.isEmpty())
        nowMs += 35_000L
        batches = emptyList()
        repo.refreshNoticesIfStale(minIntervalMs = 30_000L)
        assertTrue(repo.state.value.dismissedNoticeIds.isEmpty())

        nowMs += 35_000L
        batches = listOf(
            CamporaCloudNotice(id = "norm-1", title = "提示", content = "V1", pinned = false, publishedAtSec = 200L)
        )
        repo.refreshNoticesIfStale(minIntervalMs = 30_000L)
        assertEquals(listOf("norm-1"), repo.state.value.visibleNotices.map { it.id })
    }

    @Test
    fun refreshNoticesIfStaleRespectsCooldownAndProtectsPinnedNotices(): Unit = runBlocking {
        var nowMs = 1_000L
        var fetchCalls = 0
        var batches = listOf(
            CamporaCloudNotice(id = "pin-1", title = "置顶", content = "内容", pinned = true),
            CamporaCloudNotice(id = "norm-1", title = "普通", content = "内容", pinned = false)
        )
        val gateway = object : CamporaCloudGateway {
            private fun unused(): Nothing = error("unused in notices test")
            override suspend fun registerWithEmail(email: String, password: String, nickname: String) = unused()
            override suspend fun loginWithEmail(identifier: String, password: String) = unused()
            override suspend fun startEmailAuth(email: String, preferCode: Boolean) = unused()
            override suspend fun verifyEmailCode(email: String, code: String) = unused()
            override suspend fun completeEmailSignup(email: String, signupToken: String, password: String) = unused()
            override suspend fun syncQqLogin(accessToken: String) = unused()
            override suspend fun bindEmail(token: String, email: String, password: String) = unused()
            override suspend fun bindQq(token: String, accessToken: String) = unused()
            override suspend fun unbindEmail(token: String) = unused()
            override suspend fun unbindQq(token: String) = unused()
            override suspend fun updateNickname(token: String, nickname: String) = unused()
            override suspend fun uploadAvatar(token: String, imageBase64: String) = unused()
            override suspend fun deleteAvatar(token: String) = unused()
            override suspend fun restoreQqAvatar(token: String) = unused()
            override suspend fun changePassword(token: String, currentPassword: String, newPassword: String) = unused()
            override suspend fun fetchSessions(token: String) = unused()
            override suspend fun revokeOtherSessions(token: String) = unused()
            override suspend fun fetchMe(token: String) = unused()
            override suspend fun logoutCloud(token: String) = false
            override suspend fun deleteCloudAccount(token: String) = unused()
            override suspend fun fetchAppVersion() = Result.failure<CamporaAppVersionInfo>(IllegalStateException("skip"))
            override suspend fun fetchNotices(): Result<List<CamporaCloudNotice>> {
                fetchCalls += 1
                return Result.success(batches)
            }
        }
        val repo = CamporaCloudRepository(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            client = gateway,
            clockMs = { nowMs }
        )

        repo.refreshNoticesIfStale(minIntervalMs = 30_000L)
        assertEquals(1, fetchCalls)
        assertEquals(listOf("pin-1", "norm-1"), repo.state.value.visibleNotices.map { it.id })

        // Calling again within cooldown does not re-fetch
        nowMs += 10_000L
        repo.refreshNoticesIfStale(minIntervalMs = 30_000L)
        assertEquals(1, fetchCalls)

        // Dismissing pinned is ignored; normal is hidden
        repo.dismissNotice("pin-1")
        repo.dismissNotice("norm-1")
        assertEquals(listOf("pin-1"), repo.state.value.visibleNotices.map { it.id })

        // Advancing past cooldown triggers refresh
        nowMs += 25_000L
        batches = listOf(
            CamporaCloudNotice(id = "pin-1", title = "置顶", content = "内容", pinned = true),
            CamporaCloudNotice(id = "norm-2", title = "新公告", content = "内容", pinned = false)
        )
        repo.refreshNoticesIfStale(minIntervalMs = 30_000L)
        assertEquals(2, fetchCalls)
        assertEquals(listOf("pin-1", "norm-2"), repo.state.value.visibleNotices.map { it.id })
    }

    @Test
    fun evaluatePasswordEnforcesPolicyAndRejectsWeakInputs() {
        assertFalse(CamporaCloudCodec.evaluatePassword("abc123", "alice@bupt.edu.cn").ok)
        assertFalse(CamporaCloudCodec.evaluatePassword("abcdefgh", "alice@bupt.edu.cn").ok)
        assertFalse(CamporaCloudCodec.evaluatePassword("12345678", "alice@bupt.edu.cn").ok)
        assertFalse(CamporaCloudCodec.evaluatePassword("aaaaaaaa", "alice@bupt.edu.cn").ok)
        assertFalse(CamporaCloudCodec.evaluatePassword("alice1234", "alice1234@bupt.edu.cn").ok)

        val valid = CamporaCloudCodec.evaluatePassword("bupt2026!", "alice@bupt.edu.cn")
        assertTrue(valid.ok)
        assertTrue(valid.validLength)
        assertTrue(valid.hasTwoCategories)
        assertTrue(valid.notWeakOrEmail)
    }
}
