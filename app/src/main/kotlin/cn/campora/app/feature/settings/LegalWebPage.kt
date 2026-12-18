package cn.campora.app.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.io.File
import java.util.concurrent.TimeUnit
import cn.campora.app.BuildConfig
import cn.campora.app.data.*
import cn.campora.app.design.*

internal sealed interface LegalBlock {
    data class Eyebrow(val text: String) : LegalBlock
    data class Title(val text: String) : LegalBlock
    data class Meta(val text: String) : LegalBlock
    data class Highlights(val items: List<Pair<String, String>>) : LegalBlock
    data class Intro(val content: List<InlinePart>) : LegalBlock
    data class SectionTitle(val text: String) : LegalBlock
    data class Paragraph(val content: List<InlinePart>) : LegalBlock
    data class BulletList(val items: List<List<InlinePart>>) : LegalBlock
    data class Details(val summary: String, val body: String) : LegalBlock
    data class Footer(val content: List<InlinePart>) : LegalBlock
}

internal sealed interface InlinePart {
    data class Plain(val text: String) : InlinePart
    data class Bold(val text: String) : InlinePart
    data class Code(val text: String) : InlinePart
    data class Link(val text: String, val url: String) : InlinePart
    data class DocLink(val text: String, val asset: String) : InlinePart
}

internal object LegalHtmlParser {
    private val allowedAssets = setOf("privacy.html", "terms.html", "licenses.html")

    internal fun resolveDocAsset(href: String): String? {
        val normalized = href.trim().substringBefore('#').substringBefore('?').trimEnd('/')
        return when (normalized) {
            "/privacy", "privacy.html", "https://campora.cn/privacy", "https://www.campora.cn/privacy" -> "privacy.html"
            "/terms", "terms.html", "https://campora.cn/terms", "https://www.campora.cn/terms" -> "terms.html"
            "/licenses", "licenses.html", "https://campora.cn/licenses", "https://www.campora.cn/licenses" -> "licenses.html"
            else -> null
        }?.takeIf { it in allowedAssets }
    }

    private fun parseInlineParts(node: Node): List<InlinePart> {
        val out = mutableListOf<InlinePart>()
        fun walk(n: Node, bold: Boolean = false) {
            when (n) {
                is TextNode -> {
                    val t = n.text()
                    if (t.isNotEmpty()) out.add(if (bold) InlinePart.Bold(t) else InlinePart.Plain(t))
                }
                is Element -> when (n.tagName().lowercase()) {
                    "strong", "b" -> n.childNodes().forEach { walk(it, bold = true) }
                    "code" -> {
                        val code = n.text()
                        if (code.isNotEmpty()) out.add(InlinePart.Code(code))
                    }
                    "a" -> {
                        val href = n.attr("href").trim()
                        val label = n.text().trim()
                        val internalAsset = resolveDocAsset(href)
                        when {
                            label.isEmpty() -> Unit
                            internalAsset != null -> out.add(InlinePart.DocLink(label, internalAsset))
                            href.startsWith("https://") -> out.add(InlinePart.Link(label, href))
                            else -> out.add(if (bold) InlinePart.Bold(label) else InlinePart.Plain(label))
                        }
                    }
                    else -> n.childNodes().forEach { walk(it, bold) }
                }
            }
        }
        node.childNodes().forEach { walk(it) }
        return out
    }

    private fun parseFooterParts(footer: Element): List<InlinePart> {
        val spans = footer.select("> span")
        if (spans.isEmpty()) return parseInlineParts(footer)
        val out = mutableListOf<InlinePart>()
        spans.forEachIndexed { idx, span ->
            if (idx > 0) out.add(InlinePart.Plain("\n"))
            out.addAll(parseInlineParts(span))
        }
        return out
    }

