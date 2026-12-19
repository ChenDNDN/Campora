package cn.campora.app.school.bupt

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import cn.campora.app.school.*

/** Bridges encrypted BUPT CAS SSO cookies (auth.bupt.edu.cn) to Android WebView CookieManager
 *  for passwordless viewing of official BUPT pages and silent iClass-token / iClass-uuid minting.
 *  All cookies & web storage are wiped completely on logout or school switch. */
internal object BuptWebSessionBridge {
    const val UCLOUD_HOME_URL = "https://ucloud.bupt.edu.cn/"
    const val UCLOUD_ASSIGNMENTS_URL =
        "https://ucloud.bupt.edu.cn/uclass/course.html#/student/studentAssignmentListPage?ind=3"
    const val OFFICIAL_NOTICES_URL =
        "https://mymob.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154"
    private const val UCLOUD_SSO_ENTRY_URL =
        "https://auth.bupt.edu.cn/authserver/login?service=https://ucloud.bupt.edu.cn/"

    fun assignmentWebUrl(assignmentId: String): String =
        if (assignmentId.isBlank()) UCLOUD_ASSIGNMENTS_URL
        else "https://ucloud.bupt.edu.cn/uclass/course.html#/student/assignmentDetails_fullpage?assignmentId=${Uri.encode(assignmentId)}&activeTabName=first"

    fun casWrappedUrl(targetUrl: String): String {
        val clean = targetUrl.trim()
        if (clean.isBlank() || clean.startsWith("https://auth.bupt.edu.cn/")) return clean
        return "https://auth.bupt.edu.cn/authserver/login?service=${Uri.encode(clean)}"
    }

    fun isUcloudUrl(rawUrl: String?): Boolean {
        val host = runCatching { Uri.parse(rawUrl).host?.lowercase(Locale.ROOT) }.getOrNull() ?: return false
        return host == "ucloud.bupt.edu.cn" || host.endsWith(".ucloud.bupt.edu.cn")
    }

    /** Seeds the authenticated TeachingSession tokens into WebView cookies for ucloud.bupt.edu.cn. */
    fun seedUcloudSession(session: TeachingSession?) {
        if (session == null || session.identity.schoolId != "bupt") return
        val token = session.access.trim()
        if (token.isBlank() || token.length > 32768 || token.any(Char::isWhitespace)) return
        val uid = session.userId.trim().ifBlank { decodeJwtMeta(token).second }
        runCatching {
            val manager = CookieManager.getInstance()
            manager.setAcceptCookie(true)
            val encodedToken = java.net.URLEncoder.encode(token, "UTF-8").replace("+", "%20")
            val maxAge = if (session.expiresAt > System.currentTimeMillis()) {
                ((session.expiresAt - System.currentTimeMillis()) / 1000L).coerceIn(60L, 86_400L)
            } else 3600L
            manager.setCookie(
                UCLOUD_HOME_URL,
                "iClass-token=$encodedToken; Domain=ucloud.bupt.edu.cn; Path=/; Max-Age=$maxAge; Secure"
            )
            if (uid.isNotBlank()) {
                manager.setCookie(
                    UCLOUD_HOME_URL,
                    "iClass-uuid=${java.net.URLEncoder.encode(uid, "UTF-8").replace("+", "%20")}; Domain=ucloud.bupt.edu.cn; Path=/; Max-Age=$maxAge; Secure"
                )
            }
            manager.flush()
        }
    }

