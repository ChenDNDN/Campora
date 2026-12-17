package cn.campora.app.school.bupt

import cn.campora.app.*

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import cn.campora.app.data.*
import cn.campora.app.feature.home.*
import cn.campora.app.school.*

internal data class MobileAcademicState(
    val account:String?=null,val connected:Boolean=false,val busy:Boolean=false,val loginSucceeded:Boolean=false,val status:String="",
    val schedule:JSONObject?=null,val grades:JSONObject?=null,val exams:JSONObject?=null,
    val rooms:Map<String,JSONObject> = emptyMap(),val terms:List<String> = emptyList(),
    val savedPassword:Boolean=false,val autoRefresh:Boolean=true,
    val activeQueries:Set<MobileQuery> = emptySet(),val completedQueries:Set<MobileQuery> = emptySet(),
    val failedQueries:Set<MobileQuery> = emptySet(),val gradeTerm:String="",val examTerm:String="",val currentGradeTerm:String="",
    val examReports:Map<String,JSONObject> = emptyMap()
)
private data class MobileStoredSession(val token:String?,val password:String?,val autoRefresh:Boolean)
private class MobileTokenStore(context:Context) {
    private val prefs=context.getSharedPreferences("mobile_academic_private_v1",Context.MODE_PRIVATE)
    private val alias="campus_mobile_academic_v1"
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
            generateKey()
        }
    }
    fun save(account:String,token:String?,password:String?,autoRefresh:Boolean) {
        require(token==null || validMobileToken(token))
        require(password==null || password.length in 1..1024)
        val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key())
        val json=JSONObject().put("account",account).put("autoRefresh",autoRefresh)
        token?.let { json.put("token",it) }
        password?.let { json.put("password",it) }
        val bytes=c.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("iv",Base64.encodeToString(c.iv,Base64.NO_WRAP))
            .putString("session",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit())
    }
    fun read(account:String):MobileStoredSession? {
        val bytes=prefs.getString("session",null)?:return null
        val iv=prefs.getString("iv",null)?:return null
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)))
        val j=JSONObject(String(c.doFinal(Base64.decode(bytes,Base64.NO_WRAP)),Charsets.UTF_8))
        if(j.text("account")!=account) { clear();return null }
        return MobileStoredSession(j.text("token").takeIf(::validMobileToken),j.text("password").takeIf { it.isNotEmpty() && it.length<=1024 },j.optBoolean("autoRefresh",true))
    }
    fun clear() { check(prefs.edit().clear().commit()) }
}