    fun parse(html: String, requireMainElement: Boolean = false): List<LegalBlock> {
        val doc = Jsoup.parse(html)
        val main = doc.selectFirst("main") ?: if (requireMainElement) return emptyList() else doc.body()
        val blocks = mutableListOf<LegalBlock>()
        fun parseElement(el: Element) {
            when (el.tagName().lowercase()) {
                "span" -> if (el.hasClass("eyebrow")) {
                    el.text().trim().takeIf { it.isNotEmpty() }?.let { blocks.add(LegalBlock.Eyebrow(it)) }
                }
                "div" -> when {
                    el.hasClass("meta") -> el.text().trim().takeIf { it.isNotEmpty() }?.let { blocks.add(LegalBlock.Eyebrow(it)) }
                    el.hasClass("intro") -> blocks.add(LegalBlock.Intro(parseInlineParts(el)))
                    el.hasClass("highlights") -> {
                        val items = el.select("> .hl-card").mapNotNull { card ->
                            val title = card.selectFirst("h3, strong")?.text()?.trim().orEmpty()
                            val desc = card.selectFirst("p")?.text()?.trim().orEmpty()
                            if (title.isNotEmpty() && desc.isNotEmpty()) title to desc else null
                        }
                        if (items.isNotEmpty()) blocks.add(LegalBlock.Highlights(items))
                    }
                    else -> el.children().forEach(::parseElement)
                }
                "h1" -> el.text().trim().takeIf { it.isNotEmpty() }?.let { blocks.add(LegalBlock.Title(it)) }
                "h2" -> el.text().trim().takeIf { it.isNotEmpty() }?.let { blocks.add(LegalBlock.SectionTitle(it)) }
                "p" -> {
                    val text = el.text().trim()
                    if (el.hasClass("meta")) {
                        if (text.isNotEmpty()) blocks.add(LegalBlock.Meta(text))
                    } else {
                        val parts = parseInlineParts(el)
                        if (parts.isNotEmpty()) blocks.add(LegalBlock.Paragraph(parts))
                    }
                }
                "ul" -> {
                    val items = el.select("> li").map(::parseInlineParts).filter { it.isNotEmpty() }
                    if (items.isNotEmpty()) blocks.add(LegalBlock.BulletList(items))
                }
                "details" -> {
                    val summary = el.selectFirst("summary")?.text()?.trim().orEmpty()
                    val pre = el.selectFirst("pre")?.wholeText()?.trim()
                        ?: el.children().filter { it.tagName().lowercase() != "summary" }.joinToString("\n\n") { it.text().trim() }
                    if (summary.isNotEmpty()) blocks.add(LegalBlock.Details(summary, pre))
                }
                "section" -> el.children().forEach(::parseElement)
                "footer" -> {
                    val parts = parseFooterParts(el)
                    if (parts.isNotEmpty()) blocks.add(LegalBlock.Footer(parts))
                }
            }
        }
        main.children().forEach(::parseElement)
        return blocks
    }
}

internal object LegalDocumentStore {
    private const val MAX_HTML_BYTES = 2 * 1024 * 1024
    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun urlForAsset(asset: String): String = when (asset) {
        "privacy.html" -> "https://campora.cn/privacy"
        "terms.html" -> "https://campora.cn/terms"
        "licenses.html" -> "https://campora.cn/licenses"
        else -> error("unsupported legal asset: $asset")
    }

    fun readCachedHtml(cacheDir: File, asset: String): String? {
        val target = File(cacheDir, asset)
        if (!target.isFile || target.length() !in 200L..MAX_HTML_BYTES.toLong()) return null
        val text = runCatching { target.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        if (LegalHtmlParser.parse(text, requireMainElement = true).isEmpty()) {
            runCatching { target.delete() }
            return null
        }
        return text
    }

    fun writeCachedHtmlAtomic(cacheDir: File, asset: String, html: String): Boolean {
        if (html.toByteArray(Charsets.UTF_8).size > MAX_HTML_BYTES) return false
        if (LegalHtmlParser.parse(html, requireMainElement = true).isEmpty()) return false
        return runCatching {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val tmp = File(cacheDir, "$asset.tmp")
            val dest = File(cacheDir, asset)
            tmp.writeText(html, Charsets.UTF_8)
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                dest.writeText(html, Charsets.UTF_8)
                tmp.delete()
            }
            true
        }.getOrDefault(false)
    }

