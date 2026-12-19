package cn.campora.app.data

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.campora.app.school.bupt.*
import cn.campora.app.school.tust.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import cn.campora.app.design.*
import cn.campora.app.feature.academic.*
import cn.campora.app.feature.home.*
import cn.campora.app.motion.*
import cn.campora.app.reminder.*
import cn.campora.app.school.*

class CampusViewModel(app: Application): AndroidViewModel(app) {
    private val repo = CampusRepository(app)
    internal val reminders=ReminderCoordinator(app,viewModelScope)
    internal val cloud=CamporaCloudRepository(viewModelScope, context = app)
    internal val qqAccount=QqAccountRepository(app,viewModelScope)
    internal val mobileAcademic=MobileAcademicRepository(app,viewModelScope)
    internal val buptUcloud=BuptUcloudRepository(app,viewModelScope)
    internal val downloads=CampusDownloadsRepository(app,viewModelScope)
    internal fun currentTeachingSession():TeachingSession?=teachingCoordinator.currentSession
    val data = repo.data
    private val schoolStore=SchoolIdentityStore(app)
    private val _schoolIdentity=MutableStateFlow<SchoolIdentity?>(null)
    internal val schoolIdentity=_schoolIdentity.asStateFlow()
    private val _schoolBusy=MutableStateFlow(false)
    internal val schoolBusy=_schoolBusy.asStateFlow()
    private val _schoolLoginSucceeded=MutableStateFlow(false)
    internal val schoolLoginSucceeded=_schoolLoginSucceeded.asStateFlow()
    private val _schoolStatus=MutableStateFlow("")
    internal val schoolStatus=_schoolStatus.asStateFlow()
    private var schoolGeneration=0
    private val _schoolSsoCookies=MutableStateFlow<List<PersistedSsoCookie>>(emptyList())
    internal val schoolSsoCookies=_schoolSsoCookies.asStateFlow()
    private val _schoolSavedPassword=MutableStateFlow(false)
    internal val schoolSavedPassword=_schoolSavedPassword.asStateFlow()
    private var schoolForegroundJob:kotlinx.coroutines.Job?=null
    private val schoolContextReady=MutableStateFlow(false)
    private val _schoolSessionState=MutableStateFlow("未认证")
    internal val schoolSessionState=_schoolSessionState.asStateFlow()
    private val schoolFlow=SchoolLoginFlow()
    private val teachingCoordinator:TeachingSessionCoordinator=TeachingSessionCoordinator(
        configured={ true },
        currentIdentity={ _schoolIdentity.value },
        currentGeneration={ schoolGeneration },
        currentSsoCookies={ _schoolSsoCookies.value },
        refreshWithSession={ existing ->
            if(TeachingCloud.configured && existing.refresh.isNotBlank()) TeachingCloud.refresh(existing) else null
        },
        mintFromCookies={ cookies ->
            val oauth=if(TeachingCloud.configured) schoolFlow.mintFromSavedCookies(cookies) else null
            if(oauth!=null) {
                TeachingAuthOutcome(oauth.identity,oauth.session,oauth.ssoCookies)
            } else {
                val id=_schoolIdentity.value?.takeIf { it.schoolId=="bupt" }
                val bridged=if(id!=null) BuptWebSessionBridge.mintUcloudSessionViaWebView(app,id,cookies) else null
                if(id!=null && bridged!=null) TeachingAuthOutcome(id,bridged,cookies) else null
            }
        },
        readSavedPassword={ studentId -> withContext(Dispatchers.IO) { schoolStore.readAuthPassword("bupt",studentId) } },
        loginWithPassword={ studentId,pwd ->
            schoolFlow.prepare()
            schoolFlow.login(studentId,pwd).let { TeachingAuthOutcome(it.identity,it.session,it.ssoCookies) }
        },
        persistSession={ identity,session,cookies ->
            withContext(Dispatchers.IO) { schoolStore.save(identity,session,cookies) }
        },
        onSessionUpdated={ updated,newCookies,label ->
            if(newCookies!=null) {
                _schoolSsoCookies.value=newCookies
                BuptWebSessionBridge.syncCookies(newCookies)
            }
            updated?.let { _schoolIdentity.value=it.identity }
            buptUcloud.updateSession(updated)
            label?.let { _schoolSessionState.value=it }
        }
    )
    private val tustFlow=TustLogin(app)
    private val _tustSms=MutableStateFlow(false)
    internal val tustSms=_tustSms.asStateFlow()
    private val _tustMethod=MutableStateFlow<TustMethod?>(null)
    internal val tustMethod=_tustMethod.asStateFlow()
    internal fun cancelTustChallenge() {
        if(_schoolBusy.value) return
        tustFlow.clear();_tustSms.value=false;_tustMethod.value=null;_schoolStatus.value=""
    }
    init {
        cloud.refreshStartup()
        viewModelScope.launch {
            val generation=schoolGeneration
            val restored=withContext(Dispatchers.IO) { runCatching {
                val stored=schoolStore.read()
                if(stored!=null && generation==schoolGeneration) repo.migrateVerifiedSchool(stored.schoolId)
                val school=repo.school.first()
                if(stored?.schoolId==school.id) {
                    val session=schoolStore.readSession()
                    val cookies=schoolStore.readSsoCookies(school.id)
                    val hasPwd=schoolStore.hasSavedAuthPassword(school.id,stored.studentId)
                    Triple(stored to session,cookies,hasPwd)
                } else null
            }.getOrNull() }
            if(generation==schoolGeneration) {
                val id=restored?.first?.first
                val session=restored?.first?.second
                val cookies=restored?.second.orEmpty()
                val hasPwd=restored?.third==true
                _schoolIdentity.value=id
                _schoolSsoCookies.value=cookies
                _schoolSavedPassword.value=hasPwd
                mobileAcademic.bind(id)
                teachingCoordinator.setSession(session)
                if(id?.schoolId=="bupt" && cookies.isNotEmpty()) {
                    BuptWebSessionBridge.syncCookies(cookies)
                }
                _schoolSessionState.value=when {
                    id==null -> "未认证"
                    session!=null -> "教学云会话已恢复"
                    cookies.isNotEmpty() -> "CAS 单点会话已保存"
                    else -> "身份已记录"
                }
                if(id?.schoolId=="bupt") {
                    buptUcloud.bind(id,session,autoSync=(session!=null || cookies.isNotEmpty()),onRefreshSession=::ensureFreshTeachingSession)
                }
                if(teachingCoordinator.currentSession!=null) refreshSchoolSession()
            }
            schoolContextReady.value=true
        }
    }
    internal fun submitSchoolLogin(username:String,password:String,rememberPassword:Boolean=false) {
        if(_schoolBusy.value || !CampusSchools.isSelected(selectedSchool.value.id) || username.isBlank() || password.isEmpty()) return
        if(selectedSchool.value.id=="tust") {
            launchTust { tustFlow.start(username,password) }
            return
        }
        _schoolBusy.value=true
        _schoolStatus.value=""
        val gen=++schoolGeneration
        viewModelScope.launch {
            try {
                schoolFlow.prepare()
                val outcome=schoolFlow.login(username,password)
                val identity=outcome.identity
                val session=outcome.session
                val ssoCookies=outcome.ssoCookies
                if(gen!=schoolGeneration) return@launch
                try {
                    withContext(Dispatchers.IO) {
                        schoolStore.save(identity,session,ssoCookies)
                        if(rememberPassword) schoolStore.saveAuthPassword("bupt",identity.studentId,password)
                        else schoolStore.clearAuthPassword()
                    }
                }
                catch(e:kotlinx.coroutines.CancellationException) { throw e }
                catch(_:Exception) { throw SchoolLoginException("APP-STORE-01：身份已返回，但本机加密存储失败。") }
                if(gen!=schoolGeneration) return@launch
                teachingCoordinator.setSession(session)
                _schoolSsoCookies.value=ssoCookies
                _schoolSavedPassword.value=rememberPassword
                if(ssoCookies.isNotEmpty()) BuptWebSessionBridge.syncCookies(ssoCookies)
                // Only acknowledge success after the school response and encrypted save.
                _schoolLoginSucceeded.value=true
                kotlinx.coroutines.delay(650)
                if(gen!=schoolGeneration) return@launch
                _schoolIdentity.value=identity
                mobileAcademic.bind(identity)
                buptUcloud.bind(identity,session,autoSync=(session!=null || ssoCookies.isNotEmpty()),onRefreshSession=::ensureFreshTeachingSession)
                _schoolSessionState.value=when {
                    session!=null -> "教学云会话已获取"
                    ssoCookies.isNotEmpty() -> "CAS 单点会话已保存"
                    else -> "学校身份已校验"
                }
                _schoolStatus.value=""
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:SchoolLoginException) { _schoolStatus.value=canonicalSchoolMessage(e.friendly) }
            catch(e:Exception) { _schoolStatus.value=schoolNetworkMessage("BUPT-NET",e) }
            finally { _schoolLoginSucceeded.value=false;schoolFlow.clear();_schoolBusy.value=false }
        }
    }
    internal fun saveSchoolAuthPassword(password:String) {
        val current=_schoolIdentity.value ?: return
        if(_schoolBusy.value || current.schoolId!="bupt" || password.isEmpty()) return
        _schoolBusy.value=true
        _schoolStatus.value=""
        viewModelScope.launch {
            try {
                schoolFlow.prepare()
                val outcome=schoolFlow.login(current.studentId,password)
                withContext(Dispatchers.IO) {
                    schoolStore.save(outcome.identity,outcome.session,outcome.ssoCookies)
                    schoolStore.saveAuthPassword("bupt",outcome.identity.studentId,password)
                }
                teachingCoordinator.setSession(outcome.session)
                _schoolSsoCookies.value=outcome.ssoCookies
                _schoolSavedPassword.value=true
                if(outcome.ssoCookies.isNotEmpty()) BuptWebSessionBridge.syncCookies(outcome.ssoCookies)
                buptUcloud.updateSession(outcome.session)
                buptUcloud.sync(::ensureFreshTeachingSession)
                _schoolSessionState.value=if(outcome.session!=null) "教学云会话已获取" else if(outcome.ssoCookies.isNotEmpty()) "CAS 单点会话已保存" else "学校身份已校验"
                _schoolStatus.value="已加密保存统一认证密码。"
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:SchoolLoginException) { _schoolStatus.value=canonicalSchoolMessage(e.friendly) }
            catch(e:Exception) { _schoolStatus.value=schoolNetworkMessage("BUPT-NET",e) }
            finally { schoolFlow.clear();_schoolBusy.value=false }
        }
    }
    internal fun forgetSchoolAuthPassword() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { schoolStore.clearAuthPassword() } }
            _schoolSavedPassword.value=false
        }
    }
    internal fun syncBuptUcloud() {
        if(_schoolIdentity.value?.schoolId!="bupt") return
        buptUcloud.sync(::ensureFreshTeachingSession)
    }
    internal fun loadBuptAssignmentDetail(assignmentId:String) {
        if(_schoolIdentity.value?.schoolId!="bupt") return
        buptUcloud.loadDetail(assignmentId,::ensureFreshTeachingSession)
    }
    internal fun captureBuptUcloudCookies(token:String,userId:String) {
        val id=_schoolIdentity.value?.takeIf { it.schoolId=="bupt" } ?: return
        val session=BuptWebSessionBridge.sessionFromUcloudCookies(id,token,userId) ?: return
        val existing=teachingCoordinator.currentSession
        if(existing?.access==session.access && existing.userId==session.userId) return
        val gen=schoolGeneration
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { schoolStore.save(id,session,null) } }
            if(gen==schoolGeneration && _schoolIdentity.value?.studentId==id.studentId) {
                teachingCoordinator.setSession(session)
                buptUcloud.updateSession(session)
                _schoolSessionState.value="教学云会话已获取"
                buptUcloud.sync(::ensureFreshTeachingSession)
            }
        }
    }
    private suspend fun ensureFreshTeachingSession(
        forceRefresh:Boolean=false,
        rejectedAccessToken:String?=null
    ):TeachingSession? {
        if(forceRefresh && rejectedAccessToken!=null) {
            BuptWebSessionBridge.clearUcloudCookies()
        }
        return teachingCoordinator.ensureFreshSession(forceRefresh,rejectedAccessToken)
    }
    internal fun submitTustSms(code:String) {
        if(selectedSchool.value.id!="tust" || !_tustSms.value || _tustMethod.value?.validCode(code)!=true) return
        launchTust { tustFlow.complete(code) }
    }
    internal fun sendTustSms() {
        if(_schoolBusy.value || !_tustSms.value || selectedSchool.value.id!="tust") return
        _schoolBusy.value=true
        viewModelScope.launch {
            try { tustFlow.sendSms();_schoolStatus.value="验证码已发送，请查看对应验证渠道。" }
            catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:SchoolLoginException) { _schoolStatus.value=canonicalSchoolMessage(e.friendly) }
            catch(e:Exception) { _schoolStatus.value=schoolNetworkMessage("TUST-SMS",e) }
            finally { _schoolBusy.value=false }
        }
    }
    private fun launchTust(action:suspend ()->SchoolIdentity?) {
        if(_schoolBusy.value) return
        _schoolBusy.value=true;_schoolStatus.value=""
        val generation=++schoolGeneration
        viewModelScope.launch {
            try {
                val identity=action()
                if(generation!=schoolGeneration || selectedSchool.value.id!="tust") return@launch
                if(identity==null) {
                    _tustMethod.value=tustFlow.method
                    _tustSms.value=true;_schoolStatus.value=""
                } else {
                    try { withContext(Dispatchers.IO) { schoolStore.save(identity) } }
                    catch(e:kotlinx.coroutines.CancellationException) { throw e }
                    catch(_:Exception) { throw SchoolLoginException("APP-STORE-01：身份已返回，但本机加密存储失败。") }
                    teachingCoordinator.setSession(null);buptUcloud.updateSession(null);_tustSms.value=false;_tustMethod.value=null
                    _schoolLoginSucceeded.value=true
                    kotlinx.coroutines.delay(650)
                    _schoolIdentity.value=identity
                    mobileAcademic.bind(identity)
                    _schoolSessionState.value="学校身份已校验";_schoolStatus.value=""
                    tustFlow.clear()
                }
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:SchoolLoginException) {
                _schoolStatus.value=canonicalSchoolMessage(e.friendly)
                if(tustFlow.method==null) { _tustSms.value=false;_tustMethod.value=null }
            }
            catch(e:Exception) { _schoolStatus.value=schoolNetworkMessage("TUST-NET",e) }
            finally { _schoolLoginSucceeded.value=false;_schoolBusy.value=false }
        }
    }
    internal fun schoolForeground(active:Boolean) {
        mobileAcademic.foreground(active)
        schoolForegroundJob?.cancel()
        schoolForegroundJob=null
        if(active) schoolForegroundJob=viewModelScope.launch {
            while(true) {
                val session=teachingCoordinator.currentSession
                if(session!=null && !_schoolBusy.value &&
                    shouldRefreshTeachingSession(session.expiresAt,System.currentTimeMillis())) {
                    refreshSchoolSession()
                }
                kotlinx.coroutines.delay(60_000L)
            }
        }
    }
    internal fun refreshSchoolSession() {
        val session=teachingCoordinator.currentSession?:return
        if(_schoolBusy.value) return
        val gen=schoolGeneration
        val studentId=session.identity.studentId
        _schoolBusy.value=true
        viewModelScope.launch {
            try {
                when(teachingCoordinator.refreshExplicitly()) {
                    is RefreshSchoolSessionOutcome.Refreshed,
                    is RefreshSchoolSessionOutcome.Recovered -> {
                        if(gen==schoolGeneration && _schoolIdentity.value?.studentId==studentId) {
                            _schoolStatus.value="学校会话刷新成功。"
                        }
                    }
                    RefreshSchoolSessionOutcome.Expired -> {
                        if(gen==schoolGeneration && _schoolIdentity.value?.studentId==studentId) {
                            _schoolStatus.value="请重新登录。"
                        }
                    }
                    RefreshSchoolSessionOutcome.NetworkError -> {
                        if(gen==schoolGeneration && _schoolIdentity.value?.studentId==studentId) {
                            _schoolSessionState.value="在线状态待确认"
                            _schoolStatus.value="无法确认在线会话，本机身份记录仍保留。"
                        }
                    }
                    RefreshSchoolSessionOutcome.Ignored -> Unit
                }
            } finally { _schoolBusy.value=false }
        }
    }
    internal fun beginSchoolAuth(renew:Boolean=false,launchBrowser:(String)->Unit) {
        if(selectedSchool.value.id!="bupt") return
        if(!SchoolCas.configured) {
            _schoolStatus.value="尚未配置学校批准的 Campora 回调地址。"
            return
        }
        if(_schoolBusy.value) return
        viewModelScope.launch {
            try {
                val state=withContext(Dispatchers.IO) { schoolStore.begin() }
                _schoolStatus.value="请在学校官方页面完成认证，返回应用后校验身份。"
                launchBrowser(SchoolCas.loginUrl(state,renew))
            } catch(_:Exception) { _schoolStatus.value="无法发起认证，请重试。" }
        }
    }
    internal fun acceptSchoolCallback(uri:Uri) {
        if(selectedSchool.value.id!="bupt" || !SchoolCas.matchesCallback(uri) || _schoolBusy.value) return
        val state=uri.getQueryParameters("state").singleOrNull()?:return
        val ticket=uri.getQueryParameters("ticket").singleOrNull()?:return
        _schoolBusy.value=true
        val generation=++schoolGeneration
        viewModelScope.launch {
            try {
                val accepted=withContext(Dispatchers.IO) { schoolStore.consume(state) }
                if(!accepted) { _schoolStatus.value="认证请求已过期或不匹配，请重新认证。";return@launch }
                val identity=SchoolCas.validate(ticket,state)
                if(generation!=schoolGeneration) return@launch
                withContext(Dispatchers.IO) { schoolStore.save(identity) }
                if(generation==schoolGeneration) {
                    _schoolIdentity.value=identity
                    mobileAcademic.bind(identity)
                    teachingCoordinator.setSession(null)
                    buptUcloud.updateSession(null)
                    _schoolSessionState.value="学校身份已校验"
                    _schoolStatus.value="学校身份校验成功。"
                }
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:SchoolLoginException) { _schoolStatus.value=canonicalSchoolMessage(e.friendly) }
            catch(e:Exception) { _schoolStatus.value=schoolNetworkMessage("BUPT-CAS-NET",e) }
            finally { _schoolBusy.value=false }
        }
    }
    internal fun forgetSchoolIdentity() {
        if(_schoolBusy.value) return
        ++schoolGeneration
        viewModelScope.launch {
            _schoolBusy.value=true
            try {
                mobileAcademic.disconnect(clearIdentity=true)
                buptUcloud.clear()
                BuptWebSessionBridge.clearAll()
                withContext(Dispatchers.IO) { schoolStore.clear() }
                _schoolIdentity.value=null
                _schoolSsoCookies.value=emptyList()
                _schoolSavedPassword.value=false
                teachingCoordinator.setSession(null);schoolFlow.clear();tustFlow.clear();_tustSms.value=false;_tustMethod.value=null
                _schoolSessionState.value="未认证"
                _schoolStatus.value=""
            } catch(_:Exception) { _schoolStatus.value="清除失败，请重试。" }
            finally { _schoolBusy.value=false }
        }
    }
    internal val pageScrollMemory=PageScrollMemory()
    internal val selectedSchool=repo.school.stateIn(viewModelScope,SharingStarted.Eagerly,CampusSchools.none)
    internal fun selectSchool(id:String,confirmed:Boolean=false,onDone:()->Unit={}) {
        if(_schoolBusy.value || CampusSchools.find(id)==null) return
        val current=selectedSchool.value.id
        if(id==current) { onDone();return }
        if(!canSwitchSchool(current,id,_schoolIdentity.value!=null,confirmed)) return
        ++schoolGeneration
        _schoolBusy.value=true
        viewModelScope.launch {
            try {
                // Fail closed: clear old identity before persisting a different provider.
                mobileAcademic.disconnect(clearIdentity=true)
                buptUcloud.clear()
                BuptWebSessionBridge.clearAll()
                withContext(Dispatchers.IO) { schoolStore.clear() }
                _schoolSsoCookies.value=emptyList()
                _schoolSavedPassword.value=false
                teachingCoordinator.setSession(null);schoolFlow.clear();tustFlow.clear();_tustSms.value=false;_tustMethod.value=null;_schoolIdentity.value=null
                _schoolSessionState.value="未认证";_schoolStatus.value=""
                repo.setSchool(id)
                onDone()
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(_:Exception) { _schoolStatus.value="切换学校失败，请重试。" }
            finally { _schoolBusy.value=false }
        }
    }
    val theme: StateFlow<String?> = repo.theme.stateIn(viewModelScope,SharingStarted.Eagerly,null)
    val campus = repo.campus.map { pref -> pref.takeIf { it in setOf("shahe","xitucheng") } ?: "shahe" }
        .stateIn(viewModelScope,SharingStarted.Eagerly,"shahe")
    // Keep legacy BUPT business data and preferences isolated from TUST.
    internal val schoolCampus=combine(selectedSchool,campus,repo.tustCampus) { school,buptCampus,tustCampus ->
        CampusSchools.selectedCampus(school,if(school.id=="tust") tustCampus else buptCampus)
    }.stateIn(viewModelScope,SharingStarted.Eagerly,"")
    internal val businessContext=combine(repo.school,schoolCampus,schoolIdentity,qqAccount.state,mobileAcademic.state) {
        school,campus,identity,qq,mobile ->
        CampusBusinessContext.resolve(school,campus,identity,qq.profile!=null,"身份已记录",mobile)
    }.combine(buptUcloud.state) { context,ucloud ->
        val scopedUcloud=if(context.school.id=="bupt" && context.identity!=null && ucloud.account==context.identity.studentId) ucloud else BuptUcloudState()
        context.copy(ucloud=scopedUcloud)
    }.combine(schoolSessionState) { context,label ->
        context.copy(schoolSessionLabel=if(context.identity==null) "未认证" else label)
    }.combine(schoolContextReady) { context,ready ->
        context.copy(ready=ready)
    }.stateIn(viewModelScope,SharingStarted.Eagerly,
        CampusBusinessContext.resolve(CampusSchools.none,"",null,false,"未认证",MobileAcademicState()).copy(ready=false))
    internal val designTheme:StateFlow<CampusDesignTheme?> = repo.designTheme.stateIn(viewModelScope,SharingStarted.Eagerly,null)
    internal fun setDesignTheme(value:CampusDesignTheme,onSaved:()->Unit,onFailure:()->Unit) {
        viewModelScope.launch {
            try { repo.setDesignTheme(value); onSaved() }
            catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:Exception) { _message.value="切换标签栏失败，请重试"; onFailure() }
        }
    }
    val haptics = repo.haptics.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),true)
    fun haptics(value:Boolean) = run { repo.setHaptics(value) }
    val appIcon = repo.appIcon.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),AppIconOption.DARK)
    internal val dailyChannels = repo.dailyChannels.stateIn(viewModelScope,SharingStarted.Eagerly,dailyDestinations)
    internal fun setDailyChannels(channels:List<DailyDestination>) = run { repo.setDailyChannels(channels) }
    internal val accountOnboardingSeen:StateFlow<Boolean?> = repo.accountOnboardingSeen.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        if(repo.isOnboardingSeenSync()) true else null
    )
    internal fun markAccountOnboardingSeen() {
        repo.markAccountOnboardingSeenSync()
        run { repo.markAccountOnboardingSeen() }
    }
    private val _reference = MutableStateFlow(JSONObject()); val reference = _reference.asStateFlow()
    private val _message = MutableStateFlow(""); val message = _message.asStateFlow()
    private val _pending = MutableStateFlow<JSONObject?>(null); val pending = _pending.asStateFlow()
    init {
        run { _reference.value = repo.reference() }
        run { repo.load() }
    }
    private fun run(action:suspend () -> Unit) { viewModelScope.launch { try { action() } catch(e:kotlinx.coroutines.CancellationException) { throw e } catch(e:Exception) { _message.value = "操作失败：${e.message ?: "数据无效"}" } } }
    fun theme(value:String) = run { repo.setTheme(value) }
    fun campus(value:String) = run {
        val school=selectedSchool.value
        require(CampusSchools.availableCampuses(school.id)
            .any { it.first==value }) { "请先选择学校及对应校区" }
        if(school.id=="tust") repo.setTustCampus(value) else repo.setCampus(value)
    }
    fun appIcon(value:AppIconOption,onSaved:()->Unit={},onFailure:()->Unit={}) {
        viewModelScope.launch {
            try {
                // Persist before staging the alias or closing the task.
                repo.setAppIcon(value)
                AppIconSwitcher.stage(value)
                onSaved()
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:Exception) {
                _message.value="更换应用图标失败：${e.message ?: "无法保存设置"}"
                onFailure()
            }
        }
    }
    fun import(uri:Uri) = run { _pending.value = repo.readImport(uri) }
    fun cancelImport() { _pending.value = null }
    fun confirmImport() = run { _pending.value?.let { repo.replace(it); _pending.value = null; _message.value = "已导入离线备份，请在功能中单独查看" } }
    internal fun prepareExport(archive: Boolean = false): Boolean {
        val payload = CampusBackupBuilder.build(businessContext.value, repo.data.value, archive)
        if (!CampusBackupBuilder.hasExportableContent(payload)) {
            _message.value = "当前没有可导出的课表、成绩、考试或作业数据"
            return false
        }
        return true
    }
    fun export(uri: Uri, archive: Boolean = false) = run {
        val payload = CampusBackupBuilder.build(businessContext.value, repo.data.value, archive)
        repo.export(uri, payload)
        _message.value = "备份已导出"
    }
    fun clearMessage() { _message.value = "" }
}