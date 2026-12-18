package cn.campora.app.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import cn.campora.app.BuildConfig

internal class CamporaCloudApiException(
    val code: Int,
    val detail: String
) : Exception("cloud_http_${code}_$detail")

internal data class CamporaCloudUser(
    val userId: Long,
    val accountUid: String,
    val email: String = "",
    val qqBound: Boolean = false,
    val openId: String = "",
    val nickname: String = "",
    val avatarUrl: String? = null,
    val qqAvatarUrl: String? = null,
    val customAvatar: Boolean = false,
    val hasPassword: Boolean = false
)

internal data class CamporaCloudAuthResult(
    val token: String,
    val expiresAtSec: Long,
    val user: CamporaCloudUser
) {
    val userId: Long get() = user.userId
    val accountUid: String get() = user.accountUid
    val email: String get() = user.email
    val qqBound: Boolean get() = user.qqBound
    val openId: String get() = user.openId
    val nickname: String get() = user.nickname
    val avatarUrl: String? get() = user.avatarUrl
    val hasPassword: Boolean get() = user.hasPassword
}

internal enum class EmailAuthStartMode { PASSWORD, VERIFY_REGISTER, VERIFY_LOGIN }

internal data class EmailAuthStartResult(
    val mode: EmailAuthStartMode,
    val email: String,
    val cooldownSeconds: Int = 60
)

internal sealed interface EmailCodeVerifyResult {
    data class Authenticated(val auth: CamporaCloudAuthResult) : EmailCodeVerifyResult
    data class SetPassword(val email: String, val signupToken: String) : EmailCodeVerifyResult
}

internal data class PasswordPolicyStatus(
    val validLength: Boolean,
    val hasTwoCategories: Boolean,
    val notWeakOrEmail: Boolean
) {
    val ok: Boolean get() = validLength && hasTwoCategories && notWeakOrEmail
}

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
    val pinned: Boolean = false,
    val publishedAtSec: Long = 0L
) {
    val dismissKey: String get() = if (publishedAtSec > 0L) "$id:$publishedAtSec" else id
}

internal data class CamporaCloudMetaState(
    val versionInfo: CamporaAppVersionInfo? = null,
    val checkingVersion: Boolean = false,
    val versionError: String = "",
    val notices: List<CamporaCloudNotice> = emptyList(),
    val dismissedNoticeIds: Set<String> = emptySet()
) {
    val visibleNotices: List<CamporaCloudNotice>
        get() = notices.filter { it.pinned || (it.dismissKey !in dismissedNoticeIds && it.id !in dismissedNoticeIds) }
}

