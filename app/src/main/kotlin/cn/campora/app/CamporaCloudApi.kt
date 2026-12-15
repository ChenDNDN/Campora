package cn.campora.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

internal data class CamporaCloudAuthResult(
    val token: String,
    val expiresAtSec: Long,
    val userId: Long,
    val openId: String,
    val nickname: String,
    val avatarUrl: String?
)

internal data class CamporaAppVersionInfo(
    val latestVersionName: String,
    val latestVersionCode: Int,
    val minSupportedVersionCode: Int,
    val forceUpdate: Boolean,
    val releaseNotes: String,
    val downloadUrl: String
) {
    fun hasUpdate(currentVersionCode: Int): Boolean = latestVersionCode > currentVersionCode
    fun requiresForceUpdate(currentVersionCode: Int): Boolean =
        forceUpdate && minSupportedVersionCode > currentVersionCode
}

internal data class CamporaCloudNotice(
    val id: String,
    val title: String,
    val content: String,
    val level: String = "info",
    val publishedAtSec: Long = 0L
)

internal data class CamporaCloudMetaState(
    val versionInfo: CamporaAppVersionInfo? = null,
    val checkingVersion: Boolean = false,
    val versionError: String = "",
    val notices: List<CamporaCloudNotice> = emptyList(),
    val dismissedNoticeIds: Set<String> = emptySet()
) {
    val visibleNotices: List<CamporaCloudNotice>
        get() = notices.filterNot { it.id in dismissedNoticeIds }
}

internal object CamporaCloudCodec {
    fun safeHttpsUrl(raw: String): String? = runCatching {
        val uri = URI(raw.trim())
        if (uri.scheme?.lowercase() != "https" || uri.host.isNullOrBlank() || uri.userInfo != null) null
        else uri.toASCIIString()
    }.getOrNull()

    fun parseAuthResult(raw: String): CamporaCloudAuthResult {
        val json = JSONObject(raw)
        val token = json.getString("token").trim()
        val expiresAtSec = json.getLong("expires_at")
        val user = json.getJSONObject("user")
        val userId = user.getLong("id")
        val openId = user.getString("qq_openid").trim()
        require(token.isNotBlank() && token.length <= 512 && userId > 0L && openId.isNotBlank() && expiresAtSec > 0L)
        return CamporaCloudAuthResult(
            token = token,
            expiresAtSec = expiresAtSec,
            userId = userId,
            openId = openId,
            nickname = user.optString("nickname").trim().take(128),
            avatarUrl = QqSessionRules.avatar(user.optString("avatar_url"))
        )
    }

    fun parseAppVersion(raw: String): CamporaAppVersionInfo {
        val json = JSONObject(raw)
        val latestName = json.getString("latestVersionName").trim()
        val latestCode = json.getInt("latestVersionCode")
        val minSupported = json.optInt("minSupportedVersionCode", 0)
        val force = json.optBoolean("forceUpdate", false)
        val notes = json.optString("releaseNotes").trim().take(1000)
        val url = safeHttpsUrl(json.optString("downloadUrl"))
            ?: "https://github.com/ChenDNDN/Campora/releases/latest"
        require(latestName.isNotBlank() && latestCode > 0)
        return CamporaAppVersionInfo(
            latestVersionName = latestName,
            latestVersionCode = latestCode,
            minSupportedVersionCode = minSupported,
            forceUpdate = force,
            releaseNotes = notes,
            downloadUrl = url
        )
    }

    fun parseNotices(raw: String): List<CamporaCloudNotice> {
        val json = JSONObject(raw)
        val arr = json.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id").trim()
                val title = item.optString("title").trim()
                val content = item.optString("content").trim()
                if (id.isBlank() || (title.isBlank() && content.isBlank())) continue
                add(
                    CamporaCloudNotice(
                        id = id.take(64),
                        title = title.take(120),
                        content = content.take(500),
                        level = item.optString("level", "info").trim().lowercase(),
                        publishedAtSec = item.optLong("published_at", 0L)
                    )
                )
            }
        }
    }
}

internal class CamporaCloudClient(
    private val baseUrl: String = BuildConfig.CAMPORA_API_BASE_URL
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private fun url(path: String): String {
        val cleanBase = CamporaCloudCodec.safeHttpsUrl(baseUrl.trimEnd('/'))
            ?: error("invalid_api_base_url")
        return cleanBase + path
    }

    suspend fun syncQqLogin(accessToken: String): Result<CamporaCloudAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("access_token", accessToken).toString()
            val req = Request.Builder()
                .url(url("/v1/auth/qq"))
                .post(payload.toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("cloud_auth_http_${resp.code}")
                CamporaCloudCodec.parseAuthResult(body)
            }
        }
    }

    suspend fun logoutCloud(token: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url("/v1/auth/logout"))
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { it.isSuccessful || it.code == 401 }
        }.getOrDefault(false)
    }

    suspend fun deleteCloudAccount(token: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url("/v1/me"))
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) error("cloud_delete_http_${resp.code}")
            }
        }
    }

    suspend fun fetchAppVersion(): Result<CamporaAppVersionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url("/v1/app/version")).get().build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("cloud_version_http_${resp.code}")
                CamporaCloudCodec.parseAppVersion(body)
            }
        }
    }

    suspend fun fetchNotices(): Result<List<CamporaCloudNotice>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url("/v1/notices")).get().build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("cloud_notices_http_${resp.code}")
                CamporaCloudCodec.parseNotices(body)
            }
        }
    }
}

internal class CamporaCloudRepository(
    private val scope: CoroutineScope,
    private val client: CamporaCloudClient = CamporaCloudClient()
) {
    private val _state = MutableStateFlow(CamporaCloudMetaState())
    val state = _state.asStateFlow()

    fun refreshStartup() {
        scope.launch {
            client.fetchAppVersion().onSuccess { info ->
                _state.value = _state.value.copy(versionInfo = info, versionError = "")
            }
        }
        scope.launch {
            client.fetchNotices().onSuccess { list ->
                _state.value = _state.value.copy(notices = list)
            }
        }
    }

    fun checkVersionManually(onResult: (CamporaAppVersionInfo?, String) -> Unit = { _, _ -> }) {
        if (_state.value.checkingVersion) return
        _state.value = _state.value.copy(checkingVersion = true, versionError = "")
        scope.launch {
            val result = client.fetchAppVersion()
            result.onSuccess { info ->
                _state.value = _state.value.copy(
                    versionInfo = info,
                    checkingVersion = false,
                    versionError = ""
                )
                onResult(info, "")
            }.onFailure {
                val msg = "检查更新失败，请稍后重试"
                _state.value = _state.value.copy(checkingVersion = false, versionError = msg)
                onResult(null, msg)
            }
        }
    }

    fun dismissNotice(id: String) {
        if (id.isBlank()) return
        _state.value = _state.value.copy(dismissedNoticeIds = _state.value.dismissedNoticeIds + id)
    }
}
