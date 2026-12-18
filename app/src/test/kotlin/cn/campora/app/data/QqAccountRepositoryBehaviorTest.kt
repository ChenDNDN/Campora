package cn.campora.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.coroutines.ContinuationInterceptor

class QqAccountRepositoryBehaviorTest {

    private class FakeQqSessionStore(
        initialConsent: Boolean = false,
        initialSession: QqSession? = null
    ) : QqSessionPersistence {
        var consentStored: Boolean = initialConsent
        var savedSession: QqSession? = initialSession
        var saveFail: Boolean = false
        var setConsentFail: Boolean = false
        var clearFail: Boolean = false
        var saveCount: Int = 0
        var clearCount: Int = 0
        var saveGate: CompletableDeferred<Unit>? = null
        val operations = mutableListOf<String>()

        override suspend fun consent(): Boolean = consentStored

        override suspend fun setConsent(value: Boolean): Boolean {
            operations.add("setConsent:$value")
            if (setConsentFail) return false
            consentStored = value
            return true
        }

        override suspend fun save(session: QqSession): Boolean {
            saveGate?.await()
            operations.add("save:${session.profile.accountUid}:${session.cloudUserId}")
            if (saveFail) return false
            savedSession = session
            saveCount++
            return true
        }

        override suspend fun read(): QqSession? {
            operations.add("read")
            return savedSession
        }

        override suspend fun clear(withdraw: Boolean): Boolean {
            operations.add("clear:$withdraw")
            clearCount++
            if (clearFail) return false
            savedSession = null
            if (withdraw) consentStored = false
            return true
        }
    }

    private class FakeCloudGateway : CamporaCloudGateway {
        var syncQqHandler: suspend (String) -> Result<CamporaCloudAuthResult> = {
            Result.failure(IllegalStateException("unexpected syncQqLogin"))
        }
        var loginEmailHandler: suspend (String, String) -> Result<CamporaCloudAuthResult> = { _, _ ->
            Result.failure(IllegalStateException("unexpected loginWithEmail"))
        }
        var registerEmailHandler: suspend (String, String, String) -> Result<CamporaCloudAuthResult> = { _, _, _ ->
            Result.failure(IllegalStateException("unexpected registerWithEmail"))
        }
        var startEmailAuthHandler: suspend (String, Boolean) -> Result<EmailAuthStartResult> = { _, _ ->
            Result.failure(IllegalStateException("unexpected startEmailAuth"))
        }
        var verifyEmailCodeHandler: suspend (String, String) -> Result<EmailCodeVerifyResult> = { _, _ ->
            Result.failure(IllegalStateException("unexpected verifyEmailCode"))
        }
        var completeEmailSignupHandler: suspend (String, String, String) -> Result<CamporaCloudAuthResult> = { _, _, _ ->
            Result.failure(IllegalStateException("unexpected completeEmailSignup"))
        }
        var fetchSessionsHandler: suspend (String) -> Result<Pair<Int, Int>> = {
            Result.success(1 to 0)
        }
        var revokeOthersHandler: suspend (String) -> Result<Int> = { Result.success(1) }
        var changePasswordHandler: suspend (String, String, String) -> Result<Int> = { _, _, _ -> Result.success(1) }
        var fetchMeHandler: suspend (String) -> Result<CamporaCloudUser> = {
            Result.failure(IllegalStateException("unexpected fetchMe"))
        }
        var updateNicknameHandler: suspend (String, String) -> Result<CamporaCloudUser> = { _, _ ->
            Result.failure(IllegalStateException("unexpected updateNickname"))
        }
        val loggedOutTokens = mutableListOf<String>()

        override suspend fun registerWithEmail(
            email: String,
            password: String,
            nickname: String
        ) = registerEmailHandler(email, password, nickname)

        override suspend fun loginWithEmail(
            identifier: String,
            password: String
        ) = loginEmailHandler(identifier, password)

        override suspend fun startEmailAuth(email: String, preferCode: Boolean) = startEmailAuthHandler(email, preferCode)

        override suspend fun verifyEmailCode(email: String, code: String) = verifyEmailCodeHandler(email, code)

        override suspend fun completeEmailSignup(
            email: String,
            signupToken: String,
            password: String
        ) = completeEmailSignupHandler(email, signupToken, password)

