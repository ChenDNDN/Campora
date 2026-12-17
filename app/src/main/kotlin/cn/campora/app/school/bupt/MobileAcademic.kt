package cn.campora.app.school.bupt

import cn.campora.app.*

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/** Read-only experimental client. Protocol referenced from public wts_py.
 * No password storage, logging, redirects, third-party services or TLS exceptions. */
internal class MobileAcademic {
    private val origin="https://jwglweixin.bupt.edu.cn"
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(25,TimeUnit.SECONDS).build()
    @Volatile private var token:String?=null
    val connected:Boolean get()=token!=null
    fun sessionToken():String=token ?: error("请先连接移动教务")
    fun restore(value:String) { require(validMobileToken(value)); token=value }
    fun clear() { token=null; client.dispatcher.cancelAll() }
    private suspend fun request(path:String,query:Map<String,String> = emptyMap(),
        form:FormBody?=null,get:Boolean=false,authenticated:Boolean=true):JSONObject=withContext(Dispatchers.IO) {
        val url=(origin+"/bjyddx/"+path).toHttpUrl().newBuilder().apply {
            query.forEach { (key,value) -> addQueryParameter(key,value) }
        }.build()
        val builder=Request.Builder().url(url).header("Accept","application/json")
            .header("Origin",origin).header("Referer",origin+"/sjd/")
            .header("User-Agent","Mozilla/5.0")
        if(authenticated) builder.header("Token",token?:error("请先连接移动教务"))
        if(get) builder.get() else builder.post(form?:FormBody.Builder().build())
        client.newCall(builder.build()).execute().use { response ->
            if(authenticated && response.code==401) throw MobileSessionRejected()
            if(!authenticated && response.code==401) throw MobileLoginRejected()
            if(!response.isSuccessful && response.code!=500) error("学校接口 HTTP "+response.code)
            val source=response.body?.source()?:error("学校返回空响应")
            val limit=4L*1024L*1024L
            source.request(limit+1)
            if(source.buffer.size>limit) error("学校响应超过大小限制")
            val json=runCatching { JSONObject(source.readUtf8()) }.getOrElse { error("学校响应并非有效 JSON") }
            if(authenticated && json.optString("code")=="401") throw MobileSessionRejected()
            if(!response.isSuccessful) error("学校接口 HTTP "+response.code)
            if(json.optString("code")!="1") {
                if(!authenticated) throw MobileLoginRejected()
                error("学校接口未确认请求成功，请检查会话或稍后重试")
            }
            json
        }
    }
    suspend fun connect(account:String,password:String) {
        require(account.matches(Regex("[A-Za-z0-9]{4,40}")) && password.isNotBlank()) { "请输入教务密码" }
        token=null
        val response=request("login",form=FormBody.Builder().add("userNo",account).add("pwd",password).build(),authenticated=false)
        val value=response.optJSONObject("data")?.optString("token").orEmpty()
        require(validMobileToken(value)) { "学校未返回有效会话" }
        token=value
    }
    suspend fun currentCurriculum():Any {
        val data=request("student/curriculum",mapOf("week" to "")).opt("data")
        require(data is JSONArray || data is JSONObject) { "未识别当前教学周" }
        return data
    }
    suspend fun currentTerm():String {
        val response=request("currentTerm")
        val value=response.optJSONArray("data")?.optJSONObject(0)?.optString("semesterId").orEmpty()
        require(value.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "未识别当前学期，请手动输入" }
        return value
    }
    suspend fun query(kind:MobileQuery,term:String,campus:String):Any {
        val semester=if(kind==MobileQuery.EXAMS || kind==MobileQuery.GRADES) {
            term.trim().ifEmpty { currentTerm() }.also { require(it.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "学期格式不正确" } }
        } else ""
        val json=when(kind) {
            MobileQuery.SCHEDULE -> request("student/curriculum",mapOf("week" to "all"))
            MobileQuery.EXAMS -> request("student/examinationArrangement",mapOf("semester" to semester))
            MobileQuery.GRADES -> request("student/termGPA",mapOf("semester" to semester,"type" to "1"))
            MobileQuery.ROOMS -> request("todayClassrooms",mapOf("campusId" to mobileCampusId(campus)),get=true)
            MobileQuery.TERMS -> request("semesterList")
        }
        val data=json.opt("data")
        require(data is JSONArray || data is JSONObject) { "学校返回的数据结构尚未识别" }
        return data
    }
}

internal enum class MobileQuery(val label:String) {
    SCHEDULE("课程表"), EXAMS("考试安排"), GRADES("学期考试成绩"), ROOMS("空闲教室"), TERMS("学期列表")
}

internal fun mobileCampusId(campus:String):String = if(campus=="xitucheng") "01" else "04"
internal fun validMobileToken(value:String)=value.isNotBlank() && value.length<=32768 && value.all { it.code in 33..126 }
internal class MobileSessionRejected:Exception("移动教务会话已失效，请重新连接")

internal class MobileLoginRejected:Exception("移动教务登录未通过")
