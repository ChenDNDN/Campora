package com.campus.assistant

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

internal data class MobileAcademicState(
    val account:String?=null,val connected:Boolean=false,val busy:Boolean=false,val status:String="",
    val schedule:JSONObject?=null,val grades:JSONObject?=null,val exams:JSONObject?=null,
    val rooms:Map<String,JSONObject> = emptyMap(),val terms:List<String> = emptyList()
)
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
    fun save(account:String,token:String) {
        require(validMobileToken(token))
        val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key())
        val bytes=c.doFinal(JSONObject().put("account",account).put("token",token).toString().toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("iv",Base64.encodeToString(c.iv,Base64.NO_WRAP))
            .putString("session",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit())
    }
    fun read(account:String):String? {
        val bytes=prefs.getString("session",null)?:return null
        val iv=prefs.getString("iv",null)?:return null
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)))
        val j=JSONObject(String(c.doFinal(Base64.decode(bytes,Base64.NO_WRAP)),Charsets.UTF_8))
        if(j.text("account")!=account) { clear();return null }
        return j.text("token").takeIf(::validMobileToken)
    }
    fun clear() { check(prefs.edit().clear().commit()) }
}

/** ViewModel-owned session, isolated by verified BUPT identity. No passwords or query data on disk. */
internal class MobileAcademicRepository(context:Context,private val scope:CoroutineScope) {
    private val store=MobileTokenStore(context)
    private val lock=Mutex()
    private var api=MobileAcademic()
    private var job:Job?=null
    private var generation=0
    private var desiredCampus="shahe"
    private var lastCampusAttempt=""
    private val _state=MutableStateFlow(MobileAcademicState())
    val state=_state.asStateFlow()
    fun bind(identity:SchoolIdentity?) {
        val account=identity?.takeIf { it.schoolId=="bupt" }?.studentId
        if(account==_state.value.account) return
        ++generation;job?.cancel();api.clear();api=MobileAcademic();lastCampusAttempt=""
        _state.value=MobileAcademicState(account=account)
        if(account==null) return
        execute {
            val token=withContext(Dispatchers.IO) { lock.withLock { store.read(account) } }
            if(token!=null) {
                api.restore(token);_state.value=_state.value.copy(connected=true)
                syncAll()
            }
        }
    }
    private fun execute(block:suspend ()->Unit) {
        if(_state.value.busy || _state.value.account==null) return
        val g=generation;_state.value=_state.value.copy(busy=true,status="")
        job=scope.launch {
            try { block() }
            catch(e:CancellationException) { throw e }
            catch(_:MobileSessionRejected) {
                if(g==generation) {
                    api.clear()
                    withContext(Dispatchers.IO) { lock.withLock { store.clear() } }
                    _state.value=MobileAcademicState(account=_state.value.account,status="教务会话已失效，请重新连接")
                }
            }
            catch(_:Exception) { if(g==generation) _state.value=_state.value.copy(status="教务操作未完成，请检查网络、登录状态或稍后重试") }
            finally {
                if(g==generation) _state.value=_state.value.copy(busy=false,connected=api.connected)
            }
        }
    }
    fun connect(account:String,password:String,campus:String) {
        if(account!=_state.value.account || _state.value.connected) return
        desiredCampus=campus.takeIf { it in setOf("shahe","xitucheng") } ?: "shahe"
        execute {
            api.connect(account,password)
            val token=api.sessionToken()
            try { withContext(Dispatchers.IO) { lock.withLock { store.save(account,token) } } }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) { api.clear();throw e }
            _state.value=_state.value.copy(connected=true)
            syncAll()
        }
    }
    suspend fun disconnect(clearIdentity:Boolean=false) {
        ++generation
        val previous=job;job=null;previous?.cancel();api.clear();api=MobileAcademic()
        lastCampusAttempt=""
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
        if(_state.value.connected && !_state.value.busy && lastCampusAttempt!=campus) {
            execute { load(MobileQuery.ROOMS,"",campus);_state.value=_state.value.copy(status="空闲教室已更新") }
        }
    }
    fun query(kind:MobileQuery,term:String,campus:String) {
        if(!_state.value.connected) return
        execute { load(kind,term,campus);_state.value=_state.value.copy(status=kind.label+"已更新至对应页面") }
    }
    fun refresh(campus:String) {
        if(!_state.value.connected) return
        desiredCampus=campus.takeIf { it in setOf("shahe","xitucheng") } ?: "shahe"
        execute { syncAll() }
    }
    private suspend fun syncAll() {
        val failed=mutableListOf<String>()
        for(kind in listOf(MobileQuery.SCHEDULE,MobileQuery.TERMS,MobileQuery.GRADES,MobileQuery.EXAMS,MobileQuery.ROOMS)) {
            try { load(kind,"",desiredCampus) }
            catch(e:CancellationException) { throw e }
            catch(e:MobileSessionRejected) { throw e }
            catch(_:Exception) { failed.add(kind.label) }
        }
        _state.value=_state.value.copy(status=if(failed.isEmpty()) "移动教务已连接，数据已同步" else "移动教务已连接，部分查询失败："+failed.joinToString("、"))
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
                if(kind==MobileQuery.GRADES) _state.value=_state.value.copy(grades=MobileAcademicModels.grades(result,semester,_state.value.grades))
                else _state.value=_state.value.copy(exams=MobileAcademicModels.exams(result,semester))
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

/** Leave imported backups intact. Live query snapshots exist only in this verified account's memory. */
internal fun mergeMobileData(backup:JSONObject,mobile:MobileAcademicState,schoolId:String,identity:SchoolIdentity?,campus:String):JSONObject {
    if(schoolId!="bupt" || identity?.schoolId!="bupt" || mobile.account!=identity.studentId || !mobile.connected) return backup
    return JSONObject(backup.toString()).apply {
        mobile.schedule?.let { put("academicSchedule",it);remove("academicDeletions") }
        mobile.grades?.let { put("gradeSnapshot",it) }
        mobile.exams?.let { put("examSnapshot",it) }
        mobile.rooms[campus]?.let { room ->
            put("classroomSnapshots",JSONArray(listOf(room)+backup.optJSONArray("classroomSnapshots").objects().filter { it.text("campus")!=campus }))
        }
    }
}
