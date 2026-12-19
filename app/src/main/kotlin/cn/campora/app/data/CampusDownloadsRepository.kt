package cn.campora.app.data

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.AtomicFile
import android.webkit.MimeTypeMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Base64
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal enum class DownloadStatus { DOWNLOADING, COMPLETED, FAILED, CANCELLED }

internal data class CampusDownloadItem(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val url: String,
    val sourceLabel: String,
    val contentUri: String = "",
    val cookieHeader: String = "",
    val referer: String = "",
    val userAgent: String = "",
    val bytesRead: Long = 0L,
    val totalBytes: Long = -1L,
    val createdAtMs: Long,
    val status: DownloadStatus,
    val error: String = ""
)

internal object CampusDownloadRules {
    private const val MAX_DOWNLOAD_BYTES = 512L * 1024L * 1024L
    private val rfc5987Regex = Regex("filename\\*\\s*=\\s*([^;']+)'[^']*'([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
    private val rfc2047Regex = Regex("=\\?([^?]+)\\?([BbQq])\\?([^?]+)\\?=")
    private val quotedNameRegex = Regex("filename\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
    private val plainNameRegex = Regex("filename\\s*=\\s*([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
    private val percentEncodedRegex = Regex("%[0-9A-Fa-f]{2}")
    private val illegalChars = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+")

    fun maxDownloadBytes(): Long = MAX_DOWNLOAD_BYTES

    fun isAllowedDownloadUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val lower = rawUrl.trim().lowercase(Locale.ROOT)
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    fun isUnsupportedInlineUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val lower = rawUrl.trim().lowercase(Locale.ROOT)
        return lower.startsWith("blob:") || lower.startsWith("data:")
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(illegalChars, "_")
            .trim()
            .trim('.', ' ')
        if (cleaned.isBlank() || cleaned == "." || cleaned == "..") return "download"
        return if (cleaned.length > 120) cleaned.take(120).trimEnd('.', ' ') else cleaned
    }

    private fun decodePercentPreservingPlus(raw: String, charsetName: String = "UTF-8"): String {
        val safe = raw.replace("+", "%2B")
        val targetCharset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        return runCatching { URLDecoder.decode(safe, targetCharset.name()) }.getOrDefault(raw)
    }

    private fun decodeRfc2047(raw: String): String =
        rfc2047Regex.replace(raw) { m ->
            val charset = runCatching { Charset.forName(m.groupValues[1].trim()) }.getOrDefault(Charsets.UTF_8)
            val enc = m.groupValues[2].uppercase(Locale.ROOT)
            val payload = m.groupValues[3]
            runCatching {
                when (enc) {
                    "B" -> String(Base64.getDecoder().decode(payload), charset)
                    "Q" -> decodePercentPreservingPlus(payload.replace('_', ' ').replace('=', '%'), charset.name())
                    else -> m.value
                }
            }.getOrDefault(m.value)
        }

    private fun decodeLatin1MojibakeIfNeeded(raw: String): String {
        if (raw.none { it.code in 0x80..0xFF } || raw.any { it.code > 0xFF }) return raw
        val bytes = raw.toByteArray(Charsets.ISO_8859_1)
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return runCatching { decoder.decode(ByteBuffer.wrap(bytes)).toString() }.getOrDefault(raw)
    }

    private fun decodeHeaderFileName(rawValue: String, declaredCharset: String? = null): String {
        val trimmed = rawValue.trim().trim('"')
        if (trimmed.isBlank()) return ""
        val after2047 = if (trimmed.contains("=?")) decodeRfc2047(trimmed) else trimmed
        val afterPercent = if (percentEncodedRegex.containsMatchIn(after2047)) {
            val charset = declaredCharset?.trim()?.takeIf { it.isNotBlank() } ?: "UTF-8"
            val decoded = decodePercentPreservingPlus(after2047, charset)
            if (decoded.contains('\uFFFD') && declaredCharset == null) {
                decodePercentPreservingPlus(after2047, "GB18030")
            } else decoded
        } else after2047
        return decodeLatin1MojibakeIfNeeded(afterPercent)
    }

    private fun isBrokenFileName(name: String): Boolean =
        name.contains('\uFFFD') || name.contains("???")

    fun resolveDownloadFileName(
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        fallbackName: String? = null
    ): String {
        val fromFallback = fallbackName?.trim()?.takeIf { it.isNotBlank() }
        val fromCd = contentDisposition?.let { cd ->
            rfc5987Regex.find(cd)?.let { m ->
                decodeHeaderFileName(m.groupValues[2], m.groupValues[1])
            }
                ?: quotedNameRegex.find(cd)?.groupValues?.get(1)?.let { decodeHeaderFileName(it) }
                ?: plainNameRegex.find(cd)?.groupValues?.get(1)?.let { decodeHeaderFileName(it) }
        }?.takeIf { it.isNotBlank() }
        val fromUrl = runCatching {
            val noQuery = url.substringBefore('#').substringBefore('?')
            val seg = noQuery.substringAfterLast('/')
            if (percentEncodedRegex.containsMatchIn(seg)) decodePercentPreservingPlus(seg) else seg
        }.getOrNull()?.takeIf { it.isNotBlank() }

        val chosen = when {
            fromCd != null && !(isBrokenFileName(fromCd) && fromFallback != null) -> fromCd
            fromFallback != null -> fromFallback
            fromCd != null -> fromCd
            fromUrl != null -> fromUrl
            else -> "download"
        }
        val candidate = sanitizeFileName(chosen)
        val hasExt = candidate.contains('.') && candidate.substringAfterLast('.').length in 1..10
        if (hasExt) return candidate
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val ext = when {
            cleanMime.isBlank() || cleanMime == "application/octet-stream" -> ""
            else -> runCatching { MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: fallbackMimeExtension(cleanMime)
        }
        return if (ext.isNotBlank()) "$candidate.$ext" else candidate
    }

    private fun fallbackMimeExtension(mime: String): String = when (mime) {
        "application/pdf" -> "pdf"
        "application/msword" -> "doc"
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
        "application/vnd.ms-excel" -> "xls"
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
        "application/vnd.ms-powerpoint" -> "ppt"
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
        "application/zip" -> "zip"
        "text/plain" -> "txt"
        "text/csv" -> "csv"
        "image/png" -> "png"
        "image/jpeg" -> "jpg"
        else -> ""
    }

    fun resolveMimeType(fileName: String, serverMime: String?): String {
        val clean = serverMime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (clean.isNotBlank() && clean != "application/octet-stream") return clean
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isNotBlank()) {
            val mapped = runCatching { MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) }.getOrNull()
            if (!mapped.isNullOrBlank()) return mapped
        }
        return "application/octet-stream"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "未知大小"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatTimestamp(ms: Long): String =
        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ms))
}