internal object CamporaCloudCodec {
    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,63}$")
    private val weakPasswords = setOf(
        "12345678", "87654321", "123456789", "00000000", "88888888",
        "password", "password1", "qwerty12", "qwerty123"
    )

    fun evaluatePassword(password: String, email: String = ""): PasswordPolicyStatus {
        val validLength = password.length in 8..64
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        val hasTwoCategories = (if (hasLetter) 1 else 0) + (if (hasDigit) 1 else 0) + (if (hasSymbol) 1 else 0) >= 2
        val lower = password.lowercase()
        val localPart = email.substringBefore('@', "").trim().lowercase()
        val notWeakOrEmail = password.toSet().size > 1 &&
            lower !in weakPasswords &&
            !(localPart.length >= 4 && lower == localPart)
        return PasswordPolicyStatus(validLength, hasTwoCategories, notWeakOrEmail)
    }

    fun isValidEmail(raw: String): Boolean {
        val clean = raw.trim()
        return clean.length in 5..128 && emailRegex.matches(clean)
    }

    fun safeHttpsUrl(raw: String): String? = runCatching {
        val uri = URI(raw.trim())
        if (uri.scheme?.lowercase() != "https" || uri.host.isNullOrBlank() || uri.userInfo != null) null
        else uri.toASCIIString()
    }.getOrNull()

    fun safeAvatarUrl(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        QqSessionRules.avatar(clean)?.let { return it }
        return runCatching {
            val uri = URI(clean)
            val host = uri.host?.lowercase() ?: return null
            val apiHost = runCatching { URI(BuildConfig.CAMPORA_API_BASE_URL).host?.lowercase() }.getOrNull()
            val allowedHost = host == "api.campora.cn" || (apiHost != null && host == apiHost)
            val path = uri.path ?: return null
            if (uri.scheme?.lowercase() != "https" || uri.userInfo != null || !allowedHost) return null
            if (!path.startsWith("/v1/avatars/")) return null
            uri.toASCIIString()
        }.getOrNull()
    }

    fun parseErrorDetail(body: String): String = runCatching {
        JSONObject(body).optString("detail", "").trim()
    }.getOrDefault("")

    fun friendlyError(error: Throwable, fallback: String): String {
        val api = error as? CamporaCloudApiException ?: return fallback
        if (api.detail.startsWith("code_cooldown:")) {
            val sec = api.detail.removePrefix("code_cooldown:").toIntOrNull()?.coerceAtLeast(1) ?: 60
            return "发送过于频繁，请 $sec 秒后重试"
        }
        return when (api.detail) {
            "invalid_email" -> "邮箱格式不正确，请检查后重试"
            "invalid_password_length" -> "密码长度需为 8 至 64 位"
            "weak_password" -> "密码过于简单，请更换为更安全的组合"
            "password_needs_two_categories" -> "密码需至少包含字母、数字、符号中的两种"
            "invalid_current_password" -> "当前密码不正确"
            "password_not_set" -> "当前账户尚未设置邮箱密码"
            "email_service_not_configured", "email_send_failed" -> "邮件服务暂不可用，请稍后再试或使用 QQ 登录"
            "too_many_code_requests", "too_many_verify_attempts" -> "操作过于频繁，请稍后再试"
            "code_expired" -> "验证码已过期或失效，请重新发送"
            "invalid_code" -> "验证码不正确，请核对后重试"
            "invalid_signup_token", "signup_token_expired" -> "注册会话已过期，请重新验证邮箱"
            "avatar_too_large" -> "头像文件过大，请重新选择图片"
            "unsupported_avatar_format", "invalid_avatar_base64" -> "暂不支持该图片格式，请选择 JPG、PNG 或 WebP"
            "no_qq_avatar_available" -> "暂无可恢复的 QQ 头像，请重新授权 QQ 后重试"
            "email_already_registered" -> "该邮箱已注册 Campora 账户，请直接登录"
            "invalid_credentials" -> "邮箱、Campora ID 或密码不正确"
            "email_already_bound" -> "该邮箱已绑定其他 Campora 账户"
            "qq_already_bound" -> "该 QQ 已绑定其他 Campora 账户"
            "invalid_nickname" -> "昵称不能为空且不超过 64 个字符"
            "cannot_unbind_last_method" -> "请至少保留邮箱或 QQ 中的一种登录方式"
            "invalid_or_expired_token", "missing_bearer_token", "empty_bearer_token" -> "云端登录状态已失效，请重新登录"
            "qq_token_invalid", "qq_app_id_mismatch" -> "QQ 授权校验未通过，请重新授权"
            else -> fallback
        }
    }

    fun parseUser(user: JSONObject): CamporaCloudUser {
        val userId = user.getLong("id")
        val openId = user.optString("qq_openid", "").takeUnless { it == "null" }.orEmpty().trim()
        val rawUid = user.optString("account_uid", "").takeUnless { it == "null" }.orEmpty().trim()
        val accountUid = rawUid.ifBlank { "CMP-${userId.toString().padStart(6, '0')}" }
        val email = user.optString("email", "").takeUnless { it == "null" }.orEmpty().trim().lowercase()
        val qqBound = if (user.has("qq_bound")) user.optBoolean("qq_bound", openId.isNotBlank()) else openId.isNotBlank()
        val hasPassword = user.optBoolean("has_password", email.isNotBlank())
        require(userId > 0L && (openId.isNotBlank() || email.isNotBlank() || rawUid.isNotBlank()))
        val avatarUrl = safeAvatarUrl(user.optString("avatar_url", "").takeUnless { it == "null" }.orEmpty())
        val qqAvatarUrl = QqSessionRules.avatar(user.optString("qq_avatar_url", "").takeUnless { it == "null" }.orEmpty())
        val customAvatar = user.optBoolean("custom_avatar", avatarUrl?.contains("/v1/avatars/") == true)
        return CamporaCloudUser(
            userId = userId,
            accountUid = accountUid.take(32),
            email = email.take(128),
            qqBound = qqBound,
            openId = openId.take(256),
            nickname = user.optString("nickname", "").takeUnless { it == "null" }.orEmpty().trim().take(128),
            avatarUrl = avatarUrl,
            qqAvatarUrl = qqAvatarUrl,
            customAvatar = customAvatar,
            hasPassword = hasPassword
        )
    }

    fun parseUserEnvelope(raw: String): CamporaCloudUser {
        val json = JSONObject(raw)
        return parseUser(json.getJSONObject("user"))
    }

    fun parseAuthResult(raw: String): CamporaCloudAuthResult {
        val json = JSONObject(raw)
        val token = json.getString("token").trim()
        val expiresAtSec = json.getLong("expires_at")
        val user = parseUser(json.getJSONObject("user"))
        require(token.isNotBlank() && token.length <= 512 && expiresAtSec > 0L)
        return CamporaCloudAuthResult(
            token = token,
            expiresAtSec = expiresAtSec,
            user = user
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
            ?: "https://github.com/ChenDNDN/Campora-Android/releases/latest"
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
                        pinned = item.optBoolean("pinned", false) || item.optInt("pinned", 0) != 0,
                        publishedAtSec = item.optLong("published_at", 0L)
                    )
                )
            }
        }
    }
}

