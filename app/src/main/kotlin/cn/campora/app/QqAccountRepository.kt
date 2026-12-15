package cn.campora.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.tencent.connect.UserInfo
import com.tencent.connect.common.Constants
import com.tencent.tauth.IUiListener
import com.tencent.tauth.Tencent
import com.tencent.tauth.UiError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal const val QQ_APP_ID="1906666851"
internal const val QQ_PRIVACY_URL="https://wiki.connect.qq.com/qq%E4%BA%92%E8%81%94sdk%E9%9A%90%E7%A7%81%E4%BF%9D%E6%8A%A4%E5%A3%B0%E6%98%8E/"
internal const val QQ_PRIVACY_SUMMARY="QQ互联 SDK（Android 3.5.20，深圳市腾讯计算机系统有限公司）用于 QQ 授权登录。经你同意后，SDK 可能处理设备型号、系统与网络信息、QQ/TIM 安装状态及授权所需信息；应用获取 OpenID、昵称、头像、访问令牌和有效期用于本机账户识别，并将访问令牌发送至 Campora 服务器（api.campora.cn）向腾讯官方核验后保存你的 OpenID、昵称、头像与登录时间。你可以随时在账户页退出登录或注销云端账户；拒绝不影响其他校园功能。"

internal data class QqProfile(val openId:String,val nickname:String="",val avatar:String?=null)
internal data class QqAccountState(
    val profile:QqProfile?=null,
    val consent:Boolean=false,
    val busy:Boolean=false,
    val message:String="",
    val cloudSynced:Boolean=false,
    val cloudUserId:Long?=null,
    val cloudBusy:Boolean=false
)
internal object QqSessionRules {
    fun expiry(now:Long,seconds:Long):Long? {
        if(now<=0 || seconds !in 1..31_536_000L || now>Long.MAX_VALUE-seconds*1000L) return null
        return now+seconds*1000L
    }
    fun remainingSeconds(now:Long,expires:Long):Long = if(now<0 || expires<=now) 0 else (expires-now)/1000L
    // Prefer the largest authorized QQ image; do not derive a QQ number or
    // rewrite CDN paths. The optional high-resolution field may be absent.
    fun bestAvatar(fields:(String)->String):String? =
        listOf("figureurl_qq","figureurl_qq_2","figureurl_qq_1","figureurl_2","figureurl_1","figureurl")
            .firstNotNullOfOrNull { avatar(fields(it)) }
    fun avatar(raw:String):String? = runCatching {
        val u=URI(raw)
        val host=u.host?.lowercase() ?: return null
        if(u.userInfo!=null || u.port!=-1 || (host!="qlogo.cn" && !host.endsWith(".qlogo.cn"))) return null
        if(u.scheme!="https" && u.scheme!="http") return null
        URI("https",null,host,-1,u.path,u.query,null).toASCIIString()
    }.getOrNull()
}
private class QqSession(
    val profile:QqProfile,
    val token:String,
    val expires:Long,
    val cloudToken:String="",
    val cloudExpires:Long=0L,
    val cloudUserId:Long=0L
) {
    fun hasValidCloudSession(now:Long=System.currentTimeMillis()):Boolean =
        cloudToken.isNotBlank() && cloudUserId>0L && cloudExpires>now+60_000L
    fun withCloud(token:String,expiresMs:Long,userId:Long,nickname:String="",avatar:String?=null)=QqSession(
        profile=QqProfile(
            openId=profile.openId,
            nickname=profile.nickname.ifBlank { nickname },
            avatar=profile.avatar ?: avatar
        ),
        token=this.token,
        expires=expires,
        cloudToken=token,
        cloudExpires=expiresMs,
        cloudUserId=userId
    )
    fun json()=JSONObject().put("openid",profile.openId).put("nickname",profile.nickname)
        .put("avatar",profile.avatar.orEmpty()).put("access_token",token).put("expires",expires)
        .put("cloud_token",cloudToken).put("cloud_expires",cloudExpires).put("cloud_user_id",cloudUserId).toString()
    companion object {
        fun parse(raw:String):QqSession {
            val j=JSONObject(raw)
            val id=j.getString("openid");val token=j.getString("access_token")
            require(id.isNotBlank() && id.length<=256 && token.isNotBlank() && token.length<=4096)
            return QqSession(
                QqProfile(id,j.optString("nickname").take(128),QqSessionRules.avatar(j.optString("avatar"))),
                token,
                j.getLong("expires"),
                j.optString("cloud_token").take(512),
                j.optLong("cloud_expires",0L),
                j.optLong("cloud_user_id",0L)
            )
        }
    }
}