    private val versionPattern = Regex("""(适用版本：\s*(?:<span[^>]*>)?)\d+(?:\.\d+)*((?:</span>)?)""")
    private val footerVersionPattern = Regex("""(Campora\s*·\s*Version\s*(?:<span[^>]*>)?)\d+(?:\.\d+)*((?:</span>)?)""")

    internal fun normalizeVersion(html: String, appVersion: String = BuildConfig.VERSION_NAME): String {
        val replaced = html.replace("{{VERSION}}", appVersion)
        val withTop = versionPattern.replace(replaced) { m -> "${m.groupValues[1]}$appVersion${m.groupValues[2]}" }
        return footerVersionPattern.replace(withTop) { m -> "${m.groupValues[1]}$appVersion${m.groupValues[2]}" }
    }

    fun fetchHttpsText(url: String): String {
        require(url.startsWith("https://"))
        val req = Request.Builder()
            .url(url)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Cache-Control", "no-cache")
            .header("Accept", "text/html,application/xhtml+xml")
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            check(resp.isSuccessful) { "HTTP ${resp.code}" }
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            check(contentType.isEmpty() || contentType.contains("html") || contentType.contains("text/plain"))
            val body = resp.body?.string().orEmpty()
            check(body.length in 200..MAX_HTML_BYTES)
            return body
        }
    }

    suspend fun syncRemote(
        cacheDir: File,
        asset: String,
        fetchHtml: suspend (String) -> String = ::fetchHttpsText
    ): String? {
        return try {
            val html = fetchHtml(urlForAsset(asset))
            if (LegalHtmlParser.parse(html, requireMainElement = true).isEmpty()) return null
            writeCachedHtmlAtomic(cacheDir, asset, html)
            html
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}

private fun buildRichText(
    parts: List<InlinePart>,
    linkColor: Color,
    codeBg: Color,
    openExternal: (String) -> Unit,
    openInternalDoc: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    parts.forEach { part ->
        when (part) {
            is InlinePart.Plain -> append(part.text)
            is InlinePart.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part.text) }
            is InlinePart.Code -> withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    background = codeBg
                )
            ) { append(" ${part.text} ") }
            is InlinePart.Link -> {
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = part.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    ) { openExternal(part.url) }
                )
                append(part.text)
                pop()
            }
            is InlinePart.DocLink -> {
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = "legal:${part.asset}",
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    ) { openInternalDoc(part.asset) }
                )
                append(part.text)
                pop()
            }
        }
    }
}

