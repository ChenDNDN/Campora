package cn.campora.app.school.bupt

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit
import cn.campora.app.data.*

internal data class UcloudResource(
    val id: String,
    val name: String
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name)

    companion object {
        fun fromJson(o: JSONObject): UcloudResource? {
            val id = o.optString("id").trim().ifBlank { o.optString("resourceId").trim() }
            val name = o.optString("name").trim().ifBlank { o.optString("resourceName").trim() }
            if (name.isBlank()) return null
            return UcloudResource(id, name)
        }
    }
}

internal data class UcloudCourse(
    val id: String,
    val name: String,
    val teachers: String
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("teachers", teachers)
    companion object {
        fun fromJson(o: JSONObject): UcloudCourse? {
            val id = o.optString("id").trim()
            val name = o.optString("name").trim()
            if (id.isBlank() || name.isBlank()) return null
            return UcloudCourse(id, name, o.optString("teachers").trim())
        }
    }
}

internal data class UcloudAssignment(
    val id: String,
    val siteId: String,
    val course: String,
    val title: String,
    val due: String,
    val status: String,
    val chapter: String = "",
    val content: String = "",
    val resources: List<String> = emptyList(),
    val resourceLinks: List<UcloudResource> = emptyList()
) {
    fun toSnapshotItem(): JSONObject = JSONObject()
        .put("id", id)
        .put("siteId", siteId)
        .put("course", course)
        .put("title", title)
        .put("due", due)
        .put("status", status)
        .put("chapter", chapter)
        .put("content", content)
        .put("resources", JSONArray(resources))
        .apply {
            if (resourceLinks.isNotEmpty()) {
                put("resourceLinks", JSONArray().apply { resourceLinks.forEach { put(it.toJson()) } })
            }
        }

    companion object {
        fun fromSnapshotItem(o: JSONObject): UcloudAssignment? {
            val id = o.optString("id").trim()
            val title = o.optString("title").trim()
            if (id.isBlank() || title.isBlank()) return null
            val resArr = o.optJSONArray("resources")
            val resList = if (resArr == null) emptyList() else (0 until resArr.length()).mapNotNull {
                resArr.optString(it).trim().takeIf { s -> s.isNotEmpty() }
            }
            val linkArr = o.optJSONArray("resourceLinks")
            val links = if (linkArr == null) emptyList() else (0 until linkArr.length()).mapNotNull {
                linkArr.optJSONObject(it)?.let(UcloudResource::fromJson)
            }
            return UcloudAssignment(
                id = id,
                siteId = o.optString("siteId").trim(),
                course = o.optString("course").trim(),
                title = title,
                due = o.optString("due").trim(),
                status = o.optString("status").trim(),
                chapter = o.optString("chapter").trim(),
                content = o.optString("content").trim(),
                resources = resList,
                resourceLinks = links
            )
        }
    }
}

internal data class UcloudAssignmentDetail(
    val id: String,
    val content: String,
    val comment: String = "",
    val score: String = "",
    val resources: List<String> = emptyList(),
    val resourceLinks: List<UcloudResource> = emptyList()
)

internal class UcloudSessionRejected : Exception("教学云会话已失效")

/** Read-only BUPT Teaching Cloud (apiucloud.bupt.edu.cn) client.
 *  Protocol reference: 5upernova-heng/ucloud_plus, Yokumii/bupt-api-collected (Apache-2.0) & byrdocs/bupt-auth (MIT).
 *  Endpoints (authenticated via Blade-Auth = iClass-token):
 *  - GET  /ykt-site/site/list/student/current?size=999999&current=1&userId=<uid>&siteRoleCode=2
 *  - POST /ykt-site/work/student/list  (payload: siteId, userId, current, size)
 *  - GET  /ykt-site/work/detail?assignmentId=<id> */
internal class BuptUcloudClient(private val base: String = "https://apiucloud.bupt.edu.cn") {
    private val jsonMedia = "application/json; charset=UTF-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun headers(session: TeachingSession): Request.Builder = Request.Builder()
        .header("Blade-Auth", session.access)
        .header("Accept", "application/json")
        .header("tenant-id", "000000")
        .header("Referer", "https://ucloud.bupt.edu.cn/")

    private fun resolvedUserId(session: TeachingSession): String =
        session.userId.trim().ifBlank { BuptWebSessionBridge.decodeJwtMeta(session.access).second }

