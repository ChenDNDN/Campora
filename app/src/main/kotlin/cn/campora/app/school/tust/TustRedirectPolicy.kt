package cn.campora.app.school.tust

import cn.campora.app.*

import okhttp3.HttpUrl

/** Only the identity origin is authorized; never downgrade transport. */
internal object TustRedirectPolicy {
    private const val host="id.tust.edu.cn"
    fun allowed(url:HttpUrl):Boolean=url.scheme=="https" && url.host==host &&
        url.port==443 && url.username.isEmpty() && url.password.isEmpty()
    fun secureTarget(url:HttpUrl):HttpUrl? {
        if(allowed(url)) return url
        if(url.scheme=="http" && url.host==host && url.port==80 &&
            url.username.isEmpty() && url.password.isEmpty())
            return url.newBuilder().scheme("https").port(443).build()
        return null
    }
}