/** Manages in-app downloads written directly into public Downloads/Campora/ via MediaStore (zero storage permissions). */
internal class CampusDownloadsRepository(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val indexFile by lazy {
        val dir = File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        AtomicFile(File(dir, "index.json"))
    }

    private val _items = MutableStateFlow<List<CampusDownloadItem>>(emptyList())
    val items = _items.asStateFlow()

    private val _notice = MutableStateFlow("")
    val notice = _notice.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()

    init {
        scope.launch(Dispatchers.IO) {
            val loaded = loadIndex().map { item ->
                if (item.status == DownloadStatus.DOWNLOADING) {
                    item.copy(status = DownloadStatus.FAILED, error = "下载已中断")
                } else item
            }
            _items.value = loaded
            saveIndex(loaded)
        }
    }

    fun clearNotice() {
        _notice.value = ""
    }

    fun enqueue(
        url: String,
        sourceLabel: String,
        contentDisposition: String? = null,
        mimeType: String? = null,
        fallbackFileName: String? = null,
        cookieHeader: String = "",
        referer: String = "",
        userAgent: String = "",
        totalBytesHint: Long = -1L
    ): Boolean {
        if (CampusDownloadRules.isUnsupportedInlineUrl(url)) {
            _notice.value = "暂不支持此类临时链接，请在浏览器中下载"
            return false
        }
        if (!CampusDownloadRules.isAllowedDownloadUrl(url)) {
            _notice.value = "仅支持 HTTP/HTTPS 文件链接"
            return false
        }
        val fileName = CampusDownloadRules.resolveDownloadFileName(
            url = url,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            fallbackName = fallbackFileName
        )
        val resolvedMime = CampusDownloadRules.resolveMimeType(fileName, mimeType)
        val item = CampusDownloadItem(
            id = UUID.randomUUID().toString(),
            fileName = fileName,
            mimeType = resolvedMime,
            url = url,
            sourceLabel = sourceLabel,
            cookieHeader = cookieHeader,
            referer = referer,
            userAgent = userAgent,
            totalBytes = totalBytesHint,
            createdAtMs = System.currentTimeMillis(),
            status = DownloadStatus.DOWNLOADING
        )
        updateItems { listOf(item) + it }
        _notice.value = "已开始下载：$fileName"
        startJob(item)
        return true
    }

    fun cancel(id: String) {
        activeJobs.remove(id)?.cancel()
        updateItems { list ->
            list.map {
                if (it.id == id && it.status == DownloadStatus.DOWNLOADING) {
                    it.copy(status = DownloadStatus.CANCELLED, error = "已取消")
                } else it
            }
        }
    }

    fun retry(id: String) {
        val current = _items.value.firstOrNull { it.id == id } ?: return
        if (current.status == DownloadStatus.DOWNLOADING) return
        val reset = current.copy(
            status = DownloadStatus.DOWNLOADING,
            bytesRead = 0L,
            error = "",
            contentUri = "",
            createdAtMs = System.currentTimeMillis()
        )
        updateItems { list -> list.map { if (it.id == id) reset else it } }
        _notice.value = "正在重新下载：${reset.fileName}"
        startJob(reset)
    }

    fun delete(id: String) {
        activeJobs.remove(id)?.cancel()
        val removed = _items.value.firstOrNull { it.id == id }
        updateItems { list -> list.filterNot { it.id == id } }
        if (removed != null && removed.contentUri.isNotBlank()) {
            scope.launch(Dispatchers.IO) {
                runCatching { context.contentResolver.delete(Uri.parse(removed.contentUri), null, null) }
            }
        }
    }

    fun clearAll() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        val old = _items.value
        updateItems { emptyList() }
        scope.launch(Dispatchers.IO) {
            old.forEach { item ->
                if (item.contentUri.isNotBlank()) {
                    runCatching { context.contentResolver.delete(Uri.parse(item.contentUri), null, null) }
                }
            }
        }
    }

    fun openItem(activityContext: Context, item: CampusDownloadItem) {
        if (item.status != DownloadStatus.COMPLETED || item.contentUri.isBlank()) return
        val uri = runCatching { Uri.parse(item.contentUri) }.getOrNull() ?: return
        val mime = CampusDownloadRules.resolveMimeType(item.fileName, item.mimeType)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            activityContext.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            _notice.value = "未找到可打开此文件的应用"
        } catch (_: Exception) {
            _notice.value = "文件无法打开，可能已被移走或删除"
        }
    }

    fun shareItem(activityContext: Context, item: CampusDownloadItem) {
        if (item.status != DownloadStatus.COMPLETED || item.contentUri.isBlank()) return
        val uri = runCatching { Uri.parse(item.contentUri) }.getOrNull() ?: return
        val mime = CampusDownloadRules.resolveMimeType(item.fileName, item.mimeType)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            activityContext.startActivity(
                Intent.createChooser(shareIntent, "分享 ${item.fileName}").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Exception) {
            _notice.value = "分享失败，请重试"
        }
    }

    private fun startJob(item: CampusDownloadItem) {
        val job = scope.launch(Dispatchers.IO) {
            var pendingUri: Uri? = null
            try {
                val reqBuilder = Request.Builder().url(item.url)
                if (item.cookieHeader.isNotBlank()) reqBuilder.header("Cookie", item.cookieHeader)
                if (item.referer.isNotBlank()) reqBuilder.header("Referer", item.referer)
                if (item.userAgent.isNotBlank()) reqBuilder.header("User-Agent", item.userAgent)

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("服务器返回 HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("响应内容为空")
                    val serverCd = response.header("Content-Disposition")
                    val serverMime = response.header("Content-Type")
                    val finalName = CampusDownloadRules.resolveDownloadFileName(
                        url = response.request.url.toString(),
                        contentDisposition = serverCd,
                        mimeType = serverMime,
                        fallbackName = item.fileName
                    )
                    val finalMime = CampusDownloadRules.resolveMimeType(finalName, serverMime ?: item.mimeType)
                    val total = body.contentLength().takeIf { it > 0L } ?: item.totalBytes
                    if (total > CampusDownloadRules.maxDownloadBytes()) {
                        throw IllegalStateException("文件超过 512 MB 上限")
                    }

                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, finalName)
                        put(MediaStore.Downloads.MIME_TYPE, finalMime)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Campora")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val targetUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("无法创建下载文件")
                    pendingUri = targetUri

                    var read = 0L
                    var lastEmit = 0L
                    val buf = ByteArray(16 * 1024)
                    resolver.openOutputStream(targetUri)?.use { out ->
                        body.byteStream().use { input ->
                            while (true) {
                                val n = input.read(buf)
                                if (n == -1) break
                                read += n
                                if (read > CampusDownloadRules.maxDownloadBytes()) {
                                    throw IllegalStateException("文件超过 512 MB 上限")
                                }
                                out.write(buf, 0, n)
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 160L) {
                                    lastEmit = now
                                    patchItem(item.id) {
                                        it.copy(
                                            fileName = finalName,
                                            mimeType = finalMime,
                                            bytesRead = read,
                                            totalBytes = total
                                        )
                                    }
                                }
                            }
                            out.flush()
                        }
                    } ?: throw IllegalStateException("无法写入文件")

                    val doneValues = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(targetUri, doneValues, null, null)

                    patchItem(item.id, persist = true) {
                        it.copy(
                            fileName = finalName,
                            mimeType = finalMime,
                            contentUri = targetUri.toString(),
                            bytesRead = read,
                            totalBytes = if (total > 0L) total else read,
                            status = DownloadStatus.COMPLETED,
                            error = ""
                        )
                    }
                    _notice.value = "下载完成：$finalName"
                }
            } catch (e: CancellationException) {
                pendingUri?.let { uri ->
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
                throw e
            } catch (e: Exception) {
                pendingUri?.let { uri ->
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
                val msg = e.message?.takeIf { it.isNotBlank() }?.take(80) ?: "下载失败"
                patchItem(item.id, persist = true) {
                    it.copy(status = DownloadStatus.FAILED, error = msg)
                }
                _notice.value = "下载失败：${item.fileName}"
            } finally {
                activeJobs.remove(item.id)
            }
        }
        activeJobs[item.id] = job
    }

    private fun patchItem(id: String, persist: Boolean = false, transform: (CampusDownloadItem) -> CampusDownloadItem) {
        val next = _items.value.map { if (it.id == id) transform(it) else it }
        _items.value = next
        if (persist) {
            scope.launch(Dispatchers.IO) { saveIndex(next) }
        }
    }

    private fun updateItems(transform: (List<CampusDownloadItem>) -> List<CampusDownloadItem>) {
        val next = transform(_items.value)
        _items.value = next
        scope.launch(Dispatchers.IO) { saveIndex(next) }
    }

    private fun loadIndex(): List<CampusDownloadItem> = runCatching {
        val file = indexFile.baseFile
        if (!file.exists()) return emptyList()
        val text = indexFile.openRead().bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            CampusDownloadItem(
                id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null,
                fileName = o.optString("fileName").ifBlank { "download" },
                mimeType = o.optString("mimeType").ifBlank { "application/octet-stream" },
                url = o.optString("url"),
                sourceLabel = o.optString("sourceLabel").ifBlank { "校内网页" },
                contentUri = o.optString("contentUri"),
                referer = o.optString("referer"),
                userAgent = o.optString("userAgent"),
                bytesRead = o.optLong("bytesRead", 0L),
                totalBytes = o.optLong("totalBytes", -1L),
                createdAtMs = o.optLong("createdAtMs", 0L),
                status = runCatching { DownloadStatus.valueOf(o.optString("status")) }.getOrDefault(DownloadStatus.FAILED),
                error = o.optString("error")
            )
        }
    }.getOrDefault(emptyList())

    private fun saveIndex(items: List<CampusDownloadItem>) {
        runCatching {
            val arr = JSONArray()
            // Do not persist Cookie headers to disk for privacy/security.
            items.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("fileName", item.fileName)
                        .put("mimeType", item.mimeType)
                        .put("url", item.url)
                        .put("sourceLabel", item.sourceLabel)
                        .put("contentUri", item.contentUri)
                        .put("referer", item.referer)
                        .put("userAgent", item.userAgent)
                        .put("bytesRead", item.bytesRead)
                        .put("totalBytes", item.totalBytes)
                        .put("createdAtMs", item.createdAtMs)
                        .put("status", item.status.name)
                        .put("error", item.error)
                )
            }
            val stream = indexFile.startWrite()
            try {
                stream.write(arr.toString().toByteArray(Charsets.UTF_8))
                indexFile.finishWrite(stream)
            } catch (e: Exception) {
                indexFile.failWrite(stream)
                throw e
            }
        }
    }
}
