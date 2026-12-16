package cn.campora.app.school.tust

import cn.campora.app.*

import android.util.Base64
import android.content.Context
import android.util.AtomicFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.json.JSONObject
import java.security.SecureRandom
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import cn.campora.app.data.*
import cn.campora.app.school.*

/** Experimental native adapter. Reference: RoomGap CAS protocol (MIT).
 * Only the owner enters the password and any SMS code. No MFA bypass. */
internal class TustLogin(context:Context) {
    private val deviceFile=AtomicFile(File(context.applicationContext.noBackupFilesDir,"tust_device_seed"))
    private val origin="https://id.tust.edu.cn"
    private val base=origin+"/authserver"
    private val profile=origin+"/personalInfo/personalMobile/index.html"
    private val cookies=mutableListOf<Cookie>()
    private val random=SecureRandom()
    private var account=""
    private var service=profile
    private var smsPage:String?=null
    private var challenge:TustChallenge?=null
    val method:TustMethod? get()=challenge?.method
    private var fingerprintValue=""
    private var lastSend=0L
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(25,TimeUnit.SECONDS).cookieJar(object:CookieJar {
            override fun saveFromResponse(url:HttpUrl,incoming:List<Cookie>) {
                if(!allowed(url)) return
                synchronized(cookies) {
                    incoming.forEach { item ->
                        cookies.removeAll { it.name==item.name && it.domain==item.domain && it.path==item.path }
                        if(item.expiresAt>System.currentTimeMillis()) cookies.add(item)
                    }
                }
            }
            override fun loadForRequest(url:HttpUrl):List<Cookie> =
                if(!allowed(url)) emptyList() else synchronized(cookies) {
                    cookies.filter { it.expiresAt>System.currentTimeMillis() && it.matches(url) }
                }
        }).build()
    private fun allowed(url:HttpUrl)=TustRedirectPolicy.allowed(url)
    fun clear() {
        account="";smsPage=null;challenge=null;fingerprintValue="";lastSend=0L;service=profile
        synchronized(cookies) { cookies.clear() }
        client.dispatcher.cancelAll()
    }
    private fun fail(message:String):Nothing=throw SchoolLoginException(message)
    private data class Reply(val url:HttpUrl,val body:String)
    private fun request(raw:String,form:FormBody?=null,referer:String=profile,follow:Boolean=false,
        stopAtExternal:Boolean=false):Reply {
        var url=raw.toHttpUrl()
        var body=form
        repeat(9) {
            if(!allowed(url)) fail("TUST-01：学校返回了非预期地址，已停止。")
            val builder=Request.Builder().url(url).header("Accept","application/json,text/html")
                .header("Referer",referer).header("User-Agent","Mozilla/5.0")
                .header("X-Requested-With","XMLHttpRequest")
            synchronized(cookies) {
                cookies.firstOrNull { it.name=="REFERERCE_TOKEN" && it.matches(url) }?.let { builder.header("refererToken",it.value) }
            }
            if(body!=null) builder.header("Origin",origin).post(body) else builder.get()
            client.newCall(builder.build()).execute().use { response ->
                if(response.code in 300..399) {
                    if(!follow || response.code !in listOf(301,302,303)) fail("TUST-02：学校要求进一步认证。")
                    val target=response.header("Location")?.let { url.resolve(it) } ?: fail("TUST-02：重定向无效。")
                    val next=TustRedirectPolicy.secureTarget(target)
                    if(next==null) {
                        // After successful MFA, stop at an unrelated service redirect.
                        // Do not send cookies, credentials, or tickets to another origin.
                        if(stopAtExternal) return Reply(url,"")
                        fail("TUST-01：学校返回了非预期地址，已停止。")
                    }
                    url=next
                    body=null
                } else {
                    if(!response.isSuccessful) fail("TUST-HTTP：学校响应 "+response.code)
                    val source=response.body?.source()?:fail("TUST-03：学校响应为空。")
                    source.request(1048577)
                    if(source.buffer.size>1048576) fail("TUST-03：学校响应过大。")
                    return Reply(url,source.readUtf8())
                }
            }
        }
        fail("TUST-02：重定向次数过多。")
    }
    private fun json(reply:Reply)=runCatching { JSONObject(reply.body) }.getOrElse { fail("TUST-03：学校响应格式未识别。") }
    private fun form(vararg entries:Pair<String,String>)=FormBody.Builder().apply { entries.forEach { add(it.first,it.second) } }.build()
    private fun randomText(n:Int):String {
        val chars="ABCDEFGHJKMNPQRSTWXYZabcdefhijkmnprstwxyz2345678"
        return (1..n).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }
    private fun encrypt(password:String,salt:String):String {
        val key=salt.toByteArray(Charsets.UTF_8)
        if(key.size!=16) fail("TUST-04：密码加密参数未识别。")
        val cipher=Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),IvParameterSpec(randomText(16).toByteArray(Charsets.UTF_8)))
        return Base64.encodeToString(cipher.doFinal((randomText(64)+password).toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)
    }
    private fun loginUrl()=(base+"/login").toHttpUrl().newBuilder().addQueryParameter("service",service).build().toString()
    // Use a random installation-local seed, never a hardware identifier.
    // A different account gets a different fingerprint; app backup cannot copy the seed.
    private fun deviceSeed():String {
        val stored=runCatching { deviceFile.readFully().toString(Charsets.UTF_8) }.getOrNull()
        if(stored!=null && stored.matches(Regex("[A-Za-z0-9]{64}"))) return stored
        val seed=randomText(64)
        val stream=deviceFile.startWrite()
        try {
            stream.write(seed.toByteArray(Charsets.UTF_8))
            deviceFile.finishWrite(stream)
        } catch(e:Exception) { deviceFile.failWrite(stream);throw e }
        return seed
    }
    private fun fingerprint(referer:String) {
        if(fingerprintValue.isEmpty()) fingerprintValue=MessageDigest.getInstance("SHA-256")
            .digest(("Campora:TUST:"+deviceSeed()+":"+account).toByteArray(Charsets.UTF_8))
            .take(16).joinToString("") { "%02X".format(it.toInt() and 255) }
        request((base+"/bfp/info").toHttpUrl().newBuilder().addQueryParameter("bfp",fingerprintValue)
            .addQueryParameter("_",System.currentTimeMillis().toString()).build().toString(),referer=referer)
    }
    suspend fun start(username:String,password:String):SchoolIdentity?=withContext(Dispatchers.IO) {
        clear()
        account=username.trim()
        require(account.matches(Regex("[A-Za-z0-9]{4,40}")) && password.isNotEmpty())
        try {
            // The school may choose its own exact CAS service on the initial navigation.
            val landing=request(profile,follow=true)
            if(landing.url.encodedPath=="/authserver/login") {
                val target=landing.url.queryParameter("service")?.toHttpUrl()
                if(target!=null && TustRedirectPolicy.secureTarget(target)!=null) service=target.toString()
            }
            val page=if(landing.url.encodedPath=="/authserver/login") landing else request(loginUrl(),follow=true)
            val html=Jsoup.parse(page.body)
            val login=html.selectFirst("form#pwdFromId")?:fail("TUST-04：未找到学校密码登录表单。")
            val salt=html.selectFirst("#pwdEncryptSalt")?.attr("value").orEmpty()
            val fields=linkedMapOf<String,String>()
            login.select("input[name]").forEach { fields[it.attr("name")]=it.attr("value") }
            if(!fields.containsKey("username") || !fields.containsKey("password") || salt.isBlank()) fail("TUST-04：登录表单格式变化。")
            val captcha=json(request((base+"/checkNeedCaptcha.htl").toHttpUrl().newBuilder()
                .addQueryParameter("username",account).build().toString(),referer=loginUrl()))
            if(captcha.optString("isNeed")=="true") fail("TUST-05：学校要求图片验证码，当前原生版本暂不支持此类验证码。")
            fingerprint(loginUrl())
            fields["username"]=account;fields["password"]=encrypt(password,salt)
            fields.remove("passwordText");fields.remove("captcha")
            val result=request(loginUrl(),FormBody.Builder().apply { fields.forEach { (k,v)->add(k,v) } }.build(),loginUrl(),true)
            if(result.url.encodedPath=="/authserver/reAuthCheck/reAuthLoginView.do") {
                challenge=parseTustChallenge(result.body,account)
                    ?:fail("TUST-06：无法识别学校指定的二次验证方式。")
                smsPage=result.url.toString()
                fingerprint(result.url.toString())
                null
            } else readIdentity()
        } catch(e:Exception) { clear();throw e }
    }
    suspend fun sendSms()=withContext(Dispatchers.IO) {
        val page=smsPage?:fail("TUST-09：认证已过期，请重新认证。")
        val active=challenge?:fail("TUST-09：认证已过期，请重新认证。")
        val channel=active.method.channel?:fail("TUST-06：该验证方式不需要发送验证码。")
        val now=System.currentTimeMillis()
        if(now-lastSend<60_000) fail("TUST-10：请等待一分钟后重新获取验证码。")
        val res=json(request(base+"/dynamicCode/getDynamicCodeByReauth.do",
            form("userName" to active.userId,"authCodeTypeName" to channel),page))
        if(res.optString("res")=="code_time_fail") fail("TUST-10：学校限制验证码发送频率。")
        if(res.optString("res")!="success") fail("TUST-SMS：学校未确认验证码发送，请稍后重试。")
        lastSend=now
    }
    suspend fun complete(code:String):SchoolIdentity=withContext(Dispatchers.IO) {
        val page=smsPage?:fail("TUST-09：认证已过期，请重新认证。")
        val active=challenge?:fail("TUST-09：认证已过期，请重新认证。")
        if(!active.method.validCode(code)) fail("TUST-11：验证码格式不正确。")
        val otp=active.method==TustMethod.OTP
        val res=json(request(base+"/reAuthCheck/reAuthSubmit.do",form("service" to service,
            "reAuthType" to active.method.type,"isMultifactor" to "true","password" to "",
            "dynamicCode" to if(otp) "" else code,"uuid" to "","answer1" to "","answer2" to "",
            "otpCode" to if(otp) code else "",
            // Same official trust-device choice, submitted with the user's real MFA code.
            "skipTmpReAuth" to "true"),page))
        if(res.optString("code")=="reAuth_unauthorized") {
            clear();fail("TUST-09：认证已过期，请重新认证。")
        }
        if(res.optString("code")!="reAuth_success") fail("TUST-11：学校未通过验证码校验，请重试。")
        // The MFA endpoint has explicitly accepted the code. Finish CAS on
        // the identity origin, but do not follow a portal redirect elsewhere.
        try {
            request(loginUrl(),follow=true,stopAtExternal=true)
            readIdentity(afterMfa=true)
        } finally {
            clear()
        }
    }
    private fun readIdentity(afterMfa:Boolean=false):SchoolIdentity {
        val page=request(profile,follow=true,stopAtExternal=afterMfa)
        if(!afterMfa && page.url.encodedPath!=profile.toHttpUrl().encodedPath)
            fail("TUST-07：未进入已认证个人中心。")
        // These paths are known from the same authentication product, not yet
        // verified on TUST. Fail closed if no matching school-returned identity.
        val endpoints=listOf("/personalInfo/common/getUserConf","/personalInfo/personalInfo/mobile/queryPersonalInfo")
        for(endpoint in endpoints) {
            val payload=try { json(request(origin+endpoint)) } catch(_:SchoolLoginException) { continue }
            // Require actual identity data from a successful HTTPS endpoint.
            val code=payload.optString("code").trim()
            if(code.isNotEmpty() && code !in setOf("0","1","200")) continue
            val fields=listOfNotNull(payload.optJSONObject("data"),payload.optJSONObject("datas"))
                .flatMap { listOfNotNull(it,it.optJSONObject("userInfo")) }
            val ids=fields.flatMap { obj -> listOf("uid","userName","username","userNo","studentId","employeeNumber","account").map { obj.optString(it).trim().takeUnless { v -> v=="null" }.orEmpty() } }.filter { it.isNotBlank() }.distinct()
            val names=fields.flatMap { obj -> listOf("cn","realName","name","userRealName").map { obj.optString(it).trim().takeUnless { v -> v=="null" }.orEmpty() } }.filter { it.isNotBlank() }.distinct()
            if(account in ids && names.size==1 && names[0].length<=100 && names[0].none { it.isISOControl() })
                return SchoolIdentity(account,names[0],System.currentTimeMillis(),"tust")
        }
        fail("TUST-08：已尝试个人中心接口，但未确认学校返回的姓名和学工号。")
    }
}
