package com.example.data.remote

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.example.data.model.AccountInfo
import com.example.data.model.ForumBoard
import com.example.data.model.LoadResult
import com.example.data.model.ThreadDetail
import com.example.data.model.ThreadSummary
import java.io.File

data class ThreadListPayload(
    val items: List<ThreadSummary>,
    val boardTitle: String,
    val hasNextPage: Boolean,
    val totalPages: Int,
    val account: AccountInfo,
)

/**
 * Pure OkHttp + Kotlin HTML parser session engine for all native Compose feeds,
 * board syncing, searches, and thread reading.
 *
 * Intentionally never spawns a hidden background Chromium WebView so cold start
 * and native browsing avoid Chromium variations-seed logs and TLS -113 handshake
 * storms. Interactive WebView is only initialized when the user explicitly opens
 * WebBrowserScreen (e.g., login, reply, CAPTCHA verification).
 */
class ForumSessionEngine(private val appContext: Context) {

    suspend fun fetchThreadList(url: String): LoadResult<ThreadListPayload> {
        return when (val http = DiscuzHttpClient.fetchHtml(url)) {
            is HttpFetchResult.Failure -> {
                LoadResult.Error(message = http.message, url = url, isChallenge = false)
            }

            is HttpFetchResult.Success -> {
                val (payload, isChallenge) = DiscuzHtmlParser.parseThreadList(http.html, http.finalUrl)
                when {
                    payload.items.isNotEmpty() && !isChallenge -> LoadResult.Success(payload)
                    isChallenge -> LoadResult.Error(
                        message = "论坛触发了安全验证，请点击下方按钮在原网页完成验证后返回。",
                        url = http.finalUrl,
                        isChallenge = true,
                    )
                    http.httpCode !in 200..299 -> LoadResult.Error(
                        message = "论坛返回状态码 ${http.httpCode}，可点击重试或切换原网页查看。",
                        url = http.finalUrl,
                        isChallenge = false,
                    )
                    else -> {
                        val titleHint = DiscuzHtmlParser.extractPageTitle(http.html)
                        val detailMsg = if (titleHint.isNotBlank()) {
                            "当前页面（$titleHint）需要网页验证或与标准列表结构不同，可点击打开原网页查看。"
                        } else {
                            "未能解析出帖子列表，可能需要完成网页验证或稍后重试。"
                        }
                        LoadResult.Error(
                            message = detailMsg,
                            url = http.finalUrl,
                            isChallenge = true,
                        )
                    }
                }
            }
        }
    }

    suspend fun fetchBoards(url: String = DiscuzUrls.FORUM_HOME): LoadResult<List<ForumBoard>> {
        return when (val http = DiscuzHttpClient.fetchHtml(url)) {
            is HttpFetchResult.Failure -> {
                LoadResult.Error(message = http.message, url = url, isChallenge = false)
            }

            is HttpFetchResult.Success -> {
                val (boards, isChallenge) = DiscuzHtmlParser.parseBoards(http.html, http.finalUrl)
                when {
                    boards.isNotEmpty() && !isChallenge -> LoadResult.Success(boards)
                    isChallenge -> LoadResult.Error(
                        message = "需要完成网页验证后才能同步板块目录。",
                        url = http.finalUrl,
                        isChallenge = true,
                    )
                    http.httpCode !in 200..299 -> LoadResult.Error(
                        message = "论坛返回状态码 ${http.httpCode}，请稍后重试或打开原网页。",
                        url = http.finalUrl,
                        isChallenge = false,
                    )
                    else -> LoadResult.Error(
                        message = "暂未提取到板块结构，可点击重试或打开原网页完成验证。",
                        url = http.finalUrl,
                        isChallenge = true,
                    )
                }
            }
        }
    }

    suspend fun fetchThreadDetail(
        tid: String,
        page: Int,
        authorId: String?,
    ): LoadResult<ThreadDetail> {
        val url = DiscuzUrls.threadUrl(tid = tid, page = page, authorId = authorId)
        val onlyAuthor = !authorId.isNullOrBlank()
        return when (val http = DiscuzHttpClient.fetchHtml(url)) {
            is HttpFetchResult.Failure -> {
                LoadResult.Error(message = http.message, url = url, isChallenge = false)
            }

            is HttpFetchResult.Success -> {
                val (detail, isChallenge) = DiscuzHtmlParser.parseThreadDetail(
                    html = http.html,
                    tid = tid,
                    baseUrl = http.finalUrl,
                    isOnlyAuthor = onlyAuthor,
                )
                when {
                    detail.posts.isNotEmpty() && !isChallenge -> LoadResult.Success(detail)
                    isChallenge -> LoadResult.Error(
                        message = "该帖子需要安全验证，请在原网页继续浏览。",
                        url = http.finalUrl,
                        isChallenge = true,
                    )
                    http.httpCode !in 200..299 -> LoadResult.Error(
                        message = "帖子页面返回状态码 ${http.httpCode}，可重试或切换原网页查看。",
                        url = http.finalUrl,
                        isChallenge = false,
                    )
                    else -> LoadResult.Error(
                        message = "未检测到标准楼层结构（可能需要登录或网页验证），可一键切换原网页查看。",
                        url = http.finalUrl,
                        isChallenge = true,
                    )
                }
            }
        }
    }

    suspend fun fetchAccountInfo(): AccountInfo {
        val hasAuthCookie = DiscuzHttpClient.hasDiscuzAuthCookie()
        var best = AccountInfo()

        listOf(DiscuzUrls.MY_PROFILE_URL, DiscuzUrls.FORUM_HOME).forEach { target ->
            val res = DiscuzHttpClient.fetchHtml(target)
            if (res is HttpFetchResult.Success) {
                val parsed = DiscuzHtmlParser.extractAccount(res.html)
                if (parsed.isLoggedIn) {
                    best = AccountInfo(
                        isLoggedIn = true,
                        username = parsed.username.ifBlank { best.username },
                        uid = parsed.uid.ifBlank { best.uid },
                        noticeCount = maxOf(parsed.noticeCount, best.noticeCount),
                        avatarUrl = parsed.avatarUrl.ifBlank { best.avatarUrl },
                    )
                    if (best.username.isNotBlank() && best.uid.isNotBlank()) {
                        return best
                    }
                }
            }
        }

        if (!best.isLoggedIn && hasAuthCookie) {
            return AccountInfo(isLoggedIn = true)
        }
        return best
    }

    fun clearSessionCache() {
        runCatching {
            val cacheDir = appContext.cacheDir
            cacheDir.listFiles()?.forEach { child ->
                if (child.name != "datastore") {
                    deleteRecursivelySafe(child)
                }
            }
        }
        // Only touch WebView storage if a WebView session was already opened; keep login cookies
        if (DiscuzHttpClient.isWebViewSessionActive()) {
            runCatching {
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
        }
    }

    fun destroy() {
        // No persistent headless WebView instance to release
    }

    private fun deleteRecursivelySafe(file: File) {
        if (file.isDirectory) {
            file.listFiles()?.forEach(::deleteRecursivelySafe)
        }
        runCatching { file.delete() }
    }
}