/** Separate encrypted credential store. No token in observable UI state, backups, or logs. */
private class QqSessionStore(context:Context) {
    private val prefs=context.getSharedPreferences("qq_account_v1",Context.MODE_PRIVATE)
    private val alias="campus.qq.session.v1"
    private val aad="campora:qq:1906666851:v1".toByteArray()
    private val legacyAad="campus-assistant:qq:1906666851:v1".toByteArray()
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun consent()=prefs.getBoolean("consent",false)
    fun consent(value:Boolean)=prefs.edit().putBoolean("consent",value).commit()
    fun save(session:QqSession) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(aad)
        val encrypted=cipher.doFinal(session.json().toByteArray(Charsets.UTF_8))
        check(cipher.iv.size==12)
        check(prefs.edit().putString("session",Base64.encodeToString(cipher.iv+encrypted,Base64.NO_WRAP)).commit())
    }
    fun read():QqSession? {
        val raw=prefs.getString("session",null) ?: return null
        val bytes=Base64.decode(raw,Base64.NO_WRAP)
        require(bytes.size in 29..32768)
        fun decryptWith(associated:ByteArray):String {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
            cipher.updateAAD(associated)
            return String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8)
        }
        val plain=runCatching { decryptWith(aad) }.getOrElse {
            decryptWith(legacyAad).also {
                runCatching { save(QqSession.parse(it)) }
            }
        }
        return QqSession.parse(plain)
    }
    fun clear(withdraw:Boolean):Boolean {
        val edit=prefs.edit().remove("session")
        if(withdraw) edit.putBoolean("consent",false)
        val saved=edit.commit()
        val removed=runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null);deleteEntry(alias) } }.isSuccess
        return saved && removed
    }
}

/** Activity result forwarding follows Tencent's native client login API.
 * All mutations run on the ViewModel main scope; generation gates late SDK callbacks.
 */
