package com.example.data.remote

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.example.data.model.AccountInfo
import com.example.data.model.BoardFilterTab
import com.example.data.model.FeedTab
import com.example.data.model.ForumBoard
import com.example.data.model.LoadResult
import com.example.data.model.MyThreadsTab
import com.example.data.model.PostFloor
import com.example.data.model.ThreadDetail
import com.example.data.model.ThreadSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ThreadListPayload(
    val items: List<ThreadSummary>,
    val boardTitle: String,
    val hasNextPage: Boolean,
    val totalPages: Int,
    val account: AccountInfo,
    val filterTabs: List<BoardFilterTab> = emptyList(),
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

    init {
        DiscuzHttpClient.init(appContext)
    }

    suspend fun fetchBoardThreadList(
        fid: String,
        page: Int,
        filterUrl: String? = null,
    ): LoadResult<ThreadListPayload> {
        val candidates = if (!filterUrl.isNullOrBlank()) {
            val paged = DiscuzUrls.withPage(DiscuzUrls.resolveAbsolute(filterUrl), page)
            listOf(
                paged,
                DiscuzUrls.withQueryParam(paged, "mobile", "2"),
                DiscuzUrls.withQueryParam(paged, "mobile", "1"),
            ).distinct()
        } else {
            listOf(
                DiscuzUrls.canonicalBoardUrl(fid, page),
                DiscuzUrls.boardUrlVariant(fid, page, "2"),
                DiscuzUrls.boardUrlVariant(fid, page, "1"),
            )
        }
        var lastError: LoadResult.Error? = null
        for (targetUrl in candidates) {
            when (val res = fetchThreadList(targetUrl, useDesktopUa = false)) {
                is LoadResult.Success -> return res
                is LoadResult.Error -> {
                    lastError = res
                    // Immediately stop on slider/WAF challenge or SSL error to avoid aggravating rate limits
                    if (res.isChallenge || res.message.contains("SSL/TLS", ignoreCase = true)) {
                        return res
                    }
                }
            }
        }
        return lastError ?: LoadResult.Error(
            message = "未能加载该板块帖子列表，可点击原网页查看。",
            url = DiscuzUrls.boardUrl(fid, page),
            isChallenge = false,
        )
    }

    suspend fun fetchGuideFeed(tab: FeedTab, page: Int): LoadResult<ThreadListPayload> {
        val candidates = buildList {
            add(DiscuzUrls.canonicalFeedUrl(tab, page))
            add(DiscuzUrls.feedUrl(tab, page))
            if (page == 1) {
                add(DiscuzUrls.BASE_ORIGIN + "/")
                add(DiscuzUrls.FORUM_HOME)
            }
        }
        var lastError: LoadResult.Error? = null
        for (targetUrl in candidates) {
            when (val res = fetchThreadList(targetUrl, useDesktopUa = false, targetTab = tab)) {
                is LoadResult.Success -> return res
                is LoadResult.Error -> {
                    lastError = res
                    if (res.message.contains("SSL/TLS", ignoreCase = true)) {
                        return res
                    }
                }
            }
        }
        return lastError ?: LoadResult.Error(
            message = "未能加载导读帖子列表，可点击打开原网页查看。",
            url = DiscuzUrls.BASE_ORIGIN + "/",
            isChallenge = false,
        )
    }

    suspend fun fetchThreadList(
        url: String,
        useDesktopUa: Boolean = false,
        targetTab: FeedTab? = null,
    ): LoadResult<ThreadListPayload> {
        return when (val http = DiscuzHttpClient.fetchHtml(url, useDesktopUa = useDesktopUa)) {
            is HttpFetchResult.Failure -> {
                LoadResult.Error(message = http.message, url = url, isChallenge = false)
            }

            is HttpFetchResult.Success -> {
                val (payload, isChallenge) = withContext(Dispatchers.Default) {
                    DiscuzHtmlParser.parseThreadList(http.html, http.finalUrl, targetTab)
                }
                when {
                    payload.items.isNotEmpty() && !isChallenge -> LoadResult.Success(payload)
                    isChallenge -> LoadResult.Error(
                        message = "论坛触发了滑块/安全验证，请点击下方按钮在原网页完成验证后返回。",
                        url = http.finalUrl,
                        isChallenge = true,
                    )
                    http.httpCode !in 200..299 -> LoadResult.Error(
                        message = "论坛返回状态码 ${http.httpCode}，可点击重试或切换原网页查看。",
                        url = http.finalUrl,
                        isChallenge = false,
                    )
                    else -> {
                        val titleHint = withContext(Dispatchers.Default) {
                            DiscuzHtmlParser.extractPageTitle(http.html)
                        }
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

    suspend fun fetchBoards(): LoadResult<List<ForumBoard>> {
        // 1. Fetch actual Discuz! X3.5 pages starting with canonical root/forum URLs (auto-serves touch HTML for mobile UA)
        val candidates = listOf(
            DiscuzUrls.BASE_ORIGIN + "/",
            DiscuzUrls.FORUM_BASE,
            DiscuzUrls.FORUM_HOME,
            DiscuzUrls.BOARD_LIST_LEGACY_URL,
        )
        var bestSmallBoards: List<ForumBoard> = emptyList()
        var lastTitle = ""
        var lastStatus = 200
        var lastUrl = DiscuzUrls.BOARD_LIST_URL
        var lastFailureMsg = ""
        var lastHtmlLen = 0
        var lastLinkCount = 0

        for (targetUrl in candidates) {
            when (val http = DiscuzHttpClient.fetchHtml(targetUrl, useDesktopUa = false)) {
                is HttpFetchResult.Failure -> {
                    lastFailureMsg = http.message
                    lastUrl = targetUrl
                    if (http.isSslError) {
                        return LoadResult.Error(
                            message = http.message,
                            url = targetUrl,
                            isChallenge = false,
                        )
                    }
                }

                is HttpFetchResult.Success -> {
                    lastUrl = http.finalUrl
                    lastStatus = http.httpCode
                    lastHtmlLen = http.html.length
                    val parsedResult = withContext(Dispatchers.Default) {
                        val title = DiscuzHtmlParser.extractPageTitle(http.html)
                        val linkCount = Regex("""mod=forumdisplay|forum-\d+-\d+\.html""", RegexOption.IGNORE_CASE)
                            .findAll(http.html).count()
                        val boardsPair = DiscuzHtmlParser.parseBoards(http.html, http.finalUrl)
                        Triple(title, linkCount, boardsPair)
                    }
                    lastTitle = parsedResult.first
                    lastLinkCount = parsedResult.second
                    val (boards, isChallenge) = parsedResult.third
                    if (isChallenge && boards.isEmpty()) {
                        val authFlag = if (DiscuzHttpClient.hasDiscuzAuthCookie()) "已登录Cookie" else "无登录Cookie"
                        return LoadResult.Error(
                            message = "论坛触发了滑块/安全验证（HTTP $lastStatus · ${lastHtmlLen / 1024}KB · $authFlag）。请切到「网页」视图完成验证后自动同步。",
                            url = http.finalUrl,
                            isChallenge = true,
                        )
                    }

                    if (boards.size >= 3) {
                        return LoadResult.Success(boards)
                    }
                    if (boards.size > bestSmallBoards.size) {
                        bestSmallBoards = boards
                    }
                }
            }
        }

        if (bestSmallBoards.isNotEmpty()) {
            return LoadResult.Success(bestSmallBoards)
        }

        // 2. Secondary fallback to Discuz! mobile JSON API if HTML pages yielded nothing
        when (val apiHttp = DiscuzHttpClient.fetchHtml(DiscuzUrls.MOBILE_API_FORUM_INDEX, useDesktopUa = false)) {
            is HttpFetchResult.Success -> {
                val jsonBoards = DiscuzHtmlParser.parseBoardsJson(apiHttp.html)
                if (jsonBoards.isNotEmpty()) {
                    return LoadResult.Success(jsonBoards)
                }
            }
            else -> Unit
        }

        val authFlag = if (DiscuzHttpClient.hasDiscuzAuthCookie()) "已带登录Cookie" else "未检测到登录Cookie"
        val diag = "HTTP $lastStatus · ${lastHtmlLen / 1024}KB · 板块链接 $lastLinkCount 个 · $authFlag"
        val message = when {
            lastStatus !in 200..299 -> "论坛返回异常状态（$diag），请稍后重试或打开原网页。"
            lastFailureMsg.isNotBlank() -> lastFailureMsg
            lastTitle.isNotBlank() -> "未从「$lastTitle」提取到板块（$diag），可点击「打开原网页」并在右上角点「同步并返回」。"
            else -> "暂未提取到板块结构（$diag），可打开原网页并点「同步并返回」。"
        }
        return LoadResult.Error(
            message = message,
            url = lastUrl,
            isChallenge = lastTitle.isNotBlank() || lastHtmlLen > 0,
        )
    }

    suspend fun fetchThreadDetail(
        tid: String,
        page: Int,
        authorId: String?,
    ): LoadResult<ThreadDetail> {
        val candidates = listOf(
            DiscuzUrls.canonicalThreadPageUrl(tid = tid, page = page, authorId = authorId),
            DiscuzUrls.threadUrl(tid = tid, page = page, authorId = authorId),
        )
        val onlyAuthor = !authorId.isNullOrBlank()
        var lastError: LoadResult.Error? = null

        for (url in candidates) {
            when (val http = DiscuzHttpClient.fetchHtml(url)) {
                is HttpFetchResult.Failure -> {
                    lastError = LoadResult.Error(message = http.message, url = url, isChallenge = false)
                    if (http.isSslError) return lastError
                }

                is HttpFetchResult.Success -> {
                    val (detail, isChallenge) = withContext(Dispatchers.Default) {
                        DiscuzHtmlParser.parseThreadDetail(
                            html = http.html,
                            tid = tid,
                            baseUrl = http.finalUrl,
                            isOnlyAuthor = onlyAuthor,
                        )
                    }
                    when {
                        detail.posts.isNotEmpty() && !isChallenge ->
                            return LoadResult.Success(detail.copy(charsetName = http.charsetName))
                        isChallenge -> return LoadResult.Error(
                            message = "该帖子需要安全验证，请在原网页继续浏览。",
                            url = http.finalUrl,
                            isChallenge = true,
                        )
                        http.httpCode !in 200..299 -> lastError = LoadResult.Error(
                            message = "帖子页面返回状态码 ${http.httpCode}，可重试或切换原网页查看。",
                            url = http.finalUrl,
                            isChallenge = false,
                        )
                        else -> lastError = LoadResult.Error(
                            message = "未检测到标准楼层结构（可能需要登录或网页验证），可一键切换原网页查看。",
                            url = http.finalUrl,
                            isChallenge = true,
                        )
                    }
                }
            }
        }
        return lastError ?: LoadResult.Error(
            message = "未能解析帖子内容，可一键切换原网页查看。",
            url = candidates.first(),
            isChallenge = false,
        )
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

    suspend fun submitThreadReply(
        tid: String,
        fid: String,
        formhashHint: String,
        charsetName: String,
        message: String,
        quoteFloor: PostFloor? = null,
    ): ReplyPostOutcome {
        val trimmedMsg = message.trim()
        if (trimmedMsg.isEmpty()) {
            return ReplyPostOutcome(success = false, message = "请输入回复内容")
        }

        val formFields = LinkedHashMap<String, String>()
        var resolvedFormhash = formhashHint
        var resolvedCharset = charsetName.ifBlank { "UTF-8" }

        // If quoting a specific floor, fetch repquote hidden fields (noticetrimstr / noticeauthormsg) + fresh formhash
        if (quoteFloor != null && quoteFloor.pid.all { it.isDigit() }) {
            val prepUrl = DiscuzUrls.quotePrepUrl(fid = fid, tid = tid, pid = quoteFloor.pid)
            when (val prep = DiscuzHttpClient.fetchHtml(prepUrl)) {
                is HttpFetchResult.Success -> {
                    resolvedCharset = prep.charsetName
                    if (DiscuzInteractionParser.isLoginGateHtml(prep.html, prep.finalUrl)) {
                        return ReplyPostOutcome(
                            success = false,
                            message = "请先登录恩山账号后再回复",
                            requiresLogin = true,
                        )
                    }
                    val parsed = DiscuzInteractionParser.parseQuoteFormFields(prep.html)
                    formFields.putAll(parsed)
                    parsed["formhash"]?.takeIf { it.isNotBlank() }?.let { resolvedFormhash = it }
                }
                else -> Unit
            }
        }

        // Ensure we have a valid formhash (fetch thread page if missing)
        if (resolvedFormhash.isBlank()) {
            when (val threadFetch = DiscuzHttpClient.fetchHtml(DiscuzUrls.threadUrl(tid, 1))) {
                is HttpFetchResult.Success -> {
                    resolvedCharset = threadFetch.charsetName
                    if (DiscuzInteractionParser.isLoginGateHtml(threadFetch.html, threadFetch.finalUrl)) {
                        return ReplyPostOutcome(
                            success = false,
                            message = "请先登录恩山账号后再回复",
                            requiresLogin = true,
                        )
                    }
                    resolvedFormhash = DiscuzHtmlParser.extractFormhash(threadFetch.html)
                }
                else -> Unit
            }
        }

        if (resolvedFormhash.isBlank()) {
            val hasAuth = DiscuzHttpClient.hasDiscuzAuthCookie()
            return if (!hasAuth) {
                ReplyPostOutcome(
                    success = false,
                    message = "请先登录恩山账号后再发布回复",
                    requiresLogin = true,
                )
            } else {
                ReplyPostOutcome(
                    success = false,
                    message = "未获取到表单校验令牌 (formhash)，可切换原网页回复",
                    requiresWebFallback = true,
                )
            }
        }

        formFields["formhash"] = resolvedFormhash
        formFields.putIfAbsent("posttime", (System.currentTimeMillis() / 1000).toString())
        formFields.putIfAbsent("usesig", "1")
        formFields["subject"] = ""

        val finalMessage = if (quoteFloor != null &&
            !formFields.containsKey("noticetrimstr") &&
            !formFields.containsKey("noticeauthormsg")
        ) {
            val snippet = quoteFloor.blocks.firstNotNullOfOrNull { block ->
                when (block) {
                    is com.example.data.model.PostBlock.Paragraph -> block.text
                    else -> null
                }
            }?.replace('\n', ' ')?.take(80).orEmpty()
            val header = "${quoteFloor.author} (${quoteFloor.floorLabel})"
            if (quoteFloor.pid.all { it.isDigit() }) {
                formFields["reppost"] = quoteFloor.pid
            }
            "[quote]$header: $snippet[/quote]\n$trimmedMsg"
        } else {
            trimmedMsg
        }
        formFields["message"] = finalMessage

        val postUrl = DiscuzUrls.replySubmitUrl(fid = fid, tid = tid)
        val referer = DiscuzUrls.canonicalThreadPageUrl(tid, 1)
        return when (val res = DiscuzHttpClient.postForm(postUrl, formFields, referer = referer, charsetName = resolvedCharset)) {
            is HttpFetchResult.Failure -> ReplyPostOutcome(
                success = false,
                message = res.message,
                requiresWebFallback = true,
            )
            is HttpFetchResult.Success -> withContext(Dispatchers.Default) {
                DiscuzInteractionParser.parseReplyOutcome(res.html, res.finalUrl)
            }
        }
    }

    suspend fun fetchNotices(isPm: Boolean, page: Int): LoadResult<NoticeListPayload> {
        val candidates = listOf(
            DiscuzUrls.myNoticesUrl(isPm = isPm, page = page),
            DiscuzUrls.myNoticesUrl(isPm = isPm, page = page).replace("&mobile=2", ""),
        )
        var lastError: LoadResult.Error? = null
        for (url in candidates) {
            when (val http = DiscuzHttpClient.fetchHtml(url)) {
                is HttpFetchResult.Failure -> {
                    lastError = LoadResult.Error(message = http.message, url = url, isChallenge = false)
                    if (http.isSslError) return lastError
                }
                is HttpFetchResult.Success -> {
                    val (payload, isChallenge) = withContext(Dispatchers.Default) {
                        DiscuzInteractionParser.parseNotices(http.html, http.finalUrl, isPm)
                    }
                    if (isChallenge) {
                        return LoadResult.Error(
                            message = "消息页面触发安全验证，请打开原网页查看",
                            url = http.finalUrl,
                            isChallenge = true,
                        )
                    }
                    if (payload.requiresLogin) {
                        return LoadResult.Success(payload)
                    }
                    if (payload.items.isNotEmpty() || url == candidates.last()) {
                        return LoadResult.Success(payload)
                    }
                }
            }
        }
        return lastError ?: LoadResult.Error("未能加载消息列表", url = candidates.first())
    }

    suspend fun fetchMyThreads(tab: MyThreadsTab, page: Int): LoadResult<ThreadListPayload> {
        val candidates = listOf(
            DiscuzUrls.myThreadsUrl(type = tab.key, page = page),
            DiscuzUrls.myThreadsUrl(type = tab.key, page = page).replace("&mobile=2", ""),
        )
        var lastError: LoadResult.Error? = null
        for (url in candidates) {
            when (val http = DiscuzHttpClient.fetchHtml(url)) {
                is HttpFetchResult.Failure -> {
                    lastError = LoadResult.Error(message = http.message, url = url, isChallenge = false)
                    if (http.isSslError) return lastError
                }
                is HttpFetchResult.Success -> {
                    if (DiscuzInteractionParser.isLoginGateHtml(http.html, http.finalUrl)) {
                        return LoadResult.Error(
                            message = "需要登录恩山账号后查看「${tab.label}」",
                            url = DiscuzUrls.LOGIN_URL,
                            isChallenge = false,
                        )
                    }
                    val (payload, isChallenge) = withContext(Dispatchers.Default) {
                        DiscuzInteractionParser.parseMyThreads(http.html, http.finalUrl)
                    }
                    if (isChallenge) {
                        return LoadResult.Error(
                            message = "个人帖子页触发安全验证，请打开原网页查看",
                            url = http.finalUrl,
                            isChallenge = true,
                        )
                    }
                    if (payload.items.isNotEmpty() || url == candidates.last()) {
                        return LoadResult.Success(payload)
                    }
                }
            }
        }
        return lastError ?: LoadResult.Error("未能加载「${tab.label}」", url = candidates.first())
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