internal interface CamporaCloudGateway {
    suspend fun registerWithEmail(
        email: String,
        password: String,
        nickname: String = ""
    ): Result<CamporaCloudAuthResult>

    suspend fun loginWithEmail(
        identifier: String,
        password: String
    ): Result<CamporaCloudAuthResult>

    suspend fun startEmailAuth(
        email: String,
        preferCode: Boolean = false
    ): Result<EmailAuthStartResult> = Result.failure(UnsupportedOperationException("email_start_unsupported"))

    suspend fun verifyEmailCode(
        email: String,
        code: String
    ): Result<EmailCodeVerifyResult> = Result.failure(UnsupportedOperationException("email_verify_unsupported"))

    suspend fun completeEmailSignup(
        email: String,
        signupToken: String,
        password: String = ""
    ): Result<CamporaCloudAuthResult> = Result.failure(UnsupportedOperationException("email_complete_unsupported"))

    suspend fun syncQqLogin(accessToken: String): Result<CamporaCloudAuthResult>
    suspend fun bindEmail(token: String, email: String, password: String): Result<CamporaCloudUser>
    suspend fun bindQq(token: String, accessToken: String): Result<CamporaCloudUser>
    suspend fun unbindEmail(token: String): Result<CamporaCloudUser>
    suspend fun unbindQq(token: String): Result<CamporaCloudUser>
    suspend fun updateNickname(token: String, nickname: String): Result<CamporaCloudUser>
    suspend fun uploadAvatar(token: String, imageBase64: String): Result<CamporaCloudUser>
    suspend fun deleteAvatar(token: String): Result<CamporaCloudUser>
    suspend fun restoreQqAvatar(token: String): Result<CamporaCloudUser>
    suspend fun changePassword(
        token: String,
        currentPassword: String,
        newPassword: String
    ): Result<Int>

