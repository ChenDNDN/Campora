package cn.campora.app.school.bupt

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import cn.campora.app.*
import cn.campora.app.design.*
import cn.campora.app.school.*

/** Scoped official BUPT campus web viewer (Teaching Cloud homework / campus notices).
 *  Injects persisted encrypted auth.bupt.edu.cn CAS cookies before load so BUPT SSO opens
 *  without re-entering passwords. Strictly restricted to *.bupt.edu.cn; external URLs hand off
 *  to system Custom Tabs. Never replaces Campora's native Compose screens. */
@SuppressLint("SetJavaScriptEnabled")
@Composable internal fun BuptWebViewerPage(
    title: String,
    initialUrl: String,
    ssoCookies: List<PersistedSsoCookie>,
    teachingSession: TeachingSession? = null,
    onOpenExternal: (String) -> Unit,
    onUcloudSessionCaptured: ((String, String) -> Unit)? = null,
    onDownload: ((url: String, userAgent: String, contentDisposition: String, mimeType: String, contentLength: Long, cookieHeader: String, referer: String) -> Unit)? = null,
    onClose: () -> Unit
) {
    val dark = LocalCampusDark.current
    val bg = CampusPalette.background(dark)
    val card = CampusPalette.card(dark)
    val border = CampusPalette.cardBorder(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val accent = CampusPalette.accent(dark)

    val effectiveUrl = remember(initialUrl, ssoCookies, teachingSession) {
        when {
            BuptWebSessionBridge.isUcloudUrl(initialUrl) && teachingSession == null && ssoCookies.isNotEmpty() ->
                BuptWebSessionBridge.casWrappedUrl(initialUrl)
            initialUrl.contains("mymob.bupt.edu.cn", ignoreCase = true) && ssoCookies.isNotEmpty() ->
                BuptWebSessionBridge.casWrappedUrl(initialUrl)
            else -> initialUrl
        }
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val latestTeachingSession by rememberUpdatedState(teachingSession)
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf(effectiveUrl) }
    var canGoBack by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf("") }

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    LaunchedEffect(ssoCookies, teachingSession) {
        BuptWebSessionBridge.syncCookies(ssoCookies)
        BuptWebSessionBridge.seedUcloudSession(teachingSession)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        Modifier.fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Slim top status & quick action bar (leaves room for CampusFixedHeader back disc on left)
        Row(
            Modifier.fillMaxWidth()
                .height(68.dp)
                .padding(start = 74.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (ssoCookies.isNotEmpty()) "北邮统一身份免密访问" else "北邮官方网页",
                    fontSize = 11.sp,
                    color = muted,
                    maxLines = 1
                )
            }
            if (canGoBack) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(card)
                        .then(if (border.alpha > 0f) Modifier.border(.5.dp, border, RoundedCornerShape(50)) else Modifier)
                        .campusClickable(role = Role.Button) { webViewRef?.goBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ArrowBack, "网页后退", tint = ink, modifier = Modifier.size(18.dp))
                }
            }
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(card)
                    .then(if (border.alpha > 0f) Modifier.border(.5.dp, border, RoundedCornerShape(50)) else Modifier)
                    .campusClickable(role = Role.Button) {
                        loadError = ""
                        BuptWebSessionBridge.syncCookies(ssoCookies)
                        BuptWebSessionBridge.seedUcloudSession(teachingSession)
                        webViewRef?.reload()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Refresh, "刷新网页", tint = ink, modifier = Modifier.size(18.dp))
            }
            Box(
                Modifier.height(38.dp).clip(RoundedCornerShape(50)).background(card)
                    .then(if (border.alpha > 0f) Modifier.border(.5.dp, border, RoundedCornerShape(50)) else Modifier)
                    .campusClickable(role = Role.Button) { onOpenExternal(currentUrl.ifBlank { initialUrl }) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("浏览器 ↗", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ink)
            }
        }

        if (loading && progress < 100) {
            LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = accent,
                trackColor = CampusPalette.divider(dark)
            )
        } else {
            Box(Modifier.fillMaxWidth().height(.5.dp).background(CampusPalette.divider(dark)))
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                BuptWebSessionBridge.syncCookies(ssoCookies)
                BuptWebSessionBridge.seedUcloudSession(teachingSession)
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    if (onDownload != null) {
                        setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                            val cookieHeader = runCatching { CookieManager.getInstance().getCookie(url).orEmpty() }.getOrDefault("")
                            val referer = currentUrl.ifBlank { initialUrl }
                            onDownload(url, userAgent.orEmpty(), contentDisposition.orEmpty(), mimetype.orEmpty(), contentLength, cookieHeader, referer)
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                            loading = newProgress < 100
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            loading = true
                            loadError = ""
                            if (!url.isNullOrBlank()) currentUrl = url
                            canGoBack = view?.canGoBack() == true
                            if (BuptWebSessionBridge.isUcloudUrl(url)) {
                                BuptWebSessionBridge.ucloudLocalStorageSeedJs(latestTeachingSession)?.let { js ->
                                    view?.evaluateJavascript(js, null)
                                }
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false
                            if (!url.isNullOrBlank()) currentUrl = url
                            canGoBack = view?.canGoBack() == true
                            if (BuptWebSessionBridge.isUcloudUrl(url)) {
                                BuptWebSessionBridge.ucloudLocalStorageSeedJs(latestTeachingSession)?.let { js ->
                                    view?.evaluateJavascript(js, null)
                                }
                            }
                            fitDesktopViewportIfNeeded(view, url)
                            view?.postDelayed({
                                if (view.isAttachedToWindow) {
                                    fitDesktopViewportIfNeeded(view, view.url ?: url)
                                }
                            }, 650L)
                            if (url?.contains("ucloud.bupt.edu.cn", ignoreCase = true) == true) {
                                val immediate = BuptWebSessionBridge.extractUcloudCookies()
                                if (immediate != null) {
                                    onUcloudSessionCaptured?.invoke(immediate.first, immediate.second)
                                } else {
                                    view?.postDelayed({
                                        BuptWebSessionBridge.extractUcloudCookies()?.let { (token, uuid) ->
                                            onUcloudSessionCaptured?.invoke(token, uuid)
                                        }
                                    }, 900L)
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                loading = false
                                val desc = error?.description?.toString().orEmpty().trim()
                                loadError = if (desc.isNotBlank()) "网页暂时无法打开（$desc）" else "网页暂时无法打开，请检查网络或校园网连接"
                            }
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: SslErrorHandler?,
                            error: SslError?
                        ) {
                            handler?.cancel()
                            loading = false
                            loadError = "站点安全证书校验失败，可尝试在系统浏览器中打开"
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            loading = false
                            loadError = "网页渲染进程已中断，请点击重试"
                            return true
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            if (target.isBlank()) return false
                            if (BuptWebSessionBridge.isAllowedUrl(target)) return false
                            onOpenExternal(target)
                            return true
                        }
                    }
                    webViewRef = this
                    loadUrl(effectiveUrl)
                }
            }
        )
        if (loadError.isNotBlank()) {
            Box(
                Modifier.fillMaxSize()
                    .background(bg)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CampusEmptyState(
                    title = "无法打开页面",
                    subtitle = loadError,
                    icon = SettingsGlyphs.info,
                    actionLabel = "重新加载",
                    onAction = {
                        loadError = ""
                        BuptWebSessionBridge.syncCookies(ssoCookies)
                        BuptWebSessionBridge.seedUcloudSession(teachingSession)
                        webViewRef?.loadUrl(effectiveUrl)
                    }
                )
            }
        }
        }
    }
}

