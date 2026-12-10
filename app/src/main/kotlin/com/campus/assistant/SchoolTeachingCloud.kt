package com.campus.assistant

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Credentials
import org.json.JSONObject
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Protocol reference: byrdocs/bupt-auth (MIT), commit b0771c23.
 * User-initiated sign-in to their own school account only. No automatic
 * CAPTCHA solving, stored passwords, third-party OCR or TLS exceptions.
 */
internal fun shouldRefreshTeachingSession(expiresAt:Long,now:Long):Boolean =
    expiresAt<=now+120_000L

internal data class TeachingSession(val identity:SchoolIdentity,val access:String,val refresh:String,val expiresAt:Long)
internal data class SchoolChallenge(val execution:String,val captchaId:String?,val image:Bitmap?)
internal class SchoolLoginException(val friendly:String):Exception(friendly)
internal class SchoolSessionExpired:Exception()
internal class SchoolLoginFlow {
    private val school="https://auth.bupt.edu.cn"
    private val service="https://ucloud.bupt.edu.cn"
    private val loginUrl="$school/authserver/login".toHttpUrl().newBuilder().addQueryParameter("service",service).build()
    private val cookies=mutableListOf<Cookie>()
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(25,TimeUnit.SECONDS).cookieJar(object:CookieJar {
            override fun saveFromResponse(url:HttpUrl,incoming:List<Cookie>) {
                if(url.host!="auth.bupt.edu.cn") return
                synchronized(cookies) {
                    incoming.forEach { c ->
                        cookies.removeAll { it.name==c.name && it.domain==c.domain && it.path==c.path }
                        if(c.expiresAt>System.currentTimeMillis()) cookies.add(c)
                    }
                }
            }
            override fun loadForRequest(url:HttpUrl):List<Cookie> =
                if(url.host!="auth.bupt.edu.cn") emptyList() else synchronized(cookies) {
                    cookies.filter { it.expiresAt>System.currentTimeMillis() && it.matches(url) }
                }
        }).build()
    private var challenge:SchoolChallenge?=null
    fun clear() { challenge=null;synchronized(cookies){cookies.clear()} }
    private fun Response.bounded(max:Long):ByteArray {
        val source=body?.source()?:throw SchoolLoginException("学校返回空响应。")
        source.request(max+1)
        if(source.buffer.size>max) throw SchoolLoginException("学校响应过大，已停止。")
        return source.readByteArray()
    }
    suspend fun prepare():SchoolChallenge=withContext(Dispatchers.IO) {
        clear()
        client.newCall(Request.Builder().url(loginUrl).build()).execute().use { res ->
            if(!res.isSuccessful) throw SchoolLoginException("LOGIN-01：学校登录页面 HTTP "+res.code)
            val html=String(res.bounded(524288),Charsets.UTF_8)
            val doc=Jsoup.parse(html)
            val execution=doc.selectFirst("input[name=execution]")?.attr("value").orEmpty()
            if(execution.isBlank()) throw SchoolLoginException("LOGIN-02：未找到登录表单，学校页面可能已调整，请使用官方页面认证。")
            val captchaId=Regex("config\\.captcha[^{}]*\\{[^}]*id:\\s*['\"]([^'\"]+)['\"]").find(html)?.groupValues?.get(1)
            val image=captchaId?.let { id ->
                val url="$school/authserver/captcha".toHttpUrl().newBuilder()
                    .addQueryParameter("captchaId",id).addQueryParameter("r",System.nanoTime().toString()).build()
                client.newCall(Request.Builder().url(url).build()).execute().use { img ->
                    if(!img.isSuccessful) throw SchoolLoginException("CAPTCHA-01：验证码加载 HTTP "+img.code)
                    val bytes=img.bounded(262144)
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:throw SchoolLoginException("CAPTCHA-02：验证码响应不是有效图片。")
                }
            }
            SchoolChallenge(execution,captchaId,image).also { challenge=it }
        }
    }
    suspend fun login(username:String,password:String,captcha:String):Pair<SchoolIdentity,TeachingSession?> = withContext(Dispatchers.IO) {
        val current=challenge?:throw SchoolLoginException("请先加载学校登录页面。")
        if(username.isBlank() || password.isEmpty()) throw SchoolLoginException("请输入本人学工号和密码。")
        if(current.captchaId!=null && captcha.isBlank()) throw SchoolLoginException("请输入图片验证码。")
        challenge=null
        try {
            val form=FormBody.Builder().add("username",username.trim()).add("password",password)
                .add("submit","登录").add("type","username_password").add("execution",current.execution)
                .add("_eventId","submit").apply { if(current.captchaId!=null) add("captcha",captcha.trim()) }.build()
            val ticket=client.newCall(Request.Builder().url(loginUrl).header("Referer",loginUrl.toString())
                .post(form).build()).execute().use { res ->
                if(res.code!=302 && res.code!=303) {
                    throw SchoolLoginException("LOGIN-03：学校未签发票据（HTTP "+res.code+"）。请检查账号、密码和验证码；如要求双因素验证，请在官方页面完成。")
                }
                val target=res.header("Location")?.let { loginUrl.resolve(it) }
                if(target==null || target.scheme!="https" || target.host!="ucloud.bupt.edu.cn" ||
                    target.port!=443 || target.username.isNotEmpty() || target.password.isNotEmpty())
                    throw SchoolLoginException("LOGIN-04：学校要求进一步验证或返回非预期地址，请使用官方页面。")
                target.queryParameterValues("ticket").singleOrNull()
                    ?.takeIf { it!=null && it.startsWith("ST-") && it.length<=2048 && it.none(Char::isWhitespace) }
                    ?:throw SchoolLoginException("LOGIN-05：未取得有效学校票据。")
            }
            // The ticket is one-time: select ONE exchange path, not both.
            if(TeachingCloud.configured) {
                val session=TeachingCloud.exchange(ticket)
                session.identity to session
            } else {
                val identity=SchoolCas.validateService(ticket,service)
                identity to null
            }
        } finally { clear() }
    }
}
internal object TeachingCloud {
    // Use only an explicitly authorized OAuth client, never the upstream
    // project's embedded portal client secret or a borrowed third-party token.
    val configured:Boolean get()=BuildConfig.CAMPUS_UCLOUD_CLIENT_ID.isNotBlank()
    private val endpoint="https://apiucloud.bupt.edu.cn/ykt-basics/oauth/token"
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(25,TimeUnit.SECONDS).build()
    private suspend fun token(form:FormBody,refreshing:Boolean=false):TeachingSession=withContext(Dispatchers.IO) {
        check(configured)
        val request=Request.Builder().url(endpoint)
            .header("Authorization",Credentials.basic(BuildConfig.CAMPUS_UCLOUD_CLIENT_ID,BuildConfig.CAMPUS_UCLOUD_CLIENT_SECRET))
            .header("Accept","application/json").header("tenant-id","000000")
            .header("Referer","https://ucloud.bupt.edu.cn/").post(form).build()
        client.newCall(request).execute().use { res ->
            val source=res.body?.source()?:throw SchoolLoginException("教学云响应为空。")
            source.request(131073)
            if(source.buffer.size>131072) throw SchoolLoginException("教学云响应过大。")
            val json=runCatching { JSONObject(source.readUtf8()) }.getOrNull()
            if(refreshing && (res.code==401 || (res.code==400 && json?.optString("error")=="invalid_grant"))) throw SchoolSessionExpired()
            if(!res.isSuccessful || json==null) throw SchoolLoginException("教学云暂不可用或应用客户端未获授权。")
            val id=json.optString("user_name").trim()
            val name=json.optString("real_name").trim()
            val access=json.optString("access_token")
            val refresh=json.optString("refresh_token")
            val duration=json.optLong("expires_in",0)
            if(!id.matches(Regex("[A-Za-z0-9]{4,40}")) || name.isBlank() || name.length>100 ||
                name.any { it.isISOControl() } || access.isBlank() || refresh.isBlank() ||
                access.length>32768 || refresh.length>32768 || duration !in 1L..31536000L)
                throw SchoolLoginException("教学云未返回完整身份或会话，请重新认证。")
            val now=System.currentTimeMillis()
            TeachingSession(SchoolIdentity(id,name,now),access,refresh,now+duration*1000)
        }
    }
    suspend fun exchange(ticket:String)=token(FormBody.Builder().add("ticket",ticket).add("grant_type","third").build())
    suspend fun refresh(session:TeachingSession):TeachingSession {
        val updated=token(FormBody.Builder().add("grant_type","refresh_token").add("refresh_token",session.refresh).build(),true)
        if(updated.identity.studentId!=session.identity.studentId) throw SchoolSessionExpired()
        return updated
    }
}
