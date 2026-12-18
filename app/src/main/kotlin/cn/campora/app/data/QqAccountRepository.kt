package cn.campora.app.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import com.tencent.connect.UserInfo
import com.tencent.connect.common.Constants
import com.tencent.tauth.IUiListener
import com.tencent.tauth.Tencent
import com.tencent.tauth.UiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext
import org.json.JSONObject

/** Unified Campora Account Repository (Campora ID + Email/Password + QQ OAuth + Bidirectional Bind/Unbind). */
internal class QqAccountRepository(
    private val app:Context?,
    private val scope:CoroutineScope,
    private val store:QqSessionPersistence,
    private val cloudClient:CamporaCloudGateway=CamporaCloudClient(),
    private val nowMs:()->Long={ System.currentTimeMillis() }
) {
    constructor(
        context:Context,
        scope:CoroutineScope,
        cloudClient:CamporaCloudGateway=CamporaCloudClient()
    ) : this(
        app=context.applicationContext,
        scope=scope,
        store=QqSessionStore(context.applicationContext,Dispatchers.IO),
        cloudClient=cloudClient
    )

    private val _state=MutableStateFlow(QqAccountState())
    val state=_state.asStateFlow()
    private val cloudTokenMutex=Mutex()
    private var session:QqSession?=null
    private var sdk:Tencent?=null
    private var sessionGeneration=0L
    private var qqAuthGeneration=0L
    private var loginListener:IUiListener?=null
    private var profileListener:IUiListener?=null
    private var userInfo:UserInfo?=null
    private var restoreJob:Job?=null
    private var timeout:Job?=null
    private var expiryJob:Job?=null
    private var cloudSyncJob:Job?=null
    private var sessionsJob:Job?=null
    private var consentJob:Job?=null
    private var persistJob:Job?=null
    private var lastRefresh=0L

    init {
        restoreSessionAsync()
    }

    private fun <T> runSerializedPersistence(block:suspend ()->T):Deferred<T> {
        val previous=persistJob
        val deferred=scope.async {
            previous?.join()
            block()
        }
        persistJob=deferred
        return deferred
    }

    private suspend fun persistForGeneration(
        expectedGen:Long,
        target:QqSession,
        expectedSession:QqSession?=null
    ):Boolean {
        return runSerializedPersistence {
            coroutineContext.ensureActive()
            if(sessionGeneration!=expectedGen) return@runSerializedPersistence false
            if(expectedSession!=null && !isActiveSession(expectedGen,expectedSession)) {
                return@runSerializedPersistence false
            }
            store.save(target)
        }.await()
    }

    private fun isActiveSession(expectedGen:Long,expected:QqSession):Boolean {
        val active=session ?: return false
        if(sessionGeneration!=expectedGen) return false
        return active.sameIdentityAs(expected)
    }

    private fun currentActiveSession(expectedGen:Long,expected:QqSession):QqSession? =
        session?.takeIf { sessionGeneration==expectedGen && it.sameIdentityAs(expected) }

    private fun cancelActiveSessionJobs(cancelExpiry:Boolean=true) {
        restoreJob?.cancel();restoreJob=null
        sessionsJob?.cancel();sessionsJob=null
        cloudSyncJob?.cancel();cloudSyncJob=null
        consentJob?.cancel();consentJob=null
        timeout?.cancel();timeout=null
        if(cancelExpiry) { expiryJob?.cancel();expiryJob=null }
        loginListener=null;profileListener=null;userInfo=null
    }

    private fun restoreSessionAsync() {
        val startGen=sessionGeneration
        restoreJob?.cancel()
        restoreJob=scope.launch {
            try {
                val (savedConsent,restored)=runSerializedPersistence {
                    Pair(store.consent(),store.read())
                }.await()
                if(sessionGeneration!=startGen) return@launch
                val mergedConsent=savedConsent || _state.value.consent
                val now=nowMs()
                if(restored!=null && restored.isAlive(now)) {
                    // Only keep a QQ-only session if user still retains QQ consent.
                    if(!restored.hasValidCloudSession(now) && !mergedConsent) {
                        runSerializedPersistence {
                            if(sessionGeneration==startGen) store.clear(false) else true
                        }.await()
                        if(sessionGeneration!=startGen) return@launch
                        _state.value=_state.value.copy(consent=mergedConsent,ready=true)
                    } else {
                        session=restored
                        val synced=restored.hasValidCloudSession(now)
                        _state.value=_state.value.copy(
                            profile=restored.profile,
                            consent=mergedConsent,
                            ready=true,
                            message="",
                            cloudSynced=synced,
                            cloudUserId=restored.cloudUserId.takeIf { synced && it>0L },
                            sessionsState=CloudSessionsState.Idle
                        )
                        scheduleExpiry()
                        if(!synced && restored.hasQqToken) syncCloudSession(silent=true)
                        else if(synced) refreshCloudProfile(silent=true)
                    }
                } else if(restored!=null) {
                    runSerializedPersistence {
                        if(sessionGeneration==startGen) store.clear(false) else true
                    }.await()
                    if(sessionGeneration!=startGen) return@launch
                    session=null
                    _state.value=_state.value.copy(
                        consent=mergedConsent,
                        ready=true,
                        message="登录状态已过期，请重新登录"
                    )
                } else {
                    session=null
                    _state.value=_state.value.copy(consent=mergedConsent,ready=true)
                }
            } catch(e:CancellationException) {
                throw e
            } catch(_:Exception) {
                if(sessionGeneration!=startGen) return@launch
                session=null
                runCatching {
                    runSerializedPersistence {
                        if(sessionGeneration==startGen) store.clear(false) else true
                    }.await()
                }.onFailure { if(it is CancellationException) throw it }
                if(sessionGeneration!=startGen) return@launch
                _state.value=_state.value.copy(
                    consent=_state.value.consent,
                    ready=true,
                    message="本机登录会话无法恢复，请重新登录"
                )
            }
        }
    }

    fun grantConsent(onGranted:()->Unit={}) {
        if(_state.value.consent) { onGranted(); return }
        if(consentJob?.isActive==true) return
        val opGen=sessionGeneration
        consentJob=scope.launch {
            val saved=runSerializedPersistence { store.setConsent(true) }.await()
            if(opGen!=sessionGeneration) return@launch
            if(!saved) { message("无法保存授权选择，请重试"); return@launch }
            _state.value=_state.value.copy(consent=true,message="")
            onGranted()
        }
    }

    private fun requireAppContext():Context =
        requireNotNull(app) { "QQ SDK requires Android Context" }

    private fun initialize():Tencent {
        check(_state.value.consent)
        val context=requireAppContext()
        sdk?.let { return it }
        Tencent.setIsPermissionGranted(true,Build.MODEL)
        return requireNotNull(Tencent.createInstance(QQ_APP_ID,context,context.packageName+".qq.fileprovider")).also { sdk=it }
    }

    private fun message(value:String) { _state.value=_state.value.copy(message=value) }
    private fun done(value:String) {
        timeout?.cancel();timeout=null;loginListener=null;profileListener=null;userInfo=null
        _state.value=_state.value.copy(busy=false,message=value)
    }
    private fun startTimeout(id:Long,seconds:Long,message:String) {
        timeout?.cancel()
        timeout=scope.launch { delay(seconds*1000);if(id==qqAuthGeneration) { ++qqAuthGeneration;done(message) } }
    }

    private fun listener(id:Long,complete:suspend (JSONObject)->Unit,failed:suspend (String)->Unit):IUiListener =
        object:IUiListener {
            override fun onComplete(response:Any?) { scope.launch {
                if(id==qqAuthGeneration) {
                    try { val json=response as? JSONObject ?: error("invalid QQ result");complete(json) }
                    catch(e:CancellationException) { throw e }
                    catch(_:Exception) { failed("QQ 返回数据异常，请重试") }
                }
            } }
            override fun onError(error:UiError?) { scope.launch {
                if(id==qqAuthGeneration) failed("QQ 操作失败（错误码 "+(error?.errorCode ?: -1)+"），请重试")
            } }
            override fun onCancel() { scope.launch { if(id==qqAuthGeneration) failed("已取消 QQ 操作") } }
            override fun onWarning(code:Int) { /* Warnings do not imply failure or success. */ }
        }

    fun startEmailAuth(
        email:String,
        preferCode:Boolean=false,
        onResult:(EmailAuthStartResult)->Unit
    ) {
        if(_state.value.busy || _state.value.cloudBusy || session!=null) return
        if(!CamporaCloudCodec.isValidEmail(email)) { message("请输入有效的邮箱地址"); return }
        cancelActiveSessionJobs()
        val opGen=++sessionGeneration
        ++qqAuthGeneration
        _state.value=_state.value.copy(cloudBusy=true,sessionsState=CloudSessionsState.Idle,message="正在检查邮箱状态")
        cloudSyncJob=scope.launch {
            val result=cloudClient.startEmailAuth(email,preferCode)
            if(sessionGeneration!=opGen) return@launch
            result.onSuccess { start ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=if(start.mode==EmailAuthStartMode.PASSWORD) "" else "验证码已发送至 ${start.email}"
                )
                onResult(start)
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(sessionGeneration!=opGen) return@launch
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"请求失败，请检查网络后重试")
                )
            }
        }
    }

    fun verifyEmailCode(
        email:String,
        code:String,
        onVerifiedLogin:()->Unit={},
        onRequireSetPassword:(String,String)->Unit
    ) {
        if(_state.value.busy || _state.value.cloudBusy || session!=null) return
        if(code.trim().length < 4) { message("请输入完整验证码"); return }
        cancelActiveSessionJobs()
        val opGen=++sessionGeneration
        ++qqAuthGeneration
        _state.value=_state.value.copy(cloudBusy=true,sessionsState=CloudSessionsState.Idle,message="正在验证邮箱")
        cloudSyncJob=scope.launch {
            val result=cloudClient.verifyEmailCode(email,code)
            if(sessionGeneration!=opGen) return@launch
            result.onSuccess { verified ->
                when(verified) {
                    is EmailCodeVerifyResult.Authenticated -> {
                        val next=QqSession.fromCloudAuth(verified.auth)
                        val saved=persistForGeneration(opGen,next)
                        if(sessionGeneration!=opGen) return@launch
                        if(!saved) {
                            _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                            return@launch
                        }
                        ++sessionGeneration
                        session=next
                        _state.value=_state.value.copy(
                            profile=next.profile,
                            cloudSynced=true,
                            cloudUserId=verified.auth.userId,
                            cloudBusy=false,
                            sessionsState=CloudSessionsState.Idle,
                            message="登录成功"
                        )
                        scheduleExpiry()
                        onVerifiedLogin()
                    }
                    is EmailCodeVerifyResult.SetPassword -> {
                        _state.value=_state.value.copy(cloudBusy=false,message="")
                        onRequireSetPassword(verified.email,verified.signupToken)
                    }
                }
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(sessionGeneration!=opGen) return@launch
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"验证码校验失败，请重试")
                )
            }
        }
    }

    fun completeEmailSignup(
        email:String,
        signupToken:String,
        password:String="",
        onSuccess:()->Unit={}
    ) {
        if(_state.value.busy || _state.value.cloudBusy || session!=null) return
        if(password.isNotEmpty() && !CamporaCloudCodec.evaluatePassword(password,email).ok) {
            message("密码需 8–64 位，包含字母、数字、符号中至少两种且不可过弱")
            return
        }
        cancelActiveSessionJobs()
        val opGen=++sessionGeneration
        ++qqAuthGeneration
        _state.value=_state.value.copy(cloudBusy=true,sessionsState=CloudSessionsState.Idle,message="正在创建 Campora 账户")
        cloudSyncJob=scope.launch {
            val result=cloudClient.completeEmailSignup(email,signupToken,password)
            if(sessionGeneration!=opGen) return@launch
            result.onSuccess { auth ->
                val next=QqSession.fromCloudAuth(auth)
                val saved=persistForGeneration(opGen,next)
                if(sessionGeneration!=opGen) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    return@launch
                }
                ++sessionGeneration
                session=next
                _state.value=_state.value.copy(
                    profile=next.profile,
                    cloudSynced=true,
                    cloudUserId=auth.userId,
                    cloudBusy=false,
                    sessionsState=CloudSessionsState.Idle,
                    message="注册成功，已生成专属 Campora ID：${auth.accountUid}"
                )
                scheduleExpiry()
                onSuccess()
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(sessionGeneration!=opGen) return@launch
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"注册失败，请检查网络后重试")
                )
            }
        }
    }

    fun registerWithEmail(email:String,password:String,nickname:String="",onSuccess:()->Unit={}) {
        if(_state.value.busy || _state.value.cloudBusy || session!=null) return
        if(!CamporaCloudCodec.isValidEmail(email)) { message("请输入有效的邮箱地址"); return }
        if(password.length !in 8..128) { message("密码长度需为 8 至 128 位"); return }
        cancelActiveSessionJobs()
        val opGen=++sessionGeneration
        ++qqAuthGeneration
        _state.value=_state.value.copy(cloudBusy=true,sessionsState=CloudSessionsState.Idle,message="正在注册并生成 Campora ID")
        cloudSyncJob=scope.launch {
            val result=cloudClient.registerWithEmail(email,password,nickname)
            if(sessionGeneration!=opGen) return@launch
            result.onSuccess { auth ->
                val next=QqSession.fromCloudAuth(auth)
                val saved=persistForGeneration(opGen,next)
                if(sessionGeneration!=opGen) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    return@launch
                }
                ++sessionGeneration
                session=next
                _state.value=_state.value.copy(
                    profile=next.profile,
                    cloudSynced=true,
                    cloudUserId=auth.userId,
                    cloudBusy=false,
                    sessionsState=CloudSessionsState.Idle,
                    message="注册成功，已生成专属 Campora ID：${auth.accountUid}"
                )
                scheduleExpiry()
                onSuccess()
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(sessionGeneration!=opGen) return@launch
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
        cancelActiveSessionJobs()
        val opGen=++sessionGeneration
        ++qqAuthGeneration
        _state.value=_state.value.copy(cloudBusy=true,sessionsState=CloudSessionsState.Idle,message="正在登录 Campora 账户")
        cloudSyncJob=scope.launch {
            val result=cloudClient.loginWithEmail(identifier,password)
            if(sessionGeneration!=opGen) return@launch
            result.onSuccess { auth ->
                val next=QqSession.fromCloudAuth(auth)
                val saved=persistForGeneration(opGen,next)
                if(sessionGeneration!=opGen) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    return@launch
                }
                ++sessionGeneration
                session=next
                _state.value=_state.value.copy(
                    profile=next.profile,
                    cloudSynced=true,
                    cloudUserId=auth.userId,
                    cloudBusy=false,
                    sessionsState=CloudSessionsState.Idle,
                    message="登录成功"
                )
                scheduleExpiry()
                onSuccess()
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(sessionGeneration!=opGen) return@launch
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
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在绑定邮箱")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val tokenResult=ensureCloudToken(current,opGen)
            val bindResult=tokenResult.fold(
                onSuccess={ token -> cloudClient.bindEmail(token,email,password) },
                onFailure={ Result.failure(it) }
            )
            val latest=currentActiveSession(opGen,current) ?: return@launch
            bindResult.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    onDone(false)
                    return@launch
                }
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
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        val id=++qqAuthGeneration
        val opGen=sessionGeneration
        _state.value=_state.value.copy(busy=true,message="正在打开 QQ 授权绑定")
        try {
            val context=requireAppContext()
            val t=initialize()
            t.logout(context)
            Tencent.resetTargetAppInfoCache()
            val callback=listener(id,{ j ->
                require(j.optInt("ret",-1)==0)
                val openId=j.optString("openid");val token=j.optString("access_token")
                val expires=requireNotNull(QqSessionRules.expiry(nowMs(),j.optLong("expires_in")))
                require(openId.isNotBlank() && openId.length<=256 && token.isNotBlank() && token.length<=4096)
                loginListener=null;timeout?.cancel();timeout=null
                if(!isActiveSession(opGen,current)) {
                    _state.value=_state.value.copy(busy=false)
                    return@listener
                }
                _state.value=_state.value.copy(busy=false,cloudBusy=true,message="正在向 Campora 服务器绑定 QQ")
                cloudSyncJob?.cancel()
                cloudSyncJob=scope.launch {
                    val tokenResult=ensureCloudToken(current,opGen)
                    val bindResult=tokenResult.fold(
                        onSuccess={ cloudTok -> cloudClient.bindQq(cloudTok,token) },
                        onFailure={ Result.failure(it) }
                    )
                    val latest=currentActiveSession(opGen,current) ?: return@launch
                    bindResult.onSuccess { user ->
                        val updated=latest.withCloudUser(user,newQqToken=token,newQqExpires=expires)
                        val saved=persistForGeneration(opGen,updated,latest)
                        if(!isActiveSession(opGen,latest)) return@launch
                        if(!saved) {
                            _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                            return@launch
                        }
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
                        if(err is CancellationException) throw err
                        if(!isActiveSession(opGen,current)) return@launch
                        _state.value=_state.value.copy(
                            cloudBusy=false,
                            message=CamporaCloudCodec.friendlyError(err,"绑定 QQ 失败，请稍后重试")
                        )
                    }
                }
            },{ reason -> ++qqAuthGeneration;if(app!=null) runCatching { sdk?.logout(app) };done(reason) })
            loginListener=callback
            startTimeout(id,180,"QQ 绑定超时，请重新尝试")
            val result=t.login(activity,"get_simple_userinfo",callback)
            if(result<0) { ++qqAuthGeneration;done("无法打开 QQ 授权，请检查 QQ 客户端或网络") }
        } catch(_:Exception) {
            ++qqAuthGeneration;if(app!=null) runCatching { sdk?.logout(app) };done("QQ 授权初始化失败，请重试")
        }
    }

    fun updateNickname(nickname:String,onDone:(Boolean)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        val clean=nickname.trim()
        if(clean.isEmpty() || clean.length>64) { message("昵称不能为空且不超过 64 个字符"); onDone(false); return }
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在更新昵称")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.updateNickname(it,clean) },
                onFailure={ Result.failure(it) }
            )
            val latest=currentActiveSession(opGen,current) ?: return@launch
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    onDone(false)
                    return@launch
                }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已更新昵称")
                onDone(true)
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在上传头像")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.uploadAvatar(it,imageBase64) },
                onFailure={ Result.failure(it) }
            )
            val latest=currentActiveSession(opGen,current) ?: return@launch
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    onDone(false)
                    return@launch
                }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="头像已更新")
                onDone(true)
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在清除头像")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.deleteAvatar(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=currentActiveSession(opGen,current) ?: return@launch
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    onDone(false)
                    return@launch
                }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已清除头像")
                onDone(true)
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在恢复 QQ 高清头像")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.restoreQqAvatar(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=currentActiveSession(opGen,current) ?: return@launch
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    onDone(false)
                    return@launch
                }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已恢复 QQ 高清头像")
                onDone(true)
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在修改密码")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.changePassword(it,currentPassword,newPassword) },
                onFailure={ Result.failure(it) }
            )
            if(!isActiveSession(opGen,current)) return@launch
            res.onSuccess { revoked ->
                val suffix=if(revoked>0) "，并已退出其他 $revoked 台设备" else ""
                _state.value=_state.value.copy(cloudBusy=false,message="密码已修改$suffix")
                onDone(true)
                refreshSessions()
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"修改密码失败，请稍后重试")
                )
                onDone(false)
            }
        }
    }

    fun refreshSessions(onResult:(Int,Int)->Unit={ _, _ -> }) {
        val current=session ?: run {
            _state.value=_state.value.copy(sessionsState=CloudSessionsState.Idle)
            return
        }
        val opGen=sessionGeneration
        sessionsJob?.cancel()
        _state.value=_state.value.copy(sessionsState=CloudSessionsState.Loading)
        sessionsJob=scope.launch {
            val tokenRes=ensureCloudToken(current,opGen)
            if(!isActiveSession(opGen,current)) return@launch
            val token=tokenRes.getOrElse { err ->
                if(err is CancellationException) throw err
                val expired=err is CamporaCloudApiException && err.code==401
                _state.value=_state.value.copy(
                    cloudSynced=if(expired) false else _state.value.cloudSynced,
                    sessionsState=if(expired) {
                        CloudSessionsState.SessionExpired("登录会话已失效，请重新登录")
                    } else {
                        CloudSessionsState.Failed(CamporaCloudCodec.friendlyError(err,"获取活跃设备失败，请点击重试"))
                    }
                )
                return@launch
            }
            val res=cloudClient.fetchSessions(token)
            if(!isActiveSession(opGen,current)) return@launch
            res.onSuccess { (active,other) ->
                val normalizedActive=active.coerceAtLeast(1)
                val normalizedOther=other.coerceAtLeast(0)
                _state.value=_state.value.copy(
                    sessionsState=CloudSessionsState.Loaded(normalizedActive,normalizedOther)
                )
                onResult(normalizedActive,normalizedOther)
            }.onFailure { err ->
                if(err is CancellationException) throw err
                val expired=err is CamporaCloudApiException && err.code==401
                _state.value=_state.value.copy(
                    cloudSynced=if(expired) false else _state.value.cloudSynced,
                    sessionsState=if(expired) {
                        CloudSessionsState.SessionExpired("登录会话已失效，请重新登录")
                    } else {
                        CloudSessionsState.Failed(CamporaCloudCodec.friendlyError(err,"获取活跃设备失败，请点击重试"))
                    }
                )
            }
        }
    }

    fun revokeOtherSessions(onDone:(Int)->Unit={}) {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在退出其他设备")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.revokeOtherSessions(it) },
                onFailure={ Result.failure(it) }
            )
            if(!isActiveSession(opGen,current)) return@launch
            res.onSuccess { revoked ->
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    sessionsState=CloudSessionsState.Loaded(activeCount=1,otherCount=0),
                    message=if(revoked>0) "已退出其他 $revoked 台设备" else "当前没有其他活跃设备"
                )
                onDone(revoked)
                refreshSessions()
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在解绑邮箱")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.unbindEmail(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=currentActiveSession(opGen,current) ?: return@launch
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    return@launch
                }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已解绑邮箱")
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在解绑 QQ 账户")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.unbindQq(it) },
                onFailure={ Result.failure(it) }
            )
            val latest=currentActiveSession(opGen,current) ?: return@launch
            res.onSuccess { user ->
                if(app!=null) runCatching { sdk?.logout(app) }
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(cloudBusy=false,message="本机安全存储写入失败，请重试")
                    return@launch
                }
                session=updated
                _state.value=_state.value.copy(profile=updated.profile,cloudBusy=false,message="已解绑 QQ 账户")
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=CamporaCloudCodec.friendlyError(err,"解绑 QQ 失败，请稍后重试")
                )
            }
        }
    }

    private suspend fun ensureCloudToken(current:QqSession,expectedGen:Long):Result<String> =
        cloudTokenMutex.withLock {
            val activeNow=currentActiveSession(expectedGen,current)
                ?: return@withLock Result.failure(CancellationException("session_changed"))
            if(activeNow.hasValidCloudSession(nowMs())) {
                return@withLock Result.success(activeNow.cloudToken)
            }
            if(!activeNow.hasQqToken) {
                return@withLock Result.failure(CamporaCloudApiException(401,"invalid_or_expired_token"))
            }
            cloudClient.syncQqLogin(activeNow.token).fold(
                onSuccess={ auth ->
                    val stillActive=currentActiveSession(expectedGen,activeNow)
                        ?: return@withLock Result.failure(CancellationException("session_changed"))
                    val updated=stillActive.withCloudAuth(auth)
                    val saved=persistForGeneration(expectedGen,updated,stillActive)
                    if(!isActiveSession(expectedGen,stillActive)) {
                        return@withLock Result.failure(CancellationException("session_changed"))
                    }
                    if(!saved) {
                        return@withLock Result.failure(IllegalStateException("local_persistence_failed"))
                    }
                    session=updated
                    _state.value=_state.value.copy(
                        profile=updated.profile,
                        cloudSynced=true,
                        cloudUserId=auth.userId
                    )
                    scheduleExpiry()
                    Result.success(auth.token)
                },
                onFailure={ err ->
                    if(err is CancellationException) throw err
                    Result.failure(err)
                }
            )
        }

    fun login(activity:Activity) {
        if(!_state.value.consent || _state.value.busy || _state.value.cloudBusy || session!=null) return
        val id=++qqAuthGeneration
        val startGen=sessionGeneration
        _state.value=_state.value.copy(busy=true,message="正在打开 QQ 授权")
        try {
            val context=requireAppContext()
            val t=initialize()
            // Start fresh; never let stale SDK-local state impersonate an app account.
            t.logout(context)
            Tencent.resetTargetAppInfoCache()
            val callback=listener(id,{ j ->
                require(j.optInt("ret",-1)==0)
                val openId=j.optString("openid");val token=j.optString("access_token")
                val expires=requireNotNull(QqSessionRules.expiry(nowMs(),j.optLong("expires_in")))
                require(openId.isNotBlank() && openId.length<=256 && token.isNotBlank() && token.length<=4096)
                if(id!=qqAuthGeneration || sessionGeneration!=startGen || session!=null) return@listener
                val next=QqSession(QqProfile(openId=openId,qqBound=true),token,expires)
                val saved=persistForGeneration(startGen,next)
                if(id!=qqAuthGeneration || sessionGeneration!=startGen || session!=null) return@listener
                if(!saved) {
                    if(app!=null) runCatching { sdk?.logout(app) }
                    ++qqAuthGeneration
                    done("本机凭据保存失败，请重试")
                    return@listener
                }
                val activeGen=++sessionGeneration
                session=next
                _state.value=_state.value.copy(
                    profile=next.profile,
                    message="已授权，正在生成或同步 Campora ID",
                    cloudSynced=false,
                    cloudUserId=null,
                    sessionsState=CloudSessionsState.Idle
                )
                loginListener=null;scheduleExpiry()
                fetchProfile(id,activeGen)
                syncCloudSession(silent=true)
            },{ reason -> ++qqAuthGeneration;if(app!=null) runCatching { sdk?.logout(app) };done(reason) })
            loginListener=callback
            startTimeout(id,180,"QQ 登录超时，请重新尝试")
            val result=t.login(activity,"get_simple_userinfo",callback)
            if(result<0) { ++qqAuthGeneration;done("无法打开 QQ 登录，请检查 QQ 客户端或网络") }
        } catch(_:Exception) {
            ++qqAuthGeneration;if(app!=null) runCatching { sdk?.logout(app) };done("QQ 登录初始化或本机保存失败，请重试")
        }
    }

    fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        val callback=loginListener ?: return
        if(requestCode==Constants.REQUEST_LOGIN && _state.value.consent) {
            try { Tencent.onActivityResultData(requestCode,resultCode,data,callback) }
            catch(_:Exception) { ++qqAuthGeneration;done("QQ 登录回调失败，请重试") }
        }
    }

    private fun scheduleExpiry() {
        expiryJob?.cancel()
        val expires=session?.effectiveExpiry()?.takeIf { it>0L } ?: return
        expiryJob=scope.launch {
            delay((expires-nowMs()).coerceAtLeast(0L))
            if(session?.effectiveExpiry()==expires) expire()
        }
    }

    private fun expire() {
        performLogout(
            withdraw=false,
            revokeRemote=false,
            cancelExpiry=false,
            customMessage="登录会话已过期，请重新登录"
        )
    }

    fun foreground() {
        val s=session ?: return
        val now=nowMs()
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
        if(s.hasValidCloudSession(nowMs())) refreshCloudProfile(silent=silent)
        else if(s.hasQqToken) syncCloudSession(silent=silent)
    }

    fun refreshCloudProfile(silent:Boolean=false) {
        val current=session ?: return
        if(!current.hasValidCloudSession(nowMs())) return
        if(cloudSyncJob?.isActive==true) return
        val opGen=sessionGeneration
        if(!silent) _state.value=_state.value.copy(cloudBusy=true,message="正在刷新云端账户信息")
        lastRefresh=nowMs()
        cloudSyncJob=scope.launch {
            val res=cloudClient.fetchMe(current.cloudToken)
            val latest=currentActiveSession(opGen,current) ?: return@launch
            res.onSuccess { user ->
                val updated=latest.withCloudUser(user)
                val saved=persistForGeneration(opGen,updated,latest)
                if(!isActiveSession(opGen,latest)) return@launch
                if(!saved) {
                    _state.value=_state.value.copy(
                        cloudBusy=false,
                        message=if(silent) _state.value.message else "本机安全存储写入失败，请重试"
                    )
                    return@launch
                }
                session=updated
                _state.value=_state.value.copy(
                    profile=updated.profile,
                    cloudSynced=true,
                    cloudUserId=user.userId,
                    cloudBusy=false,
                    message=if(silent) _state.value.message else "已更新云端账户信息"
                )
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
                if(err is CamporaCloudApiException && err.code==401 && !latest.hasQqToken) {
                    expire()
                } else {
                    val expired=err is CamporaCloudApiException && err.code==401
                    _state.value=_state.value.copy(
                        cloudSynced=if(expired) false else _state.value.cloudSynced,
                        cloudBusy=false,
                        sessionsState=if(expired) CloudSessionsState.SessionExpired("登录会话已失效，请重新登录") else _state.value.sessionsState,
                        message=if(silent) _state.value.message else "暂时无法连接 Campora 服务器"
                    )
                }
            }
        }
    }

    private fun syncCloudSession(silent:Boolean) {
        val current=session ?: return
        if(!current.hasQqToken) return
        if(cloudSyncJob?.isActive==true) return
        val opGen=sessionGeneration
        if(!silent) _state.value=_state.value.copy(cloudBusy=true,message="正在同步至 Campora 云端")
        cloudSyncJob=scope.launch {
            val res=ensureCloudToken(current,opGen)
            if(!isActiveSession(opGen,current)) return@launch
            res.onSuccess {
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=if(silent) _state.value.message else "已同步至 Campora 云端"
                )
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
                val persistErr=err.message=="local_persistence_failed"
                _state.value=_state.value.copy(
                    cloudBusy=false,
                    message=when {
                        persistErr -> "本机安全存储写入失败，请重试"
                        silent -> _state.value.message
                        else -> "云端同步暂时不可用，已保留本机登录状态"
                    }
                )
            }
        }
    }

    fun deleteCloudAccount() {
        val current=session ?: return
        if(_state.value.busy || _state.value.cloudBusy) return
        val opGen=sessionGeneration
        _state.value=_state.value.copy(cloudBusy=true,message="正在注销 Campora 云端账户")
        cloudSyncJob?.cancel()
        cloudSyncJob=scope.launch {
            val deleteResult=ensureCloudToken(current,opGen).fold(
                onSuccess={ cloudClient.deleteCloudAccount(it) },
                onFailure={ Result.failure(it) }
            )
            if(!isActiveSession(opGen,current)) return@launch
            deleteResult.onSuccess {
                performLogout(
                    withdraw=false,
                    revokeRemote=false,
                    cancelExpiry=true,
                    customMessage="已注销 Campora 云端账户并退出登录"
                )
            }.onFailure { err ->
                if(err is CancellationException) throw err
                if(!isActiveSession(opGen,current)) return@launch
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
        fetchProfile(++qqAuthGeneration,sessionGeneration)
    }

    private fun fetchProfile(id:Long,expectedSessionGen:Long) {
        val current=session ?: run { done("请重新登录");return }
        val remaining=QqSessionRules.remainingSeconds(nowMs(),current.expires)
        if(remaining==0L) { done("");return }
        lastRefresh=nowMs()
        try {
            val context=requireAppContext()
            val t=initialize()
            t.setOpenId(current.profile.openId);t.setAccessToken(current.token,remaining.toString())
            val callback=listener(id,{ j ->
                val ret=j.optInt("ret",-1)
                if(ret==0) {
                    val qqAvatar=QqSessionRules.bestAvatar { j.optString(it) }
                    val latest=currentActiveSession(expectedSessionGen,current) ?: return@listener
                    val keepCustom=latest.profile.customAvatar
                    val next=QqSession(
                        latest.profile.copy(
                            nickname=latest.profile.nickname.ifBlank { j.optString("nickname").take(128) },
                            avatar=if(keepCustom) latest.profile.avatar else (qqAvatar ?: latest.profile.avatar),
                            qqAvatarUrl=qqAvatar ?: latest.profile.qqAvatarUrl
                        ),
                        latest.token,latest.expires,latest.cloudToken,latest.cloudExpires,latest.cloudUserId
                    )
                    val saved=persistForGeneration(expectedSessionGen,next,latest)
                    if(id!=qqAuthGeneration || !isActiveSession(expectedSessionGen,latest)) return@listener
                    if(!saved) {
                        done("本机凭据保存失败，可稍后重试")
                        return@listener
                    }
                    session=next
                    _state.value=_state.value.copy(profile=next.profile)
                    done("")
                } else if(ret in setOf(100013,100014,100015,100016)) {
                    if(!isActiveSession(expectedSessionGen,current)) return@listener
                    if(!current.hasValidCloudSession(nowMs())) expire() else done("")
                } else {
                    if(isActiveSession(expectedSessionGen,current)) {
                        done("QQ 资料获取失败（错误码 "+ret+"），可稍后自动重试")
                    }
                }
            },{ reason -> ++qqAuthGeneration;if(isActiveSession(expectedSessionGen,current)) done(reason+"；本机登录状态保留") })
            profileListener=callback
            userInfo=UserInfo(context,t.getQQToken())
            startTimeout(id,30,"QQ 资料获取超时，可稍后自动重试")
            userInfo!!.getUserInfo(callback)
        } catch(_:Exception) { ++qqAuthGeneration;done("QQ 资料获取失败，可稍后自动重试") }
    }

    fun logout(withdraw:Boolean=false,revokeRemote:Boolean=true) {
        performLogout(withdraw=withdraw,revokeRemote=revokeRemote,cancelExpiry=true,customMessage=null)
    }

    private fun performLogout(
        withdraw:Boolean,
        revokeRemote:Boolean,
        cancelExpiry:Boolean,
        customMessage:String?
    ) {
        val currentSession=session
        val remoteToken=if(revokeRemote) currentSession?.cloudToken.orEmpty() else ""
        val previousConsent=_state.value.consent
        val hadQqToken=currentSession?.hasQqToken==true
        val nextConsent=previousConsent && !withdraw
        val nextGen=++sessionGeneration
        ++qqAuthGeneration
        cancelActiveSessionJobs(cancelExpiry=cancelExpiry)
        if(app!=null && previousConsent) {
            runCatching { (sdk ?: if(hadQqToken) initialize() else null)?.logout(app) }
        }
        if(withdraw && sdk!=null) runCatching { Tencent.setIsPermissionGranted(false) }
        sdk=null;session=null;lastRefresh=0
        val clearDeferred=runSerializedPersistence { store.clear(withdraw) }
        if(remoteToken.isNotBlank()) scope.launch { cloudClient.logoutCloud(remoteToken) }
        val immediateMsg=customMessage ?: if(withdraw) "已撤回 QQ SDK 授权" else "已退出登录"
        _state.value=QqAccountState(
            consent=nextConsent,
            ready=true,
            sessionsState=CloudSessionsState.Idle,
            message=immediateMsg
        )
        scope.launch {
            val cleared=clearDeferred.await()
            if(sessionGeneration==nextGen && !cleared) {
                _state.value=_state.value.copy(
                    message="本机凭据清理未完全成功，请再次退出或清除应用数据"
                )
            }
        }
    }
}