    private fun executeJson(request: Request): JSONObject {
        client.newCall(request).execute().use { res ->
            if (res.code == 401) throw UcloudSessionRejected()
            val source = res.body?.source() ?: error("教学云返回空响应")
            val limit = 4L * 1024L * 1024L
            source.request(limit + 1)
            if (source.buffer.size > limit) error("教学云响应超过大小限制")
            val json = runCatching { JSONObject(source.readUtf8()) }.getOrElse { error("教学云响应非有效 JSON") }
            if (json.optInt("code") == 401) throw UcloudSessionRejected()
            if (!res.isSuccessful) error("教学云接口 HTTP ${res.code}")
            if (json.has("success") && !json.optBoolean("success", true)) {
                val msg = json.optString("msg").ifBlank { "教学云接口返回失败" }
                if (msg.contains("token", true) || msg.contains("授权") || msg.contains("登录")) throw UcloudSessionRejected()
                error(msg)
            }
            return json
        }
    }

    suspend fun listCurrentCourses(session: TeachingSession): List<UcloudCourse> = withContext(Dispatchers.IO) {
        val uid = resolvedUserId(session)
        val url = "$base/ykt-site/site/list/student/current".toHttpUrl().newBuilder()
            .addQueryParameter("size", "999999")
            .addQueryParameter("current", "1")
            .apply { if (uid.isNotBlank()) addQueryParameter("userId", uid) }
            .addQueryParameter("siteRoleCode", "2")
            .build()
        parseCoursesJson(executeJson(headers(session).url(url).get().build()))
    }

    suspend fun listCourseAssignments(session: TeachingSession, course: UcloudCourse): List<UcloudAssignment> =
        withContext(Dispatchers.IO) {
            val uid = resolvedUserId(session)
            val all = mutableListOf<UcloudAssignment>()
            var page = 1
            var totalPages = 1
            while (page <= totalPages && page <= 15) {
                val payload = JSONObject()
                    .put("siteId", course.id)
                    .apply { if (uid.isNotBlank()) put("userId", uid) }
                    .put("current", page)
                    .put("size", 200)
                val req = headers(session)
                    .url("$base/ykt-site/work/student/list")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                val json = executeJson(req)
                val (items, pages) = parseWorksPageJson(json, course)
                all.addAll(items)
                totalPages = pages.coerceAtLeast(1)
                page++
            }
            all.distinctBy { it.id }
        }

    suspend fun getAssignmentDetail(session: TeachingSession, assignmentId: String): UcloudAssignmentDetail =
        withContext(Dispatchers.IO) {
            val url = "$base/ykt-site/work/detail".toHttpUrl().newBuilder()
                .addQueryParameter("assignmentId", assignmentId)
                .build()
            parseDetailJson(assignmentId, executeJson(headers(session).url(url).get().build()))
        }

    companion object {
        private val zone = ZoneId.of("Asia/Shanghai")

        internal fun cleanHtmlText(raw: String): String {
            if (raw.isBlank()) return ""
            return if (raw.contains('<') && raw.contains('>')) {
                Jsoup.parse(raw).text().trim()
            } else raw.trim()
        }

        internal fun extractTeachers(obj: JSONObject): String {
            val direct = obj.optString("teacherNames").trim().ifBlank { obj.optString("teacherName").trim() }
            if (direct.isNotBlank()) return direct
            val arr = obj.optJSONArray("teachers") ?: return ""
            return (0 until arr.length()).mapNotNull { i ->
                when (val entry = arr.opt(i)) {
                    is String -> entry.trim().takeIf { it.isNotEmpty() }
                    is JSONObject -> entry.optString("name").trim().takeIf { it.isNotEmpty() }
                    else -> null
                }
            }.distinct().joinToString("、")
        }

        private const val RESOURCE_KEY_SALT = "gZTwLteBkHIxHhXFMcQvUMjosqYWPuzTcQwYKpFidkFcradHFm"

        internal fun resourceDownloadUrl(resourceId: String): String {
            val cleanId = resourceId.trim()
            if (cleanId.isBlank()) return ""
            val digest = MessageDigest.getInstance("MD5")
                .digest((cleanId + RESOURCE_KEY_SALT).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(Locale.ROOT, it) }
            val encoded = URLEncoder.encode(cleanId, "UTF-8")
            return "https://apiucloud.bupt.edu.cn/blade-source/resource/download?resourceId=$encoded&oauthKey=$digest"
        }

        internal fun extractResources(obj: JSONObject): List<UcloudResource> {
            val arr = obj.optJSONArray("assignmentResource") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val item = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = item.optString("resourceName").trim().ifBlank { item.optString("name").trim() }
                if (name.isBlank()) return@mapNotNull null
                val id = item.optString("resourceId").trim().ifBlank { item.optString("id").trim() }
                UcloudResource(id = id, name = name)
            }.distinctBy { "${it.id}|${it.name}" }
        }