        override suspend fun syncQqLogin(accessToken: String) = syncQqHandler(accessToken)
        override suspend fun bindEmail(token: String, email: String, password: String) =
            Result.failure<CamporaCloudUser>(UnsupportedOperationException())
        override suspend fun bindQq(token: String, accessToken: String) =
            Result.failure<CamporaCloudUser>(UnsupportedOperationException())
        override suspend fun unbindEmail(token: String) =
            Result.failure<CamporaCloudUser>(UnsupportedOperationException())
        override suspend fun unbindQq(token: String) =
            Result.failure<CamporaCloudUser>(UnsupportedOperationException())
        override suspend fun updateNickname(token: String, nickname: String) =
            updateNicknameHandler(token, nickname)
        override suspend fun uploadAvatar(token: String, imageBase64: String) =
            Result.failure<CamporaCloudUser>(UnsupportedOperationException())
        override suspend fun deleteAvatar(token: String) =
            Result.failure<CamporaCloudUser>(UnsupportedOperationException())
        override suspend fun restoreQqAvatar(token: String) =
            Result.failure<CamporaCloudUser>(UnsupportedOperationException())
        override suspend fun changePassword(token: String, currentPassword: String, newPassword: String) =
            changePasswordHandler(token, currentPassword, newPassword)
        override suspend fun fetchSessions(token: String) = fetchSessionsHandler(token)
        override suspend fun revokeOtherSessions(token: String) = revokeOthersHandler(token)
        override suspend fun fetchMe(token: String) = fetchMeHandler(token)
        override suspend fun logoutCloud(token: String): Boolean {
            loggedOutTokens.add(token)
            return true
        }
        override suspend fun deleteCloudAccount(token: String) = Result.success(Unit)
        override suspend fun fetchAppVersion() = Result.failure<CamporaAppVersionInfo>(UnsupportedOperationException())
        override suspend fun fetchNotices() = Result.success(emptyList<CamporaCloudNotice>())
    }

    private fun testUser(
        id: Long,
        uid: String,
        nickname: String = "User$id",
        email: String = "user$id@campora.cn",
        qqBound: Boolean = false,
        openId: String = ""
    ) = CamporaCloudUser(
        userId = id,
        accountUid = uid,
        email = email,
        qqBound = qqBound,
        openId = openId,
        nickname = nickname,
        hasPassword = email.isNotBlank()
    )

