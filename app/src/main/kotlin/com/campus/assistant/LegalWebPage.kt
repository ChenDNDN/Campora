package com.campus.assistant

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/** Local, script-free documents. External HTTPS links open in the browser. */
@Composable internal fun LegalWebPage(asset:String,dark:Boolean,open:(String)->Unit,modifier:Modifier=Modifier) {
    require(asset in setOf("privacy.html","terms.html","licenses.html"))
    val context=LocalContext.current
    val latestOpen by rememberUpdatedState(open)
    val html=remember(asset,dark) {
        context.assets.open("legal/"+asset).bufferedReader(Charsets.UTF_8).use { it.readText() }
            .replace("{{THEME}}",if(dark) "dark" else "light")
            .replace("{{VERSION}}",BuildConfig.VERSION_NAME)
    }
    key(asset,dark) {
        AndroidView(factory={ ctx ->
            WebView(ctx).apply {
                setBackgroundColor(if(dark) CampusPalette.darkBackground.toArgb() else android.graphics.Color.WHITE)
                settings.javaScriptEnabled=false
                settings.domStorageEnabled=false
                settings.allowFileAccess=false
                settings.allowContentAccess=false
                settings.blockNetworkLoads=true
                webViewClient=object:WebViewClient() {
                    override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
                        if(request.isForMainFrame && request.url.scheme=="https") latestOpen(request.url.toString())
                        return true
                    }
                }
                loadDataWithBaseURL(null,html,"text/html","UTF-8",null)
            }
        },modifier=modifier,onReset=null,onRelease={ it.stopLoading();it.destroy() })
    }
}
