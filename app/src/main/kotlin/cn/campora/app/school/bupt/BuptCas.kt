package cn.campora.app.school.bupt

import android.net.Uri
import cn.campora.app.BuildConfig
import cn.campora.app.SchoolIdentity
import cn.campora.app.SchoolLoginException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

internal object SchoolCas {
    const val officialPortal = "https://auth.bupt.edu.cn/authserver/login"
    private const val casNs = "http://www.yale.edu/tp/cas"
    const val callbackPath = "/campus-assistant/cas"
    val configured: Boolean get() = BuildConfig.CAMPUS_CAS_HOST != "campus-assistant.invalid"

    fun matchesCallback(uri: Uri): Boolean =
        configured && uri.scheme == "https" && uri.host == BuildConfig.CAMPUS_CAS_HOST &&
            uri.port in listOf(-1, 443) && uri.path == callbackPath && uri.userInfo == null &&
            uri.fragment == null

    fun service(state: String): String = "https://" + BuildConfig.CAMPUS_CAS_HOST + callbackPath + "?state=" + state

    fun loginUrl(state: String, renew: Boolean = false): String = officialPortal.toHttpUrl().newBuilder()
        .addQueryParameter("service", service(state))
        .apply { if (renew) addQueryParameter("renew", "true") }.build().toString()

    // Parse only attributes in the authenticated success element. Never read
    // names from the redirect, imported backups or unauthenticated HTML.
    fun parse(xml: ByteArray, now: Long): SchoolIdentity {
        require(xml.size <= 65536) { "BUPT-CAS-03: 响应超出大小限制" }
        val content = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(xml)).toString()
            .removePrefix("\uFEFF")
        require(!content.contains('\u0000') && !content.contains("<!DOCTYPE", true) &&
            !content.contains("<!ENTITY", true)) { "BUPT-CAS-03: 禁止 DTD 或实体声明" }
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isValidating = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val builder = factory.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> throw SAXException("External entities disabled") }
        val doc = builder.parse(InputSource(StringReader(content)))
        val root = doc.documentElement
        require(root.localName == "serviceResponse" && root.namespaceURI == casNs) { "BUPT-CAS-03: 学校响应不是 CAS XML" }
        val success = root.getElementsByTagNameNS(casNs, "authenticationSuccess")
        require(success.length == 1 && root.getElementsByTagNameNS(casNs, "authenticationFailure").length == 0) { "BUPT-CAS-04: 学校未确认票据" }
        val node = success.item(0) as Element
        fun value(parent: Element, key: String): String =
            parent.getElementsByTagNameNS(casNs, key).let { if (it.length == 1) it.item(0).textContent.trim() else "" }
        val attrs = node.getElementsByTagNameNS(casNs, "attributes").item(0) as? Element
        val id = attrs?.let { value(it, "uid").ifBlank { value(it, "employeeNumber") } }.orEmpty().ifBlank { value(node, "user") }
        val name = attrs?.let { value(it, "name") }.orEmpty()
        require(id.matches(Regex("[A-Za-z0-9]{4,40}")) && name.isNotBlank() && name.length <= 100 && name.none { it.isISOControl() }) {
            "BUPT-CAS-05: 学校未返回完整学工号和姓名"
        }
        return SchoolIdentity(id, name, now, "bupt")
    }

    private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(25, TimeUnit.SECONDS).build()

    suspend fun validate(ticket: String, state: String): SchoolIdentity = validateService(ticket, service(state))

    suspend fun validateService(ticket: String, serviceUrl: String): SchoolIdentity = withContext(Dispatchers.IO) {
        require(ticket.startsWith("ST-") && ticket.length <= 2048 && ticket.none { it.isWhitespace() })
        val url = "https://auth.bupt.edu.cn/authserver/serviceValidate".toHttpUrl().newBuilder()
            .addQueryParameter("service", serviceUrl).addQueryParameter("ticket", ticket).build()
        client.newCall(Request.Builder().url(url).header("Accept", "application/xml,text/xml").build()).execute().use { res ->
            if (!res.isSuccessful) throw SchoolLoginException("BUPT-CAS-02：票据校验 HTTP " + res.code)
            val body = res.body ?: error("认证响应为空")
            require(body.contentLength() <= 65536)
            val source = body.source()
            source.request(65537)
            require(source.buffer.size <= 65536)
            val bytes = source.readByteArray()
            try {
                parse(bytes, System.currentTimeMillis())
            } catch (e: IllegalArgumentException) {
                val code = e.message?.substringBefore(":")?.takeIf { it in setOf("BUPT-CAS-03", "BUPT-CAS-04", "BUPT-CAS-05") } ?: "BUPT-CAS-03"
                throw SchoolLoginException(
                    when (code) {
                        "BUPT-CAS-04" -> "BUPT-CAS-04：学校拒绝票据校验，请重新认证。"
                        "BUPT-CAS-05" -> "BUPT-CAS-05：学校未返回完整学工号和姓名，需要确认属性授权。"
                        else -> "BUPT-CAS-03：学校返回内容不是可解析的 CAS XML。"
                    }
                )
            } catch (_: Exception) {
                throw SchoolLoginException("BUPT-CAS-03：无法安全解析学校身份响应。")
            }
        }
    }
}
