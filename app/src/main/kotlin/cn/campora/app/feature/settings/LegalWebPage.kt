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
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import cn.campora.app.BuildConfig
import cn.campora.app.data.*
import cn.campora.app.design.*

private sealed interface LegalBlock {
    data class Eyebrow(val text: String) : LegalBlock
    data class Title(val text: String) : LegalBlock
    data class Meta(val text: String) : LegalBlock
    data class Intro(val content: List<InlinePart>) : LegalBlock
    data class SectionTitle(val text: String) : LegalBlock
    data class Paragraph(val content: List<InlinePart>) : LegalBlock
    data class BulletList(val items: List<List<InlinePart>>) : LegalBlock
    data class Details(val summary: String, val body: String) : LegalBlock
    data class Footer(val text: String) : LegalBlock
}

private sealed interface InlinePart {
    data class Plain(val text: String) : InlinePart
    data class Bold(val text: String) : InlinePart
    data class Link(val text: String, val url: String) : InlinePart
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
                "a" -> {
                    val href = n.attr("href").trim()
                    val label = n.text().trim()
                    if (href.startsWith("https://") && label.isNotEmpty()) {
                        out.add(InlinePart.Link(label, href))
                    } else if (label.isNotEmpty()) {
                        out.add(if (bold) InlinePart.Bold(label) else InlinePart.Plain(label))
                    }
                }
                else -> n.childNodes().forEach { walk(it, bold) }
            }
        }
    }
    node.childNodes().forEach { walk(it) }
    return out
}

private fun parseLegalHtml(html: String): List<LegalBlock> {
    val doc = Jsoup.parse(html)
    val main = doc.selectFirst("main") ?: doc.body()
    val blocks = mutableListOf<LegalBlock>()
    fun parseElement(el: Element) {
        when (el.tagName().lowercase()) {
            "div" -> when {
                el.hasClass("meta") -> blocks.add(LegalBlock.Eyebrow(el.text().trim()))
                el.hasClass("intro") -> blocks.add(LegalBlock.Intro(parseInlineParts(el)))
                else -> el.children().forEach(::parseElement)
            }
            "h1" -> blocks.add(LegalBlock.Title(el.text().trim()))
            "h2" -> blocks.add(LegalBlock.SectionTitle(el.text().trim()))
            "p" -> {
                if (el.hasClass("meta")) blocks.add(LegalBlock.Meta(el.text().trim()))
                else blocks.add(LegalBlock.Paragraph(parseInlineParts(el)))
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
            "footer" -> blocks.add(LegalBlock.Footer(el.text().trim()))
        }
    }
    main.children().forEach(::parseElement)
    return blocks
}

private fun buildRichText(
    parts: List<InlinePart>,
    linkColor: Color,
    open: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    parts.forEach { part ->
        when (part) {
            is InlinePart.Plain -> append(part.text)
            is InlinePart.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part.text) }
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
                    ) { open(part.url) }
                )
                append(part.text)
                pop()
            }
        }
    }
}

// Pure native Compose legal reader backed by local assets/legal HTML files.
// Participates natively in Settings' GPU top spatial blur with zero WebView theme flash.
@Composable internal fun LegalWebPage(
    asset: String,
    dark: Boolean,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 28.dp
) {
    require(asset in setOf("privacy.html", "terms.html", "licenses.html"))
    val context = LocalContext.current
    val latestOpen by rememberUpdatedState(open)
    val blocks = remember(asset) {
        val raw = context.assets.open("legal/$asset").bufferedReader(Charsets.UTF_8).use { it.readText() }
            .replace("{{VERSION}}", BuildConfig.VERSION_NAME)
        parseLegalHtml(raw)
    }
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val panel = CampusPalette.panel(dark)
    val cardBorder = CampusPalette.cardBorder(dark)
    val divider = CampusPalette.divider(dark)
    val linkColor = CampusPalette.glassNavigationAccent(dark)
    val listState = key(asset) { rememberLazyListState() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = topInset, bottom = bottomInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(blocks, key = { index, _ -> "$asset-$index" }) { index, block ->
            when (block) {
                is LegalBlock.Eyebrow -> Text(
                    block.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = muted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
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
                is LegalBlock.Intro -> Box(
                    Modifier.fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .settingsCapsule(panel, cardBorder)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        buildRichText(block.content, linkColor, latestOpen),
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
                    buildRichText(block.content, linkColor, latestOpen),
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
                                buildRichText(itemParts, linkColor, latestOpen),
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
                        block.text,
                        fontSize = 13.sp,
                        color = muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}
