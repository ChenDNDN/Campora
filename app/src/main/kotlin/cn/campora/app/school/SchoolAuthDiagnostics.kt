package cn.campora.app.school

/** Error codes deliberately contain no server payload, URL, credentials, tokens or cookies. */
internal fun schoolNetworkMessage(stage:String,error:Exception):String {
    val kind=when(error) {
        is java.net.UnknownHostException -> "DNS：无法解析学校域名"
        is java.net.SocketTimeoutException -> "TIMEOUT：连接学校超时"
        is javax.net.ssl.SSLException -> "TLS：学校 HTTPS 连接验证失败"
        is java.net.ConnectException -> "CONNECT：无法连接学校"
        is java.io.IOException -> "IO：学校网络请求失败"
        else -> "INTERNAL：认证客户端处理失败"
    }
    return canonicalSchoolMessage("$stage-$kind。请检查网络或提供此错误代码。")
}


private val legacySchoolErrorCatalog:Map<String,String> = linkedMapOf(
    "LOGIN-01" to "北邮登录页面返回 HTTP 错误。检查网络和学校服务状态。",
    "LOGIN-02" to "北邮登录表单未识别，学校页面可能已更新。",
    "LOGIN-03" to "学校未签发登录票据。检查学工号、密码或学校是否要求额外验证。",
    "LOGIN-04" to "学校要求进一步认证或返回非预期地址。",
    "LOGIN-05" to "学校没有返回有效认证票据。",
    "CAS-02" to "学校票据校验接口返回 HTTP 错误。",
    "CAS-03" to "学校身份校验响应无法安全解析。",
    "CAS-04" to "学校拒绝票据校验，请重新认证。",
    "CAS-05" to "学校未返回完整姓名和学工号。",
    "TUST-01" to "天津科技大学返回非预期地址，安全检查已终止请求。同域 HTTP 回跳仅升级到 HTTPS；不会向其他域名发送会话。若仍出现，请反馈发生步骤，不要发送含票据的完整链接。",
    "TUST-02" to "学校重定向异常或要求进一步认证。",
    "TUST-03" to "学校响应为空、过大或格式未识别。",
    "TUST-04" to "学校登录表单或密码加密参数发生变化。",
    "TUST-05" to "学校要求图片验证码，此类验证码暂未接入。",
    "TUST-06" to "无法明确识别当前二次认证类型，或学校要求尚未支持的验证方式。",
    "TUST-07" to "未进入已认证的个人中心。",
    "TUST-08" to "未能核实学校返回的真实姓名与匹配的学工号。",
    "TUST-09" to "二次认证会话失效，请返回账号登录重新认证。",
    "TUST-10" to "验证码发送过于频繁，请稍后重试。",
    "TUST-11" to "验证码格式不正确或学校未通过验证。",
    "TUST-SMS" to "学校未确认动态验证码发送，请检查绑定渠道后重试。",
    "TUST-HTTP" to "天津科技大学服务器返回 HTTP 错误。",
    "STORE-01" to "身份已返回，但本机加密保存失败。",
    "AUTH-OTHER" to "其他认证错误，例如学校未返回有效响应、教学云配置或认证请求状态异常。"
) + listOf("AUTH-NET","CAS-NET","TUST-NET","TUST-SMS").flatMap { stage ->
    listOf("DNS" to "无法解析学校域名","TIMEOUT" to "连接学校超时",
        "TLS" to "HTTPS 证书或连接校验失败","CONNECT" to "无法连接学校",
        "IO" to "学校网络请求失败","INTERNAL" to "认证客户端内部处理失败")
        .map { (kind,detail) -> "$stage-$kind" to detail }
}.toMap()

/** Canonical public codes; old codes are accepted for historical reports. */
private fun canonicalSchoolCode(code:String):String=when {
    code.startsWith("LOGIN-") || code.startsWith("CAS-") -> "BUPT-"+code
    code.startsWith("AUTH-NET-") -> "BUPT-NET-"+code.removePrefix("AUTH-NET-")
    code=="STORE-01" -> "APP-STORE-01"
    code=="AUTH-OTHER" -> "APP-AUTH-OTHER"
    else -> code
}
internal val schoolErrorCatalog:Map<String,String> = legacySchoolErrorCatalog.entries
    .associate { canonicalSchoolCode(it.key) to it.value }
