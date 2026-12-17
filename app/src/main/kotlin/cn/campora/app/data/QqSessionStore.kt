package cn.campora.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal const val QQ_APP_ID = "1906666851"
internal const val QQ_PRIVACY_URL = "https://wiki.connect.qq.com/qq%E4%BA%92%E8%81%94sdk%E9%9A%90%E7%A7%81%E4%BF%9D%E6%8A%A4%E5%A3%B0%E6%98%8E/"
internal const val QQ_PRIVACY_SUMMARY = "QQ互联 SDK（Android 3.5.20，深圳市腾讯计算机系统有限公司）用于 QQ 授权登录与账户绑定。经你同意后，SDK 可能处理设备型号、系统与网络信息、QQ/TIM 安装状态及授权所需信息；应用将访问令牌发送至 Campora 服务器（api.campora.cn）向腾讯官方核验后生成或关联你的唯一 Campora ID，并保存 OpenID、昵称、头像与登录时间。你可以随时在「账户与安全」退出登录、解绑 QQ 或注销云端账户；拒绝不影响其他校园功能。"

internal data class QqProfile(
    val openId: String = "",
    val nickname: String = "",
    val avatar: String? = null,
    val qqAvatarUrl: String? = null,
    val customAvatar: Boolean = false,
    val accountUid: String = "",
    val email: String = "",
    val qqBound: Boolean = openId.isNotBlank(),
    val hasPassword: Boolean = email.isNotBlank()
)

internal sealed interface CloudSessionsState {
    data object Idle : CloudSessionsState
    data object Loading : CloudSessionsState
    data class Loaded(val activeCount: Int, val otherCount: Int) : CloudSessionsState
    data class Failed(val message: String) : CloudSessionsState
    data class SessionExpired(val message: String) : CloudSessionsState
}

internal data class QqAccountState(
    val profile: QqProfile? = null,
    val consent: Boolean = false,
    val busy: Boolean = false,
    val message: String = "",
    val cloudSynced: Boolean = false,
    val cloudUserId: Long? = null,
    val cloudBusy: Boolean = false,
    val ready: Boolean = false,
    val sessionsState: CloudSessionsState = CloudSessionsState.Idle
) {
    val accountUid: String get() = profile?.accountUid.orEmpty()
    val email: String get() = profile?.email.orEmpty()
    val qqBound: Boolean get() = profile?.qqBound == true
    val hasPassword: Boolean get() = profile?.hasPassword == true
}

internal object QqSessionRules {
    fun expiry(now: Long, seconds: Long): Long? {
        if (now <= 0 || seconds !in 1..31_536_000L || now > Long.MAX_VALUE - seconds * 1000L) return null
        return now + seconds * 1000L
    }

    fun remainingSeconds(now: Long, expires: Long): Long = if (now < 0 || expires <= now) 0 else (expires - now) / 1000L

    // Prefer the largest authorized QQ image and upgrade legacy 40/100/140px
    // qlogo.cn sizes to 640px for crisp high-DPI display.
    fun bestAvatar(fields: (String) -> String): String? =
        listOf("figureurl_qq", "figureurl_qq_2", "figureurl_qq_1", "figureurl_2", "figureurl_1", "figureurl")
            .firstNotNullOfOrNull { avatar(fields(it)) }

    fun avatar(raw: String): String? = runCatching {
        val u = URI(raw.trim())
        val host = u.host?.lowercase() ?: return null
        if (u.userInfo != null || u.port != -1 || (host != "qlogo.cn" && !host.endsWith(".qlogo.cn"))) return null
        if (u.scheme != "https" && u.scheme != "http") return null
        val upgradedPath = u.path?.replace(Regex("/(40|100|140)$"), "/640")
        val upgradedQuery = u.query?.replace(Regex("(^|&)spec=(40|100|140)(&|$)"), "$1spec=640$3")
        URI("https", null, host, -1, upgradedPath, upgradedQuery, null).toASCIIString()
    }.getOrNull()
}

