package cn.campora.app.data

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.campora.app.school.bupt.*
import cn.campora.app.school.tust.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime
import cn.campora.app.BuildConfig
import cn.campora.app.design.*
import cn.campora.app.feature.academic.*
import cn.campora.app.feature.home.*
import cn.campora.app.motion.*
import cn.campora.app.reminder.*
import cn.campora.app.school.*

private const val CURRENT_BACKUP_APP_ID = "cn.campora.app"

/** Drop just the obsolete override, including an explicit false, on first settings read. */
internal object GlassSettingsMigration : DataMigration<Preferences> {
    private val obsoleteKey = booleanPreferencesKey("liquid_glass_reduce_transparency")

    override suspend fun shouldMigrate(currentData: Preferences) = obsoleteKey in currentData

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply { remove(obsoleteKey) }.toPreferences()

    override suspend fun cleanUp() = Unit
}

private val Context.settings by preferencesDataStore(
    name = "campus_settings",
    produceMigrations = { listOf(GlassSettingsMigration) }
)
private const val LIMIT = 2 * 1024 * 1024
fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray?.ints(): List<Int> = if (this == null) emptyList() else (0 until length()).map { getInt(it) }
fun JSONObject.text(key: String): String = optString(key, "").takeUnless { it == "null" }.orEmpty()

object BackupCodec {
    // Validate the current Campora backup identity and schema; preserve unknown fields.
    fun decode(bytes: ByteArray): JSONObject {
        require(bytes.size <= LIMIT) { "备份超过 2 MB" }
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        require(root.optString("app") == CURRENT_BACKUP_APP_ID && root.optInt("schemaVersion") == 1) { "不支持的备份格式" }
        val data = root.getJSONObject("data")
        fun array(parent: JSONObject, key: String, max: Int): JSONArray {
            if (parent.isNull(key)) return JSONArray()
            return parent.getJSONArray(key).also { require(it.length() <= max) { "$key 数量超过限制" } }
        }
        listOf("tasks", "materials", "reservations", "posts", "favorites").forEach { array(data, it, 1000) }
        require(data.isNull("academicSchedule") || data.optJSONObject("academicSchedule") != null)
        data.optJSONObject("academicSchedule")?.let { s ->
            require(s.text("source") == "bupt-undergraduate" && s.optInt("schemaVersion") == 1)
            val start = LocalDate.parse(s.getString("termStart")); val total = s.getInt("weeks")
            AcademicLogic.week(start, start, total)
            val seen = mutableSetOf<String>()
            array(s,"courses",500).also { a -> require(a.objects().size == a.length()) }.objects().forEach { c ->
                require(c.text("source") == "official" && c.text("name").isNotBlank() && c.text("id").isNotBlank() && seen.add(c.text("id")))
                require(c.getInt("day") in 1..7 && AcademicLogic.validSlots(c.getInt("startSlot"), c.getInt("endSlot"), c.getString("start"), c.getString("end")))
                require(c.getJSONArray("weeks").ints().let { it.isNotEmpty() && it.all { w -> w in 1..total } })
            }
        }
        listOf("examSnapshot" to "exams", "gradeSnapshot" to "grades", "assignmentSnapshot" to "assignments").forEach { (key,kind) ->
            require(data.isNull(key) || data.optJSONObject(key) != null)
            data.optJSONObject(key)?.let { s ->
                require(s.text("kind") == kind && s.text("source") == if (kind == "assignments") "bupt-ucloud" else "bupt-mobile-$kind")
                require(s.text("accountLabel").matches(Regex("\\*{4}[A-Za-z0-9]{0,4}")))
                OffsetDateTime.parse(s.getString("fetchedAt"))
                if (kind == "grades") array(s,"terms",40).objects().forEach { array(it,"items",500) }
                else array(s,"items",if(kind == "exams") 500 else 1000)
            }
        }
        array(data,"classroomSnapshots",2).objects().forEach { s ->
            require(s.text("source") == "bupt-mobile-classrooms" && s.text("kind") == "rooms" && s.text("campus") in setOf("shahe","xitucheng"))
            LocalDate.parse(s.getString("date")); array(s,"periods",32).objects().forEach { array(it,"rooms",3000) }
        }
        return data
    }
    fun encode(data: JSONObject): ByteArray = JSONObject().put("app","cn.campora.app").put("schemaVersion",1)
        .put("version",BuildConfig.VERSION_NAME).put("exportedAt",OffsetDateTime.now().toString()).put("data",data).toString(2).toByteArray(Charsets.UTF_8)