/** Scales desktop-only wide pages cleanly to fit screen width while leaving mobile pages and CAS logins untouched. */
private fun fitDesktopViewportIfNeeded(view: WebView?, url: String?) {
    if (view == null || url.isNullOrBlank()) return
    if (url.contains("auth.bupt.edu.cn", ignoreCase = true)) return
    val density = view.resources.displayMetrics.density.coerceAtLeast(1f)
    val dpWidth = (view.width / density).toInt()
    if (dpWidth <= 0) return
    val js = """
        (function() {
          try {
            var href = location.href;
            var meta = document.querySelector('meta[name="viewport"]');
            if (window.__camporaFitUrl === href && meta && meta.getAttribute('data-campora-fit') === '1') return;
            var docEl = document.documentElement;
            var body = document.body;
            var contentW = Math.max(
              docEl ? (docEl.scrollWidth || 0) : 0,
              body ? (body.scrollWidth || 0) : 0
            );
            var dpW = $dpWidth;
            if (contentW > dpW + 24) {
              var fitScale = Math.max(0.25, Math.min(1.0, dpW / contentW));
              var minScale = Math.max(0.2, fitScale * 0.85);
              if (!meta) {
                meta = document.createElement('meta');
                meta.name = 'viewport';
                (document.head || docEl).appendChild(meta);
              }
              meta.setAttribute(
                'content',
                'width=' + Math.round(contentW) +
                ', initial-scale=' + fitScale.toFixed(4) +
                ', minimum-scale=' + minScale.toFixed(4) +
                ', maximum-scale=5.0, user-scalable=yes'
              );
              meta.setAttribute('data-campora-fit', '1');
              window.__camporaFitUrl = href;
            }
          } catch (e) {}
        })();
    """.trimIndent()
    view.evaluateJavascript(js, null)
}