internal class QqSession(
    val profile: QqProfile,
    val token: String = "",
    val expires: Long = 0L,
    val cloudToken: String = "",
    val cloudExpires: Long = 0L,
    val cloudUserId: Long = 0L
) {
    val hasQqToken: Boolean get() = profile.openId.isNotBlank() && token.isNotBlank() && expires > 0L
    fun hasValidCloudSession(now: Long = System.currentTimeMillis()): Boolean =
        cloudToken.isNotBlank() && cloudUserId > 0L && cloudExpires > now + 60_000L

    fun effectiveExpiry(): Long = maxOf(expires, cloudExpires)
    fun isAlive(now: Long = System.currentTimeMillis()): Boolean =
        (hasQqToken && QqSessionRules.remainingSeconds(now, expires) > 0L) || hasValidCloudSession(now)

    fun sameIdentityAs(other: QqSession): Boolean {
        if (cloudUserId > 0L && other.cloudUserId > 0L) return cloudUserId == other.cloudUserId
        if (profile.accountUid.isNotBlank() && other.profile.accountUid.isNotBlank()) {
            return profile.accountUid == other.profile.accountUid
        }
        if (profile.openId.isNotBlank() && other.profile.openId.isNotBlank()) {
            return profile.openId == other.profile.openId
        }
        return false
    }

    fun withCloudAuth(auth: CamporaCloudAuthResult) = QqSession(
        profile = QqProfile(
            openId = auth.openId.ifBlank { profile.openId },
            nickname = auth.nickname.ifBlank { profile.nickname },
            avatar = auth.avatarUrl ?: if (auth.user.customAvatar) null else profile.avatar,
            qqAvatarUrl = auth.user.qqAvatarUrl ?: profile.qqAvatarUrl,
            customAvatar = auth.user.customAvatar,
            accountUid = auth.accountUid,
            email = auth.email,
            qqBound = auth.qqBound,
            hasPassword = auth.hasPassword
        ),
        token = this.token,
        expires = this.expires,
        cloudToken = auth.token,
        cloudExpires = auth.expiresAtSec * 1000L,
        cloudUserId = auth.userId
    )

    fun withCloudUser(user: CamporaCloudUser, newQqToken: String? = null, newQqExpires: Long? = null) = QqSession(
        profile = QqProfile(
            openId = user.openId,
            nickname = user.nickname.ifBlank { profile.nickname },
            avatar = user.avatarUrl,
            qqAvatarUrl = user.qqAvatarUrl ?: if (user.qqBound) profile.qqAvatarUrl else null,
            customAvatar = user.customAvatar,
            accountUid = user.accountUid,
            email = user.email,
            qqBound = user.qqBound,
            hasPassword = user.hasPassword
        ),
        token = if (!user.qqBound) "" else (newQqToken ?: token),
        expires = if (!user.qqBound) 0L else (newQqExpires ?: expires),
        cloudToken = cloudToken,
        cloudExpires = cloudExpires,
        cloudUserId = user.userId
    )

    fun json() = JSONObject()
        .put("openid", profile.openId)
        .put("nickname", profile.nickname)
        .put("avatar", profile.avatar.orEmpty())
        .put("qq_avatar", profile.qqAvatarUrl.orEmpty())
        .put("custom_avatar", profile.customAvatar)
        .put("account_uid", profile.accountUid)
        .put("email", profile.email)
        .put("qq_bound", profile.qqBound)
        .put("has_password", profile.hasPassword)
        .put("access_token", token)
        .put("expires", expires)
        .put("cloud_token", cloudToken)
        .put("cloud_expires", cloudExpires)
        .put("cloud_user_id", cloudUserId)
        .toString()

    companion object {
        fun fromCloudAuth(auth: CamporaCloudAuthResult, qqToken: String = "", qqExpires: Long = 0L) = QqSession(
            profile = QqProfile(
                openId = auth.openId,
                nickname = auth.nickname,
                avatar = auth.avatarUrl,
                qqAvatarUrl = auth.user.qqAvatarUrl,
                customAvatar = auth.user.customAvatar,
                accountUid = auth.accountUid,
                email = auth.email,
                qqBound = auth.qqBound,
                hasPassword = auth.hasPassword
            ),
            token = qqToken,
            expires = qqExpires,
            cloudToken = auth.token,
            cloudExpires = auth.expiresAtSec * 1000L,
            cloudUserId = auth.userId
        )

        fun parse(raw: String): QqSession {
            val j = JSONObject(raw)
            val openId = j.optString("openid", "").trim()
            val qqToken = j.optString("access_token", "").trim()
            val qqExpires = j.optLong("expires", 0L)
            val cloudToken = j.optString("cloud_token", "").trim().take(512)
            val cloudExpires = j.optLong("cloud_expires", 0L)
            val cloudUserId = j.optLong("cloud_user_id", 0L)
            val accountUid = j.optString("account_uid", "").trim().take(32)
            val email = j.optString("email", "").trim().lowercase().take(128)
            val qqBound = if (j.has("qq_bound")) j.optBoolean("qq_bound", openId.isNotBlank()) else openId.isNotBlank()
            val hasPassword = j.optBoolean("has_password", email.isNotBlank())
            val validQq = openId.isNotBlank() && openId.length <= 256 && qqToken.isNotBlank() && qqToken.length <= 4096
            val validCloud = cloudToken.isNotBlank() && cloudUserId > 0L && cloudExpires > 0L
            require(validQq || validCloud)
            val parsedAvatar = CamporaCloudCodec.safeAvatarUrl(j.optString("avatar"))
            return QqSession(
                profile = QqProfile(
                    openId = openId,
                    nickname = j.optString("nickname").take(128),
                    avatar = parsedAvatar,
                    qqAvatarUrl = QqSessionRules.avatar(j.optString("qq_avatar")),
                    customAvatar = j.optBoolean("custom_avatar", parsedAvatar?.contains("/v1/avatars/") == true),
                    accountUid = accountUid,
                    email = email,
                    qqBound = qqBound,
                    hasPassword = hasPassword
                ),
                token = qqToken,
                expires = qqExpires,
                cloudToken = cloudToken,
                cloudExpires = cloudExpires,
                cloudUserId = cloudUserId
            )
        }
    }
}