private val legacyCodeByCanonical=legacySchoolErrorCatalog.keys.associateBy(::canonicalSchoolCode)
internal fun schoolErrorCode(status:String):String? {
    if(status.isBlank() || status.startsWith("验证码已发送") || status.startsWith("请获取并输入") ||
        status.startsWith("学校身份校验成功") || status.startsWith("学校会话刷新成功") ||
        status.startsWith("请在学校官方页面")) return null
    val prefix=status.substringBefore('：').substringBefore(':').trim()
    return canonicalSchoolCode(prefix).takeIf { it in schoolErrorCatalog } ?: "APP-AUTH-OTHER"
}
/** Convert only a known code at the beginning of a diagnostic, never touch its payload. */
internal fun canonicalSchoolMessage(status:String):String {
    val prefix=status.substringBefore('：').substringBefore(':').trim()
    val code=canonicalSchoolCode(prefix)
    return if(prefix!=code && code in schoolErrorCatalog) code+status.substring(prefix.length) else status
}
internal val schoolErrorGroups:Map<String,List<Map.Entry<String,String>>> =
    schoolErrorCatalog.entries.groupBy { it.key.substringBefore('-') }

internal data class SchoolErrorSection(val id:String,val title:String,val summary:String,val codes:List<String>)
private val networkKinds=setOf("DNS","TIMEOUT","TLS","CONNECT","IO","INTERNAL")
private fun networkCodes(prefix:String)=schoolErrorCatalog.keys.filter { it.startsWith(prefix+"-") && it.substringAfterLast('-') in networkKinds }
internal val schoolErrorSections:List<SchoolErrorSection> = listOf(
    SchoolErrorSection("app","APP · 通用与本机","本机存储及其他认证异常。",listOf("APP-STORE-01","APP-AUTH-OTHER")),
    SchoolErrorSection("bupt-login","BUPT · 北京邮电大学 · 登录","账号、密码、登录页面及学校签发票据。",(1..5).map { "BUPT-LOGIN-0"+it }),
    SchoolErrorSection("bupt-cas","BUPT · 票据与身份校验","CAS 回调、学校身份响应和授权属性。",(2..5).map { "BUPT-CAS-0"+it }),
    SchoolErrorSection("bupt-network","BUPT · 网络与连接","登录及票据校验阶段的网络异常。",networkCodes("BUPT")),
    SchoolErrorSection("tust-login","TUST · 天津科技大学 · 登录","登录表单、跳转安全与个人中心。",listOf("TUST-01","TUST-02","TUST-03","TUST-04","TUST-07","TUST-08","TUST-HTTP")),
    SchoolErrorSection("tust-second","TUST · 二次认证","图片验证码、短信、动态口令和会话有效期。",listOf("TUST-05","TUST-06","TUST-09","TUST-10","TUST-11","TUST-SMS")),
    SchoolErrorSection("tust-network","TUST · 网络与连接","登录及二次认证网络异常。",networkCodes("TUST"))
)
/** A-Z indexes point to the first matching group; item zero is the intro. */
internal val schoolErrorIndex:Map<Char,Int> = schoolErrorSections.withIndex()
    .groupBy { it.value.codes.first().first() }.mapValues { (_,groups)->groups.first().index+1 }
internal fun schoolErrorAdvice(code:String):String = when(code.substringAfterLast('-')) {
    "DNS" -> "检查网络、校园网接入与域名解析；确认官方认证网页能否打开。"
    "TIMEOUT","CONNECT","IO" -> "切换可用网络，确认学校服务正常后稍候重试。"
    "TLS" -> "核对系统日期、时间和网络；不要关闭证书验证或安装不可信证书。"
    "INTERNAL" -> "重试一次；若持续出现，反馈错误码和操作步骤。"
    else -> when(legacyCodeByCanonical[code] ?: code) {
        "LOGIN-01","CAS-02","TUST-HTTP" -> "在浏览器检查学校官方服务是否可用；服务异常时稍后再试。"
        "LOGIN-02","TUST-04" -> "改用学校官方登录页，并反馈页面变更问题。"
        "LOGIN-03","LOGIN-05" -> "核对学工号、密码及官方登录结果；若需要额外验证，请使用学校官方页面。"
        "LOGIN-04","TUST-01","TUST-02" -> "在官方页面完成认证；不要绕过地址或安全校验。"
        "CAS-03","TUST-03" -> "确认学校服务正常；若仍出现，请反馈错误码，不要提交完整响应。"
        "CAS-04","TUST-07" -> "退出当前认证流程，重新从账号登录开始。"
        "CAS-05","TUST-08" -> "确认学校账号信息完整；若官方页面正常而应用仍失败，请反馈。"
        "TUST-05","TUST-06" -> "使用学校官方页面完成当前不支持的验证方式。"
        "TUST-09" -> "返回账号登录，重新发起二次认证。"
        "TUST-10" -> "至少等待一分钟，并遵守学校的发送频率限制。"
        "TUST-11" -> "核对当前验证方式、验证码内容和有效期，再重试。"
        "TUST-SMS" -> "检查学校绑定的验证渠道，稍后重新获取验证码。"
        "STORE-01" -> "检查本机存储空间及系统状态，重启应用后重试；不要清除数据作为首选。"
        else -> "重新认证一次；若仍失败，反馈错误码、学校和操作步骤。"
    }
}
