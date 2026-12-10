package com.campus.assistant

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
    return "$stage-$kind。请检查网络或提供此错误代码。"
}


internal val schoolErrorCatalog:Map<String,String> = linkedMapOf(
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

internal fun schoolErrorCode(status:String):String? {
    if(status.isBlank() || status.startsWith("验证码已发送") || status.startsWith("请获取并输入") ||
        status.startsWith("学校身份校验成功") || status.startsWith("学校会话刷新成功") ||
        status.startsWith("请在学校官方页面")) return null
    val prefix=status.substringBefore('：').substringBefore(':').trim()
    return prefix.takeIf { it in schoolErrorCatalog } ?: "AUTH-OTHER"
}

/** Group by the first code segment, not by individual network subtypes. */
internal val schoolErrorGroups:Map<String,List<Map.Entry<String,String>>> =
    schoolErrorCatalog.entries.groupBy { it.key.substringBefore('-') }