    suspend fun fetchSessions(token: String): Result<Pair<Int, Int>>
    suspend fun revokeOtherSessions(token: String): Result<Int>
    suspend fun fetchMe(token: String): Result<CamporaCloudUser>
    suspend fun logoutCloud(token: String): Boolean
    suspend fun deleteCloudAccount(token: String): Result<Unit>
    suspend fun fetchAppVersion(): Result<CamporaAppVersionInfo>
    suspend fun fetchNotices(): Result<List<CamporaCloudNotice>>
}

private inline fun <T> runCloudCatching(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        Result.failure(t)
    }

internal class CamporaCloudClient(
    private val baseUrl: String = BuildConfig.CAMPORA_API_BASE_URL,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : CamporaCloudGateway {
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

    private suspend fun executeJson(req: Request): String = suspendCancellableCoroutine { cont ->
        val call = http.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWith(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            if (!cont.isCancelled) {
                                cont.resumeWith(
                                    Result.failure(
                                        CamporaCloudApiException(resp.code, CamporaCloudCodec.parseErrorDetail(body))
                                    )
                                )
                            }
                        } else if (!cont.isCancelled) {
                            cont.resumeWith(Result.success(body))
                        }
                    }
                } catch (t: Throwable) {
                    if (!cont.isCancelled) cont.resumeWith(Result.failure(t))
                }
            }
        })
    }

    override suspend fun registerWithEmail(
        email: String,
        password: String,
        nickname: String
    ): Result<CamporaCloudAuthResult> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject()
                .put("email", email.trim())
                .put("password", password)
                .put("nickname", nickname.trim())
                .toString()
            val req = Request.Builder()
                .url(url("/v1/auth/register"))
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseAuthResult(executeJson(req))
        }
    }

    override suspend fun loginWithEmail(
        identifier: String,
        password: String
    ): Result<CamporaCloudAuthResult> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject()
                .put("identifier", identifier.trim())
                .put("password", password)
                .toString()
            val req = Request.Builder()
                .url(url("/v1/auth/login"))
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseAuthResult(executeJson(req))
        }
    }

    override suspend fun startEmailAuth(
        email: String,
        preferCode: Boolean
    ): Result<EmailAuthStartResult> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject()
                .put("email", email.trim())
                .put("prefer_code", preferCode)
                .toString()
            val req = Request.Builder()
                .url(url("/v1/auth/email/start"))
                .post(payload.toRequestBody(jsonMedia))
                .build()
            val json = JSONObject(executeJson(req))
            val mode = when (json.optString("mode")) {
                "password" -> EmailAuthStartMode.PASSWORD
                "verify_login" -> EmailAuthStartMode.VERIFY_LOGIN
                else -> EmailAuthStartMode.VERIFY_REGISTER
            }
            EmailAuthStartResult(
                mode = mode,
                email = json.optString("email", email.trim().lowercase()).trim(),
                cooldownSeconds = json.optInt("cooldown", 60).coerceAtLeast(1)
            )
        }
    }

    override suspend fun verifyEmailCode(
        email: String,
        code: String
    ): Result<EmailCodeVerifyResult> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject()
                .put("email", email.trim())
                .put("code", code.trim())
                .toString()
            val req = Request.Builder()
                .url(url("/v1/auth/email/verify"))
                .post(payload.toRequestBody(jsonMedia))
                .build()
            val raw = executeJson(req)
            val json = JSONObject(raw)
            if (json.optString("action") == "authenticated") {
                EmailCodeVerifyResult.Authenticated(CamporaCloudCodec.parseAuthResult(raw))
            } else {
                EmailCodeVerifyResult.SetPassword(
                    email = json.optString("email", email.trim().lowercase()).trim(),
                    signupToken = json.getString("signup_token")
                )
            }
        }
    }

    override suspend fun completeEmailSignup(
        email: String,
        signupToken: String,
        password: String
    ): Result<CamporaCloudAuthResult> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject()
                .put("email", email.trim())
                .put("signup_token", signupToken)
                .put("password", password)
                .toString()
            val req = Request.Builder()
                .url(url("/v1/auth/email/complete"))
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseAuthResult(executeJson(req))
        }
    }

    override suspend fun syncQqLogin(accessToken: String): Result<CamporaCloudAuthResult> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject().put("access_token", accessToken).toString()
            val req = Request.Builder()
                .url(url("/v1/auth/qq"))
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseAuthResult(executeJson(req))
        }
    }

    override suspend fun bindEmail(
        token: String,
        email: String,
        password: String
    ): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject()
                .put("email", email.trim())
                .put("password", password)
                .toString()
            val req = Request.Builder()
                .url(url("/v1/account/bind/email"))
                .header("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun bindQq(
        token: String,
        accessToken: String
    ): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject().put("access_token", accessToken).toString()
            val req = Request.Builder()
                .url(url("/v1/account/bind/qq"))
                .header("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun unbindEmail(token: String): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/account/bind/email"))
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun unbindQq(token: String): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/account/bind/qq"))
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun updateNickname(token: String, nickname: String): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject().put("nickname", nickname.trim()).toString()
            val req = Request.Builder()
                .url(url("/v1/account/profile"))
                .header("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun uploadAvatar(token: String, imageBase64: String): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject().put("image_base64", imageBase64).toString()
            val req = Request.Builder()
                .url(url("/v1/me/avatar"))
                .header("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun deleteAvatar(token: String): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/me/avatar"))
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun restoreQqAvatar(token: String): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/me/avatar/qq"))
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody(jsonMedia))
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun changePassword(
        token: String,
        currentPassword: String,
        newPassword: String
    ): Result<Int> = withContext(ioDispatcher) {
        runCloudCatching {
            val payload = JSONObject()
                .put("current_password", currentPassword)
                .put("new_password", newPassword)
                .toString()
            val req = Request.Builder()
                .url(url("/v1/me/password"))
                .header("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            JSONObject(executeJson(req)).optInt("revoked_other_sessions", 0)
        }
    }

    override suspend fun fetchSessions(token: String): Result<Pair<Int, Int>> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/me/sessions"))
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            val json = JSONObject(executeJson(req))
            json.optInt("active_sessions", 1) to json.optInt("other_sessions", 0)
        }
    }

    override suspend fun revokeOtherSessions(token: String): Result<Int> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/me/sessions/revoke-others"))
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody(jsonMedia))
                .build()
            JSONObject(executeJson(req)).optInt("revoked_sessions", 0)
        }
    }

    override suspend fun fetchMe(token: String): Result<CamporaCloudUser> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/me"))
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            CamporaCloudCodec.parseUserEnvelope(executeJson(req))
        }
    }

    override suspend fun logoutCloud(token: String): Boolean = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/auth/logout"))
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { it.isSuccessful || it.code == 401 }
        }.getOrDefault(false)
    }

    override suspend fun deleteCloudAccount(token: String): Result<Unit> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder()
                .url(url("/v1/me"))
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    val body = resp.body?.string().orEmpty()
                    throw CamporaCloudApiException(resp.code, CamporaCloudCodec.parseErrorDetail(body))
                }
            }
        }
    }

    override suspend fun fetchAppVersion(): Result<CamporaAppVersionInfo> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder().url(url("/v1/app/version")).get().build()
            CamporaCloudCodec.parseAppVersion(executeJson(req))
        }
    }

    override suspend fun fetchNotices(): Result<List<CamporaCloudNotice>> = withContext(ioDispatcher) {
        runCloudCatching {
            val req = Request.Builder().url(url("/v1/notices")).get().build()
            CamporaCloudCodec.parseNotices(executeJson(req))
        }
    }
}