/** Separate encrypted credential store. No token in observable UI state, backups, or logs. */
internal interface QqSessionPersistence {
    suspend fun consent(): Boolean
    suspend fun setConsent(value: Boolean): Boolean
    suspend fun save(session: QqSession): Boolean
    suspend fun read(): QqSession?
    suspend fun clear(withdraw: Boolean): Boolean
}

/** Separate encrypted credential store. All keystore/disk I/O runs sequentially off Main. */
internal class QqSessionStore(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : QqSessionPersistence {
    private val prefs = context.getSharedPreferences("qq_account_v1", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val alias = "campus.qq.session.v1"
    private val aad = "campora:qq:1906666851:v1".toByteArray()
    private val legacyAad = "campus-assistant:qq:1906666851:v1".toByteArray()

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
            )
        }.generateKey()
    }

    private fun saveLocked(session: QqSession): Boolean {
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            cipher.updateAAD(aad)
            val encrypted = cipher.doFinal(session.json().toByteArray(Charsets.UTF_8))
            check(cipher.iv.size == 12)
            prefs.edit().putString("session", Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)).commit()
        } catch (_: Exception) {
            false
        }
    }

    private fun clearLocked(withdraw: Boolean): Boolean {
        val edit = prefs.edit().remove("session")
        if (withdraw) edit.putBoolean("consent", false)
        val saved = edit.commit()
        val removed = runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) } }.isSuccess
        return saved && removed
    }

    override suspend fun consent(): Boolean = withContext(ioDispatcher) {
        mutex.withLock { prefs.getBoolean("consent", false) }
    }

    override suspend fun setConsent(value: Boolean): Boolean = withContext(ioDispatcher) {
        mutex.withLock { prefs.edit().putBoolean("consent", value).commit() }
    }

    override suspend fun save(session: QqSession): Boolean = withContext(ioDispatcher) {
        mutex.withLock { saveLocked(session) }
    }

    override suspend fun read(): QqSession? = withContext(ioDispatcher) {
        mutex.withLock {
            val raw = prefs.getString("session", null) ?: return@withLock null
            val bytes = Base64.decode(raw, Base64.NO_WRAP)
            require(bytes.size in 29..32768)
            fun decryptWith(associated: ByteArray): String {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
                cipher.updateAAD(associated)
                return String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
            }
            val plain = runCatching { decryptWith(aad) }.getOrElse {
                decryptWith(legacyAad).also { migrated ->
                    runCatching { saveLocked(QqSession.parse(migrated)) }
                }
            }
            QqSession.parse(plain)
        }
    }

    override suspend fun clear(withdraw: Boolean): Boolean = withContext(ioDispatcher) {
        mutex.withLock { clearLocked(withdraw) }
    }
}
