package cn.campora.app.school.bupt

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.time.OffsetDateTime
import java.time.ZoneId
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import cn.campora.app.school.*

internal data class BuptUcloudState(
    val account: String? = null,
    val configured: Boolean = true,
    val busy: Boolean = false,
    val status: String = "",
    val courses: List<UcloudCourse> = emptyList(),
    val assignments: List<UcloudAssignment> = emptyList(),
    val fetchedAt: String = "",
    val details: Map<String, UcloudAssignmentDetail> = emptyMap(),
    val loadingDetailIds: Set<String> = emptySet()
) {
    val snapshot: JSONObject?
        get() = if (account != null && fetchedAt.isNotBlank()) {
            BuptUcloudClient.toAssignmentSnapshotJson(assignments, fetchedAt)
        } else null
}

internal interface UcloudApiGateway {
    suspend fun listCurrentCourses(session: TeachingSession): List<UcloudCourse>
    suspend fun listCourseAssignments(session: TeachingSession, course: UcloudCourse): List<UcloudAssignment>
    suspend fun getAssignmentDetail(session: TeachingSession, assignmentId: String): UcloudAssignmentDetail
}

private class BuptUcloudClientGateway : UcloudApiGateway {
    private val client = BuptUcloudClient()

    override suspend fun listCurrentCourses(session: TeachingSession) =
        client.listCurrentCourses(session)

    override suspend fun listCourseAssignments(session: TeachingSession, course: UcloudCourse) =
        client.listCourseAssignments(session, course)

    override suspend fun getAssignmentDetail(session: TeachingSession, assignmentId: String) =
        client.getAssignmentDetail(session, assignmentId)
}

internal interface BuptUcloudCacheStore {
    suspend fun save(account: String, fetchedAt: String, courses: List<UcloudCourse>, assignments: List<UcloudAssignment>)
    suspend fun read(expectedAccount: String): Triple<String, List<UcloudCourse>, List<UcloudAssignment>>?
    suspend fun clear()
}

internal data class TeachingAuthOutcome(
    val identity: SchoolIdentity,
    val session: TeachingSession?,
    val ssoCookies: List<PersistedSsoCookie> = emptyList()
)

internal sealed interface RefreshSchoolSessionOutcome {
    data class Refreshed(val session: TeachingSession) : RefreshSchoolSessionOutcome
    data class Recovered(val session: TeachingSession) : RefreshSchoolSessionOutcome
    data object Expired : RefreshSchoolSessionOutcome
    data object NetworkError : RefreshSchoolSessionOutcome
    data object Ignored : RefreshSchoolSessionOutcome
}