internal class CamporaCloudRepository(
    private val scope: CoroutineScope,
    private val client: CamporaCloudGateway = CamporaCloudClient(),
    context: Context? = null,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private val appContext = context?.applicationContext
    private val prefs by lazy {
        appContext?.getSharedPreferences("campora_cloud_meta", Context.MODE_PRIVATE)
    }
    private val _state = MutableStateFlow(CamporaCloudMetaState())
    val state = _state.asStateFlow()
    @Volatile private var lastNoticesFetchMs = 0L
    @Volatile private var prefsLoaded = appContext == null
    private var noticesJob: Job? = null

    init {
        if (appContext != null) {
            scope.launch(Dispatchers.IO) {
                val saved = prefs?.getStringSet("dismissed_notice_ids", emptySet()).orEmpty().toSet()
                val hasFetched = lastNoticesFetchMs > 0L
                val merged = _state.value.dismissedNoticeIds + saved
                val finalIds = if (hasFetched) reconcileDismissed(_state.value.notices, merged) else merged
                prefsLoaded = true
                _state.value = _state.value.copy(dismissedNoticeIds = finalIds)
                if (hasFetched && finalIds != saved) {
                    prefs?.edit()?.putStringSet("dismissed_notice_ids", finalIds)?.apply()
                }
            }
        }
    }

    private fun reconcileDismissed(items: List<CamporaCloudNotice>, dismissed: Set<String>): Set<String> {
        if (dismissed.isEmpty()) return emptySet()
        val activeKeys = items.filterNot { it.pinned }.mapTo(HashSet()) { it.dismissKey }
        return dismissed.intersect(activeKeys)
    }

    fun refreshStartup() {
        scope.launch {
            client.fetchAppVersion().onSuccess { info ->
                _state.value = _state.value.copy(versionInfo = info, versionError = "")
            }
        }
        refreshNoticesIfStale(minIntervalMs = 0L)
    }

    fun refreshNoticesIfStale(minIntervalMs: Long = 30_000L) {
        if (noticesJob?.isActive == true) return
        val now = clockMs()
        if (minIntervalMs > 0L && lastNoticesFetchMs > 0L && now - lastNoticesFetchMs < minIntervalMs) return
        noticesJob = scope.launch {
            client.fetchNotices().onSuccess { items ->
                lastNoticesFetchMs = clockMs()
                val cur = _state.value
                val nextDismissed = if (prefsLoaded) {
                    reconcileDismissed(items, cur.dismissedNoticeIds)
                } else {
                    cur.dismissedNoticeIds
                }
                _state.value = cur.copy(notices = items, dismissedNoticeIds = nextDismissed)
                if (appContext != null && prefsLoaded && nextDismissed != cur.dismissedNoticeIds) {
                    scope.launch(Dispatchers.IO) {
                        prefs?.edit()?.putStringSet("dismissed_notice_ids", nextDismissed)?.apply()
                    }
                }
            }
        }
    }

    fun checkVersionManually(onResult: (CamporaAppVersionInfo?, String) -> Unit = { _, _ -> }) {
        if (_state.value.checkingVersion) return
        _state.value = _state.value.copy(checkingVersion = true, versionError = "")
        scope.launch {
            client.fetchAppVersion()
                .onSuccess { info ->
                    _state.value = _state.value.copy(
                        versionInfo = info,
                        checkingVersion = false,
                        versionError = ""
                    )
                    onResult(info, "")
                }
                .onFailure {
                    val err = "暂时无法连接 Campora 服务器检查更新"
                    _state.value = _state.value.copy(checkingVersion = false, versionError = err)
                    onResult(null, err)
                }
        }
    }

    fun dismissNotice(id: String) {
        if (id.isBlank()) return
        val target = _state.value.notices.firstOrNull { it.id == id }
        if (target?.pinned == true) return
        val key = target?.dismissKey ?: id
        val next = _state.value.dismissedNoticeIds + key
        _state.value = _state.value.copy(dismissedNoticeIds = next)
        if (appContext != null) {
            scope.launch(Dispatchers.IO) {
                prefs?.edit()?.putStringSet("dismissed_notice_ids", next)?.apply()
            }
        }
    }
}