    fun encodeValidated(data: JSONObject): ByteArray {
        require(CampusBackupBuilder.hasExportableContent(data)) { "当前没有可导出的有效数据，请先同步课表、成绩、考试、作业或导入备份" }
        val bytes = encode(data)
        require(bytes.size <= LIMIT) { "备份超过 2 MB" }
        decode(bytes)
        return bytes
    }
}

/** Builds strictly school/account-isolated, credential-free backup JSON from live or offline sources. */
internal object CampusBackupBuilder {
    private val defaultZone = java.time.ZoneId.of("Asia/Shanghai")
    private val labelPattern = Regex("\\*{4}[A-Za-z0-9]{0,4}")
    private val blockedExactKeys = setOf(
        "mobilelive", "password", "pwd", "savedpassword", "token",
        "accesstoken", "refreshtoken", "cloudtoken", "ssocookies",
        "cookie", "cookies", "authorization", "secret", "privatekey",
        "secretkey", "sessionkey", "aeskey"
    )
    private val listKeys = listOf("tasks", "materials", "reservations", "posts", "favorites")
    private val academicSnapshotKeys = listOf("academicSchedule", "examSnapshot", "gradeSnapshot", "assignmentSnapshot")

    fun maskedAccountLabel(studentId: String): String {
        val suffix = studentId.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }.takeLast(4)
        return "****$suffix"
    }

    private fun isBlockedKey(key: String): Boolean {
        val lower = key.trim().lowercase(java.util.Locale.ROOT)
        return lower in blockedExactKeys ||
            lower.contains("password") ||
            lower.contains("secret") ||
            lower.contains("cookie") ||
            lower.contains("token") ||
            lower.contains("privatekey")
    }

    private fun sanitizeObject(src: JSONObject): JSONObject {
        val out = JSONObject()
        val keys = src.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (isBlockedKey(k)) continue
            out.put(k, sanitizeAny(src.opt(k)))
        }
        return out
    }

    private fun sanitizeArray(src: JSONArray): JSONArray {
        val out = JSONArray()
        for (i in 0 until src.length()) {
            out.put(sanitizeAny(src.opt(i)))
        }
        return out
    }

    private fun sanitizeAny(value: Any?): Any? = when (value) {
        is JSONObject -> sanitizeObject(value)
        is JSONArray -> sanitizeArray(value)
        else -> value
    }

    private fun validFetchedAt(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty() && runCatching { OffsetDateTime.parse(trimmed) }.isSuccess) {
            return trimmed
        }
        return OffsetDateTime.now(defaultZone).toString()
    }

    private fun resolveAccountLabel(rawLabel: String, studentId: String): String {
        if (studentId.isNotBlank()) return maskedAccountLabel(studentId)
        val trimmed = rawLabel.trim()
        return if (trimmed.matches(labelPattern)) trimmed else "****"
    }

    private fun normalizeAcademicSchedule(raw: JSONObject): JSONObject? {
        val clean = sanitizeObject(raw)
        if (clean.optJSONArray("courses")?.length() ?: 0 == 0 &&
            clean.text("termStart").isBlank()
        ) {
            return null
        }
        clean.put("source", "bupt-undergraduate")
        clean.put("schemaVersion", 1)
        return clean
    }

    private fun normalizeLabeledSnapshot(
        key: String,
        kind: String,
        expectedSource: String,
        arrayField: String,
        raw: JSONObject,
        studentId: String
    ): JSONObject? {
        val clean = sanitizeObject(raw)
        clean.put("kind", kind)
        clean.put("source", expectedSource)
        clean.put("accountLabel", resolveAccountLabel(clean.text("accountLabel"), studentId))
        clean.put("fetchedAt", validFetchedAt(clean.text("fetchedAt")))
        if (clean.optJSONArray(arrayField) == null) {
            clean.put(arrayField, JSONArray())
        }
        val arr = clean.optJSONArray(arrayField)
        if (arr == null || arr.length() == 0) return null
        if (key == "gradeSnapshot") {
            val hasItems = arr.objects().any { (it.optJSONArray("items")?.length() ?: 0) > 0 }
            if (!hasItems) return null
        }
        return clean
    }

    private fun normalizeClassrooms(raw: JSONArray): JSONArray? {
        val valid = JSONArray()
        for (i in 0 until raw.length()) {
            if (valid.length() >= 2) break
            val item = raw.optJSONObject(i) ?: continue
            val clean = sanitizeObject(item)
            val campus = clean.text("campus")
            if (campus !in setOf("shahe", "xitucheng")) continue
            if (runCatching { LocalDate.parse(clean.text("date")) }.isFailure) continue
            val periods = clean.optJSONArray("periods") ?: continue
            if (periods.length() == 0) continue
            clean.put("kind", "rooms")
            clean.put("source", "bupt-mobile-classrooms")
            valid.put(clean)
        }
        return valid.takeIf { it.length() > 0 }
    }

    private fun storedBackupBelongsToScope(
        stored: JSONObject,
        identity: SchoolIdentity?,
        archive: Boolean
    ): Boolean {
        if (identity == null) return true
        val expectedLabel = maskedAccountLabel(identity.studentId)
        val labels = listOf("examSnapshot", "gradeSnapshot", "assignmentSnapshot")
            .mapNotNull { stored.optJSONObject(it)?.text("accountLabel")?.takeIf(String::isNotBlank) }
        if (labels.any { it != expectedLabel }) return false
        if (labels.isNotEmpty()) return true
        return archive
    }

    fun hasExportableContent(data: JSONObject): Boolean {
        if ((data.optJSONObject("academicSchedule")?.optJSONArray("courses")?.length() ?: 0) > 0) return true
        if ((data.optJSONObject("examSnapshot")?.optJSONArray("items")?.length() ?: 0) > 0) return true
        if (data.optJSONObject("gradeSnapshot")?.optJSONArray("terms")?.objects()
                ?.any { (it.optJSONArray("items")?.length() ?: 0) > 0 } == true
        ) return true
        if ((data.optJSONObject("assignmentSnapshot")?.optJSONArray("items")?.length() ?: 0) > 0) return true
        if ((data.optJSONArray("classroomSnapshots")?.length() ?: 0) > 0) return true
        return listKeys.any { (data.optJSONArray(it)?.length() ?: 0) > 0 }
    }

    fun build(
        context: CampusBusinessContext,
        storedBackup: JSONObject,
        archive: Boolean
    ): JSONObject {
        val out = JSONObject()
        val supportsBuptAcademic = context.ready && context.provider.supportsMobileAcademic && context.school.id == "bupt"
        val buptIdentity = context.identity?.takeIf { supportsBuptAcademic && it.schoolId == "bupt" }
        val studentId = buptIdentity?.studentId.orEmpty()

        val liveData = if (supportsBuptAcademic && !archive) {
            val base = CampusBusinessPolicy.data(context, JSONObject(), archive = false)
            if (buptIdentity != null && context.mobile.account == buptIdentity.studentId && context.mobile.connected) {
                val roomList = listOfNotNull(
                    context.mobile.rooms[context.campus],
                    context.mobile.rooms["shahe"].takeIf { context.campus != "shahe" },
                    context.mobile.rooms["xitucheng"].takeIf { context.campus != "xitucheng" }
                ).take(2)
                if (roomList.isNotEmpty()) base.put("classroomSnapshots", JSONArray(roomList))
            }
            base
        } else {
            JSONObject()
        }

        val allowStoredAcademic = supportsBuptAcademic && storedBackupBelongsToScope(storedBackup, buptIdentity, archive)

        fun pickObject(key: String): JSONObject? {
            val liveObj = liveData.optJSONObject(key)
            if (liveObj != null) return liveObj
            return if (allowStoredAcademic) storedBackup.optJSONObject(key) else null
        }

        pickObject("academicSchedule")?.let(::normalizeAcademicSchedule)?.let {
            out.put("academicSchedule", it)
            if (allowStoredAcademic && !liveData.has("academicSchedule")) {
                storedBackup.optJSONArray("academicDeletions")?.takeIf { arr -> arr.length() > 0 }?.let { del ->
                    out.put("academicDeletions", sanitizeArray(del))
                }
            }
        }
        pickObject("examSnapshot")?.let {
            normalizeLabeledSnapshot("examSnapshot", "exams", "bupt-mobile-exams", "items", it, studentId)
        }?.let { out.put("examSnapshot", it) }
        pickObject("gradeSnapshot")?.let {
            normalizeLabeledSnapshot("gradeSnapshot", "grades", "bupt-mobile-grades", "terms", it, studentId)
        }?.let { out.put("gradeSnapshot", it) }
        pickObject("assignmentSnapshot")?.let {
            normalizeLabeledSnapshot("assignmentSnapshot", "assignments", "bupt-ucloud", "items", it, studentId)
        }?.let { out.put("assignmentSnapshot", it) }

        val rawRooms = liveData.optJSONArray("classroomSnapshots")
            ?: if (allowStoredAcademic) storedBackup.optJSONArray("classroomSnapshots") else null
        rawRooms?.let(::normalizeClassrooms)?.let { out.put("classroomSnapshots", it) }

        if (storedBackupBelongsToScope(storedBackup, context.identity, archive)) {
            listKeys.forEach { key ->
                storedBackup.optJSONArray(key)?.takeIf { it.length() > 0 }?.let { arr ->
                    out.put(key, sanitizeArray(arr))
                }
            }
        }
        return out
    }
}