// Native Compose legal reader backed by local cache + assets fallback and silent background HTTPS sync.
// Participates natively in Settings' GPU top spatial blur with zero WebView theme flash.
@Composable internal fun LegalWebPage(
    asset: String,
    dark: Boolean,
    open: (String) -> Unit,
    onOpenDoc: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 28.dp
) {
    require(asset in setOf("privacy.html", "terms.html", "licenses.html"))
    val context = LocalContext.current
    val latestOpen by rememberUpdatedState(open)
    val latestOpenDoc by rememberUpdatedState(onOpenDoc)
    val cacheDir = remember(context) { File(context.applicationContext.filesDir, "legal_cache") }
    var blocks by remember(asset) {
        val raw = LegalDocumentStore.normalizeVersion(
            context.assets.open("legal/$asset").bufferedReader(Charsets.UTF_8).use { it.readText() }
        )
        mutableStateOf(LegalHtmlParser.parse(raw))
    }
    LaunchedEffect(asset) {
        val cached = withContext(Dispatchers.IO) { LegalDocumentStore.readCachedHtml(cacheDir, asset) }
        if (cached != null) {
            val cachedBlocks = withContext(Dispatchers.Default) {
                LegalHtmlParser.parse(LegalDocumentStore.normalizeVersion(cached), requireMainElement = true)
            }
            if (cachedBlocks.isNotEmpty()) blocks = cachedBlocks
        }
        val remote = withContext(Dispatchers.IO) { LegalDocumentStore.syncRemote(cacheDir, asset) }
        if (remote != null) {
            val remoteBlocks = withContext(Dispatchers.Default) {
                LegalHtmlParser.parse(LegalDocumentStore.normalizeVersion(remote), requireMainElement = true)
            }
            if (remoteBlocks.isNotEmpty() && remoteBlocks != blocks) blocks = remoteBlocks
        }
    }
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val panel = CampusPalette.panel(dark)
    val codeBg = CampusPalette.control(dark).copy(alpha = if (dark) .65f else .6f)
    val cardBorder = CampusPalette.cardBorder(dark)
    val divider = CampusPalette.divider(dark)
    val linkColor = CampusPalette.glassNavigationAccent(dark)
    val handleInternalDoc: (String) -> Unit = { targetAsset ->
        val nav = latestOpenDoc
        if (nav != null) nav(targetAsset)
        else latestOpen(LegalDocumentStore.urlForAsset(targetAsset))
    }
    val listState = key(asset) { rememberLazyListState() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = topInset, bottom = bottomInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(blocks, key = { index, _ -> "$asset-$index" }) { index, block ->
            when (block) {
                is LegalBlock.Eyebrow -> Box(
                    Modifier.padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(linkColor.copy(alpha = if (dark) .16f else .10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        block.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = linkColor
                    )
                }
                is LegalBlock.Title -> Text(
                    block.text,
                    fontSize = 28.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                is LegalBlock.Meta -> Text(
                    block.text,
                    fontSize = 13.sp,
                    color = muted,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
                is LegalBlock.Highlights -> BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    val columns = if (maxWidth < 340.dp) 1 else 2
                    val rows = block.items.chunked(columns)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { (hlTitle, hlDesc) ->
                                    Column(
                                        Modifier.weight(1f)
                                            .fillMaxHeight()
                                            .settingsCapsule(panel, cardBorder)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            hlTitle,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ink
                                        )
                                        Text(
                                            hlDesc,
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp,
                                            color = muted
                                        )
                                    }
                                }
                                if (rowItems.size < columns) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                is LegalBlock.Intro -> Box(
                    Modifier.fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .settingsCapsule(panel, cardBorder)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        buildRichText(block.content, linkColor, codeBg, latestOpen, handleInternalDoc),
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = ink
                    )
                }
                is LegalBlock.SectionTitle -> Column(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(thickness = .5.dp, color = divider)
                    Text(
                        block.text,
                        fontSize = 19.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                is LegalBlock.Paragraph -> Text(
                    buildRichText(block.content, linkColor, codeBg, latestOpen, handleInternalDoc),
                    fontSize = 15.sp,
                    lineHeight = 25.sp,
                    color = ink,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                is LegalBlock.BulletList -> Column(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    block.items.forEach { itemParts ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("•", fontSize = 15.sp, lineHeight = 25.sp, color = muted)
                            Text(
                                buildRichText(itemParts, linkColor, codeBg, latestOpen, handleInternalDoc),
                                fontSize = 15.sp,
                                lineHeight = 25.sp,
                                color = ink,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                is LegalBlock.Details -> {
                    var expanded by remember(asset, index) { mutableStateOf(false) }
                    Column(Modifier.fillMaxWidth().settingsCapsule(panel, cardBorder)) {
                        Row(
                            Modifier.fillMaxWidth()
                                .settingsRowHeight()
                                .campusClickable(role = Role.Button) { expanded = !expanded }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                block.summary,
                                Modifier.weight(1f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = ink
                            )
                            Icon(
                                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (expanded) "收起" else "展开",
                                tint = muted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        AnimatedVisibility(
                            visible = expanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                HorizontalDivider(
                                    Modifier.padding(horizontal = 16.dp),
                                    thickness = .5.dp,
                                    color = divider
                                )
                                Box(
                                    Modifier.fillMaxWidth()
                                        .padding(14.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CampusPalette.control(dark).copy(alpha = if (dark) .6f else .55f))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        block.body,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = muted
                                    )
                                }
                            }
                        }
                    }
                }
                is LegalBlock.Footer -> Column(
                    Modifier.fillMaxWidth().padding(top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(thickness = .5.dp, color = divider)
                    Text(
                        buildRichText(block.content, linkColor, codeBg, latestOpen, handleInternalDoc),
                        fontSize = 13.sp,
                        lineHeight = 22.sp,
                        color = muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}
