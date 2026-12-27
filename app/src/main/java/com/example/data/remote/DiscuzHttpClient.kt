package com.example.data.remote

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

sealed interface HttpFetchResult {
    data class Success(val html: String, val finalUrl: String, val httpCode: Int = 200) : HttpFetchResult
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

    @Volatile
    private var webViewSessionActive: Boolean = false

    private val memoryCookies = ConcurrentHashMap<String, MutableMap<String, Cookie>>()

    fun markWebViewSessionActive() {
        webViewSessionActive = true
    }

    fun isWebViewSessionActive(): Boolean = webViewSessionActive

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val bucket = memoryCookies.getOrPut(url.host) { ConcurrentHashMap() }
            cookies.forEach { bucket[it.name] = it }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return memoryCookies[url.host]?.values?.toList().orEmpty()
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

    suspend fun fetchHtml(url: String): HttpFetchResult = withContext(Dispatchers.IO) {
        try {
            val cookieHeader = if (webViewSessionActive) {
                getMergedCookieHeader(url)
            } else {
                ""
            }

            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", MOBILE_CHROME_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
                .header("Referer", DiscuzUrls.FORUM_BASE)
                .header("Cache-Control", "no-cache")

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
                val html = decodeBytesSmart(bytes, headerCharset)

                if (!response.isSuccessful && html.isBlank()) {
                    return@withContext HttpFetchResult.Failure(
                        message = "服务器返回状态码 ${response.code}",
                        httpCode = response.code,
                    )
                }
                HttpFetchResult.Success(html = html, finalUrl = finalUrl, httpCode = response.code)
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

    fun hasDiscuzAuthCookie(): Boolean {
        if (!webViewSessionActive) return false
        val merged = getMergedCookieHeader(DiscuzUrls.MY_PROFILE_URL)
        if (merged.isBlank()) return false
        return Regex("""(?:^|;\s*)[a-zA-Z0-9_]*_auth=([^;\s]+)""")
            .findAll(merged)
            .any { m ->
                val v = m.groupValues[1]
                v.isNotBlank() && !v.equals("deleted", ignoreCase = true)
            }
    }

    private fun getMergedCookieHeader(url: String): String {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return ""
        val ordered = LinkedHashMap<String, String>()
        // Load broader origins first, then more specific URL so specific cookies win
        listOf(DiscuzUrls.BASE_ORIGIN, DiscuzUrls.FORUM_BASE, url).forEach { target ->
            val raw = runCatching { cm.getCookie(target) }.getOrNull().orEmpty()
            raw.split(';').forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val name = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (name.isNotEmpty() && !value.equals("deleted", ignoreCase = true)) {
                        ordered[name] = value
                    }
                }
            }
        }
        return ordered.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun syncCookiesToWebView(url: String, setCookies: List<String>) {
        if (!webViewSessionActive || setCookies.isEmpty()) return
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            setCookies.forEach { cookie ->
                cm.setCookie(url, cookie)
            }
            cm.flush()
        }
    }

    private fun decodeBytesSmart(bytes: ByteArray, headerCharset: Charset?): String {
        if (headerCharset != null) {
            return runCatching { String(bytes, headerCharset) }.getOrElse { String(bytes, Charsets.UTF_8) }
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
        return String(bytes, targetCharset)
    }
}
