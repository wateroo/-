package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.ForumBoard
import com.example.data.remote.DiscuzDomExtractors
import com.example.data.remote.DiscuzHttpClient
import com.example.data.remote.DiscuzScripts
import com.example.data.remote.DiscuzUrls
import com.example.ui.theme.EnshanGlass

/**
 * In-place themed Discuz! WebView used inside BoardsScreen and BoardFeedScreen
 * when complex forum markup or WAF challenges prevent native OkHttp syncing.
 * Shares persistent cookies & real Chromium UA, harvests board lists automatically
 * from the rendered DOM, and routes board/thread taps into native screens.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbeddedForumWebView(
    url: String,
    fontSizePercent: Int,
    enhanceWebCss: Boolean,
    harvestBoards: Boolean = false,
    onBoardsExtracted: (List<ForumBoard>) -> Unit = {},
    onOpenBoardLink: ((fid: String, name: String) -> Unit)? = null,
    onOpenThreadLink: ((tid: String, title: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val glass = EnshanGlass.palette
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf(url) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var isDisposed by remember { mutableStateOf(false) }

    LaunchedEffect(glass.isDark, enhanceWebCss, fontSizePercent) {
        webViewRef?.let { wv ->
            wv.settings.textZoom = fontSizePercent.coerceIn(80, 150)
            wv.evaluateJavascript(
                DiscuzScripts.buildWebCssInjectionJs(isDark = glass.isDark, enhanceCss = enhanceWebCss),
                null,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isDisposed = true
            mainHandler.removeCallbacksAndMessages(null)
            if (DiscuzHttpClient.isWebViewSessionActive()) {
                runCatching { CookieManager.getInstance().flush() }
                DiscuzHttpClient.snapshotWebViewCookies(currentUrl)
            }
            webViewRef?.apply {
                runCatching { stopLoading() }
                runCatching { (parent as? ViewGroup)?.removeView(this) }
                runCatching { removeAllViews() }
                runCatching { destroy() }
            }
            webViewRef = null
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (isLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = glass.subtleBorder,
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            androidx.compose.runtime.key(webViewKey) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.textZoom = fontSizePercent.coerceIn(80, 150)
                        settings.allowFileAccess = false
                        settings.allowContentAccess = true
                        // Preserve genuine Chromium UA so Sec-CH-UA stays consistent
                        DiscuzHttpClient.updateUserAgent(settings.userAgentString)
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        DiscuzHttpClient.markWebViewSessionActive()
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        DiscuzHttpClient.restoreCookiesToWebView()

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url ?: return false
                                val targetStr = target.toString()
                                val scheme = target.scheme?.lowercase()
                                if (scheme != "http" && scheme != "https") {
                                    return runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, target))
                                        true
                                    }.getOrDefault(true)
                                }
                                if (!DiscuzUrls.isForumHost(targetStr)) {
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, target)) }
                                    return true
                                }

                                // Route thread taps straight into native reader when requested
                                if (onOpenThreadLink != null) {
                                    val tid = DiscuzUrls.extractTid(targetStr)
                                    if (tid != null) {
                                        onOpenThreadLink(tid, "")
                                        return true
                                    }
                                }
                                // Route board taps straight into native board feed when requested
                                if (onOpenBoardLink != null && targetStr != url && !targetStr.contains("forumlist=1")) {
                                    val fid = DiscuzUrls.extractFid(targetStr)
                                    if (fid != null && (targetStr.contains("mod=forumdisplay") || targetStr.contains("forum-"))) {
                                        onOpenBoardLink(fid, "")
                                        return true
                                    }
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                                isLoading = true
                                errorMessage = null
                                pageUrl?.let { currentUrl = it }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?,
                            ) {
                                handler?.cancel()
                                val errUrl = error?.url
                                if (errUrl.isNullOrBlank() || DiscuzUrls.isForumHost(errUrl)) {
                                    view?.stopLoading()
                                    isLoading = false
                                    errorMessage = "当前环境 Chromium WebView 与论坛服务器 SSL/TLS 不兼容（net_error -113）。请使用真机网络或外部浏览器打开。"
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    val rawDesc = error?.description?.toString().orEmpty()
                                    val isSsl = error?.errorCode == ERROR_FAILED_SSL_HANDSHAKE ||
                                        rawDesc.contains("SSL", ignoreCase = true) ||
                                        rawDesc.contains("CIPHER", ignoreCase = true) ||
                                        rawDesc.contains("HANDSHAKE", ignoreCase = true)
                                    if (isSsl) view?.stopLoading()
                                    errorMessage = if (isSsl) {
                                        "当前环境 Chromium WebView 与论坛服务器 SSL/TLS 不兼容（net_error -113）。请使用真机网络或外部浏览器打开。"
                                    } else {
                                        rawDesc.ifBlank { "网页加载失败，请检查网络连接。" }
                                    }
                                }
                            }

                            override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                isLoading = false
                                val u = pageUrl.orEmpty()
                                if (u.isNotBlank()) currentUrl = u
                                CookieManager.getInstance().flush()
                                DiscuzHttpClient.snapshotWebViewCookies(u)
                                view?.evaluateJavascript(
                                    DiscuzScripts.buildWebCssInjectionJs(
                                        isDark = glass.isDark,
                                        enhanceCss = enhanceWebCss,
                                    ),
                                    null,
                                )
                                if (harvestBoards) {
                                    val harvest: (WebView?) -> Unit = { targetView ->
                                        if (!isDisposed && targetView != null && webViewRef === targetView &&
                                            DiscuzUrls.isForumHost(u) &&
                                            !u.contains("mod=viewthread", ignoreCase = true) &&
                                            !u.contains("mod=forumdisplay", ignoreCase = true) &&
                                            !u.contains("logging", ignoreCase = true)
                                        ) {
                                            targetView.evaluateJavascript(DiscuzDomExtractors.EXTRACT_BOARDS_JS) { raw ->
                                                val boards = DiscuzDomExtractors.parseDomBoards(raw)
                                                if (boards.size >= 3) {
                                                    onBoardsExtracted(boards)
                                                }
                                            }
                                        }
                                    }
                                    harvest(view)
                                    mainHandler.postDelayed({ harvest(view) }, 900L)
                                }
                            }
                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                isDisposed = true
                                mainHandler.removeCallbacksAndMessages(null)
                                isLoading = false
                                errorMessage = "网页渲染进程已重置，请点击重试或切换至外部浏览器打开。"
                                view?.apply {
                                    runCatching { (parent as? ViewGroup)?.removeView(this) }
                                    runCatching { destroy() }
                                }
                                webViewRef = null
                                return true
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }

                        loadUrl(url)
                    }
                },
            )
            }

            errorMessage?.let { err ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(glass.backdropTop.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassStatusCard(
                        icon = Icons.Rounded.WifiOff,
                        title = "无法建立安全网页连接",
                        subtitle = err,
                        primaryActionLabel = "外部浏览器打开",
                        onPrimaryAction = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                            }
                        },
                        secondaryActionLabel = "重试",
                        onSecondaryAction = {
                            errorMessage = null
                            isDisposed = false
                            if (webViewRef != null) {
                                webViewRef?.loadUrl(currentUrl)
                            } else {
                                webViewKey++
                            }
                        },
                    )
                }
            }
        }
    }
}
