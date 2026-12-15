package cn.campora.app.school.tust

import cn.campora.app.*

import org.jsoup.Jsoup

/** Current method only: never choose an unadvertised alternative or skip MFA. */
internal enum class TustMethod(val type:String,val label:String,val channel:String?) {
    SMS("3","短信验证码","reAuthDynamicCodeType"),
    WECHAT("4","企业微信验证码","reAuthWChatDynamicCodeType"),
    CPDAILY("5","今日校园验证码","reAuthCpdailyDynamicCodeType"),
    OTP("10","身份验证器动态口令",null),
    EMAIL("11","邮箱验证码","reAuthEmailDynamicCodeType"),
    DINGTALK("12","钉钉验证码","reAuthDingTalkDynamicCodeType"),
    WELINK("13","WeLink 验证码","reAuthWeLinkDynamicCodeType");
    fun validCode(code:String)=if(this==OTP) code.matches(Regex("[0-9]{6}"))
        else code.matches(Regex("[A-Za-z0-9]{4,12}"))
}
internal data class TustChallenge(val method:TustMethod,val userId:String)

internal fun parseTustChallenge(html:String,account:String):TustChallenge? {
    val doc=Jsoup.parse(html)
    // Server templates may use hidden inputs, select fields or a JS reAuthParams object.
    // Never execute page scripts, and ignore alternative method keys such as reAuthTypeName.
    fun value(key:String):String? {
        val dom=doc.select("input[name=$key],input[id=$key],select[name=$key] option[selected],select[id=$key] option[selected]")
            .map { it.attr("value").trim() }.filter { it.isNotEmpty() }.distinct()
        if(dom.size>1) return null
        val pattern=Regex("""(?:^|[^\w])['"]?$key['"]?\s*[:=]\s*(?:['"]([^'"\r\n]{1,128})['"]|([0-9]+)(?![\w]))""")
        val scripts=doc.select("script").flatMap { script ->
            pattern.findAll(script.data()).map { m ->
                m.groupValues[1].ifEmpty { m.groupValues[2] }.trim()
            }.toList()
        }.filter { it.isNotEmpty() }.distinct()
        if(dom.isNotEmpty()) {
            if(scripts.isNotEmpty() && (scripts.size!=1 || scripts[0]!=dom[0])) return null
            return dom[0]
        }
        return scripts.singleOrNull()
    }
    val method=TustMethod.entries.firstOrNull { it.type==value("reAuthType") } ?: return null
    val userId=value("reAuthUserId") ?: account
    if(!userId.matches(Regex("[A-Za-z0-9_.@-]{1,128}"))) return null
    return TustChallenge(method,userId)
}
