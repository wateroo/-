package com.example.data.remote

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

sealed interface HttpFetchResult {
    data class Success(
        val html: String,
        val finalUrl: String,
        val httpCode: Int = 200,
        val charsetName: String = "UTF-8",
    ) : HttpFetchResult
    data class Failure(
        val message: String,
        val isSslError: Boolean = false,
        val httpCode: Int = 0,
    ) : HttpFetchResult
}

/**
 * Lightweight OkHttp client that negotiates TLS cleanly through Android's system
 * Conscrypt stack while avoiding eager Chromium WebView initialization on cold start.
 * Once a WebView session is opened (login/reply/challenge), cookies sync bidirectionally
 * with WebView's CookieManager.
 */
object DiscuzHttpClient {

    const val MOBILE_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/128.0.6613.127 Mobile Safari/537.36"

    const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

    private const val PREFS_NAME = "enshan_http_session"
    private const val KEY_USER_AGENT = "real_user_agent"
    private const val KEY_COOKIE_HEADER = "cookie_header"

    @Volatile
    private var appPrefs: android.content.SharedPreferences? = null

    @Volatile
    private var currentUserAgent: String = MOBILE_CHROME_UA

    @Volatile
    private var webViewSessionActive: Boolean = false

    private val memoryCookies = ConcurrentHashMap<String, MutableMap<String, Cookie>>()
    private val persistedCookieMap = ConcurrentHashMap<String, String>()

    fun init(context: android.content.Context) {
        if (appPrefs != null) return
        synchronized(this) {
            if (appPrefs != null) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            appPrefs = prefs
            prefs.getString(KEY_USER_AGENT, null)?.takeIf { it.isNotBlank() }?.let {
                currentUserAgent = it
            }
            val savedCookies = prefs.getString(KEY_COOKIE_HEADER, null).orEmpty()
            parseCookieStringInto(savedCookies, persistedCookieMap)
        }
    }

