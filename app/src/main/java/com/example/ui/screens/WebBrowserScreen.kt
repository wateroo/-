package com.example.ui.screens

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
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AccountInfo
import com.example.data.model.ForumBoard
import com.example.data.remote.DiscuzDomExtractors
import com.example.data.remote.DiscuzHttpClient
import com.example.data.remote.DiscuzScripts
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassStatusCard
import com.example.ui.theme.EnshanGlass
import androidx.compose.material.icons.rounded.WifiOff

/**
 * Enhanced persistent-cookie WebView fallback screen for login, CAPTCHA verification,
 * voting polls, replying/posting with zero-permission multi-image upload, and full web access.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebBrowserScreen(
    initialUrl: String,
    titleHint: String,
    isDark: Boolean,
    fontSizePercent: Int,
    enhanceWebCss: Boolean,
    onBack: () -> Unit,
    onCopyLink: (String) -> Unit,
    onShareLink: (String, String) -> Unit,
    onSessionUpdated: (AccountInfo?) -> Unit,
    onBoardsExtracted: (List<ForumBoard>) -> Unit = {},
) {
    val context = LocalContext.current
    val glass = EnshanGlass.palette
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf(titleHint.ifBlank { "恩山原网页" }) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var webErrorMessage by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var hasReturned by remember { mutableStateOf(false) }
    var pendingReturnRunnable by remember { mutableStateOf<Runnable?>(null) }

    val finishAndReturn: (AccountInfo?) -> Unit = { accountHint ->
        if (!hasReturned) {
            hasReturned = true
            pendingReturnRunnable?.let(mainHandler::removeCallbacks)
            pendingReturnRunnable = null
            if (DiscuzHttpClient.isWebViewSessionActive()) {
                runCatching { CookieManager.getInstance().flush() }
                DiscuzHttpClient.snapshotWebViewCookies(currentUrl)
            }
            onSessionUpdated(accountHint)
            onBack()
        }
    }

    val extractDomAndReturn: (WebView?) -> Unit = { wv ->
        if (!hasReturned) {
            if (DiscuzHttpClient.isWebViewSessionActive()) {
                runCatching { CookieManager.getInstance().flush() }
                DiscuzHttpClient.snapshotWebViewCookies(currentUrl)
            }
            if (wv == null) {
                finishAndReturn(null)
            } else {
                val u = wv.url.orEmpty()
                val shouldHarvestBoards = DiscuzUrls.isForumHost(u) &&
                    !u.contains("mod=viewthread", ignoreCase = true) &&
                    !u.contains("logging", ignoreCase = true)
                if (shouldHarvestBoards) {
                    wv.evaluateJavascript(DiscuzDomExtractors.EXTRACT_BOARDS_JS) { rawBoards ->
                        val boards = DiscuzDomExtractors.parseDomBoards(rawBoards)
                        if (boards.size >= 3) {
                            onBoardsExtracted(boards)
                        }
                        wv.evaluateJavascript(DiscuzDomExtractors.EXTRACT_ACCOUNT_JS) { rawAcc ->
                            finishAndReturn(DiscuzDomExtractors.parseDomAccount(rawAcc))
                        }
                    }
                } else {
                    wv.evaluateJavascript(DiscuzDomExtractors.EXTRACT_ACCOUNT_JS) { raw ->
                        finishAndReturn(DiscuzDomExtractors.parseDomAccount(raw))
                    }
                }
            }
        }
    }

    val scheduleAutoReturn: (WebView?, Long) -> Unit = { wv, delayMs ->
        if (!hasReturned && pendingReturnRunnable == null) {
            val r = Runnable { extractDomAndReturn(wv) }
            pendingReturnRunnable = r
            mainHandler.postDelayed(r, delayMs)
        }
    }

    // Zero-permission Android Photo Picker supporting multi-image selection for posting/replying
    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 9),
    ) { uris ->
        val cb = filePathCallback
        filePathCallback = null
        if (cb != null) {
            cb.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        }
    }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val cb = filePathCallback
        filePathCallback = null
        if (cb != null) {
            cb.onReceiveValue(if (uri == null) null else arrayOf(uri))
        }
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            extractDomAndReturn(wv)
        }
    }

    LaunchedEffect(isDark, enhanceWebCss, fontSizePercent) {
        webViewRef?.let { wv ->
            wv.settings.textZoom = fontSizePercent.coerceIn(80, 150)
            wv.evaluateJavascript(
                DiscuzScripts.buildWebCssInjectionJs(isDark = isDark, enhanceCss = enhanceWebCss),
                null,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingReturnRunnable?.let(mainHandler::removeCallbacks)
            pendingReturnRunnable = null
            mainHandler.removeCallbacksAndMessages(null)
            filePathCallback?.onReceiveValue(null)
            filePathCallback = null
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.backdropTop)
            .statusBarsPadding(),
    ) {
        // Glass Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = { extractDomAndReturn(webViewRef) },
                modifier = Modifier.testTag("web_close_button"),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = glass.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = currentUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(
                icon = Icons.Rounded.ContentCopy,
                contentDescription = "复制链接",
                onClick = { onCopyLink(currentUrl) },
            )
            GlassIconButton(
                icon = Icons.Rounded.Share,
                contentDescription = "分享链接到电脑",
                onClick = { onShareLink(pageTitle, currentUrl) },
            )
            val isLoginEntry = initialUrl.contains("logging", ignoreCase = true) || initialUrl.contains("mod=logging", ignoreCase = true)
            val isBoardEntry = initialUrl.contains("forumlist", ignoreCase = true) || titleHint.contains("板块")
            if (isLoginEntry || isBoardEntry) {
                Spacer(Modifier.width(4.dp))
                TextButton(
                    onClick = { extractDomAndReturn(webViewRef) },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = if (isLoginEntry) "完成并返回" else "同步并返回",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = glass.inkPrimary,
                    )
                }
            }
        }

        if (isLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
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
                        // Keep WebView's genuine Chromium UA so Sec-CH-UA matches and doesn't trigger sliders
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
                                val scheme = target.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") {
                                    return if (DiscuzUrls.isForumHost(target.toString())) {
                                        false
                                    } else {
                                        runCatching {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, target))
                                        }
                                        true
                                    }
                                }
                                return runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, target))
                                    true
                                }.getOrDefault(true)
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                webErrorMessage = null
                                url?.let { currentUrl = it }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?,
                            ) {
                                // Safely cancel invalid/failed TLS handshakes (never bypass verification)
                                handler?.cancel()
                                val errUrl = error?.url
                                if (errUrl.isNullOrBlank() || DiscuzUrls.isForumHost(errUrl)) {
                                    view?.stopLoading()
                                    isLoading = false
                                    webErrorMessage = "当前模拟器/网络的 Chromium WebView 与论坛服务器 SSL/TLS 加密协议不兼容（net_error -113）。出于安全考虑不会绕过证书校验，建议在真机网络或外部浏览器中打开。"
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
                                    val isSslError = error?.errorCode == ERROR_FAILED_SSL_HANDSHAKE ||
                                        rawDesc.contains("SSL", ignoreCase = true) ||
                                        rawDesc.contains("CIPHER", ignoreCase = true) ||
                                        rawDesc.contains("HANDSHAKE", ignoreCase = true)
                                    if (isSslError) {
                                        view?.stopLoading()
                                    }
                                    webErrorMessage = when {
                                        isSslError ->
                                            "当前模拟器/网络的 Chromium WebView 与论坛服务器 SSL/TLS 加密协议不兼容（net_error -113）。出于安全考虑不会绕过证书校验，建议在真机网络或外部浏览器中打开。"
                                        rawDesc.isNotBlank() -> rawDesc
                                        else -> "网页加载失败，请检查网络连接。"
                                    }
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                val u = url.orEmpty()
                                u.let { currentUrl = it }
                                view?.title?.takeIf { it.isNotBlank() }?.let { pageTitle = it }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                CookieManager.getInstance().flush()
                                DiscuzHttpClient.snapshotWebViewCookies(u)
                                view?.evaluateJavascript(
                                    DiscuzScripts.buildWebCssInjectionJs(
                                        isDark = isDark,
                                        enhanceCss = enhanceWebCss,
                                    ),
                                    null,
                                )

                                // Harvest boards cleanly via compact JS from any forum index/home page (not just URLs containing forum.php)
                                val harvestFromDom: (WebView?) -> Unit = { targetView ->
                                    if (!hasReturned &&
                                        targetView != null &&
                                        webViewRef === targetView &&
                                        DiscuzUrls.isForumHost(u) &&
                                        !u.contains("mod=viewthread", ignoreCase = true) &&
                                        !u.contains("mod=forumdisplay", ignoreCase = true) &&
                                        !u.contains("logging", ignoreCase = true)
                                    ) {
                                        targetView.evaluateJavascript(DiscuzDomExtractors.EXTRACT_BOARDS_JS) { rawBoards ->
                                            val boards = DiscuzDomExtractors.parseDomBoards(rawBoards)
                                            if (boards.size >= 3) {
                                                onBoardsExtracted(boards)
                                            }
                                        }
                                    }
                                }
                                harvestFromDom(view)
                                mainHandler.postDelayed({ harvestFromDom(view) }, 900L)

                                // Automatic login completion detection & return to app
                                val isLoginFlow = initialUrl.contains("logging", ignoreCase = true)
                                if (isLoginFlow && !hasReturned) {
                                    val leftLoginPage = !u.contains("logging", ignoreCase = true) &&
                                        (u.contains("forum.php") || u.contains("home.php") || u.contains("mod=space"))
                                    val hasAuthCookie = DiscuzHttpClient.hasDiscuzAuthCookie()
                                    if (leftLoginPage && hasAuthCookie) {
                                        scheduleAutoReturn(view, 900L)
                                    } else {
                                        view?.evaluateJavascript(DiscuzDomExtractors.EXTRACT_ACCOUNT_JS) { raw ->
                                            val parsed = DiscuzDomExtractors.parseDomAccount(raw)
                                            if (parsed?.isLoggedIn == true) {
                                                scheduleAutoReturn(view, 700L)
                                            }
                                        }
                                    }
                                }
                            }
                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                mainHandler.removeCallbacksAndMessages(null)
                                isLoading = false
                                webErrorMessage = "网页渲染进程已重置，请点击重试或使用外部浏览器打开。"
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

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                title?.takeIf { it.isNotBlank() }?.let { pageTitle = it }
                            }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                callback: ValueCallback<Array<Uri>>?,
                                params: FileChooserParams?,
                            ): Boolean {
                                filePathCallback?.onReceiveValue(null)
                                filePathCallback = callback
                                val allowMultiple = params?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                                val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                if (allowMultiple) {
                                    multiPhotoPicker.launch(request)
                                } else {
                                    singlePhotoPicker.launch(request)
                                }
                                return true
                            }
                        }

                        loadUrl(initialUrl)
                    }
                },
            )
            }

            webErrorMessage?.let { err ->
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
                            webErrorMessage = null
                            if (webViewRef != null) {
                                webViewRef?.loadUrl(currentUrl)
                            } else {
                                webViewKey++
                            }
                        },
                    )
                }
            }

            // Floating glass browser action capsule
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp, start = 20.dp, end = 20.dp),
            ) {
                GlassCard(
                    shape = CircleShape,
                    strong = true,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "网页后退",
                            onClick = { webViewRef?.goBack() },
                            tint = if (canGoBack) glass.inkPrimary else glass.inkTertiary.copy(alpha = 0.4f),
                        )
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "网页前进",
                            onClick = { webViewRef?.goForward() },
                            tint = if (canGoForward) glass.inkPrimary else glass.inkTertiary.copy(alpha = 0.4f),
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "刷新网页",
                            onClick = { webViewRef?.reload() },
                        )
                        GlassIconButton(
                            icon = Icons.Outlined.OpenInBrowser,
                            contentDescription = "在外部浏览器打开",
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