class CampusRepository(private val context: Context) {
    private val file = AtomicFile(File(context.filesDir, "native_backup_v1.json"))
    private val mutex = Mutex()
    private val _data = MutableStateFlow(JSONObject())
    val data = _data.asStateFlow()
    val theme = context.settings.data.catch { e -> if(e is java.io.IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e }.map { it[stringPreferencesKey("theme")] ?: "system" }
    internal val school = context.settings.data.map { CampusSchools.resolve(it[stringPreferencesKey("school")] ?: "none") }
    // Preserve old verified BUPT identities if they predate the explicit school preference.
    // Never overwrite an explicit "none" or any newly selected school.
    internal suspend fun migrateVerifiedSchool(id:String) {
        if(!CampusSchools.isSelected(id)) return
        context.settings.edit {
            val key=stringPreferencesKey("school")
            if(it[key]==null) it[key]=id
        }
    }
    suspend fun setSchool(value:String) {
        require(CampusSchools.find(value)!=null)
        context.settings.edit { it[stringPreferencesKey("school")]=value }
    }
    val campus = context.settings.data.map { it[stringPreferencesKey("campus")] ?: "" }
    internal val designTheme = context.settings.data.catch { e -> if(e is java.io.IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e }.map { CampusDesignTheme.fromId(it[stringPreferencesKey("tab_bar_style")] ?: it[stringPreferencesKey("design_theme")] ?: it[stringPreferencesKey("navigation_style")]) }
    internal suspend fun setDesignTheme(value:CampusDesignTheme) { context.settings.edit { it[stringPreferencesKey("tab_bar_style")]=value.id; it.remove(stringPreferencesKey("design_theme")); it.remove(stringPreferencesKey("navigation_style")) } }
    val haptics = context.settings.data.map { it[booleanPreferencesKey("haptics_enabled")] ?: true }
    suspend fun setHaptics(value:Boolean) { context.settings.edit { it[booleanPreferencesKey("haptics_enabled")] = value } }
    val appIcon = context.settings.data.map { AppIconOption.fromId(it[stringPreferencesKey("app_icon")]) }
    internal val dailyChannels = context.settings.data.catch { e -> if(e is java.io.IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e }.map { DailyChannelPolicy.normalize(it[stringPreferencesKey("daily_channels")]) }
    internal suspend fun setDailyChannels(channels:List<DailyDestination>) { context.settings.edit { it[stringPreferencesKey("daily_channels")] = DailyChannelPolicy.encode(channels) } }
    internal val accountOnboardingSeen = context.settings.data.catch { e -> if(e is java.io.IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e }.map { it[booleanPreferencesKey("account_onboarding_seen")] ?: false }
    internal suspend fun markAccountOnboardingSeen() { context.settings.edit { it[booleanPreferencesKey("account_onboarding_seen")] = true } }
    suspend fun setTheme(value:String) { context.settings.edit { it[stringPreferencesKey("theme")] = value } }
    suspend fun setCampus(value:String) { context.settings.edit { it[stringPreferencesKey("campus")] = value } }
    internal val tustCampus=context.settings.data.map { it[stringPreferencesKey("campus_tust")] ?: "" }
    internal suspend fun setTustCampus(value:String) {
        require(CampusSchools.tust.campuses.any { it.first==value })
        context.settings.edit { it[stringPreferencesKey("campus_tust")]=value }
    }
    suspend fun setAppIcon(value:AppIconOption) { context.settings.edit { it[stringPreferencesKey("app_icon")] = value.id } }
    suspend fun load() = withContext(Dispatchers.IO) { mutex.withLock { if (file.baseFile.exists()) _data.value = BackupCodec.decode(file.readFully()) } }
    suspend fun reference(): JSONObject = withContext(Dispatchers.IO) { context.assets.open("school/bupt/campus_reference.json").bufferedReader().use { JSONObject(it.readText()) } }
    suspend fun readImport(uri: Uri): JSONObject = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
            while(true) { val n = input.read(buf); if(n < 0) break; require(out.size()+n <= LIMIT) { "备份超过 2 MB" }; out.write(buf,0,n) }
            out.toByteArray()
        } ?: error("无法打开文件")
        BackupCodec.decode(bytes)
    }
    suspend fun replace(value: JSONObject) = withContext(Dispatchers.IO) { mutex.withLock {
        val bytes = BackupCodec.encode(value); BackupCodec.decode(bytes)
        val stream = file.startWrite(); try { stream.write(bytes); file.finishWrite(stream) } catch(e:Exception) { file.failWrite(stream); throw e }
        _data.value = JSONObject(value.toString())
    } }
    suspend fun export(uri: Uri, value: JSONObject = _data.value) = withContext(Dispatchers.IO) { mutex.withLock {
        val bytes = BackupCodec.encodeValidated(value)
        context.contentResolver.openOutputStream(uri,"wt")?.use { it.write(bytes) } ?: error("无法写入文件")
    } }
}
class CampusViewModel(app: Application): AndroidViewModel(app) {
    private val repo = CampusRepository(app)
    internal val reminders=ReminderCoordinator(app,viewModelScope)
    internal val cloud=CamporaCloudRepository(viewModelScope)
    internal val qqAccount=QqAccountRepository(app,viewModelScope)
    internal val mobileAcademic=MobileAcademicRepository(app,viewModelScope)
    internal val buptUcloud=BuptUcloudRepository(app,viewModelScope)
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
        configured={ TeachingCloud.configured },
        currentIdentity={ _schoolIdentity.value },
        currentGeneration={ schoolGeneration },
        currentSsoCookies={ _schoolSsoCookies.value },
        refreshWithSession={ existing -> TeachingCloud.refresh(existing) },
        mintFromCookies={ cookies ->
            schoolFlow.mintFromSavedCookies(cookies)?.let { TeachingAuthOutcome(it.identity,it.session,it.ssoCookies) }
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
                    buptUcloud.bind(id,session,autoSync=TeachingCloud.configured,onRefreshSession=::ensureFreshTeachingSession)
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
                buptUcloud.bind(identity,session,autoSync=TeachingCloud.configured,onRefreshSession=::ensureFreshTeachingSession)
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
                if(TeachingCloud.configured) buptUcloud.sync(::ensureFreshTeachingSession)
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
    private suspend fun ensureFreshTeachingSession(
        forceRefresh:Boolean=false,
        rejectedAccessToken:String?=null
    ):TeachingSession? = teachingCoordinator.ensureFreshSession(forceRefresh,rejectedAccessToken)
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
                if(session!=null && TeachingCloud.configured && !_schoolBusy.value &&
                    shouldRefreshTeachingSession(session.expiresAt,System.currentTimeMillis())) {
                    refreshSchoolSession()
                }
                kotlinx.coroutines.delay(60_000L)
            }
        }
    }
    internal fun refreshSchoolSession() {
        val session=teachingCoordinator.currentSession?:return
        if(_schoolBusy.value || !TeachingCloud.configured) return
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
    internal val accountOnboardingSeen:StateFlow<Boolean?> = repo.accountOnboardingSeen.stateIn(viewModelScope,SharingStarted.Eagerly,null)
    internal fun markAccountOnboardingSeen() = run { repo.markAccountOnboardingSeen() }
    private val _reference = MutableStateFlow(JSONObject()); val reference = _reference.asStateFlow()
    private val _message = MutableStateFlow(""); val message = _message.asStateFlow()
    private val _pending = MutableStateFlow<JSONObject?>(null); val pending = _pending.asStateFlow()
    init { run { repo.load(); _reference.value = repo.reference() } }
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
