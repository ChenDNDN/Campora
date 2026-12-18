package cn.campora.app.feature.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LegalWebSyncTest {

    private val modernWebsitePrivacyHtml = """
        <!doctype html>
        <html lang="zh-CN">
        <body>
          <header class="nav"><a href="/">官网首页</a></header>
          <aside class="toc"><a href="#s1">目录</a></aside>
          <main>
            <span class="eyebrow">Campora · Android 法务声明</span>
            <h1>隐私政策</h1>
            <p class="meta">更新日期：2026 年 12 月 17 日 · 适用版本：1.3.13</p>
            <div class="highlights">
              <div class="hl-card"><h3>零广告追踪</h3><p>不接入任何第三方广告归因。</p></div>
              <div class="hl-card"><h3>本机加密</h3><p>Android Keystore 硬件密钥库。</p></div>
            </div>
            <div class="intro">使用 <code>api.campora.cn</code> 服务，详情见 <strong>隐私条款</strong>。</div>
            <section id="s1">
              <h2>一、本机处理的信息</h2>
              <ul>
                <li><strong>加密：</strong>AES-GCM 存储。</li>
              </ul>
              <p>外部声明：<a href="https://example.com/policy">第三方政策</a>。</p>
            </section>
            <details>
              <summary>Apache License, Version 2.0</summary>
              <pre>Apache License text</pre>
            </details>
            <footer>
              <span>Campora · Version 1.3.13</span>
              <span><a href="/terms">查看使用条款</a> · <a href="/licenses">查看开源许可</a></span>
            </footer>
          </main>
        </body>
        </html>
    """.trimIndent()

    @Test
    fun parsesModernLegalHtmlAndResolvesRelativeDocLinksWhileIgnoringChrome() {
        val blocks = LegalHtmlParser.parse(modernWebsitePrivacyHtml, requireMainElement = true)
        assertTrue(blocks.any { it == LegalBlock.Eyebrow("Campora · Android 法务声明") })
        assertTrue(blocks.any { it == LegalBlock.Title("隐私政策") })
        assertTrue(blocks.any { it == LegalBlock.Meta("更新日期：2026 年 12 月 17 日 · 适用版本：1.3.13") })
        assertTrue(blocks.any { it == LegalBlock.Highlights(listOf("零广告追踪" to "不接入任何第三方广告归因。", "本机加密" to "Android Keystore 硬件密钥库。")) })
        assertTrue(blocks.any { it is LegalBlock.Details && it.summary == "Apache License, Version 2.0" })

        val intro = blocks.filterIsInstance<LegalBlock.Intro>().single()
        assertTrue(intro.content.contains(InlinePart.Code("api.campora.cn")))
        assertTrue(intro.content.contains(InlinePart.Bold("隐私条款")))

        val footer = blocks.filterIsInstance<LegalBlock.Footer>().single()
        assertTrue(footer.content.contains(InlinePart.DocLink("查看使用条款", "terms.html")))
        assertTrue(footer.content.contains(InlinePart.DocLink("查看开源许可", "licenses.html")))

        // Header/TOC outside <main> must not leak into native blocks
        assertTrue(blocks.none { it is LegalBlock.Paragraph && it.content.toString().contains("官网首页") })
    }

    @Test
    fun syncRemoteCachesValidMainHtmlAndRejectsCorruptOrPortalPages(): Unit = runBlocking {
        val tempDir: File = Files.createTempDirectory("campora_legal_test").toFile()
        try {
            // 1. Valid HTTPS fetch caches cleanly
            val updated = LegalDocumentStore.syncRemote(tempDir, "privacy.html") { modernWebsitePrivacyHtml }
            assertNotNull(updated)
            val cached = LegalDocumentStore.readCachedHtml(tempDir, "privacy.html")
            assertEquals(modernWebsitePrivacyHtml, cached)

            // 2. Portal / 404 HTML missing <main> must NOT overwrite valid cache
            val portalRes = LegalDocumentStore.syncRemote(tempDir, "privacy.html") {
                "<html><body><div>Wi-Fi Captive Portal Login</div></body></html>"
            }
            assertNull(portalRes)
            assertEquals(modernWebsitePrivacyHtml, LegalDocumentStore.readCachedHtml(tempDir, "privacy.html"))

            // 3. Network failure preserves existing cache
            val networkErrRes = LegalDocumentStore.syncRemote(tempDir, "privacy.html") {
                throw java.io.IOException("timeout")
            }
            assertNull(networkErrRes)
            assertEquals(modernWebsitePrivacyHtml, LegalDocumentStore.readCachedHtml(tempDir, "privacy.html"))

            // 4. Corrupt cached file on disk is purged and rejected
            File(tempDir, "terms.html").writeText("corrupted_no_main_content".repeat(20))
            assertNull(LegalDocumentStore.readCachedHtml(tempDir, "terms.html"))

            // 5. CancellationException must propagate instead of returning null
            val gate = CompletableDeferred<Unit>()
            var caughtCancel = false
            val job = launch {
                try {
                    LegalDocumentStore.syncRemote(tempDir, "licenses.html") {
                        gate.await()
                        modernWebsitePrivacyHtml
                    }
                } catch (_: CancellationException) {
                    caughtCancel = true
                }
            }
            yield()
            job.cancelAndJoin()
            assertTrue(caughtCancel)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun normalizeVersionUpdatesHardcodedAndSpanVersions() {
        val rawSpan = """<p class="meta">更新日期：2026 年 12 月 17 日 · 适用版本：<span class="legal-app-version" id="legal-app-version">1.3.13</span></p><footer><span>Campora · Version <span class="legal-app-version">1.3.13</span></span></footer>"""
        val outSpan = LegalDocumentStore.normalizeVersion(rawSpan, "1.3.22")
        assertTrue(outSpan.contains(">1.3.22</span></p>"))
        assertTrue(outSpan.contains("Version <span class=\"legal-app-version\">1.3.22</span>"))

        val rawPlain = """<p class="meta">适用版本：1.3.12 · 占位 {{VERSION}}</p><footer><span>Campora · Version 1.3.13</span></footer>"""
        val outPlain = LegalDocumentStore.normalizeVersion(rawPlain, "1.3.22")
        assertTrue(outPlain.contains("适用版本：1.3.22"))
        assertTrue(outPlain.contains("占位 1.3.22"))
        assertTrue(outPlain.contains("Campora · Version 1.3.22"))
    }
}