internal class QqAccountRepository(
    context:Context,
    private val scope:CoroutineScope,
    private val cloudClient:CamporaCloudClient=CamporaCloudClient()
) {
    private val app=context.applicationContext
    private val store=QqSessionStore(app)
    private val _state=MutableStateFlow(QqAccountState(consent=store.consent()))
    val state=_state.asStateFlow()
    private var session:QqSession?=null
    private var sdk:Tencent?=null
    private var generation=0L
    private var loginListener:IUiListener?=null
    private var profileListener:IUiListener?=null
    private var userInfo:UserInfo?=null
    private var timeout:Job?=null
    private var expiryJob:Job?=null
    private var cloudSyncJob:Job?=null
    private var lastRefresh=0L
    init {
        if(_state.value.consent) {
            try {
                session=store.read()
                if(session?.let { QqSessionRules.remainingSeconds(System.currentTimeMillis(),it.expires)>0 }==true) {
                    val s=session!!
                    val synced=s.hasValidCloudSession()
                    _state.value=_state.value.copy(
                        profile=s.profile,
                        message="本机登录状态已恢复，等待校验",
                        cloudSynced=synced,
                        cloudUserId=s.cloudUserId.takeIf { synced && it>0L }
                    )
                    scheduleExpiry()
                    if(!synced) syncCloudSession(silent=true)
                } else if(session!=null) { session=null;store.clear(false);_state.value=_state.value.copy(message="QQ 授权已过期，请重新登录") }
            } catch(_:Exception) {
                session=null;store.clear(false)
                _state.value=_state.value.copy(message="本机 QQ 会话无法恢复，请重新登录")
            }
        }
    }
    fun grantConsent():Boolean {
        if(!store.consent(true)) { message("无法保存授权选择，请重试");return false }
        _state.value=_state.value.copy(consent=true,message="")
        return true
    }
    private fun initialize():Tencent {
        check(_state.value.consent)
        sdk?.let { return it }
        Tencent.setIsPermissionGranted(true,Build.MODEL)
        return requireNotNull(Tencent.createInstance(QQ_APP_ID,app,app.packageName+".qq.fileprovider")).also { sdk=it }
    }
    private fun message(value:String) { _state.value=_state.value.copy(message=value) }
    private fun done(value:String) {
        timeout?.cancel();timeout=null;loginListener=null;profileListener=null;userInfo=null
        _state.value=_state.value.copy(busy=false,message=value)
    }
    private fun startTimeout(id:Long,seconds:Long,message:String) {
        timeout?.cancel()
        timeout=scope.launch { delay(seconds*1000);if(id==generation) { ++generation;done(message) } }
    }
    private fun listener(id:Long,complete:(JSONObject)->Unit,failed:(String)->Unit):IUiListener =
        object:IUiListener {
            override fun onComplete(response:Any?) { scope.launch {
                if(id==generation) {
                    try { val json=response as? JSONObject ?: error("invalid QQ result");complete(json) }
                    catch(_:Exception) { failed("QQ 返回数据异常，请重试") }
                }
            } }
            override fun onError(error:UiError?) { scope.launch {
                if(id==generation) failed("QQ 操作失败（错误码 "+(error?.errorCode ?: -1)+"），请重试")
            } }
            override fun onCancel() { scope.launch { if(id==generation) failed("已取消 QQ 操作") } }
            override fun onWarning(code:Int) { /* Warnings do not imply failure or success. */ }
        }
    fun login(activity:Activity) {
        if(!_state.value.consent || _state.value.busy || session!=null) return
        val id=++generation
        _state.value=_state.value.copy(busy=true,message="正在打开 QQ 授权")
        try {
            val t=initialize()
            // Start fresh; never let stale SDK-local state impersonate an app account.
            t.logout(app)
            Tencent.resetTargetAppInfoCache()
            val callback=listener(id,{ j ->
                require(j.optInt("ret",-1)==0)
                val openId=j.optString("openid");val token=j.optString("access_token")
                val expires=requireNotNull(QqSessionRules.expiry(System.currentTimeMillis(),j.optLong("expires_in")))
                require(openId.isNotBlank() && openId.length<=256 && token.isNotBlank() && token.length<=4096)
                val next=QqSession(QqProfile(openId),token,expires)
                store.save(next);session=next
                _state.value=_state.value.copy(profile=next.profile,message="已授权，正在获取账户资料",cloudSynced=false,cloudUserId=null)
                loginListener=null;scheduleExpiry()
                fetchProfile(id)
                syncCloudSession(silent=true)
            },{ reason -> ++generation;runCatching { sdk?.logout(app) };done(reason) })
            loginListener=callback
            startTimeout(id,180,"QQ 登录超时，请重新尝试")
            val result=t.login(activity,"get_simple_userinfo",callback)
            if(result<0) { ++generation;done("无法打开 QQ 登录，请检查 QQ 客户端或网络") }
        } catch(_:Exception) {
            ++generation;runCatching { sdk?.logout(app) };done("QQ 登录初始化或本机保存失败，请重试")
        }
    }
    fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        val callback=loginListener ?: return
        if(requestCode==Constants.REQUEST_LOGIN && _state.value.consent) {
            try { Tencent.onActivityResultData(requestCode,resultCode,data,callback) }
            catch(_:Exception) { ++generation;done("QQ 登录回调失败，请重试") }
        }
    }
    private fun scheduleExpiry() {
        expiryJob?.cancel()
        val expires=session?.expires ?: return
        expiryJob=scope.launch {
            delay((expires-System.currentTimeMillis()).coerceAtLeast(0L))
            if(session?.expires==expires) expire()
        }
    }
    private fun expire() {
        logout(false)
        message("QQ 授权已过期，请重新登录")
    }
    fun foreground() {
        val s=session ?: return
        val now=System.currentTimeMillis()
        if(QqSessionRules.remainingSeconds(now,s.expires)==0L) { expire();return }
        if(!s.hasValidCloudSession(now)) syncCloudSession(silent=true)
        if(!_state.value.busy && (lastRefresh==0L || now-lastRefresh>=300_000L)) refresh()
    }
    fun syncCloudNow() {
        if(session==null || _state.value.cloudBusy) return
        syncCloudSession(silent=false)
    }
    private fun syncCloudSession(silent:Boolean) {
        val current=session ?: return
        val openId=current.profile.openId
        val accessToken=current.token
        if(cloudSyncJob?.isActive==true) return
        if(!silent) _state.value=_state.value.copy(cloudBusy=true,message="正在同步至 Campora 云端")
        cloudSyncJob=scope.launch {
            val result=cloudClient.syncQqLogin(accessToken)
            val latest=session
            if(latest==null || latest.profile.openId!=openId) {
                _state.value=_state.value.copy(cloudBusy=false)
                return@launch
            }
            result.onSuccess { auth ->
                val updated=latest.withCloud(
                    token=auth.token,
                    expiresMs=auth.expiresAtSec*1000L,
                    userId=auth.userId,
                    nickname=auth.nickname,
                    avatar=auth.avatarUrl
                )
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(
                    profile=updated.profile,
                    cloudSynced=true,
                    cloudUserId=auth.userId,
                    cloudBusy=false,
                    message=if(silent) _state.value.message else "已同步至 Campora 云端"
                )
            }.onFailure {
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=if(silent) _state.value.message else "云端同步暂时不可用，已保留本机登录状态"
                )
            }
        }
    }
    fun deleteCloudAccount() {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        val openId=current.profile.openId
        _state.value=_state.value.copy(cloudBusy=true,message="正在注销 Campora 云端账户")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val tokenResult=if(current.hasValidCloudSession()) Result.success(current.cloudToken)
            else cloudClient.syncQqLogin(current.token).map { it.token }
            val deleteResult=tokenResult.fold(
                onSuccess={ cloudClient.deleteCloudAccount(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=session
            if(latest==null || latest.profile.openId!=openId) {
                _state.value=_state.value.copy(cloudBusy=false)
                return@launch
            }
            deleteResult.onSuccess {
                logout(withdraw=false,revokeRemote=false)
                message("已注销 Campora 云端账户并退出登录")
            }.onFailure {
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message="暂时无法连接 Campora 服务器完成注销，请检查网络后重试"
                )
            }
        }
    }
    fun refresh() {
        if(!_state.value.consent || _state.value.busy || session==null) return
        _state.value=_state.value.copy(busy=true,message="正在刷新 QQ 账户资料")
        fetchProfile(++generation)
    }
    private fun fetchProfile(id:Long) {
        val current=session ?: run { done("请重新登录");return }
        val remaining=QqSessionRules.remainingSeconds(System.currentTimeMillis(),current.expires)
        if(remaining==0L) { expire();return }
        lastRefresh=System.currentTimeMillis()
        try {
            val t=initialize()
            t.setOpenId(current.profile.openId);t.setAccessToken(current.token,remaining.toString())
            val callback=listener(id,{ j ->
                val ret=j.optInt("ret",-1)
                if(ret==0) {
                    val avatar=QqSessionRules.bestAvatar { j.optString(it) } ?: current.profile.avatar
                    val latest=session ?: current
                    val next=QqSession(
                        QqProfile(current.profile.openId,j.optString("nickname").take(128),avatar),
                        latest.token,latest.expires,latest.cloudToken,latest.cloudExpires,latest.cloudUserId
                    )
                    store.save(next);session=next
                    _state.value=_state.value.copy(profile=next.profile)
                    done("")
                } else if(ret in setOf(100013,100014,100015,100016)) {
                    expire()
                } else done("QQ 资料获取失败（错误码 "+ret+"），可稍后自动重试或重新登录")
            },{ reason -> ++generation;done(reason+"；本机授权状态保留") })
            profileListener=callback
            userInfo=UserInfo(app,t.getQQToken())
            startTimeout(id,30,"QQ 资料获取超时，可稍后自动重试")
            userInfo!!.getUserInfo(callback)
        } catch(_:Exception) { ++generation;done("QQ 资料获取失败，可稍后自动重试") }
    }
    fun logout(withdraw:Boolean=false,revokeRemote:Boolean=true):Boolean {
        val remoteToken=if(revokeRemote) session?.cloudToken.orEmpty() else ""
        ++generation;expiryJob?.cancel();expiryJob=null;timeout?.cancel();timeout=null;cloudSyncJob?.cancel();cloudSyncJob=null
        if(remoteToken.isNotBlank()) scope.launch { cloudClient.logoutCloud(remoteToken) }
        val previousConsent=_state.value.consent
        if(previousConsent) runCatching { (sdk ?: if(session!=null) initialize() else null)?.logout(app) }
        if(withdraw && sdk!=null) runCatching { Tencent.setIsPermissionGranted(false) }
        sdk=null;session=null;lastRefresh=0;loginListener=null;profileListener=null;userInfo=null
        val cleared=store.clear(withdraw)
        _state.value=QqAccountState(consent=previousConsent && !withdraw,
            message=if(!cleared) "本机凭据清理未完全成功，请再次退出或清除应用数据" else if(withdraw) "已撤回 QQ SDK 授权" else "已退出 QQ 登录")
        return cleared
    }
}
