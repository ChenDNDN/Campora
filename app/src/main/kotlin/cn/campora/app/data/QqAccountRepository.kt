package cn.campora.app.data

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
internal const val QQ_PRIVACY_SUMMARY="QQ互联 SDK（Android 3.5.20，深圳市腾讯计算机系统有限公司）用于 QQ 授权登录与账户绑定。经你同意后，SDK 可能处理设备型号、系统与网络信息、QQ/TIM 安装状态及授权所需信息；应用将访问令牌发送至 Campora 服务器（api.campora.cn）向腾讯官方核验后生成或关联你的唯一 Campora ID，并保存 OpenID、昵称、头像与登录时间。你可以随时在「账户与安全」退出登录、解绑 QQ 或注销云端账户；拒绝不影响其他校园功能。"

internal data class QqProfile(
    val openId:String="",
    val nickname:String="",
    val avatar:String?=null,
    val qqAvatarUrl:String?=null,
    val customAvatar:Boolean=false,
    val accountUid:String="",
    val email:String="",
    val qqBound:Boolean=openId.isNotBlank(),
    val hasPassword:Boolean=email.isNotBlank()
)

internal data class QqAccountState(
    val profile:QqProfile?=null,
    val consent:Boolean=false,
    val busy:Boolean=false,
    val message:String="",
    val cloudSynced:Boolean=false,
    val cloudUserId:Long?=null,
    val cloudBusy:Boolean=false
) {
    val accountUid:String get()=profile?.accountUid.orEmpty()
    val email:String get()=profile?.email.orEmpty()
    val qqBound:Boolean get()=profile?.qqBound == true
    val hasPassword:Boolean get()=profile?.hasPassword == true
}

internal object QqSessionRules {
    fun expiry(now:Long,seconds:Long):Long? {
        if(now<=0 || seconds !in 1..31_536_000L || now>Long.MAX_VALUE-seconds*1000L) return null
        return now+seconds*1000L
    }
    fun remainingSeconds(now:Long,expires:Long):Long = if(now<0 || expires<=now) 0 else (expires-now)/1000L
    // Prefer the largest authorized QQ image and upgrade legacy 40/100/140px
    // qlogo.cn sizes to 640px for crisp high-DPI display.
    fun bestAvatar(fields:(String)->String):String? =
        listOf("figureurl_qq","figureurl_qq_2","figureurl_qq_1","figureurl_2","figureurl_1","figureurl")
            .firstNotNullOfOrNull { avatar(fields(it)) }
    fun avatar(raw:String):String? = runCatching {
        val u=URI(raw.trim())
        val host=u.host?.lowercase() ?: return null
        if(u.userInfo!=null || u.port!=-1 || (host!="qlogo.cn" && !host.endsWith(".qlogo.cn"))) return null
        if(u.scheme!="https" && u.scheme!="http") return null
        val upgradedPath=u.path?.replace(Regex("/(40|100|140)$"),"/640")
        val upgradedQuery=u.query?.replace(Regex("(^|&)spec=(40|100|140)(&|$)"),"$1spec=640$3")
        URI("https",null,host,-1,upgradedPath,upgradedQuery,null).toASCIIString()
    }.getOrNull()
}

