package cn.campora.app.school.bupt

import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import cn.campora.app.PersistedSsoCookie
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Bridges encrypted BUPT CAS SSO cookies (auth.bupt.edu.cn) to Android WebView CookieManager
 *  for passwordless viewing of official BUPT pages (Teaching Cloud homework & campus notices).
 *  All cookies & web storage are wiped completely on logout or school switch. */
internal object BuptWebSessionBridge {
    const val UCLOUD_HOME_URL = "https://ucloud.bupt.edu.cn/"
    const val UCLOUD_ASSIGNMENTS_URL =
        "https://ucloud.bupt.edu.cn/uclass/course.html#/student/studentAssignmentListPage?ind=3"
    const val OFFICIAL_NOTICES_URL =
        "https://my.bupt.edu.cn/list.jsp?urltype=tree.TreeTempUrl&wbtreeid=1154"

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
