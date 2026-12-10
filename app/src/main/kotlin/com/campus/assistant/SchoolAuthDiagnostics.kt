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
