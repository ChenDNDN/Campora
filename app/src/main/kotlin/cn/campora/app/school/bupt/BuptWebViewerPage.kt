package cn.campora.app.school.bupt

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
    onOpenExternal: (String) -> Unit,
    onUcloudSessionCaptured: ((String, String) -> Unit)? = null,
    onClose: () -> Unit
) {
    val dark = LocalCampusDark.current
    val bg = CampusPalette.background(dark)
    val card = CampusPalette.card(dark)
    val border = CampusPalette.cardBorder(dark)
    val ink = CampusPalette.ink(dark)
    val muted = CampusPalette.muted(dark)
    val accent = CampusPalette.accent(dark)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var canGoBack by remember { mutableStateOf(false) }

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    LaunchedEffect(ssoCookies) {
        BuptWebSessionBridge.syncCookies(ssoCookies)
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
                        BuptWebSessionBridge.syncCookies(ssoCookies)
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

        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                BuptWebSessionBridge.syncCookies(ssoCookies)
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
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                            loading = newProgress < 100
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            loading = true
                            if (!url.isNullOrBlank()) currentUrl = url
                            canGoBack = view?.canGoBack() == true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            loading = false
                            if (!url.isNullOrBlank()) currentUrl = url
                            canGoBack = view?.canGoBack() == true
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

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val target = request?.url?.toString().orEmpty()
                            if (target.isBlank()) return false
                            if (BuptWebSessionBridge.isAllowedUrl(target)) return false
                            onOpenExternal(target)
                            return true
                        }
                    }
                    webViewRef = this
                    loadUrl(initialUrl)
                }
            }
        )
    }
}