internal class TeachingSessionCoordinator(
    private val configured: () -> Boolean,
    private val currentIdentity: () -> SchoolIdentity?,
    private val currentGeneration: () -> Int,
    private val currentSsoCookies: () -> List<PersistedSsoCookie>,
    private val refreshWithSession: suspend (TeachingSession) -> TeachingSession?,
    private val mintFromCookies: suspend (List<PersistedSsoCookie>) -> TeachingAuthOutcome?,
    private val readSavedPassword: suspend (String) -> String?,
    private val loginWithPassword: suspend (String, String) -> TeachingAuthOutcome?,
    private val persistSession: suspend (SchoolIdentity, TeachingSession?, List<PersistedSsoCookie>?) -> Unit,
    private val onSessionUpdated: (TeachingSession?, List<PersistedSsoCookie>?, String?) -> Unit,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private val mutex = Mutex()

    @Volatile
    var currentSession: TeachingSession? = null

    fun setSession(session: TeachingSession?) {
        currentSession = session
    }

    private fun isValidScope(expectedGen: Int, expectedStudentId: String): Boolean {
        val id = currentIdentity()?.takeIf { it.schoolId == "bupt" } ?: return false
        return currentGeneration() == expectedGen && id.studentId == expectedStudentId
    }

    private suspend inline fun <T> runSafe(crossinline block: suspend () -> T): T? {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun ensureFreshSession(
        forceRefresh: Boolean = false,
        rejectedAccessToken: String? = null
    ): TeachingSession? {
        if (!configured()) return null
        val initialId = currentIdentity()?.takeIf { it.schoolId == "bupt" } ?: return null
        val initialGen = currentGeneration()
        return mutex.withLock {
            recoverLocked(
                initialGen = initialGen,
                expectedStudentId = initialId.studentId,
                forceRefresh = forceRefresh,
                rejectedAccessToken = rejectedAccessToken
            )
        }
    }

    suspend fun refreshExplicitly(): RefreshSchoolSessionOutcome {
        if (!configured()) return RefreshSchoolSessionOutcome.Ignored
        val initialId = currentIdentity()?.takeIf { it.schoolId == "bupt" } ?: return RefreshSchoolSessionOutcome.Ignored
        val initialSession = currentSession ?: return RefreshSchoolSessionOutcome.Ignored
        if (initialSession.identity.studentId != initialId.studentId) return RefreshSchoolSessionOutcome.Ignored
        val initialGen = currentGeneration()
        return mutex.withLock {
            if (!isValidScope(initialGen, initialId.studentId)) return@withLock RefreshSchoolSessionOutcome.Ignored
            val active = currentSession?.takeIf { it.identity.studentId == initialId.studentId } ?: initialSession
            try {
                if (active.refresh.isBlank()) {
                    val recovered = recoverLocked(
                        initialGen = initialGen,
                        expectedStudentId = initialId.studentId,
                        forceRefresh = true,
                        rejectedAccessToken = active.access,
                        skipDirectRefresh = true
                    )
                    return@withLock when {
                        !isValidScope(initialGen, initialId.studentId) -> RefreshSchoolSessionOutcome.Ignored
                        recovered != null -> RefreshSchoolSessionOutcome.Recovered(recovered)
                        else -> {
                            currentSession = null
                            runSafe { persistSession(active.identity, null, null) }
                            if (isValidScope(initialGen, initialId.studentId)) {
                                onSessionUpdated(null, null, "会话已过期")
                                RefreshSchoolSessionOutcome.Expired
                            } else RefreshSchoolSessionOutcome.Ignored
                        }
                    }
                }
                val updated = refreshWithSession(active)
                if (!isValidScope(initialGen, initialId.studentId)) return@withLock RefreshSchoolSessionOutcome.Ignored
                if (updated == null || updated.identity.studentId != initialId.studentId) {
                    return@withLock RefreshSchoolSessionOutcome.NetworkError
                }
                persistSession(updated.identity, updated, null)
                if (!isValidScope(initialGen, initialId.studentId)) return@withLock RefreshSchoolSessionOutcome.Ignored
                currentSession = updated
                onSessionUpdated(updated, null, "教学云会话已刷新")
                RefreshSchoolSessionOutcome.Refreshed(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SchoolSessionExpired) {
                val recovered = recoverLocked(
                    initialGen = initialGen,
                    expectedStudentId = initialId.studentId,
                    forceRefresh = true,
                    rejectedAccessToken = active.access,
                    skipDirectRefresh = true
                )
                if (!isValidScope(initialGen, initialId.studentId)) {
                    RefreshSchoolSessionOutcome.Ignored
                } else if (recovered != null) {
                    RefreshSchoolSessionOutcome.Recovered(recovered)
                } else {
                    currentSession = null
                    runSafe { persistSession(active.identity, null, null) }
                    if (isValidScope(initialGen, initialId.studentId)) {
                        onSessionUpdated(null, null, "会话已过期")
                        RefreshSchoolSessionOutcome.Expired
                    } else {
                        RefreshSchoolSessionOutcome.Ignored
                    }
                }
            } catch (_: Exception) {
                if (!isValidScope(initialGen, initialId.studentId)) RefreshSchoolSessionOutcome.Ignored
                else RefreshSchoolSessionOutcome.NetworkError
            }
        }
    }

    private suspend fun recoverLocked(
        initialGen: Int,
        expectedStudentId: String,
        forceRefresh: Boolean,
        rejectedAccessToken: String?,
        skipDirectRefresh: Boolean = false
    ): TeachingSession? {
        if (!isValidScope(initialGen, expectedStudentId)) return null
        val existing = currentSession?.takeIf { it.identity.studentId == expectedStudentId }
        val tokenAlreadyReplaced = rejectedAccessToken != null &&
            existing != null &&
            existing.access != rejectedAccessToken &&
            !shouldRefreshTeachingSession(existing.expiresAt, nowMs())
        if (tokenAlreadyReplaced) return existing

        val forceThisCall = forceRefresh && (rejectedAccessToken == null || existing?.access == rejectedAccessToken)
        if (existing != null && !forceThisCall && !shouldRefreshTeachingSession(existing.expiresAt, nowMs())) {
            return existing
        }

        if (!skipDirectRefresh && existing != null) {
            val refreshed = runSafe { refreshWithSession(existing) }
            if (!isValidScope(initialGen, expectedStudentId)) return null
            if (refreshed != null && refreshed.identity.studentId == expectedStudentId) {
                persistSession(refreshed.identity, refreshed, null)
                if (!isValidScope(initialGen, expectedStudentId)) return null
                currentSession = refreshed
                onSessionUpdated(refreshed, null, "教学云会话已刷新")
                return refreshed
            }
        }

        val cookies = currentSsoCookies()
        val fromCookies = runSafe { mintFromCookies(cookies) }
        if (!isValidScope(initialGen, expectedStudentId)) return null
        val cookieSession = fromCookies?.session
        if (cookieSession != null && fromCookies.identity.studentId == expectedStudentId) {
            persistSession(fromCookies.identity, cookieSession, fromCookies.ssoCookies)
            if (!isValidScope(initialGen, expectedStudentId)) return null
            currentSession = cookieSession
            onSessionUpdated(cookieSession, fromCookies.ssoCookies, "教学云会话已刷新")
            return cookieSession
        }

        val savedPwd = runSafe { readSavedPassword(expectedStudentId) } ?: run {
            if (forceThisCall && existing != null && isValidScope(initialGen, expectedStudentId)) {
                currentSession = null
                runSafe { persistSession(existing.identity, null, null) }
                if (isValidScope(initialGen, expectedStudentId)) {
                    onSessionUpdated(null, null, "会话已过期")
                }
            }
            return null
        }
        if (!isValidScope(initialGen, expectedStudentId)) return null
        val relogged = runSafe { loginWithPassword(expectedStudentId, savedPwd) }
        if (!isValidScope(initialGen, expectedStudentId)) return null
        val reloggedSession = relogged?.session
        if (reloggedSession != null && relogged.identity.studentId == expectedStudentId) {
            persistSession(relogged.identity, reloggedSession, relogged.ssoCookies)
            if (!isValidScope(initialGen, expectedStudentId)) return null
            currentSession = reloggedSession
            onSessionUpdated(reloggedSession, relogged.ssoCookies, "教学云会话已刷新")
            return reloggedSession
        }

        if (forceThisCall && existing != null && isValidScope(initialGen, expectedStudentId)) {
            currentSession = null
            runSafe { persistSession(existing.identity, null, null) }
            if (isValidScope(initialGen, expectedStudentId)) {
                onSessionUpdated(null, null, "会话已过期")
            }
        }
        return null
    }
}

private class BuptUcloudEncryptedCache(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : BuptUcloudCacheStore {
    private val prefs = context.getSharedPreferences("bupt_ucloud_cache_private_v1", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val alias = "campus_bupt_ucloud_cache_v1"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
    }

    override suspend fun save(account: String, fetchedAt: String, courses: List<UcloudCourse>, assignments: List<UcloudAssignment>) =
        withContext(ioDispatcher) {
            mutex.withLock {
                val payload = JSONObject()
                    .put("account", account)
                    .put("fetchedAt", fetchedAt)
                    .put("courses", JSONArray().apply { courses.forEach { put(it.toJson()) } })
                    .put("assignments", JSONArray().apply { assignments.forEach { put(it.toSnapshotItem()) } })
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key())
                val encrypted = cipher.doFinal(payload.toString().toByteArray(Charsets.UTF_8))
                prefs.edit()
                    .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                    .putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .commit()
                Unit
            }
        }

    override suspend fun read(expectedAccount: String): Triple<String, List<UcloudCourse>, List<UcloudAssignment>>? =
        withContext(ioDispatcher) {
            mutex.withLock {
                val raw = prefs.getString("data", null) ?: return@withLock null
                val iv = prefs.getString("iv", null) ?: return@withLock null
                val json = runCatching {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
                    JSONObject(String(cipher.doFinal(Base64.decode(raw, Base64.NO_WRAP)), Charsets.UTF_8))
                }.getOrNull() ?: return@withLock null
                if (json.optString("account") != expectedAccount) return@withLock null
                val fetchedAt = json.optString("fetchedAt").trim()
                val cArr = json.optJSONArray("courses")
                val courses = if (cArr == null) emptyList() else (0 until cArr.length()).mapNotNull {
                    cArr.optJSONObject(it)?.let(UcloudCourse::fromJson)
                }
                val aArr = json.optJSONArray("assignments")
                val assignments = if (aArr == null) emptyList() else (0 until aArr.length()).mapNotNull {
                    aArr.optJSONObject(it)?.let(UcloudAssignment::fromSnapshotItem)
                }
                Triple(fetchedAt, courses, assignments)
            }
        }

    override suspend fun clear() {
        withContext(ioDispatcher) {
            mutex.withLock {
                prefs.edit().clear().commit()
                Unit
            }
        }
    }
}

/** Manages BUPT Teaching Cloud courses + associated assignments with encrypted device-local cache.
 *  Strictly scoped to the active authenticated BUPT studentId and wiped completely on logout/school switch. */
internal class BuptUcloudRepository(
    context: Context?,
    private val scope: CoroutineScope,
    private val client: UcloudApiGateway = BuptUcloudClientGateway(),
    private val cache: BuptUcloudCacheStore = BuptUcloudEncryptedCache(requireNotNull(context).applicationContext),
    private val isConfigured: () -> Boolean = { true }
) {
    constructor(context: Context, scope: CoroutineScope) : this(
        context = context.applicationContext,
        scope = scope,
        client = BuptUcloudClientGateway(),
        cache = BuptUcloudEncryptedCache(context.applicationContext)
    )

    private val mutex = Mutex()
    private val zone = ZoneId.of("Asia/Shanghai")
    private val _state = MutableStateFlow(BuptUcloudState(configured = isConfigured()))
    val state = _state.asStateFlow()

    @Volatile private var currentSession: TeachingSession? = null
    private var generation = 0
    private var bindJob: Job? = null
    private var syncJob: Job? = null
    private val detailJobs = mutableMapOf<String, Job>()
    private var cachePersistJob: Job? = null

    private fun <T> runSerializedCache(block: suspend () -> T): Deferred<T> {
        val prev = cachePersistJob
        val deferred = scope.async {
            prev?.join()
            block()
        }
        cachePersistJob = deferred
        return deferred
    }

    fun bind(
        identity: SchoolIdentity?,
        session: TeachingSession?,
        autoSync: Boolean = true,
        onRefreshSession: (suspend (Boolean, String?) -> TeachingSession?)? = null
    ) {
        if (identity == null || identity.schoolId != "bupt") {
            clear()
            return
        }
        val gen = ++generation
        bindJob?.cancel(); bindJob = null
        syncJob?.cancel(); syncJob = null
        detailJobs.values.forEach { it.cancel() }
        detailJobs.clear()
        currentSession = session
        _state.value = BuptUcloudState(
            account = identity.studentId,
            configured = isConfigured(),
            status = if (isConfigured()) "" else "尚未配置教学云客户端"
        )
        bindJob = scope.launch {
            val cached = try {
                runSerializedCache { cache.read(identity.studentId) }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (gen != generation || _state.value.account != identity.studentId) return@launch
            if (cached != null) {
                _state.value = _state.value.copy(
                    account = identity.studentId,
                    configured = isConfigured(),
                    fetchedAt = cached.first,
                    courses = cached.second,
                    assignments = cached.third,
                    status = if (isConfigured()) "已恢复缓存 · ${cached.second.size} 门课" else "尚未配置教学云客户端"
                )
            }
            if (autoSync && isConfigured() && (session != null || onRefreshSession != null)) {
                sync(onRefreshSession)
            }
        }
    }

    fun updateSession(session: TeachingSession?) {
        val activeAccount = _state.value.account
        if (session != null && activeAccount != null && session.identity.studentId != activeAccount) {
            return
        }
        currentSession = session
    }

    fun sync(onRefreshSession: (suspend (Boolean, String?) -> TeachingSession?)? = null) {
        val account = _state.value.account ?: return
        if (!isConfigured()) {
            _state.value = _state.value.copy(configured = false, status = "尚未配置教学云客户端")
            return
        }
        val gen = generation
        syncJob?.cancel()
        syncJob = scope.launch {
            mutex.withLock {
                if (gen != generation || _state.value.account != account) return@withLock
                _state.value = _state.value.copy(busy = true, status = "正在同步教学云课程与作业…")
                try {
                    var active = onRefreshSession?.invoke(false, null)?.also { refreshed ->
                        if (gen == generation && _state.value.account == account && refreshed.identity.studentId == account) {
                            currentSession = refreshed
                        }
                    } ?: currentSession
                    if (gen != generation || _state.value.account != account) return@withLock
                    if (active == null || active.identity.studentId != account) {
                        _state.value = _state.value.copy(busy = false, status = "教学云会话不可用，请重新认证或免密打开教学云网页")
                        return@withLock
                    }
                    val (courses, assignments) = try {
                        fetchAll(active)
                    } catch (_: UcloudSessionRejected) {
                        val refreshed = onRefreshSession?.invoke(true, active.access)
                            ?: throw UcloudSessionRejected()
                        if (gen != generation || _state.value.account != account || refreshed.identity.studentId != account) {
                            return@withLock
                        }
                        currentSession = refreshed
                        active = refreshed
                        fetchAll(active)
                    }
                    if (gen != generation || _state.value.account != account) return@withLock
                    val now = OffsetDateTime.now(zone).toString()
                    runSerializedCache {
                        if (gen == generation && _state.value.account == account) {
                            runCatching { cache.save(account, now, courses, assignments) }
                        }
                    }.await()
                    if (gen != generation || _state.value.account != account) return@withLock
                    _state.value = _state.value.copy(
                        busy = false,
                        courses = courses,
                        assignments = assignments,
                        fetchedAt = now,
                        status = "已同步 ${courses.size} 门课程 · ${assignments.size} 项作业"
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: UcloudSessionRejected) {
                    if (gen == generation && _state.value.account == account) {
                        currentSession = null
                        _state.value = _state.value.copy(busy = false, status = "教学云会话已过期，请重新认证")
                    }
                } catch (e: Exception) {
                    if (gen == generation && _state.value.account == account) {
                        _state.value = _state.value.copy(busy = false, status = e.message?.take(80) ?: "教学云同步失败")
                    }
                }
            }
        }
    }

    private suspend fun fetchAll(session: TeachingSession): Pair<List<UcloudCourse>, List<UcloudAssignment>> {
        val courses = client.listCurrentCourses(session)
        val sem = Semaphore(4)
        val works = coroutineScope {
            courses.map { course ->
                async { sem.withPermit { client.listCourseAssignments(session, course) } }
            }.awaitAll()
        }.flatten()
        val deduped = works.distinctBy { it.id }.sortedWith(
            compareBy<UcloudAssignment>({ it.status != "99" && it.status != "2" }, { it.due.ifBlank { "9999" } })
        )
        return courses to deduped
    }

    fun loadDetail(assignmentId: String, onRefreshSession: (suspend (Boolean, String?) -> TeachingSession?)? = null) {
        val account = _state.value.account ?: return
        if (assignmentId.isBlank() || !isConfigured()) return
        if (_state.value.details.containsKey(assignmentId) || assignmentId in _state.value.loadingDetailIds) return
        val gen = generation
        detailJobs[assignmentId]?.cancel()
        detailJobs[assignmentId] = scope.launch {
            _state.value = _state.value.copy(loadingDetailIds = _state.value.loadingDetailIds + assignmentId)
            try {
                val active = onRefreshSession?.invoke(false, null)?.also { refreshed ->
                    if (gen == generation && _state.value.account == account && refreshed.identity.studentId == account) {
                        currentSession = refreshed
                    }
                } ?: currentSession
                if (gen != generation || _state.value.account != account) return@launch
                if (active != null && active.identity.studentId == account) {
                    val detail = try {
                        client.getAssignmentDetail(active, assignmentId)
                    } catch (_: UcloudSessionRejected) {
                        val refreshed = onRefreshSession?.invoke(true, active.access)
                        if (gen != generation || _state.value.account != account) return@launch
                        if (refreshed != null && refreshed.identity.studentId == account) {
                            currentSession = refreshed
                            client.getAssignmentDetail(refreshed, assignmentId)
                        } else null
                    }
                    if (detail != null && gen == generation && _state.value.account == account) {
                        _state.value = _state.value.copy(details = _state.value.details + (assignmentId to detail))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing summary content cleanly if detail fetch fails.
            } finally {
                detailJobs.remove(assignmentId)
                if (gen == generation && _state.value.account == account) {
                    _state.value = _state.value.copy(loadingDetailIds = _state.value.loadingDetailIds - assignmentId)
                }
            }
        }
    }

    fun clear() {
        ++generation
        bindJob?.cancel(); bindJob = null
        syncJob?.cancel(); syncJob = null
        detailJobs.values.forEach { it.cancel() }
        detailJobs.clear()
        currentSession = null
        _state.value = BuptUcloudState(configured = isConfigured())
        runSerializedCache { runCatching { cache.clear() } }
    }
}