        internal fun extractResourceNames(obj: JSONObject): List<String> =
            extractResources(obj).map { it.name }.distinct()

        internal fun parseCoursesJson(json: JSONObject): List<UcloudCourse> {
            val records = json.optJSONObject("data")?.optJSONArray("records") ?: return emptyList()
            return (0 until records.length()).mapNotNull { i ->
                val item = records.optJSONObject(i) ?: return@mapNotNull null
                val id = item.optString("id").trim().ifBlank { item.optString("siteId").trim() }
                val name = item.optString("siteName").trim()
                if (id.isBlank() || name.isBlank()) null
                else UcloudCourse(id, name, extractTeachers(item))
            }.distinctBy { it.id }
        }

        internal fun normalizeAssignmentStatus(raw: String): String {
            val v = raw.trim()
            return when (v) {
                "0", "1", "2", "99" -> v
                "" -> "99"
                else -> v
            }
        }

        internal fun parseWorksPageJson(json: JSONObject, course: UcloudCourse): Pair<List<UcloudAssignment>, Int> {
            val data = json.optJSONObject("data") ?: return emptyList<UcloudAssignment>() to 1
            val records = data.optJSONArray("records") ?: return emptyList<UcloudAssignment>() to 1
            val pages = data.optInt("pages", 1).coerceAtLeast(1)
            val items = (0 until records.length()).mapNotNull { i ->
                val item = records.optJSONObject(i) ?: return@mapNotNull null
                val id = item.optString("id").trim().ifBlank { item.optString("assignmentId").trim() }
                val title = item.optString("assignmentTitle").trim().ifBlank { item.optString("title").trim() }
                if (id.isBlank() || title.isBlank()) return@mapNotNull null
                val due = item.optString("assignmentEndTime").trim().ifBlank { item.optString("endTime").trim() }
                val status = normalizeAssignmentStatus(
                    item.optString("assignmentStatus").trim().ifBlank { item.optString("status").trim() }
                )
                val parsedResources = extractResources(item)
                UcloudAssignment(
                    id = id,
                    siteId = item.optString("siteId").trim().ifBlank { course.id },
                    course = item.optString("siteName").trim().ifBlank { course.name },
                    title = title,
                    due = due,
                    status = status,
                    chapter = item.optString("chapterName").trim(),
                    content = cleanHtmlText(item.optString("assignmentContent")),
                    resources = parsedResources.map { it.name }.distinct(),
                    resourceLinks = parsedResources
                )
            }
            return items to pages
        }

        internal fun parseDetailJson(assignmentId: String, json: JSONObject): UcloudAssignmentDetail {
            val data = json.optJSONObject("data") ?: JSONObject()
            val content = cleanHtmlText(data.optString("assignmentContent"))
            val comment = cleanHtmlText(data.optString("assignmentComment"))
            val scoreRaw = data.opt("assignmentScore")?.toString()?.trim().orEmpty()
                .takeUnless { it == "null" || it == "0" || it.isBlank() }.orEmpty()
            val parsedResources = extractResources(data)
            return UcloudAssignmentDetail(
                id = assignmentId,
                content = content,
                comment = comment,
                score = scoreRaw,
                resources = parsedResources.map { it.name }.distinct(),
                resourceLinks = parsedResources
            )
        }

        internal fun toAssignmentSnapshotJson(
            assignments: List<UcloudAssignment>,
            fetchedAt: String = OffsetDateTime.now(zone).toString()
        ): JSONObject {
            val arr = JSONArray()
            assignments.forEach { arr.put(it.toSnapshotItem()) }
            return JSONObject()
                .put("kind", "assignments")
                .put("source", "bupt-ucloud")
                .put("mobileLive", true)
                .put("fetchedAt", fetchedAt)
                .put("items", arr)
        }
    }
}