/** Account-bound session. Password is stored only after explicit opt-in and successful login. */
internal class MobileAcademicRepository(context:Context,private val scope:CoroutineScope) {
    private val store=MobileTokenStore(context)
    private val lock=Mutex()
    private var api=MobileAcademic()
    private var job:Job?=null
    private var foregroundJob:Job?=null
    private var generation=0
    private var desiredCampus="shahe"
    private var lastCampusAttempt=""
    private var lastRefresh=0L
    private var savedSecret:String?=null
    private val _state=MutableStateFlow(MobileAcademicState())
    val state=_state.asStateFlow()
    private suspend fun persist(account:String,token:String?,password:String?,auto:Boolean) {
        withContext(Dispatchers.IO) { lock.withLock { store.save(account,token,password,auto) } }
    }
    fun bind(identity:SchoolIdentity?) {
        val account=identity?.takeIf { it.schoolId=="bupt" }?.studentId
        if(account==_state.value.account) return
        ++generation
        val previous=job
        previous?.cancel()
        api.clear();api=MobileAcademic();savedSecret=null;lastCampusAttempt="";lastRefresh=0
        _state.value=MobileAcademicState(account=account)
        if(account==null) return
        execute {
            previous?.join()
            val saved=withContext(Dispatchers.IO) { lock.withLock { store.read(account) } }
            if(saved!=null) {
                savedSecret=saved.password
                saved.token?.let(api::restore)
                _state.value=_state.value.copy(connected=api.connected,savedPassword=saved.password!=null,autoRefresh=saved.autoRefresh)
                if(saved.autoRefresh && (api.connected || savedSecret!=null)) syncAll()
            }
        }
    }
    private fun execute(block:suspend ()->Unit) {
        if(_state.value.busy || _state.value.account==null) return
        val g=generation
        _state.value=_state.value.copy(busy=true,status="刷新中")
        job=scope.launch {
            try { block() }
            catch(e:CancellationException) { throw e }
            catch(_:MobileSessionRejected) {
                if(g==generation) {
                    api.clear()
                    val account=_state.value.account
                    val cleared=try {
                        if(account!=null) persist(account,null,savedSecret,_state.value.autoRefresh)
                        true
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) { false }
                    _state.value=_state.value.copy(connected=false,status=if(cleared) "教务会话已失效，请重新连接" else "会话失效且本机清除失败，请断开连接重试")
                }
            }
            catch(e:Exception) { if(g==generation) _state.value=_state.value.copy(status=mobileErrorStatus(e)) }
            finally {
                if(g==generation) _state.value=_state.value.copy(busy=false,connected=api.connected,activeQueries=emptySet())
            }
        }
    }
    private fun mobileErrorStatus(error:Throwable):String {
        val msg=error.message?.trim().orEmpty()
        return if((error is IllegalStateException || error is IllegalArgumentException) && msg.isNotEmpty() && msg.length<=48) {
            "刷新失败：$msg"
        } else {
            "刷新失败，请检查网络或登录状态"
        }
    }
    private suspend fun loginSaved() {
        val account=_state.value.account ?: throw MobileSessionRejected()
        val secret=savedSecret ?: throw MobileSessionRejected()
        api.clear()
        try { api.connect(account,secret) }
        catch(e:MobileLoginRejected) {
            // Do not keep retrying a rejected password and risk locking the school account.
            savedSecret=null
            persist(account,null,null,_state.value.autoRefresh)
            _state.value=_state.value.copy(savedPassword=false)
            throw MobileSessionRejected()
        }
        try { persist(account,api.sessionToken(),secret,_state.value.autoRefresh) }
        catch(e:CancellationException) { throw e }
        catch(e:Exception) { api.clear();throw e }
        _state.value=_state.value.copy(connected=true)
    }
    private suspend fun <T> authorized(action:suspend ()->T):T {
        if(!api.connected) loginSaved()
        return try { action() }
        catch(e:MobileSessionRejected) {
            api.clear()
            if(savedSecret==null) throw e
            loginSaved()
            action() // at most one re-login and retry per failed request
        }
    }
    fun connect(account:String,password:String,campus:String,savePassword:Boolean=false) {
        if(account!=_state.value.account || _state.value.connected || password.length !in 1..1024) return
        desiredCampus=campus.takeIf { it in setOf("shahe","xitucheng") } ?: "shahe"
        execute {
            api.connect(account,password)
            val secret=password.takeIf { savePassword }
            try { persist(account,api.sessionToken(),secret,_state.value.autoRefresh) }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) { api.clear();throw e }
            savedSecret=secret
            _state.value=_state.value.copy(loginSucceeded=true,savedPassword=savePassword)
            delay(650)
            _state.value=_state.value.copy(loginSucceeded=false,connected=true,savedPassword=savePassword)
            if(_state.value.autoRefresh) syncAll() else _state.value=_state.value.copy(status="连接成功")
        }
    }
    fun savePassword(password:String) {
        val account=_state.value.account ?: return
        if(!_state.value.connected || password.length !in 1..1024) return
        execute {
            // Verify in a separate client; a wrong password must not destroy the working session.
            val candidate=MobileAcademic()
            try {
                candidate.connect(account,password)
                val token=candidate.sessionToken()
                persist(account,token,password,_state.value.autoRefresh)
                api.clear()
                api.restore(token)
                savedSecret=password
                _state.value=_state.value.copy(savedPassword=true,status="密码已加密保存")
            } finally { candidate.clear() }
        }
    }
    fun forgetPassword() {
        val account=_state.value.account ?: return
        execute {
            persist(account,if(api.connected) api.sessionToken() else null,null,_state.value.autoRefresh)
            savedSecret=null
            _state.value=_state.value.copy(savedPassword=false,status="已删除保存的密码")
        }
    }
    fun setAutoRefresh(enabled:Boolean) {
        val account=_state.value.account ?: return
        execute {
            persist(account,if(api.connected) api.sessionToken() else null,savedSecret,enabled)
            _state.value=_state.value.copy(autoRefresh=enabled,status="")
            if(enabled && (api.connected || savedSecret!=null)) syncAll()
        }
    }
    fun foreground(active:Boolean) {
        foregroundJob?.cancel();foregroundJob=null
        if(active) foregroundJob=scope.launch {
            while(isActive) {
                if(_state.value.autoRefresh && !_state.value.busy && (api.connected || savedSecret!=null) &&
                    System.currentTimeMillis()-lastRefresh>=600_000L) refresh(desiredCampus)
                delay(60_000L)
            }
        }
    }
    suspend fun disconnect(clearIdentity:Boolean=false) {
        ++generation
        val previous=job;job=null;previous?.cancel();api.clear();api=MobileAcademic()
        savedSecret=null;lastCampusAttempt="";lastRefresh=0
        val account=if(clearIdentity) null else _state.value.account
        _state.value=MobileAcademicState(account=account,busy=true)
        try {
            previous?.join()
            withContext(Dispatchers.IO) { lock.withLock { store.clear() } }
        } finally { _state.value=_state.value.copy(busy=false) }
    }
    fun requestDisconnect() {
        scope.launch {
            try { disconnect() }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { _state.value=_state.value.copy(status="清除本机会话失败，请重试") }
        }
    }
    fun ensureCampus(campus:String) {
        if(campus !in setOf("shahe","xitucheng")) return
        desiredCampus=campus
        if(_state.value.autoRefresh && _state.value.connected && !_state.value.busy && lastCampusAttempt!=campus) query(MobileQuery.ROOMS,"",campus)
    }
    fun query(kind:MobileQuery,term:String,campus:String) {
        if(!_state.value.connected && savedSecret==null) return
        execute {
            if(kind==MobileQuery.GRADES) _state.value=_state.value.copy(gradeTerm=term)
            if(kind==MobileQuery.EXAMS) _state.value=_state.value.copy(examTerm=term)
            tracked(kind,term,campus)
            _state.value=_state.value.copy(status="刷新完成")
        }
    }
    fun refresh(campus:String) {
        if(!_state.value.connected && savedSecret==null) return
        desiredCampus=campus.takeIf { it in setOf("shahe","xitucheng") } ?: "shahe"
        execute { syncAll() }
    }
    private suspend fun tracked(kind:MobileQuery,term:String,campus:String) {
        val g=generation
        _state.value=_state.value.copy(activeQueries=setOf(kind),completedQueries=_state.value.completedQueries-kind,failedQueries=_state.value.failedQueries-kind)
        try {
            authorized { load(kind,term,campus) }
            if(g==generation) _state.value=_state.value.copy(completedQueries=_state.value.completedQueries+kind)
        } catch(e:CancellationException) { throw e }
        catch(e:Exception) {
            if(g==generation) _state.value=_state.value.copy(failedQueries=_state.value.failedQueries+kind)
            throw e
        } finally { if(g==generation) _state.value=_state.value.copy(activeQueries=emptySet()) }
    }
    private suspend fun syncAll() {
        lastRefresh=System.currentTimeMillis()
        val failed=mutableListOf<String>()
        _state.value=_state.value.copy(completedQueries=emptySet(),failedQueries=emptySet(),status="刷新中")
        if(!api.connected) loginSaved()
        for(kind in listOf(MobileQuery.SCHEDULE,MobileQuery.TERMS,MobileQuery.GRADES,MobileQuery.EXAMS,MobileQuery.ROOMS)) {
            try {
                // Home always receives current-term exams even when another term is selected.
                tracked(kind,"",desiredCampus)
                val selected=when(kind) { MobileQuery.GRADES->_state.value.gradeTerm;MobileQuery.EXAMS->_state.value.examTerm;else->"" }
                if(selected.isNotBlank()) tracked(kind,selected,desiredCampus)
            }
            catch(e:CancellationException) { throw e }
            catch(e:MobileSessionRejected) { throw e }
            catch(_:Exception) { failed.add(kind.label) }
        }
        _state.value=_state.value.copy(status=if(failed.isEmpty()) "刷新完成" else "部分刷新失败："+failed.joinToString("、"))
    }
    private suspend fun load(kind:MobileQuery,term:String,campus:String) {
        when(kind) {
            MobileQuery.SCHEDULE -> {
                val current=api.currentCurriculum()
                val result=MobileAcademicModels.schedule(current,api.query(kind,"",campus))
                _state.value=_state.value.copy(schedule=result)
            }
            MobileQuery.GRADES,MobileQuery.EXAMS -> {
                val semester=term.trim().ifBlank { api.currentTerm() }
                val result=api.query(kind,semester,campus)
                if(kind==MobileQuery.GRADES) {
                    val report=MobileAcademicModels.grades(result,semester,_state.value.grades)
                    val current=if(term.isBlank()) semester else _state.value.currentGradeTerm
                    if(current.isNotBlank()) report.put("currentTerm",current)
                    _state.value=_state.value.copy(grades=report,currentGradeTerm=current)
                }
                else {
                    val report=MobileAcademicModels.exams(result,semester)
                    _state.value=_state.value.copy(exams=if(term.isBlank()) report else _state.value.exams,
                        examReports=_state.value.examReports+(semester to report))
                }
            }
            MobileQuery.ROOMS -> {
                lastCampusAttempt=campus
                val result=MobileAcademicModels.rooms(api.query(kind,"",campus),campus)
                _state.value=_state.value.copy(rooms=_state.value.rooms+(campus to result))
            }
            MobileQuery.TERMS -> _state.value=_state.value.copy(terms=MobileAcademicModels.terms(api.query(kind,"",campus)))
        }
    }
}

/** Live projection only. Legacy archives are a separate, explicit view in CampusBusinessPolicy. */
internal fun scopedAcademicData(mobile:MobileAcademicState,schoolId:String,identity:SchoolIdentity?,campus:String):JSONObject {
    if(schoolId!="bupt" || identity?.schoolId!="bupt" || mobile.account!=identity.studentId || !mobile.connected) return JSONObject()
    return JSONObject().apply {
        mobile.schedule?.let { put("academicSchedule",it) }
        mobile.grades?.let { put("gradeSnapshot",it) }
        mobile.exams?.let { put("examSnapshot",it) }
        mobile.rooms[campus]?.let { room -> put("classroomSnapshots",JSONArray(listOf(room))) }
    }
}
