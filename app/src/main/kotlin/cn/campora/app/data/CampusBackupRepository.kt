package cn.campora.app.data

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale
import cn.campora.app.BuildConfig
import cn.campora.app.design.AppIconOption
import cn.campora.app.design.CampusDesignTheme
import cn.campora.app.feature.academic.AcademicLogic
import cn.campora.app.feature.home.CampusBusinessContext
import cn.campora.app.feature.home.CampusBusinessPolicy
import cn.campora.app.feature.home.DailyChannelPolicy
import cn.campora.app.feature.home.DailyDestination
import cn.campora.app.school.CampusSchools
import cn.campora.app.school.SchoolIdentity

private const val CURRENT_BACKUP_APP_ID = "cn.campora.app"
private const val LIMIT = 2 * 1024 * 1024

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
            array(s, "courses", 500).also { a -> require(a.objects().size == a.length()) }.objects().forEach { c ->
                require(c.text("source") == "official" && c.text("name").isNotBlank() && c.text("id").isNotBlank() && seen.add(c.text("id")))
                require(c.getInt("day") in 1..7 && AcademicLogic.validSlots(c.getInt("startSlot"), c.getInt("endSlot"), c.getString("start"), c.getString("end")))
                require(c.getJSONArray("weeks").ints().let { it.isNotEmpty() && it.all { w -> w in 1..total } })
            }
        }
        listOf("examSnapshot" to "exams", "gradeSnapshot" to "grades", "assignmentSnapshot" to "assignments").forEach { (key, kind) ->
            require(data.isNull(key) || data.optJSONObject(key) != null)
            data.optJSONObject(key)?.let { s ->
                require(s.text("kind") == kind && s.text("source") == if (kind == "assignments") "bupt-ucloud" else "bupt-mobile-$kind")
                require(s.text("accountLabel").matches(Regex("\\*{4}[A-Za-z0-9]{0,4}")))
                OffsetDateTime.parse(s.getString("fetchedAt"))
                if (kind == "grades") array(s, "terms", 40).objects().forEach { array(it, "items", 500) }
                else array(s, "items", if (kind == "exams") 500 else 1000)
            }
        }
        array(data, "classroomSnapshots", 2).objects().forEach { s ->
            require(s.text("source") == "bupt-mobile-classrooms" && s.text("kind") == "rooms" && s.text("campus") in setOf("shahe", "xitucheng"))
            LocalDate.parse(s.getString("date")); array(s, "periods", 32).objects().forEach { array(it, "rooms", 3000) }
        }
        return data
    }

    fun encode(data: JSONObject): ByteArray = JSONObject().put("app", CURRENT_BACKUP_APP_ID).put("schemaVersion", 1)
        .put("version", BuildConfig.VERSION_NAME).put("exportedAt", OffsetDateTime.now().toString()).put("data", data).toString(2).toByteArray(Charsets.UTF_8)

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
    private val defaultZone = ZoneId.of("Asia/Shanghai")
    private val labelPattern = Regex("\\*{4}[A-Za-z0-9]{0,4}")
    private val blockedExactKeys = setOf(
        "mobilelive", "password", "pwd", "savedpassword", "token",
        "accesstoken", "refreshtoken", "cloudtoken", "ssocookies",
        "cookie", "cookies", "authorization", "secret", "privatekey",
        "secretkey", "sessionkey", "aeskey"
    )
    private val listKeys = listOf("tasks", "materials", "reservations", "posts", "favorites")

    fun maskedAccountLabel(studentId: String): String {
        val suffix = studentId.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }.takeLast(4)
        return "****$suffix"
    }

    private fun isBlockedKey(key: String): Boolean {
        val lower = key.trim().lowercase(Locale.ROOT)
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
        if ((clean.optJSONArray("courses")?.length() ?: 0) == 0 && clean.text("termStart").isBlank()) {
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
    val theme = context.settings.data.catch { e -> if (e is java.io.IOException) emit(emptyPreferences()) else throw e }.map { it[stringPreferencesKey("theme")] ?: "system" }
    internal val school = context.settings.data.map { CampusSchools.resolve(it[stringPreferencesKey("school")] ?: "none") }

    // Preserve old verified BUPT identities if they predate the explicit school preference.
    // Never overwrite an explicit "none" or any newly selected school.
    internal suspend fun migrateVerifiedSchool(id: String) {
        if (!CampusSchools.isSelected(id)) return
        context.settings.edit {
            val key = stringPreferencesKey("school")
            if (it[key] == null) it[key] = id
        }
    }

    suspend fun setSchool(value: String) {
        require(CampusSchools.find(value) != null)
        context.settings.edit { it[stringPreferencesKey("school")] = value }
    }

    val campus = context.settings.data.map { it[stringPreferencesKey("campus")] ?: "" }
    internal val designTheme = context.settings.data.catch { e -> if (e is java.io.IOException) emit(emptyPreferences()) else throw e }.map {
        CampusDesignTheme.fromId(it[stringPreferencesKey("tab_bar_style")] ?: it[stringPreferencesKey("design_theme")] ?: it[stringPreferencesKey("navigation_style")])
    }

    internal suspend fun setDesignTheme(value: CampusDesignTheme) {
        context.settings.edit {
            it[stringPreferencesKey("tab_bar_style")] = value.id
            it.remove(stringPreferencesKey("design_theme"))
            it.remove(stringPreferencesKey("navigation_style"))
        }
    }

    val haptics = context.settings.data.map { it[booleanPreferencesKey("haptics_enabled")] ?: true }
    suspend fun setHaptics(value: Boolean) {
        context.settings.edit { it[booleanPreferencesKey("haptics_enabled")] = value }
    }

    val appIcon = context.settings.data.map { AppIconOption.fromId(it[stringPreferencesKey("app_icon")]) }
    internal val dailyChannels = context.settings.data.catch { e -> if (e is java.io.IOException) emit(emptyPreferences()) else throw e }.map {
        DailyChannelPolicy.normalize(it[stringPreferencesKey("daily_channels")])
    }

    internal suspend fun setDailyChannels(channels: List<DailyDestination>) {
        context.settings.edit { it[stringPreferencesKey("daily_channels")] = DailyChannelPolicy.encode(channels) }
    }

    // Synchronous launch flag eliminates cold-start race / DataStore flush delay that flashed Welcome.
    private val launchPrefs by lazy { context.getSharedPreferences("campora_launch_flags", Context.MODE_PRIVATE) }

    internal fun isOnboardingSeenSync(): Boolean =
        launchPrefs.getBoolean("account_onboarding_seen", false)

    internal fun markAccountOnboardingSeenSync() {
        launchPrefs.edit().putBoolean("account_onboarding_seen", true).commit()
    }

    internal val accountOnboardingSeen = context.settings.data.catch { e -> if (e is java.io.IOException) emit(emptyPreferences()) else throw e }.map {
        val dsSeen = it[booleanPreferencesKey("account_onboarding_seen")] ?: false
        val syncSeen = isOnboardingSeenSync()
        if (dsSeen && !syncSeen) {
            markAccountOnboardingSeenSync()
        }
        dsSeen || syncSeen
    }

    internal suspend fun markAccountOnboardingSeen() {
        markAccountOnboardingSeenSync()
        context.settings.edit { it[booleanPreferencesKey("account_onboarding_seen")] = true }
    }

    suspend fun setTheme(value: String) {
        context.settings.edit { it[stringPreferencesKey("theme")] = value }
    }

    suspend fun setCampus(value: String) {
        context.settings.edit { it[stringPreferencesKey("campus")] = value }
    }

    internal val tustCampus = context.settings.data.map { it[stringPreferencesKey("campus_tust")] ?: "" }
    internal suspend fun setTustCampus(value: String) {
        require(CampusSchools.tust.campuses.any { it.first == value })
        context.settings.edit { it[stringPreferencesKey("campus_tust")] = value }
    }

    suspend fun setAppIcon(value: AppIconOption) {
        context.settings.edit { it[stringPreferencesKey("app_icon")] = value.id }
    }

    suspend fun load() = withContext(Dispatchers.IO) { mutex.withLock { if (file.baseFile.exists()) _data.value = BackupCodec.decode(file.readFully()) } }
    suspend fun reference(): JSONObject = withContext(Dispatchers.IO) { context.assets.open("school/bupt/campus_reference.json").bufferedReader().use { JSONObject(it.readText()) } }
    suspend fun readImport(uri: Uri): JSONObject = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                require(out.size() + n <= LIMIT) { "备份超过 2 MB" }
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: error("无法打开文件")
        BackupCodec.decode(bytes)
    }

    suspend fun replace(value: JSONObject) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val bytes = BackupCodec.encode(value)
            BackupCodec.decode(bytes)
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
            } catch (e: Exception) {
                file.failWrite(stream)
                throw e
            }
            _data.value = JSONObject(value.toString())
        }
    }

    suspend fun export(uri: Uri, value: JSONObject = _data.value) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val bytes = BackupCodec.encodeValidated(value)
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("无法写入文件")
        }
    }
}