    fun updateUserAgent(ua: String?) {
        val cleaned = ua?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned == currentUserAgent) return
        currentUserAgent = cleaned
        appPrefs?.edit()?.putString(KEY_USER_AGENT, cleaned)?.apply()
    }

    fun getEffectiveUserAgent(): String = currentUserAgent

    fun markWebViewSessionActive() {
        webViewSessionActive = true
    }

    fun isWebViewSessionActive(): Boolean = webViewSessionActive

    fun snapshotWebViewCookies(url: String = DiscuzUrls.FORUM_HOME) {
        if (!webViewSessionActive) return
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        val live = LinkedHashMap<String, String>()
        listOf(DiscuzUrls.BASE_ORIGIN, DiscuzUrls.FORUM_BASE, url).distinct().forEach { target ->
            val raw = runCatching { cm.getCookie(target) }.getOrNull().orEmpty()
            parseCookieStringInto(raw, live)
        }
        if (live.isNotEmpty()) {
            // Replace snapshot with authoritative live WebView cookies so stale/deleted cookies are cleared
            persistedCookieMap.clear()
            persistedCookieMap.putAll(live)
            persistCurrentCookies()
            val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "www.right.com.cn"
            val bucket = memoryCookies.getOrPut(host) { ConcurrentHashMap() }
            bucket.clear()
            live.forEach { (name, value) ->
                bucket[name] = Cookie.Builder()
                    .name(name)
                    .value(value)
                    .domain(host)
                    .path("/")
                    .build()
            }
        }
    }

    fun restoreCookiesToWebView() {
        if (persistedCookieMap.isEmpty()) return
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            val existing = LinkedHashMap<String, String>()
            listOf(DiscuzUrls.BASE_ORIGIN, DiscuzUrls.FORUM_BASE).forEach { target ->
                parseCookieStringInto(cm.getCookie(target).orEmpty(), existing)
            }
            var changed = false
            persistedCookieMap.forEach { (name, value) ->
                if (value.isNotBlank() && !value.equals("deleted", ignoreCase = true) && !existing.containsKey(name)) {
                    cm.setCookie(DiscuzUrls.BASE_ORIGIN, "$name=$value; Path=/; Domain=.right.com.cn")
                    changed = true
                }
            }
            if (changed) {
                cm.flush()
            }
        }
    }

    private fun parseCookieStringInto(raw: String, target: MutableMap<String, String>) {
        if (raw.isBlank()) return
        raw.split(';').forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val name = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                if (name.isNotEmpty() && !value.equals("deleted", ignoreCase = true)) {
                    target[name] = value
                } else if (name.isNotEmpty() && value.equals("deleted", ignoreCase = true)) {
                    target.remove(name)
                }
            }
        }
    }

    private fun persistCurrentCookies() {
        if (persistedCookieMap.isEmpty()) return
        val serialized = persistedCookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
        appPrefs?.edit()?.putString(KEY_COOKIE_HEADER, serialized)?.apply()
    }

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val bucket = memoryCookies.getOrPut(url.host) { ConcurrentHashMap() }
            cookies.forEach { cookie ->
                bucket[cookie.name] = cookie
                if (cookie.value.equals("deleted", ignoreCase = true) || cookie.value.isBlank()) {
                    persistedCookieMap.remove(cookie.name)
                } else {
                    persistedCookieMap[cookie.name] = cookie.value
                }
            }
            persistCurrentCookies()
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val merged = LinkedHashMap<String, String>()
            // 1. Seed from memoryCookies captured from OkHttp responses
            memoryCookies[url.host]?.values?.forEach { cookie ->
                if (cookie.matches(url)) {
                    merged[cookie.name] = cookie.value
                }
            }
            // 2. Overlay authoritative live WebView cookies (when available) or persisted snapshot
            val header = getMergedCookieHeader(url.toString())
            parseCookieStringInto(header, merged)
            if (merged.isEmpty()) return emptyList()
            return merged.entries.mapNotNull { (name, value) ->
                runCatching {
                    Cookie.Builder()
                        .name(name)
                        .value(value)
                        .domain(url.host)
                        .path("/")
                        .build()
                }.getOrNull()
            }
        }
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(false) // prevent SSL handshake retry storms
            .connectionSpecs(
                listOf(
                    ConnectionSpec.MODERN_TLS,
                    ConnectionSpec.COMPATIBLE_TLS,
                ),
            )
            .build()
    }

    fun getImageHttpClient(): OkHttpClient = client.newBuilder()
        .addInterceptor { chain ->
            val req = chain.request()
            if (DiscuzUrls.isForumHost(req.url.toString())) {
                val b = req.newBuilder()
                    .header("User-Agent", currentUserAgent)
                if (req.header("Referer").isNullOrBlank()) {
                    b.header("Referer", DiscuzUrls.FORUM_BASE)
                }
                val cookieHeader = getMergedCookieHeader(req.url.toString())
                if (cookieHeader.isNotBlank()) {
                    b.header("Cookie", cookieHeader)
                }
                chain.proceed(b.build())
            } else {
                chain.proceed(req)
            }
        }
        .build()

    suspend fun fetchHtml(url: String, useDesktopUa: Boolean = false): HttpFetchResult = withContext(Dispatchers.IO) {
        try {
            val cookieHeader = getMergedCookieHeader(url)
            val ua = if (useDesktopUa) DESKTOP_CHROME_UA else currentUserAgent

            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
                .header("Upgrade-Insecure-Requests", "1")
                .header("Sec-Fetch-Dest", "document")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-User", "?1")

            if (cookieHeader.isNotBlank()) {
                requestBuilder
                    .header("Referer", DiscuzUrls.FORUM_BASE)
                    .header("Sec-Fetch-Site", "same-origin")
                    .header("Cookie", cookieHeader)
            } else {
                requestBuilder.header("Sec-Fetch-Site", "none")
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                val finalUrl = response.request.url.toString()
                syncCookiesToWebView(finalUrl, response.headers("Set-Cookie"))
                val body = response.body
                    ?: return@withContext HttpFetchResult.Failure("服务器返回空响应", httpCode = response.code)
                val bytes = body.bytes()
                val headerCharset = body.contentType()?.charset(null)
                val (html, detectedCharset) = decodeBytesSmart(bytes, headerCharset)

                if (!response.isSuccessful && html.isBlank()) {
                    return@withContext HttpFetchResult.Failure(
                        message = "服务器返回状态码 ${response.code}",
                        httpCode = response.code,
                    )
                }
                HttpFetchResult.Success(
                    html = html,
                    finalUrl = finalUrl,
                    httpCode = response.code,
                    charsetName = detectedCharset.name(),
                )
            }
        } catch (ssl: SSLException) {
            HttpFetchResult.Failure(
                message = "安全连接 (SSL/TLS) 握手失败，可能是当前网络或设备环境与论坛加密套件不兼容，可重试或使用外部浏览器打开。",
                isSslError = true,
            )
        } catch (e: Exception) {
            val msg = e.message?.takeIf { it.isNotBlank() } ?: "网络连接失败，请检查网络设置后重试。"
            HttpFetchResult.Failure(message = msg)
        }
    }

    suspend fun postForm(
        url: String,
        fields: Map<String, String>,
        referer: String = DiscuzUrls.FORUM_BASE,
        charsetName: String = "UTF-8",
        useDesktopUa: Boolean = false,
    ): HttpFetchResult = withContext(Dispatchers.IO) {
        try {
            val cookieHeader = getMergedCookieHeader(url)
            val ua = if (useDesktopUa) DESKTOP_CHROME_UA else currentUserAgent
            val targetCharset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
            val formBuilder = FormBody.Builder(targetCharset)
            fields.forEach { (k, v) ->
                formBuilder.add(k, v)
            }

            val requestBuilder = Request.Builder()
                .url(url)
                .post(formBuilder.build())
                .header("User-Agent", ua)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
                .header("Origin", DiscuzUrls.BASE_ORIGIN)
                .header("Referer", referer)
                .header("X-Requested-With", "XMLHttpRequest")

            if (cookieHeader.isNotBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                val finalUrl = response.request.url.toString()
                syncCookiesToWebView(finalUrl, response.headers("Set-Cookie"))
                val body = response.body
                    ?: return@withContext HttpFetchResult.Failure("服务器返回空响应", httpCode = response.code)
                val bytes = body.bytes()
                val headerCharset = body.contentType()?.charset(null)
                val (html, detectedCharset) = decodeBytesSmart(bytes, headerCharset)
                HttpFetchResult.Success(
                    html = html,
                    finalUrl = finalUrl,
                    httpCode = response.code,
                    charsetName = detectedCharset.name(),
                )
            }
        } catch (ssl: SSLException) {
            HttpFetchResult.Failure(
                message = "安全连接 (SSL/TLS) 握手失败，请重试或切换原网页回复。",
                isSslError = true,
            )
        } catch (e: Exception) {
            val msg = e.message?.takeIf { it.isNotBlank() } ?: "提交请求失败，请检查网络连接。"
            HttpFetchResult.Failure(message = msg)
        }
    }

    suspend fun downloadBytes(
        url: String,
        referer: String = DiscuzUrls.FORUM_BASE,
    ): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val cookieHeader = getMergedCookieHeader(url)
            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", currentUserAgent)
                .header("Referer", referer)
                .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            if (cookieHeader.isNotBlank()) {
                requestBuilder.header("Cookie", cookieHeader)
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.bytes()
            }
        }.getOrNull()
    }

    fun hasDiscuzAuthCookie(): Boolean {
        val merged = getMergedCookieHeader(DiscuzUrls.MY_PROFILE_URL)
        if (merged.isBlank()) return false
        return Regex("""(?:^|;\s*)[a-zA-Z0-9_]*_auth=([^;\s]+)""")
            .findAll(merged)
            .any { m ->
                val v = m.groupValues[1]
                v.isNotBlank() && !v.equals("deleted", ignoreCase = true)
            }
    }

    fun clearAuthCookies() {
        memoryCookies.clear()
        persistedCookieMap.clear()
        appPrefs?.edit()?.remove(KEY_COOKIE_HEADER)?.apply()
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
    }

    fun getMergedCookieHeader(url: String): String {
        val ordered = LinkedHashMap<String, String>()
        val live = LinkedHashMap<String, String>()
        val cm = runCatching { CookieManager.getInstance() }.getOrNull()
        if (cm != null) {
            runCatching { cm.setAcceptCookie(true) }
            // Load broader origins first, then more specific URL so specific cookies win
            listOf(DiscuzUrls.BASE_ORIGIN, DiscuzUrls.FORUM_BASE, url).distinct().forEach { target ->
                val raw = runCatching { cm.getCookie(target) }.getOrNull().orEmpty()
                parseCookieStringInto(raw, live)
            }
        }
        if (live.isNotEmpty()) {
            // Live WebView cookies are authoritative; avoid mixing stale persisted cookies
            ordered.putAll(live)
        } else {
            ordered.putAll(persistedCookieMap)
        }
        return ordered.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun syncCookiesToWebView(url: String, setCookies: List<String>) {
        if (setCookies.isEmpty()) return
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            setCookies.forEach { cookie ->
                cm.setCookie(url, cookie)
            }
            cm.flush()
        }
    }

    private fun decodeBytesSmart(bytes: ByteArray, headerCharset: Charset?): Pair<String, Charset> {
        if (headerCharset != null) {
            return runCatching { String(bytes, headerCharset) to headerCharset }
                .getOrElse { String(bytes, Charsets.UTF_8) to Charsets.UTF_8 }
        }
        val headAscii = String(bytes, 0, bytes.size.coerceAtMost(2048), Charsets.ISO_8859_1)
        val metaCharsetMatch = Regex(
            """<meta[^>]+charset=["']?\s*([a-zA-Z0-9_\-]+)""",
            RegexOption.IGNORE_CASE,
        ).find(headAscii)
        val detectedName = metaCharsetMatch?.groupValues?.getOrNull(1)?.lowercase()
        val targetCharset = when {
            detectedName == null -> Charsets.UTF_8
            detectedName.contains("gb") -> runCatching { Charset.forName("GB18030") }.getOrDefault(Charsets.UTF_8)
            else -> runCatching { Charset.forName(detectedName) }.getOrDefault(Charsets.UTF_8)
        }
        return String(bytes, targetCharset) to targetCharset
    }
}