    /** Builds a safe JS snippet that seeds localStorage tokens for ucloud's Vue SPA. */
    fun ucloudLocalStorageSeedJs(session: TeachingSession?): String? {
        if (session == null || session.identity.schoolId != "bupt") return null
        val token = session.access.trim()
        if (token.isBlank() || token.length > 32768 || token.any(Char::isWhitespace)) return null
        val uid = session.userId.trim().ifBlank { decodeJwtMeta(token).second }
        val escapedToken = JSONObject.quote(token)
        val escapedUid = JSONObject.quote(uid)
        return """
            (function(){
              try {
                if (location.hostname !== 'ucloud.bupt.edu.cn') return;
                var t = $escapedToken;
                var u = $escapedUid;
                if (t && !localStorage.getItem('iClass-token')) localStorage.setItem('iClass-token', t);
                if (t && !localStorage.getItem('saber-access-token')) localStorage.setItem('saber-access-token', t);
                if (u && !localStorage.getItem('iClass-uuid')) localStorage.setItem('iClass-uuid', u);
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun isAllowedHost(host: String?): Boolean {
        val h = host?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return h == "bupt.edu.cn" || h.endsWith(".bupt.edu.cn")
    }

    fun isAllowedUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "https" && scheme != "http") return false
        return isAllowedHost(uri.host)
    }

    fun formatSetCookieHeader(cookie: PersistedSsoCookie): String {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }
        val sb = StringBuilder()
        sb.append(cookie.name).append('=').append(cookie.value)
        sb.append("; Domain=").append(cookie.domain.removePrefix("."))
        sb.append("; Path=").append(cookie.path.ifBlank { "/" })
        if (cookie.expiresAt > 0L) {
            sb.append("; Expires=").append(fmt.format(Date(cookie.expiresAt)))
        }
        if (cookie.secure) sb.append("; Secure")
        if (cookie.httpOnly) sb.append("; HttpOnly")
        return sb.toString()
    }

    fun syncCookies(cookies: List<PersistedSsoCookie>) {
        val now = System.currentTimeMillis()
        val valid = cookies.filter { it.isValid(now) && isAllowedHost(it.domain.removePrefix(".")) }
        if (valid.isEmpty()) return
        runCatching {
            val manager = CookieManager.getInstance()
            manager.setAcceptCookie(true)
            valid.forEach { c ->
                val domain = c.domain.removePrefix(".")
                val origin = "https://$domain"
                manager.setCookie(origin, formatSetCookieHeader(c))
            }
            manager.flush()
        }
    }

    fun parseUcloudCookiePair(rawCookieHeader: String?): Pair<String, String>? {
        if (rawCookieHeader.isNullOrBlank()) return null
        val map = mutableMapOf<String, String>()
        rawCookieHeader.split(';').forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val key = part.substring(0, idx).trim()
                val rawVal = part.substring(idx + 1).trim()
                val decoded = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
                if (key.isNotEmpty() && decoded.isNotEmpty()) map[key] = decoded
            }
        }
        val token = map["iClass-token"].orEmpty().trim()
        if (token.isBlank() || token.length > 32768 || token.any(Char::isWhitespace)) return null
        val uuid = map["iClass-uuid"].orEmpty().trim().ifBlank { decodeJwtMeta(token).second }
        return token to uuid
    }

    fun extractUcloudCookies(): Pair<String, String>? = runCatching {
        val manager = CookieManager.getInstance()
        parseUcloudCookiePair(manager.getCookie(UCLOUD_HOME_URL))
            ?: parseUcloudCookiePair(manager.getCookie(UCLOUD_ASSIGNMENTS_URL))
    }.getOrNull()

    fun decodeJwtMeta(token: String, defaultNowMs: Long = System.currentTimeMillis()): Pair<Long, String> {
        val fallbackExp = defaultNowMs + 3_600_000L
        return runCatching {
            val bare = token.trim()
                .removePrefix("bearer ").removePrefix("Bearer ")
                .trim()
            val parts = bare.split('.')
            if (parts.size < 2) return fallbackExp to ""
            val payloadBytes = java.util.Base64.getUrlDecoder().decode(parts[1])
            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            val expSec = json.optLong("exp", 0L)
            val expMs = if (expSec > 0L) expSec * 1000L else fallbackExp
            val uid = listOf("user_id", "userId", "sub", "id")
                .firstNotNullOfOrNull { k ->
                    json.optString(k, "").trim().takeUnless { it.isBlank() || it == "null" }
                }.orEmpty()
            expMs to uid
        }.getOrDefault(fallbackExp to "")
    }

    fun sessionFromUcloudCookies(
        identity: SchoolIdentity,
        token: String,
        userId: String,
        nowMs: Long = System.currentTimeMillis()
    ): TeachingSession? {
        val cleanToken = token.trim()
        if (cleanToken.isBlank() || cleanToken.length > 32768 || cleanToken.any(Char::isWhitespace)) return null
        val (expMs, jwtUid) = decodeJwtMeta(cleanToken, nowMs)
        val resolvedUid = userId.trim().ifBlank { jwtUid }
        return TeachingSession(
            identity = identity,
            access = cleanToken,
            refresh = "",
            expiresAt = expMs,
            userId = resolvedUid
        )
    }

    fun clearUcloudCookies() {
        runCatching {
            val manager = CookieManager.getInstance()
            listOf("iClass-token", "iClass-uuid", "iClass-site-id").forEach { name ->
                manager.setCookie(
                    UCLOUD_HOME_URL,
                    "$name=; Domain=ucloud.bupt.edu.cn; Path=/; Expires=Thu, 01 Jan 1970 00:00:00 GMT"
                )
            }
            manager.flush()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun mintUcloudSessionViaWebView(
        context: Context,
        identity: SchoolIdentity,
        ssoCookies: List<PersistedSsoCookie>,
        forceRefresh: Boolean = false
    ): TeachingSession? {
        if (identity.schoolId != "bupt" || ssoCookies.isEmpty()) return null
        if (!forceRefresh) {
            extractUcloudCookies()?.let { (tok, uid) ->
                val session = sessionFromUcloudCookies(identity, tok, uid)
                if (session != null && !shouldRefreshTeachingSession(session.expiresAt, System.currentTimeMillis())) {
                    return session
                }
            }
        } else {
            clearUcloudCookies()
        }

        return withTimeoutOrNull(15_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    syncCookies(ssoCookies)
                    val handler = Handler(Looper.getMainLooper())
                    var webView: WebView? = null
                    var settled = false
                    var pollRunnable: Runnable? = null

                    fun finish(result: TeachingSession?) {
                        if (settled) return
                        settled = true
                        pollRunnable?.let(handler::removeCallbacks)
                        runCatching {
                            webView?.stopLoading()
                            webView?.destroy()
                        }
                        webView = null
                        if (cont.isActive) cont.resume(result)
                    }

                    val created = runCatching {
                        WebView(context.applicationContext).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString().orEmpty()
                                    if (target.isBlank()) return false
                                    return !isAllowedUrl(target)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val pair = extractUcloudCookies()
                                    if (pair != null) {
                                        val session = sessionFromUcloudCookies(identity, pair.first, pair.second)
                                        if (session != null) {
                                            finish(session)
                                            return
                                        }
                                    }
                                    val host = runCatching { Uri.parse(url).host?.lowercase(Locale.ROOT) }.getOrNull()
                                    if (host == "auth.bupt.edu.cn") {
                                        handler.postDelayed({
                                            if (settled || extractUcloudCookies() != null) return@postDelayed
                                            val currentHost = runCatching { Uri.parse(webView?.url).host?.lowercase(Locale.ROOT) }.getOrNull()
                                            if (currentHost == "auth.bupt.edu.cn") {
                                                view?.evaluateJavascript(
                                                    "(function(){return !!document.querySelector('input[name=\"password\"],input[type=\"password\"]');})()"
                                                ) { raw ->
                                                    if (raw == "true" && !settled) finish(null)
                                                }
                                            }
                                        }, 2_800L)
                                    } else if (host == "ucloud.bupt.edu.cn") {
                                        view?.evaluateJavascript(
                                            "(function(){try{return JSON.stringify({t:localStorage.getItem('iClass-token')||localStorage.getItem('saber-access-token')||'',u:localStorage.getItem('iClass-uuid')||''});}catch(e){return '';}})()"
                                        ) { raw ->
                                            if (settled) return@evaluateJavascript
                                            val cleanJson = runCatching { org.json.JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
                                            if (cleanJson.startsWith("{")) {
                                                val obj = runCatching { JSONObject(cleanJson) }.getOrNull()
                                                val tok = obj?.optString("t").orEmpty().trim()
                                                val uid = obj?.optString("u").orEmpty().trim()
                                                if (tok.isNotBlank()) {
                                                    sessionFromUcloudCookies(identity, tok, uid)?.let { finish(it) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }.getOrNull()

                    if (created == null) {
                        finish(null)
                        return@suspendCancellableCoroutine
                    }
                    webView = created
                    cont.invokeOnCancellation { finish(null) }

                    val checker = object : Runnable {
                        override fun run() {
                            if (settled) return
                            val pair = extractUcloudCookies()
                            if (pair != null) {
                                val session = sessionFromUcloudCookies(identity, pair.first, pair.second)
                                if (session != null) {
                                    finish(session)
                                    return
                                }
                            }
                            handler.postDelayed(this, 250L)
                        }
                    }
                    pollRunnable = checker
                    created.loadUrl(UCLOUD_SSO_ENTRY_URL)
                    handler.postDelayed(checker, 350L)
                }
            }
        }
    }

    fun clearAll() {
        runCatching {
            val manager = CookieManager.getInstance()
            manager.removeAllCookies(null)
            manager.flush()
        }
        runCatching {
            WebStorage.getInstance().deleteAllData()
        }
    }
}