    @Test
    fun delayedRefreshAfterLogoutDoesNotResurrectOldAccountOrPersist(): Unit = runBlocking {
        val now = 1_700_000_000_000L
        val scope = CoroutineScope(coroutineContext[ContinuationInterceptor]!! + SupervisorJob())
        try {
            val initialQq = QqSession(
                profile = QqProfile(openId = "qq_open_1", nickname = "OldQq", qqBound = true),
                token = "qq_tok_1",
                expires = now + 3_600_000L
            )
            val store = FakeQqSessionStore(initialConsent = true, initialSession = initialQq)
            val cloud = FakeCloudGateway()
            val syncGate = CompletableDeferred<Unit>()
            cloud.syncQqHandler = {
                withContext(NonCancellable) {
                    syncGate.await()
                    Result.success(
                        CamporaCloudAuthResult(
                            token = "cloud_tok_1",
                            expiresAtSec = (now + 7_200_000L) / 1000L,
                            user = testUser(101L, "10000101", nickname = "OldQq", qqBound = true, openId = "qq_open_1")
                        )
                    )
                }
            }
            val repo = QqAccountRepository(null, scope, store, cloud) { now }
            repeat(6) { yield() }
            assertEquals("qq_open_1", repo.state.value.profile?.openId)

            repo.refreshSessions()
            repeat(4) { yield() }
            assertEquals(CloudSessionsState.Loading, repo.state.value.sessionsState)

            // User taps logout / withdraw while ensureCloudToken -> syncQqLogin is still in flight
            repo.logout(withdraw = true)
            repeat(4) { yield() }

            // In-flight syncQqLogin returns even ignoring coroutine cancellation
            syncGate.complete(Unit)
            repeat(8) { yield() }

            assertNull(repo.state.value.profile)
            assertFalse(repo.state.value.consent)
            assertFalse(repo.state.value.cloudSynced)
            assertEquals(CloudSessionsState.Idle, repo.state.value.sessionsState)
            assertNull(store.savedSession)
            assertFalse(store.consentStored)

            // Cold start must remain logged out
            val coldRestart = QqAccountRepository(null, scope, store, cloud) { now }
            repeat(6) { yield() }
            assertNull(coldRestart.state.value.profile)
            assertFalse(coldRestart.state.value.consent)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun accountARequestsDoNotContaminateAccountBAfterSwitch(): Unit = runBlocking {
        val now = 1_700_000_000_000L
        val scope = CoroutineScope(coroutineContext[ContinuationInterceptor]!! + SupervisorJob())
        try {
            val sessionA = QqSession(
                profile = QqProfile(nickname = "UserA", accountUid = "10000001", email = "a@campora.cn", hasPassword = true),
                cloudToken = "tok_a",
                cloudExpires = now + 3_600_000L,
                cloudUserId = 1L
            )
            val store = FakeQqSessionStore(initialConsent = false, initialSession = sessionA)
            val cloud = FakeCloudGateway()
            val aFetchGate = CompletableDeferred<Unit>()
            val aNickGate = CompletableDeferred<Unit>()

            cloud.fetchMeHandler = { tok ->
                if (tok == "tok_a") {
                    withContext(NonCancellable) {
                        aFetchGate.await()
                        Result.success(testUser(1L, "10000001", nickname = "StaleA", email = "a@campora.cn"))
                    }
                } else {
                    Result.success(testUser(2L, "20000002", nickname = "UserB", email = "b@campora.cn"))
                }
            }
            cloud.updateNicknameHandler = { tok, nick ->
                if (tok == "tok_a") {
                    aNickGate.await()
                    Result.success(testUser(1L, "10000001", nickname = nick, email = "a@campora.cn"))
                } else {
                    Result.success(testUser(2L, "20000002", nickname = nick, email = "b@campora.cn"))
                }
            }
            cloud.loginEmailHandler = { identifier, _ ->
                Result.success(
                    CamporaCloudAuthResult(
                        token = "tok_b",
                        expiresAtSec = (now + 7_200_000L) / 1000L,
                        user = testUser(2L, "20000002", nickname = "UserB", email = identifier)
                    )
                )
            }
            cloud.fetchSessionsHandler = { tok ->
                if (tok == "tok_b") Result.success(2 to 1) else Result.success(9 to 8)
            }

            val repo = QqAccountRepository(null, scope, store, cloud) { now }
            repeat(6) { yield() }
            assertEquals("10000001", repo.state.value.accountUid)

            // Logout A while A's profile refresh is still in flight
            repo.logout()
            repo.loginWithEmail("b@campora.cn", "password123")
            repeat(8) { yield() }
            assertEquals("20000002", repo.state.value.accountUid)
            assertEquals("UserB", repo.state.value.profile?.nickname)

            // Now A's slow non-cancellable response completes
            aFetchGate.complete(Unit)
            aNickGate.complete(Unit)
            repo.refreshSessions()
            repeat(8) { yield() }

            // B remains untouched in state and persisted storage
            assertEquals("20000002", repo.state.value.accountUid)
            assertEquals(2L, repo.state.value.cloudUserId)
            assertEquals("UserB", repo.state.value.profile?.nickname)
            assertEquals(2L, store.savedSession?.cloudUserId)
            assertEquals(CloudSessionsState.Loaded(2, 1), repo.state.value.sessionsState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun activeSessionsStateMachineHandlesFailureExpiryRetryRevokeAndPasswordChange(): Unit = runBlocking {
        val now = 1_700_000_000_000L
        val scope = CoroutineScope(coroutineContext[ContinuationInterceptor]!! + SupervisorJob())
        try {
            val session = QqSession(
                profile = QqProfile(nickname = "Tester", accountUid = "30000003", email = "t@campora.cn", hasPassword = true),
                cloudToken = "tok_t",
                cloudExpires = now + 3_600_000L,
                cloudUserId = 3L
            )
            val store = FakeQqSessionStore(initialSession = session)
            val cloud = FakeCloudGateway()
            cloud.fetchMeHandler = { Result.success(testUser(3L, "30000003", nickname = "Tester", email = "t@campora.cn")) }

            var callNum = 0
            cloud.fetchSessionsHandler = {
                callNum++
                when (callNum) {
                    1 -> Result.failure(java.io.IOException("network down"))
                    2 -> Result.failure(CamporaCloudApiException(401, "invalid_or_expired_token"))
                    3 -> Result.success(3 to 2)
                    else -> Result.success(1 to 0)
                }
            }

            val repo = QqAccountRepository(null, scope, store, cloud) { now }
            repeat(6) { yield() }
            assertEquals(CloudSessionsState.Idle, repo.state.value.sessionsState)

            // 1. Network failure must transition to Failed, not Loaded(0) or stuck Loading
            repo.refreshSessions()
            repeat(6) { yield() }
            assertTrue(repo.state.value.sessionsState is CloudSessionsState.Failed)

            // 2. 401 must transition to SessionExpired
            repo.refreshSessions()
            repeat(6) { yield() }
            assertTrue(repo.state.value.sessionsState is CloudSessionsState.SessionExpired)
            assertFalse(repo.state.value.cloudSynced)

            // 3. Retry recovery -> Loaded(3, 2)
            repo.refreshSessions()
            repeat(6) { yield() }
            assertEquals(CloudSessionsState.Loaded(3, 2), repo.state.value.sessionsState)

            // 4. Revoke other sessions refreshes device count to Loaded(1, 0)
            var revokedReported = -1
            repo.revokeOtherSessions { revokedReported = it }
            repeat(6) { yield() }
            assertEquals(1, revokedReported)
            assertEquals(CloudSessionsState.Loaded(1, 0), repo.state.value.sessionsState)

            // 5. Password change triggers session count refresh
            var pwChanged = false
            repo.changePassword("oldPass123", "newPass1234") { pwChanged = it }
            repeat(6) { yield() }
            assertTrue(pwChanged)
            assertEquals(5, callNum)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun loginAndConsentDoNotReportSuccessWhenLocalPersistenceFails(): Unit = runBlocking {
        val now = 1_700_000_000_000L
        val scope = CoroutineScope(coroutineContext[ContinuationInterceptor]!! + SupervisorJob())
        try {
            val store = FakeQqSessionStore()
            store.setConsentFail = true
            store.saveFail = true
            val cloud = FakeCloudGateway()
            cloud.loginEmailHandler = { id, _ ->
                Result.success(
                    CamporaCloudAuthResult(
                        token = "tok_fail",
                        expiresAtSec = (now + 7_200_000L) / 1000L,
                        user = testUser(9L, "90000009", nickname = "FailUser", email = id)
                    )
                )
            }

            val repo = QqAccountRepository(null, scope, store, cloud) { now }
            repeat(6) { yield() }

            var consentGranted = false
            repo.grantConsent { consentGranted = true }
            repeat(4) { yield() }
            assertFalse(consentGranted)
            assertFalse(repo.state.value.consent)
            assertTrue(repo.state.value.message.contains("无法保存"))

            var loginSucceeded = false
            repo.loginWithEmail("fail@campora.cn", "password123") { loginSucceeded = true }
            repeat(6) { yield() }
            assertFalse(loginSucceeded)
            assertNull(repo.state.value.profile)
            assertFalse(repo.state.value.cloudSynced)
            assertFalse(repo.state.value.cloudBusy)
            assertNull(store.savedSession)
            assertTrue(repo.state.value.message.contains("写入失败"))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun expiredColdStartSessionAndCloudAccountDeletionClearPersistedCredentials(): Unit = runBlocking {
        val now = 1_700_000_000_000L
        val scope = CoroutineScope(coroutineContext[ContinuationInterceptor]!! + SupervisorJob())
        try {
            val expiredSession = QqSession(
                profile = QqProfile(nickname = "Expired", accountUid = "40000004", email = "e@campora.cn", hasPassword = true),
                cloudToken = "tok_exp",
                cloudExpires = now - 10_000L,
                cloudUserId = 4L
            )
            val expiredStore = FakeQqSessionStore(initialConsent = false, initialSession = expiredSession)
            val cloud = FakeCloudGateway()
            val expiredRepo = QqAccountRepository(null, scope, expiredStore, cloud) { now }
            repeat(6) { yield() }

            assertNull(expiredRepo.state.value.profile)
            assertNull(expiredStore.savedSession)
            assertEquals(1, expiredStore.clearCount)

            val activeSession = QqSession(
                profile = QqProfile(nickname = "Active", accountUid = "50000005", email = "a@campora.cn", hasPassword = true),
                cloudToken = "tok_del",
                cloudExpires = now + 3_600_000L,
                cloudUserId = 5L
            )
            val activeStore = FakeQqSessionStore(initialConsent = true, initialSession = activeSession)
            cloud.fetchMeHandler = { Result.success(testUser(5L, "50000005", nickname = "Active", email = "a@campora.cn")) }
            val deleteRepo = QqAccountRepository(null, scope, activeStore, cloud) { now }
            repeat(6) { yield() }

            deleteRepo.deleteCloudAccount()
            repeat(6) { yield() }

            assertNull(deleteRepo.state.value.profile)
            assertFalse(deleteRepo.state.value.cloudSynced)
            assertEquals(CloudSessionsState.Idle, deleteRepo.state.value.sessionsState)
            assertNull(activeStore.savedSession)
            assertTrue(activeStore.clearCount >= 1)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun camporaCloudClientPropagatesCancellationImmediately(): Unit = runBlocking {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val client = CamporaCloudClient(baseUrl = "https://127.0.0.1:${server.localPort}")
            var caught: Throwable? = null
            val job = launch {
                try {
                    client.fetchAppVersion()
                } catch (t: Throwable) {
                    caught = t
                }
            }
            delay(40)
            job.cancelAndJoin()
            assertTrue(caught is CancellationException)
        }
    }

    @Test
    fun multiStepEmailSignupAndPasswordlessFlowPersistsSession(): Unit = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + kotlinx.coroutines.Dispatchers.Unconfined)
        try {
            val now = 1_700_000_000_000L
            val store = FakeQqSessionStore(initialConsent = false, initialSession = null)
            val cloud = FakeCloudGateway()
            cloud.startEmailAuthHandler = { email, _ ->
                Result.success(
                    EmailAuthStartResult(
                        mode = EmailAuthStartMode.VERIFY_REGISTER,
                        email = email,
                        cooldownSeconds = 60
                    )
                )
            }
            cloud.verifyEmailCodeHandler = { email, _ ->
                Result.success(
                    EmailCodeVerifyResult.SetPassword(
                        email = email,
                        signupToken = "signup-tok-1"
                    )
                )
            }
            cloud.completeEmailSignupHandler = { _, _, password ->
                val hasPw = password.isNotBlank()
                Result.success(
                    CamporaCloudAuthResult(
                        token = "cloud-tok-pwless",
                        expiresAtSec = 1_700_099_999L,
                        user = testUser(9L, "90000009", nickname = "新同学", email = "new@bupt.edu.cn")
                            .copy(hasPassword = hasPw)
                    )
                )
            }

            val repo = QqAccountRepository(null, scope, store, cloud) { now }
            var startResult: EmailAuthStartResult? = null
            repo.startEmailAuth("new@bupt.edu.cn") { r -> startResult = r }
            assertEquals(EmailAuthStartMode.VERIFY_REGISTER, startResult?.mode)

            var verifiedEmail = ""
            var verifiedToken = ""
            repo.verifyEmailCode("new@bupt.edu.cn", "123456", onVerifiedLogin = {}) { e, tok ->
                verifiedEmail = e
                verifiedToken = tok
            }
            assertEquals("new@bupt.edu.cn", verifiedEmail)
            assertEquals("signup-tok-1", verifiedToken)

            var signupOk = false
            repo.completeEmailSignup("new@bupt.edu.cn", "signup-tok-1", "") { signupOk = true }
            assertTrue(signupOk)
            assertTrue(repo.state.value.cloudSynced)
            assertFalse(repo.state.value.hasPassword)
            assertEquals("cloud-tok-pwless", store.savedSession?.cloudToken)
        } finally {
            scope.cancel()
        }
    }
}
