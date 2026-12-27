package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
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
import com.example.data.remote.DiscuzHtmlParser
import com.example.data.remote.DiscuzHttpClient
import com.example.data.remote.DiscuzScripts
import com.example.data.remote.DiscuzUrls
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassStatusCard
import com.example.ui.theme.EnshanGlass
import androidx.compose.material.icons.rounded.WifiOff
import org.json.JSONObject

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

    val extractDomAccountAndReturn: (WebView?) -> Unit = { wv ->
        if (!hasReturned) {
            runCatching { CookieManager.getInstance().flush() }
            if (wv == null) {
                finishAndReturn(null)
            } else {
                wv.evaluateJavascript(EXTRACT_ACCOUNT_JS) { raw ->
                    finishAndReturn(parseDomAccount(raw))
                }
            }
        }
    }

    val scheduleAutoReturn: (WebView?, Long) -> Unit = { wv, delayMs ->
        if (!hasReturned && pendingReturnRunnable == null) {
            val r = Runnable { extractDomAccountAndReturn(wv) }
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
            extractDomAccountAndReturn(wv)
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
            filePathCallback?.onReceiveValue(null)
            filePathCallback = null
            if (DiscuzHttpClient.isWebViewSessionActive()) {
                runCatching { CookieManager.getInstance().flush() }
                DiscuzHttpClient.snapshotWebViewCookies(currentUrl)
            }
            webViewRef?.apply {
                stopLoading()
                destroy()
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
                onClick = { extractDomAccountAndReturn(webViewRef) },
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
            if (initialUrl.contains("logging", ignoreCase = true) || initialUrl.contains("mod=logging", ignoreCase = true)) {
                Spacer(Modifier.width(4.dp))
                TextButton(
                    onClick = { extractDomAccountAndReturn(webViewRef) },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = "完成并返回",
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

                                // If the user is on the forum board list / home page, harvest boards from the live DOM
                                if (u.contains("forum.php", ignoreCase = true) &&
                                    !u.contains("mod=viewthread", ignoreCase = true) &&
                                    !u.contains("mod=forumdisplay", ignoreCase = true) &&
                                    !u.contains("logging", ignoreCase = true)
                                ) {
                                    view?.evaluateJavascript("document.documentElement.outerHTML") { rawHtml ->
                                        val html = decodeJsString(rawHtml)
                                        if (!html.isNullOrBlank()) {
                                            val (boards, _) = DiscuzHtmlParser.parseBoards(html, u)
                                            if (boards.size >= 3) {
                                                onBoardsExtracted(boards)
                                            }
                                        }
                                    }
                                }

                                // Automatic login completion detection & return to app
                                val isLoginFlow = initialUrl.contains("logging", ignoreCase = true)
                                if (isLoginFlow && !hasReturned) {
                                    val leftLoginPage = !u.contains("logging", ignoreCase = true) &&
                                        (u.contains("forum.php") || u.contains("home.php") || u.contains("mod=space"))
                                    val hasAuthCookie = DiscuzHttpClient.hasDiscuzAuthCookie()
                                    if (leftLoginPage || hasAuthCookie) {
                                        scheduleAutoReturn(view, 700L)
                                    } else {
                                        view?.evaluateJavascript(EXTRACT_ACCOUNT_JS) { raw ->
                                            val parsed = parseDomAccount(raw)
                                            if (parsed?.isLoggedIn == true) {
                                                scheduleAutoReturn(view, 600L)
                                            }
                                        }
                                    }
                                }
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
                            webViewRef?.loadUrl(currentUrl)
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

private val EXTRACT_ACCOUNT_JS = """
(function() {
  try {
    var html = document.documentElement ? document.documentElement.innerHTML : '';
    var text = document.body ? document.body.innerText : '';
    var uid = '';
    if (typeof window.discuz_uid !== 'undefined' && String(window.discuz_uid) !== '0') {
      uid = String(window.discuz_uid);
    }
    if (!uid) {
      var m = html.match(/avatar\.php\?[^"']*uid=(\d+)/i) || html.match(/mod=space[^"']*uid=(\d+)/i) || html.match(/space-uid-(\d+)\.html/i);
      if (m && m[1] !== '0') uid = m[1];
    }
    var invalid = {'登录':1,'注册':1,'退出':1,'空间':1,'我的':1,'个人中心':1,'资料':1,'头像':1,'游客':1,'返回':1,'首页':1};
    function pick(s) {
      if (!s) return '';
      var t = s.replace(/\s+/g, ' ').trim();
      return (t.length > 0 && t.length <= 32 && !invalid[t]) ? t : '';
    }
    var nameEl = document.querySelector('h2.name, .vwmy a, .vwmy, .user_name, .userinfo_name, .myname, .user_title');
    var username = pick(nameEl ? nameEl.textContent : '');
    if (!username && typeof window.discuz_username === 'string') {
      username = pick(window.discuz_username);
    }
    if (!username && text) {
      var wm = text.match(/欢迎您(?:回来)?[，,\s]+([^\s，,！!。]{1,24})/);
      if (wm) username = pick(wm[1]);
    }
    var hasLogout = /action=logout/i.test(html);
    var loginBanner = /欢迎您|登录成功|成功登录/.test(text);
    var noticeMatch = html.match(/do=(?:notice|pm)[^>]*>[^<]{0,20}?(\d+)/i);
    var noticeCount = noticeMatch ? parseInt(noticeMatch[1], 10) || 0 : 0;
    var avatarEl = document.querySelector('img[src*="avatar.php"]');
    var avatarUrl = avatarEl ? (avatarEl.currentSrc || avatarEl.src || '') : '';
    if (!avatarUrl && uid) {
      avatarUrl = 'https://www.right.com.cn/forum/uc_server/avatar.php?uid=' + uid + '&size=middle';
    }
    var loggedIn = Boolean(hasLogout || uid || loginBanner);
    return JSON.stringify({
      isLoggedIn: loggedIn,
      uid: uid,
      username: username,
      noticeCount: noticeCount,
      avatarUrl: avatarUrl
    });
  } catch (e) {
    return JSON.stringify({ isLoggedIn: false });
  }
})();
""".trimIndent()

private fun decodeJsString(rawJsResult: String?): String? {
    if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return null
    return try {
        JSONObject("{\"v\":$rawJsResult}").getString("v")
    } catch (_: Exception) {
        null
    }
}

private fun parseDomAccount(rawJsResult: String?): AccountInfo? {
    val decoded = decodeJsString(rawJsResult) ?: return null
    return try {
        val obj = JSONObject(decoded)
        val loggedIn = obj.optBoolean("isLoggedIn", false)
        if (!loggedIn) return null
        AccountInfo(
            isLoggedIn = true,
            uid = obj.optString("uid"),
            username = obj.optString("username"),
            noticeCount = obj.optInt("noticeCount", 0),
            avatarUrl = obj.optString("avatarUrl"),
        )
    } catch (_: Exception) {
        null
    }
}
