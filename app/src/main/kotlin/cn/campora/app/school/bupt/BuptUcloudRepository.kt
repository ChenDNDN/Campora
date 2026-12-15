package cn.campora.app.school.bupt

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import cn.campora.app.SchoolIdentity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

internal data class BuptUcloudState(
    val account: String? = null,
    val configured: Boolean = TeachingCloud.configured,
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

private class BuptUcloudEncryptedCache(context: Context) {
    private val prefs = context.getSharedPreferences("bupt_ucloud_cache_private_v1", Context.MODE_PRIVATE)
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

    fun save(account: String, fetchedAt: String, courses: List<UcloudCourse>, assignments: List<UcloudAssignment>) {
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
    }

    fun read(expectedAccount: String): Triple<String, List<UcloudCourse>, List<UcloudAssignment>>? {
        val raw = prefs.getString("data", null) ?: return null
        val iv = prefs.getString("iv", null) ?: return null
        val json = runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            JSONObject(String(cipher.doFinal(Base64.decode(raw, Base64.NO_WRAP)), Charsets.UTF_8))
        }.getOrNull() ?: return null
        if (json.optString("account") != expectedAccount) return null
        val fetchedAt = json.optString("fetchedAt").trim()
        val cArr = json.optJSONArray("courses")
        val courses = if (cArr == null) emptyList() else (0 until cArr.length()).mapNotNull {
            cArr.optJSONObject(it)?.let(UcloudCourse::fromJson)
        }
        val aArr = json.optJSONArray("assignments")
        val assignments = if (aArr == null) emptyList() else (0 until aArr.length()).mapNotNull {
            aArr.optJSONObject(it)?.let(UcloudAssignment::fromSnapshotItem)
        }
        return Triple(fetchedAt, courses, assignments)
    }

    fun clear() {
        prefs.edit().clear().commit()
    }
}

/** Manages BUPT Teaching Cloud courses + associated assignments with encrypted device-local cache.
 *  Strictly scoped to the active authenticated BUPT studentId and wiped completely on logout/school switch. */
internal class BuptUcloudRepository(context: Context, private val scope: CoroutineScope) {
    private val client = BuptUcloudClient()
    private val cache = BuptUcloudEncryptedCache(context.applicationContext)
    private val mutex = Mutex()
    private val zone = ZoneId.of("Asia/Shanghai")
    private val _state = MutableStateFlow(BuptUcloudState())
    val state = _state.asStateFlow()

    @Volatile private var currentSession: TeachingSession? = null
    private var generation = 0

    fun bind(identity: SchoolIdentity?, session: TeachingSession?, autoSync: Boolean = true, onRefreshSession: (suspend () -> TeachingSession?)? = null) {
        if (identity == null || identity.schoolId != "bupt") {
            clear()
            return
        }
        val gen = ++generation
        currentSession = session
        scope.launch {
            val cached = withContext(Dispatchers.IO) { runCatching { cache.read(identity.studentId) }.getOrNull() }
            if (gen != generation) return@launch
            if (cached != null) {
                _state.value = _state.value.copy(
                    account = identity.studentId,
                    configured = TeachingCloud.configured,
                    fetchedAt = cached.first,
                    courses = cached.second,
                    assignments = cached.third,
                    status = if (TeachingCloud.configured) "已恢复缓存 · ${cached.second.size} 门课" else "尚未配置教学云客户端"
                )
            } else {
                _state.value = BuptUcloudState(
                    account = identity.studentId,
                    configured = TeachingCloud.configured,
                    status = if (TeachingCloud.configured) "" else "尚未配置教学云客户端"
                )
            }
            if (autoSync && TeachingCloud.configured && (session != null || onRefreshSession != null)) {
                sync(onRefreshSession)
            }
        }
    }

    fun updateSession(session: TeachingSession?) {
        currentSession = session
    }

    fun sync(onRefreshSession: (suspend () -> TeachingSession?)? = null) {
        val account = _state.value.account ?: return
        if (!TeachingCloud.configured) {
            _state.value = _state.value.copy(configured = false, status = "尚未配置教学云客户端")
            return
        }
        val gen = generation
        scope.launch {
            mutex.withLock {
                if (gen != generation || _state.value.account != account) return@withLock
                _state.value = _state.value.copy(busy = true, status = "正在同步教学云课程与作业…")
                try {
                    var active = currentSession ?: onRefreshSession?.invoke()?.also { currentSession = it }
                    if (active == null) {
                        _state.value = _state.value.copy(busy = false, status = "教学云会话不可用，请重新认证或免密打开教学云网页")
                        return@withLock
                    }
                    val (courses, assignments) = try {
                        fetchAll(active)
                    } catch (_: UcloudSessionRejected) {
                        val refreshed = onRefreshSession?.invoke() ?: throw UcloudSessionRejected()
                        currentSession = refreshed
                        active = refreshed
                        fetchAll(active)
                    }
                    if (gen != generation || _state.value.account != account) return@withLock
                    val now = OffsetDateTime.now(zone).toString()
                    withContext(Dispatchers.IO) { runCatching { cache.save(account, now, courses, assignments) } }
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
                    if (gen == generation) _state.value = _state.value.copy(busy = false, status = "教学云会话已过期，请重新认证")
                } catch (e: Exception) {
                    if (gen == generation) _state.value = _state.value.copy(busy = false, status = e.message?.take(80) ?: "教学云同步失败")
                }
            }
        }
    }

    private suspend fun fetchAll(session: TeachingSession): Pair<List<UcloudCourse>, List<UcloudAssignment>> {
        val courses = client.listCurrentCourses(session)
        val works = mutableListOf<UcloudAssignment>()
        courses.forEach { course ->
            works.addAll(client.listCourseAssignments(session, course))
        }
        val deduped = works.distinctBy { it.id }.sortedWith(
            compareBy<UcloudAssignment>({ it.status != "99" && it.status != "2" }, { it.due.ifBlank { "9999" } })
        )
        return courses to deduped
    }

    fun loadDetail(assignmentId: String, onRefreshSession: (suspend () -> TeachingSession?)? = null) {
        if (assignmentId.isBlank() || !TeachingCloud.configured) return
        if (_state.value.details.containsKey(assignmentId) || assignmentId in _state.value.loadingDetailIds) return
        val gen = generation
        scope.launch {
            _state.value = _state.value.copy(loadingDetailIds = _state.value.loadingDetailIds + assignmentId)
            try {
                var active = currentSession ?: onRefreshSession?.invoke()?.also { currentSession = it }
                if (active != null) {
                    val detail = try {
                        client.getAssignmentDetail(active, assignmentId)
                    } catch (_: UcloudSessionRejected) {
                        val refreshed = onRefreshSession?.invoke()
                        if (refreshed != null) {
                            currentSession = refreshed
                            client.getAssignmentDetail(refreshed, assignmentId)
                        } else null
                    }
                    if (detail != null && gen == generation) {
                        _state.value = _state.value.copy(details = _state.value.details + (assignmentId to detail))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing summary content cleanly if detail fetch fails.
            } finally {
                if (gen == generation) {
                    _state.value = _state.value.copy(loadingDetailIds = _state.value.loadingDetailIds - assignmentId)
                }
            }
        }
    }

    fun clear() {
        ++generation
        currentSession = null
        _state.value = BuptUcloudState(configured = TeachingCloud.configured)
        scope.launch(Dispatchers.IO) { runCatching { cache.clear() } }
    }
}