private class QqSession(
    val profile:QqProfile,
    val token:String="",
    val expires:Long=0L,
    val cloudToken:String="",
    val cloudExpires:Long=0L,
    val cloudUserId:Long=0L
) {
    val hasQqToken:Boolean get()=profile.openId.isNotBlank() && token.isNotBlank() && expires>0L
    fun hasValidCloudSession(now:Long=System.currentTimeMillis()):Boolean =
        cloudToken.isNotBlank() && cloudUserId>0L && cloudExpires>now+60_000L
    fun effectiveExpiry():Long = maxOf(expires,cloudExpires)
    fun isAlive(now:Long=System.currentTimeMillis()):Boolean =
        (hasQqToken && QqSessionRules.remainingSeconds(now,expires)>0L) || hasValidCloudSession(now)

    fun withCloudAuth(auth:CamporaCloudAuthResult)=QqSession(
        profile=QqProfile(
            openId=auth.openId.ifBlank { profile.openId },
            nickname=auth.nickname.ifBlank { profile.nickname },
            avatar=auth.avatarUrl ?: if(auth.user.customAvatar) null else profile.avatar,
            qqAvatarUrl=auth.user.qqAvatarUrl ?: profile.qqAvatarUrl,
            customAvatar=auth.user.customAvatar,
            accountUid=auth.accountUid,
            email=auth.email,
            qqBound=auth.qqBound,
            hasPassword=auth.hasPassword
        ),
        token=this.token,
        expires=this.expires,
        cloudToken=auth.token,
        cloudExpires=auth.expiresAtSec*1000L,
        cloudUserId=auth.userId
    )

    fun withCloudUser(user:CamporaCloudUser,newQqToken:String?=null,newQqExpires:Long?=null)=QqSession(
        profile=QqProfile(
            openId=user.openId,
            nickname=user.nickname.ifBlank { profile.nickname },
            avatar=user.avatarUrl,
            qqAvatarUrl=user.qqAvatarUrl ?: if(user.qqBound) profile.qqAvatarUrl else null,
            customAvatar=user.customAvatar,
            accountUid=user.accountUid,
            email=user.email,
            qqBound=user.qqBound,
            hasPassword=user.hasPassword
        ),
        token=if(!user.qqBound) "" else (newQqToken ?: token),
        expires=if(!user.qqBound) 0L else (newQqExpires ?: expires),
        cloudToken=cloudToken,
        cloudExpires=cloudExpires,
        cloudUserId=user.userId
    )

    fun json()=JSONObject()
        .put("openid",profile.openId)
        .put("nickname",profile.nickname)
        .put("avatar",profile.avatar.orEmpty())
        .put("qq_avatar",profile.qqAvatarUrl.orEmpty())
        .put("custom_avatar",profile.customAvatar)
        .put("account_uid",profile.accountUid)
        .put("email",profile.email)
        .put("qq_bound",profile.qqBound)
        .put("has_password",profile.hasPassword)
        .put("access_token",token)
        .put("expires",expires)
        .put("cloud_token",cloudToken)
        .put("cloud_expires",cloudExpires)
        .put("cloud_user_id",cloudUserId)
        .toString()

    companion object {
        fun fromCloudAuth(auth:CamporaCloudAuthResult,qqToken:String="",qqExpires:Long=0L)=QqSession(
            profile=QqProfile(
                openId=auth.openId,
                nickname=auth.nickname,
                avatar=auth.avatarUrl,
                qqAvatarUrl=auth.user.qqAvatarUrl,
                customAvatar=auth.user.customAvatar,
                accountUid=auth.accountUid,
                email=auth.email,
                qqBound=auth.qqBound,
                hasPassword=auth.hasPassword
            ),
            token=qqToken,
            expires=qqExpires,
            cloudToken=auth.token,
            cloudExpires=auth.expiresAtSec*1000L,
            cloudUserId=auth.userId
        )

        fun parse(raw:String):QqSession {
            val j=JSONObject(raw)
            val openId=j.optString("openid","").trim()
            val qqToken=j.optString("access_token","").trim()
            val qqExpires=j.optLong("expires",0L)
            val cloudToken=j.optString("cloud_token","").trim().take(512)
            val cloudExpires=j.optLong("cloud_expires",0L)
            val cloudUserId=j.optLong("cloud_user_id",0L)
            val accountUid=j.optString("account_uid","").trim().take(32)
            val email=j.optString("email","").trim().lowercase().take(128)
            val qqBound=if(j.has("qq_bound")) j.optBoolean("qq_bound",openId.isNotBlank()) else openId.isNotBlank()
            val hasPassword=j.optBoolean("has_password",email.isNotBlank())
            val validQq=openId.isNotBlank() && openId.length<=256 && qqToken.isNotBlank() && qqToken.length<=4096
            val validCloud=cloudToken.isNotBlank() && cloudUserId>0L && cloudExpires>0L
            require(validQq || validCloud)
            val parsedAvatar=CamporaCloudCodec.safeAvatarUrl(j.optString("avatar"))
            return QqSession(
                profile=QqProfile(
                    openId=openId,
                    nickname=j.optString("nickname").take(128),
                    avatar=parsedAvatar,
                    qqAvatarUrl=QqSessionRules.avatar(j.optString("qq_avatar")),
                    customAvatar=j.optBoolean("custom_avatar",parsedAvatar?.contains("/v1/avatars/")==true),
                    accountUid=accountUid,
                    email=email,
                    qqBound=qqBound,
                    hasPassword=hasPassword
                ),
                token=qqToken,
                expires=qqExpires,
                cloudToken=cloudToken,
                cloudExpires=cloudExpires,
                cloudUserId=cloudUserId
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

/** Unified Campora Account Repository (Campora ID + Email/Password + QQ OAuth + Bidirectional Bind/Unbind). */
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
        try {
            val restored=store.read()
            if(restored!=null && restored.isAlive()) {
                // Only keep a QQ-only session if user still retains QQ consent.
                if(!restored.hasValidCloudSession() && !_state.value.consent) {
                    store.clear(false)
                } else {
                    session=restored
                    val synced=restored.hasValidCloudSession()
                    _state.value=_state.value.copy(
                        profile=restored.profile,
                        message="",
                        cloudSynced=synced,
                        cloudUserId=restored.cloudUserId.takeIf { synced && it>0L }
                    )
                    scheduleExpiry()
                    if(!synced && restored.hasQqToken) syncCloudSession(silent=true)
                    else if(synced) refreshCloudProfile(silent=true)
                }
            } else if(restored!=null) {
                store.clear(false)
                _state.value=_state.value.copy(message="登录状态已过期，请重新登录")
            }
        } catch(_:Exception) {
            session=null;store.clear(false)
            _state.value=_state.value.copy(message="本机登录会话无法恢复，请重新登录")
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

    fun registerWithEmail(email:String,password:String,nickname:String="",onSuccess:()->Unit={}) {
        if(_state.value.busy || _state.value.cloudBusy || session!=null) return
        if(!CamporaCloudCodec.isValidEmail(email)) { message("请输入有效的邮箱地址"); return }
        if(password.length !in 8..128) { message("密码长度需为 8 至 128 位"); return }
        _state.value=_state.value.copy(cloudBusy=true,message="正在注册并生成 Campora ID")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val result=cloudClient.registerWithEmail(email,password,nickname)
            result.onSuccess { auth ->
                val next=QqSession.fromCloudAuth(auth)
                runCatching { store.save(next) }
                session=next
                _state.value=_state.value.copy(
                    profile=next.profile,
                    cloudSynced=true,
                    cloudUserId=auth.userId,
                    cloudBusy=false,
                    message="注册成功，已生成专属 Campora ID：${auth.accountUid}"
                )
                scheduleExpiry()
                onSuccess()
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"注册失败，请检查网络后重试")
                )
            }
        }
    }

    fun loginWithEmail(identifier:String,password:String,onSuccess:()->Unit={}) {
        if(_state.value.busy || _state.value.cloudBusy || session!=null) return
        if(identifier.isBlank() || password.isEmpty()) { message("请输入邮箱或 Campora ID 及密码"); return }
        _state.value=_state.value.copy(cloudBusy=true,message="正在登录 Campora 账户")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val result=cloudClient.loginWithEmail(identifier,password)
            result.onSuccess { auth ->
                val next=QqSession.fromCloudAuth(auth)
                runCatching { store.save(next) }
                session=next
                _state.value=_state.value.copy(
                    profile=next.profile,
                    cloudSynced=true,
                    cloudUserId=auth.userId,
                    cloudBusy=false,
                    message="登录成功"
                )
                scheduleExpiry()
                onSuccess()
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"登录失败，请检查账号密码或网络")
                )
            }
        }
    }

    fun bindEmail(email:String,password:String,onDone:(Boolean)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        if(!CamporaCloudCodec.isValidEmail(email)) { message("请输入有效的邮箱地址"); onDone(false); return }
        if(password.length !in 8..128) { message("密码长度需为 8 至 128 位"); onDone(false); return }
        _state.value=_state.value.copy(cloudBusy=true,message="正在绑定邮箱")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val tokenResult=ensureCloudToken(current)
            val bindResult=tokenResult.fold(
                onSuccess={ token -> cloudClient.bindEmail(token,email,password) },
                onFailure={ Result.failure(it) }
            )
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); onDone(false); return@launch }
            bindResult.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(
                    profile=updated.profile,
                    cloudSynced=true,
                    cloudUserId=user.userId,
                    cloudBusy=false,
                    message="已成功绑定邮箱：${user.email}"
                )
                onDone(true)
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"绑定邮箱失败，请检查网络后重试")
                )
                onDone(false)
            }
        }
    }

    fun bindQq(activity:Activity) {
        val current=session ?: return
        if(!_state.value.consent || _state.value.busy || _state.value.cloudBusy) return
        val id=++generation
        _state.value=_state.value.copy(busy=true,message="正在打开 QQ 授权绑定")
        try {
            val t=initialize()
            t.logout(app)
            Tencent.resetTargetAppInfoCache()
            val callback=listener(id,{ j ->
                require(j.optInt("ret",-1)==0)
                val openId=j.optString("openid");val token=j.optString("access_token")
                val expires=requireNotNull(QqSessionRules.expiry(System.currentTimeMillis(),j.optLong("expires_in")))
                require(openId.isNotBlank() && openId.length<=256 && token.isNotBlank() && token.length<=4096)
                loginListener=null;timeout?.cancel();timeout=null
                _state.value=_state.value.copy(busy=false,cloudBusy=true,message="正在向 Campora 服务器绑定 QQ")
                cloudSyncJob?.cancel()
                cloudSyncJob=scope.launch {
                    val tokenResult=ensureCloudToken(current)
                    val bindResult=tokenResult.fold(
                        onSuccess={ cloudTok -> cloudClient.bindQq(cloudTok,token) },
                        onFailure={ Result.failure(it) }
                    )
                    val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); return@launch }
                    bindResult.onSuccess { user ->
                        val updated=latest.withCloudUser(user,newQqToken=token,newQqExpires=expires)
                        runCatching { store.save(updated) }
                        session=updated
                        _state.value=_state.value.copy(
                            profile=updated.profile,
                            cloudSynced=true,
                            cloudUserId=user.userId,
                            cloudBusy=false,
                            message="已成功绑定 QQ 账户"
                        )
                        scheduleExpiry()
                    }.onFailure { err ->
                        _state.value=_state.value.copy(
                            cloudBusy=false,
                            message=CamporaCloudCodec.friendlyError(err,"绑定 QQ 失败，请稍后重试")
                        )
                    }
                }
            },{ reason -> ++generation;runCatching { sdk?.logout(app) };done(reason) })
            loginListener=callback
            startTimeout(id,180,"QQ 绑定超时，请重新尝试")
            val result=t.login(activity,"get_simple_userinfo",callback)
            if(result<0) { ++generation;done("无法打开 QQ 授权，请检查 QQ 客户端或网络") }
        } catch(_:Exception) {
            ++generation;runCatching { sdk?.logout(app) };done("QQ 授权初始化失败，请重试")
        }
    }

    fun updateNickname(nickname:String,onDone:(Boolean)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        val clean=nickname.trim()
        if(clean.isEmpty() || clean.length>64) { message("昵称不能为空且不超过 64 个字符"); onDone(false); return }
        _state.value=_state.value.copy(cloudBusy=true,message="正在更新昵称")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.updateNickname(it,clean) },
                onFailure={ Result.failure(it) }
            )
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); onDone(false); return@launch }
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已更新昵称")
                onDone(true)
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"更新昵称失败，请稍后重试")
                )
                onDone(false)
            }
        }
    }

    fun uploadAvatar(imageBase64:String,onDone:(Boolean)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        _state.value=_state.value.copy(cloudBusy=true,message="正在上传头像")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.uploadAvatar(it,imageBase64) },
                onFailure={ Result.failure(it) }
            )
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); onDone(false); return@launch }
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="头像已更新")
                onDone(true)
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"上传头像失败，请稍后重试")
                )
                onDone(false)
            }
        }
    }

    fun clearAvatar(onDone:(Boolean)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        _state.value=_state.value.copy(cloudBusy=true,message="正在清除头像")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.deleteAvatar(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); onDone(false); return@launch }
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已清除头像")
                onDone(true)
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"清除头像失败，请稍后重试")
                )
                onDone(false)
            }
        }
    }

    fun restoreQqAvatar(onDone:(Boolean)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        _state.value=_state.value.copy(cloudBusy=true,message="正在恢复 QQ 高清头像")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.restoreQqAvatar(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); onDone(false); return@launch }
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已恢复 QQ 高清头像")
                onDone(true)
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"恢复 QQ 头像失败，请稍后重试")
                )
                onDone(false)
            }
        }
    }

    fun changePassword(currentPassword:String,newPassword:String,onDone:(Boolean)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        _state.value=_state.value.copy(cloudBusy=true,message="正在修改密码")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.changePassword(it,currentPassword,newPassword) },
                onFailure={ Result.failure(it) }
            )
            res.onSuccess { revoked ->
                val suffix=if(revoked>0) "，并已退出其他 $revoked 台设备" else ""
                _state.value=_state.value.copy(cloudBusy=false,message="密码已修改$suffix")
                onDone(true)
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"修改密码失败，请稍后重试")
                )
                onDone(false)
            }
        }
    }

    fun refreshSessions(onResult:(Int,Int)->Unit) {
        val current=session ?: return
        scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.fetchSessions(it) },
                onFailure={ Result.failure(it) }
            )
            res.onSuccess { (active,other) -> onResult(active,other) }
        }
    }

    fun revokeOtherSessions(onDone:(Int)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        _state.value=_state.value.copy(cloudBusy=true,message="正在退出其他设备")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.revokeOtherSessions(it) },
                onFailure={ Result.failure(it) }
            )
            res.onSuccess { revoked ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=if(revoked>0) "已退出其他 $revoked 台设备" else "当前没有其他活跃设备"
                )
                onDone(revoked)
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"操作失败，请稍后重试")
                )
            }
        }
    }

    fun unbindEmail() {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        _state.value=_state.value.copy(cloudBusy=true,message="正在解绑邮箱")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.unbindEmail(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); return@launch }
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已解绑邮箱")
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"解绑邮箱失败，请稍后重试")
                )
            }
        }
    }

    fun unbindQq() {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        _state.value=_state.value.copy(cloudBusy=true,message="正在解绑 QQ 账户")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.unbindQq(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); return@launch }
            res.onSuccess { user ->
                runCatching { sdk?.logout(app) }
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已解绑 QQ 账户")
            }.onFailure { err ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"解绑 QQ 失败，请稍后重试")
                )
            }
        }
    }

    private suspend fun ensureCloudToken(current:QqSession):Result<String> {
        if(current.hasValidCloudSession()) return Result.success(current.cloudToken)
        if(!current.hasQqToken) return Result.failure(CamporaCloudApiException(401,"invalid_or_expired_token"))
        return cloudClient.syncQqLogin(current.token).map { auth ->
            val updated=current.withCloudAuth(auth)
            runCatching { store.save(updated) }
            session=updated
            _state.value=_state.value.copy(profile=updated.profile,cloudSynced=true,cloudUserId=auth.userId)
            auth.token
        }
    }

    fun login(activity:Activity) {
        if(!_state.value.consent || _state.value.busy || _state.value.cloudBusy || session!=null) return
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
                val next=QqSession(QqProfile(openId=openId,qqBound=true),token,expires)
                store.save(next);session=next
                _state.value=_state.value.copy(profile=next.profile,message="已授权，正在生成或同步 Campora ID",cloudSynced=false,cloudUserId=null)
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
        val expires=session?.effectiveExpiry()?.takeIf { it>0L } ?: return
        expiryJob=scope.launch {
            delay((expires-System.currentTimeMillis()).coerceAtLeast(0L))
            if(session?.effectiveExpiry()==expires) expire()
        }
    }

    private fun expire() {
        logout(false)
        message("登录会话已过期，请重新登录")
    }

    fun foreground() {
        val s=session ?: return
        val now=System.currentTimeMillis()
        if(!s.isAlive(now)) { expire();return }
        if(!s.hasValidCloudSession(now) && s.hasQqToken) syncCloudSession(silent=true)
        else if(s.hasValidCloudSession(now) && (lastRefresh==0L || now-lastRefresh>=300_000L)) {
            refreshCloudProfile(silent=true)
        }
        if(s.hasQqToken && _state.value.consent && !_state.value.busy && (lastRefresh==0L || now-lastRefresh>=300_000L)) {
            refresh()
        }
    }

    fun syncCloudNow(silent:Boolean=false) {
        val s=session ?: return
        if(_state.value.cloudBusy) return
        if(s.hasValidCloudSession()) refreshCloudProfile(silent=silent)
        else if(s.hasQqToken) syncCloudSession(silent=silent)
    }

    fun refreshCloudProfile(silent:Boolean=false) {
        val current=session ?: return
        if(!current.hasValidCloudSession()) return
        if(cloudSyncJob?.isActive==true) return
        if(!silent) _state.value=_state.value.copy(cloudBusy=true,message="正在刷新云端账户信息")
        lastRefresh=System.currentTimeMillis()
        cloudSyncJob=scope.launch {
            val res=cloudClient.fetchMe(current.cloudToken)
            val latest=session ?: run { _state.value=_state.value.copy(cloudBusy=false); return@launch }
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(
                    profile=updated.profile,
                    cloudSynced=true,
                    cloudUserId=user.userId,
                    cloudBusy=false,
                    message=if(silent) _state.value.message else "已更新云端账户信息"
                )
            }.onFailure { err ->
                if(err is CamporaCloudApiException && err.code==401 && !latest.hasQqToken) {
                    expire()
                } else {
                    _state.value=_state.value.copy(
                        cloudBusy=false,
                        message=if(silent) _state.value.message else "暂时无法连接 Campora 服务器"
                    )
                }
            }
        }
    }

    private fun syncCloudSession(silent:Boolean) {
        val current=session ?: return
        if(!current.hasQqToken) return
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
                val updated=latest.withCloudAuth(auth)
                runCatching { store.save(updated) }
                session=updated
                _state.value=_state.value.copy(
                    profile=updated.profile,
                    cloudSynced=true,
                    cloudUserId=auth.userId,
                    cloudBusy=false,
                    message=if(silent) _state.value.message else "已同步至 Campora 云端"
                )
                scheduleExpiry()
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
        val keyUid=current.profile.accountUid.ifBlank { current.profile.openId }
        _state.value=_state.value.copy(cloudBusy=true,message="正在注销 Campora 云端账户")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val deleteResult=ensureCloudToken(current).fold(
                onSuccess={ cloudClient.deleteCloudAccount(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=session
            val latestKey=latest?.profile?.accountUid?.ifBlank { latest.profile.openId }
            if(latest==null || latestKey!=keyUid) {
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
        val s=session ?: return
        if(!_state.value.consent || _state.value.busy || !s.hasQqToken) return
        _state.value=_state.value.copy(busy=true,message="正在刷新 QQ 账户资料")
        fetchProfile(++generation)
    }

    private fun fetchProfile(id:Long) {
        val current=session ?: run { done("请重新登录");return }
        val remaining=QqSessionRules.remainingSeconds(System.currentTimeMillis(),current.expires)
        if(remaining==0L) { done("");return }
        lastRefresh=System.currentTimeMillis()
        try {
            val t=initialize()
            t.setOpenId(current.profile.openId);t.setAccessToken(current.token,remaining.toString())
            val callback=listener(id,{ j ->
                val ret=j.optInt("ret",-1)
                if(ret==0) {
                    val qqAvatar=QqSessionRules.bestAvatar { j.optString(it) }
                    val latest=session ?: current
                    val keepCustom=latest.profile.customAvatar
                    val next=QqSession(
                        latest.profile.copy(
                            nickname=latest.profile.nickname.ifBlank { j.optString("nickname").take(128) },
                            avatar=if(keepCustom) latest.profile.avatar else (qqAvatar ?: latest.profile.avatar),
                            qqAvatarUrl=qqAvatar ?: latest.profile.qqAvatarUrl
                        ),
                        latest.token,latest.expires,latest.cloudToken,latest.cloudExpires,latest.cloudUserId
                    )
                    store.save(next);session=next
                    _state.value=_state.value.copy(profile=next.profile)
                    done("")
                } else if(ret in setOf(100013,100014,100015,100016)) {
                    if(!current.hasValidCloudSession()) expire() else done("")
                } else done("QQ 资料获取失败（错误码 "+ret+"），可稍后自动重试")
            },{ reason -> ++generation;done(reason+"；本机登录状态保留") })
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
        if(previousConsent) runCatching { (sdk ?: if(session?.hasQqToken==true) initialize() else null)?.logout(app) }
        if(withdraw && sdk!=null) runCatching { Tencent.setIsPermissionGranted(false) }
        sdk=null;session=null;lastRefresh=0;loginListener=null;profileListener=null;userInfo=null
        val cleared=store.clear(withdraw)
        _state.value=QqAccountState(consent=previousConsent && !withdraw,
            message=if(!cleared) "本机凭据清理未完全成功，请再次退出或清除应用数据" else if(withdraw) "已撤回 QQ SDK 授权" else "已退出登录")
        return cleared
    }
}
