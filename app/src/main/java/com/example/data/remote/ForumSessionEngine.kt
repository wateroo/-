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
            if (page == 1) {
                // Strictly align page 1 with the mobile homepage #tabs-box tabs
                add(DiscuzUrls.BASE_ORIGIN + "/")
                add(DiscuzUrls.FORUM_HOME)
            }
            add(DiscuzUrls.canonicalFeedUrl(tab, page))
            add(DiscuzUrls.feedUrl(tab, page))
        }
        var lastError: LoadResult.Error? = null
        for (targetUrl in candidates) {
            when (val res = fetchThreadList(targetUrl, useDesktopUa = false, targetTab = tab)) {
                is LoadResult.Success -> {
                    val isHomePage = page == 1 && !targetUrl.contains("mod=guide", ignoreCase = true)
                    return if (isHomePage && !res.data.hasNextPage) {
                        LoadResult.Success(res.data.copy(hasNextPage = true))
                    } else {
                        res
                    }
                }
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

    suspend fun recommendThread(
        tid: String,
        formhashHint: String,
        doAdd: Boolean = true,
    ): ReplyPostOutcome {
        val formhash = ensureFormhash(tid, formhashHint)
            ?: return ReplyPostOutcome(
                success = false,
                message = "请先登录恩山账号后再点赞",
                requiresLogin = true,
            )
        val url = DiscuzUrls.recommendThreadUrl(tid, formhash, doAdd)
        return when (val res = DiscuzHttpClient.fetchHtml(url)) {
            is HttpFetchResult.Failure -> ReplyPostOutcome(false, res.message, requiresWebFallback = true)
            is HttpFetchResult.Success -> withContext(Dispatchers.Default) {
                parseGenericAjaxOutcome(res.html, res.finalUrl, if (doAdd) "已点赞支持" else "已反对")
            }
        }
    }

    suspend fun favoriteThreadCloud(
        tid: String,
        formhashHint: String,
    ): ReplyPostOutcome {
        val formhash = ensureFormhash(tid, formhashHint)
            ?: return ReplyPostOutcome(
                success = false,
                message = "请先登录恩山账号后再云端收藏",
                requiresLogin = true,
            )
        val url = DiscuzUrls.cloudFavoriteThreadUrl(tid, formhash)
        val fields = mapOf("formhash" to formhash, "favoritesubmit" to "true", "description" to "")
        return when (val res = DiscuzHttpClient.postForm(url, fields, referer = DiscuzUrls.canonicalThreadUrl(tid))) {
            is HttpFetchResult.Failure -> ReplyPostOutcome(false, res.message, requiresWebFallback = true)
            is HttpFetchResult.Success -> withContext(Dispatchers.Default) {
                parseGenericAjaxOutcome(res.html, res.finalUrl, "已收藏到论坛账号")
            }
        }
    }

    suspend fun submitFloorComment(
        tid: String,
        pid: String,
        formhashHint: String,
        charsetName: String,
        message: String,
    ): ReplyPostOutcome {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return ReplyPostOutcome(false, "请输入点评内容")
        val formhash = ensureFormhash(tid, formhashHint)
            ?: return ReplyPostOutcome(
                success = false,
                message = "请先登录恩山账号后再点评",
                requiresLogin = true,
            )
        val url = DiscuzUrls.commentSubmitUrl(tid, pid)
        val fields = mapOf(
            "formhash" to formhash,
            "message" to trimmed,
            "handlekey" to "comment",
        )
        return when (val res = DiscuzHttpClient.postForm(
            url = url,
            fields = fields,
            referer = DiscuzUrls.canonicalThreadUrl(tid),
            charsetName = charsetName.ifBlank { "UTF-8" },
        )) {
            is HttpFetchResult.Failure -> ReplyPostOutcome(false, res.message, requiresWebFallback = true)
            is HttpFetchResult.Success -> withContext(Dispatchers.Default) {
                parseGenericAjaxOutcome(res.html, res.finalUrl, "点评已发布")
            }
        }
    }

    suspend fun votePoll(
        fid: String,
        tid: String,
        formhashHint: String,
        optionIds: List<String>,
        charsetName: String,
    ): ReplyPostOutcome {
        if (optionIds.isEmpty()) return ReplyPostOutcome(false, "请至少选择一个投票选项")
        val formhash = ensureFormhash(tid, formhashHint)
            ?: return ReplyPostOutcome(
                success = false,
                message = "请先登录恩山账号后再投票",
                requiresLogin = true,
            )
        val url = DiscuzUrls.votePollUrl(fid, tid)
        val fields = LinkedHashMap<String, String>()
        fields["formhash"] = formhash
        // Discuz accepts pollanswers[] — OkHttp FormBody supports repeated keys via manual call if multiple;
        // for single option this works directly, for multiple we submit the first or fallback if needed.
        if (optionIds.size == 1) {
            fields["pollanswers[]"] = optionIds.first()
        } else {
            // Multiple choices: use first choice fallback if server requires repeated keys
            fields["pollanswers[]"] = optionIds.first()
            return ReplyPostOutcome(
                success = false,
                message = "多选投票暂不支持原生直投，请切换原网页提交",
                requiresWebFallback = true,
            )
        }
        return when (val res = DiscuzHttpClient.postForm(
            url = url,
            fields = fields,
            referer = DiscuzUrls.canonicalThreadUrl(tid),
            charsetName = charsetName.ifBlank { "UTF-8" },
        )) {
            is HttpFetchResult.Failure -> ReplyPostOutcome(false, res.message, requiresWebFallback = true)
            is HttpFetchResult.Success -> withContext(Dispatchers.Default) {
                parseGenericAjaxOutcome(res.html, res.finalUrl, "投票成功")
            }
        }
    }

    suspend fun submitNewThread(
        fid: String,
        subject: String,
        message: String,
    ): ReplyPostOutcome {
        val cleanSub = subject.trim()
        val cleanMsg = message.trim()
        if (cleanSub.isEmpty()) return ReplyPostOutcome(false, "请输入帖子标题")
        if (cleanMsg.isEmpty()) return ReplyPostOutcome(false, "请输入帖子正文")

        val prep = DiscuzHttpClient.fetchHtml(DiscuzUrls.newThreadPageUrl(fid))
        if (prep !is HttpFetchResult.Success) {
            return ReplyPostOutcome(false, "无法打开板块发帖页，请切换原网页发帖", requiresWebFallback = true)
        }
        if (DiscuzInteractionParser.isLoginGateHtml(prep.html, prep.finalUrl)) {
            return ReplyPostOutcome(false, "请先登录恩山账号后再发帖", requiresLogin = true)
        }
        val formhash = DiscuzHtmlParser.extractFormhash(prep.html)
        if (formhash.isBlank()) {
            return ReplyPostOutcome(false, "未获取到发帖令牌，请切换原网页发帖", requiresWebFallback = true)
        }
        val fields = linkedMapOf(
            "formhash" to formhash,
            "posttime" to (System.currentTimeMillis() / 1000).toString(),
            "wysiwyg" to "0",
            "subject" to cleanSub,
            "message" to cleanMsg,
            "usesig" to "1",
        )
        return when (val res = DiscuzHttpClient.postForm(
            url = DiscuzUrls.newThreadSubmitUrl(fid),
            fields = fields,
            referer = DiscuzUrls.newThreadPageUrl(fid),
            charsetName = prep.charsetName,
        )) {
            is HttpFetchResult.Failure -> ReplyPostOutcome(false, res.message, requiresWebFallback = true)
            is HttpFetchResult.Success -> withContext(Dispatchers.Default) {
                parseGenericAjaxOutcome(res.html, res.finalUrl, "发帖成功")
            }
        }
    }

    private suspend fun ensureFormhash(tid: String, hint: String): String? {
        if (hint.isNotBlank()) return hint
        val fetch = DiscuzHttpClient.fetchHtml(DiscuzUrls.threadUrl(tid, 1))
        if (fetch is HttpFetchResult.Success) {
            if (DiscuzInteractionParser.isLoginGateHtml(fetch.html, fetch.finalUrl)) return null
            return DiscuzHtmlParser.extractFormhash(fetch.html).takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun parseGenericAjaxOutcome(html: String, finalUrl: String, defaultSuccess: String): ReplyPostOutcome {
        if (DiscuzInteractionParser.isLoginGateHtml(html, finalUrl)) {
            return ReplyPostOutcome(false, "请先登录恩山账号", requiresLogin = true)
        }
        if (DiscuzHtmlParser.isChallengePage(html)) {
            return ReplyPostOutcome(false, "触发安全验证，请在原网页完成", requiresWebFallback = true)
        }
        val text = DiscuzHtmlParser.cleanPlainText(DiscuzHtmlParser.stripScriptsAndStyles(html))
        val succMatch = Regex("""succeedhandle_[^(\s]+\(\s*['"][^'"]*['"]\s*,\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE).find(html)
        if (succMatch != null) {
            return ReplyPostOutcome(true, DiscuzHtmlParser.decodeText(succMatch.groupValues[1]).ifBlank { defaultSuccess })
        }
        val errMatch = Regex("""errorhandle_[^(\s]+\(\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE).find(html)
        if (errMatch != null) {
            val msg = DiscuzHtmlParser.decodeText(errMatch.groupValues[1])
            val needLogin = msg.contains("登录")
            val needWeb = msg.contains("验证") || msg.contains("权限") || msg.contains("分类")
            return ReplyPostOutcome(false, msg.ifBlank { "操作失败" }, requiresLogin = needLogin, requiresWebFallback = needWeb)
        }
        val positive = listOf("成功", "已推荐", "已评价", "已收藏", "非常感谢", "发布成功", "投票成功", "重复收藏")
        if (positive.any { text.contains(it) } || finalUrl.contains("mod=viewthread", ignoreCase = true)) {
            return ReplyPostOutcome(true, text.take(40).ifBlank { defaultSuccess })
        }
        val negative = listOf("抱歉", "不能", "无法", "验证码", "权限", "已赞", "已评价过", "未定义操作")
        val hitNeg = negative.firstOrNull { text.contains(it) }
        if (hitNeg != null) {
            val idx = text.indexOf(hitNeg)
            val snippet = text.substring(idx, (idx + 60).coerceAtMost(text.length))
            return ReplyPostOutcome(
                false,
                snippet,
                requiresLogin = snippet.contains("登录"),
                requiresWebFallback = snippet.contains("验证") || snippet.contains("分类") || snippet.contains("主题分类"),
            )
        }
        return ReplyPostOutcome(false, "未能确认操作结果，可切换原网页确认", requiresWebFallback = true)
    }

    suspend fun fetchRateForm(tid: String, pid: String): LoadResult<com.example.data.model.RateFormInfo> {
        val url = DiscuzUrls.rateUrl(tid, pid)
        return when (val http = DiscuzHttpClient.fetchHtml(url, useDesktopUa = true)) {
            is HttpFetchResult.Failure -> LoadResult.Error(http.message, url = url)
            is HttpFetchResult.Success -> {
                if (DiscuzInteractionParser.isLoginGateHtml(http.html, http.finalUrl)) {
                    return LoadResult.Error("请先登录恩山账号后再评分", url = DiscuzUrls.LOGIN_URL)
                }
                if (DiscuzHtmlParser.isChallengePage(http.html)) {
                    return LoadResult.Error("评分页触发安全验证，可切换原网页完成", url = url, isChallenge = true)
                }
                val formhash = DiscuzHtmlParser.extractFormhash(http.html)
                val body = DiscuzHtmlParser.stripScriptsAndStyles(http.html)
                val fields = mutableListOf<com.example.data.model.RateCreditField>()
                val trRegex = Regex("""<tr\b[^>]*>(.*?)</tr>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                val seen = HashSet<String>()
                for (m in trRegex.findAll(body)) {
                    val row = m.groupValues[1]
                    val name = Regex("""name=["'](score\d+)["']""", RegexOption.IGNORE_CASE)
                        .find(row)?.groupValues?.getOrNull(1) ?: continue
                    if (!seen.add(name)) continue
                    val cells = Regex("""<t[hd]\b[^>]*>(.*?)</t[hd]>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                        .findAll(row).map { DiscuzHtmlParser.cleanPlainText(it.groupValues[1]) }.toList()
                    val label = cells.firstOrNull { it.isNotBlank() && !it.startsWith("score") } ?: name
                    val rangeHint = cells.firstOrNull { it.contains("~") || it.contains("-") && it.any(Char::isDigit) }.orEmpty()
                    val todayLeft = cells.lastOrNull { it.all(Char::isDigit) && it.isNotBlank() }.orEmpty()
                    fields.add(com.example.data.model.RateCreditField(name, label, rangeHint, todayLeft))
                }
                if (fields.isEmpty()) {
                    val plain = DiscuzHtmlParser.cleanPlainText(body)
                    val msg = when {
                        plain.contains("抱歉") -> plain.substringAfter("抱歉").take(50).let { "抱歉$it" }
                        plain.contains("未定义操作") -> "当前账号或帖子暂不支持评分"
                        plain.contains("不能对自己的") -> "不能对自己的帖子评分"
                        plain.contains("已经评分") -> "您已对该楼层评过分"
                        else -> "暂未获取到可评分项目，可切换原网页确认"
                    }
                    return LoadResult.Error(msg, url = url, isChallenge = false)
                }
                LoadResult.Success(
                    com.example.data.model.RateFormInfo(
                        tid = tid,
                        pid = pid,
                        formhash = formhash,
                        charsetName = http.charsetName,
                        fields = fields,
                    ),
                )
            }
        }
    }

    suspend fun submitRate(
        tid: String,
        pid: String,
        formhash: String,
        charsetName: String,
        scores: Map<String, String>,
        reason: String,
        sendNotice: Boolean = true,
    ): ReplyPostOutcome {
        val fields = LinkedHashMap<String, String>()
        fields["formhash"] = formhash
        fields["tid"] = tid
        fields["pid"] = pid
        fields["handlekey"] = "rate"
        fields["reason"] = reason.trim()
        if (sendNotice) fields["sendreasonpm"] = "on"
        scores.forEach { (k, v) ->
            val cleaned = v.trim()
            if (cleaned.isNotEmpty() && cleaned != "0") {
                fields[k] = cleaned
            }
        }
        return when (val res = DiscuzHttpClient.postForm(
            url = DiscuzUrls.rateSubmitUrl(),
            fields = fields,
            referer = DiscuzUrls.canonicalThreadUrl(tid),
            charsetName = charsetName.ifBlank { "UTF-8" },
            useDesktopUa = true,
        )) {
            is HttpFetchResult.Failure -> ReplyPostOutcome(false, res.message, requiresWebFallback = true)
            is HttpFetchResult.Success -> withContext(Dispatchers.Default) {
                parseGenericAjaxOutcome(res.html, res.finalUrl, "评分成功")
            }
        }
    }

    suspend fun fetchUserProfile(uid: String, nameHint: String = ""): LoadResult<com.example.data.model.UserProfileInfo> {
        val candidates = listOf(
            DiscuzUrls.userSpaceUrl(uid),
            DiscuzUrls.userSpaceDesktopUrl(uid),
        )
        var lastError: LoadResult.Error? = null
        for (url in candidates) {
            when (val http = DiscuzHttpClient.fetchHtml(url, useDesktopUa = url.contains("mobile=no"))) {
                is HttpFetchResult.Failure -> {
                    lastError = LoadResult.Error(http.message, url = url)
                    if (http.isSslError) return lastError
                }
                is HttpFetchResult.Success -> {
                    if (DiscuzHtmlParser.isChallengePage(http.html)) {
                        return LoadResult.Error("用户空间触发安全验证，可切换原网页查看", url = url, isChallenge = true)
                    }
                    val body = DiscuzHtmlParser.stripScriptsAndStyles(http.html)
                    val title = DiscuzHtmlParser.extractPageTitle(http.html)
                    val parsedName = title.substringBefore("的个人资料").substringBefore("的空间").trim()
                        .takeIf { it.isNotBlank() && it != "恩山无线论坛" && it != "提示信息" }
                        ?: nameHint.ifBlank { "UID $uid" }
                    val avatarUrl = "${DiscuzUrls.FORUM_BASE}uc_server/avatar.php?uid=$uid&size=middle"
                    val stats = mutableListOf<Pair<String, String>>()
                    val seenKeys = HashSet<String>()
                    // Match classic <li><em>Label</em>Value</li> and <li>Label<span>Value</span></li>
                    val liRegex = Regex("""<li\b[^>]*>(.*?)</li>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    val targetKeys = listOf("用户组", "积分", "贡献", "恩山币", "主题", "回帖", "好友", "注册时间", "最后访问", "在线时间", "UID", "空间访问量")
                    for (m in liRegex.findAll(body)) {
                        val plain = DiscuzHtmlParser.cleanPlainText(m.groupValues[1])
                        if (plain.length !in 3..80) continue
                        val key = targetKeys.firstOrNull { plain.startsWith(it) } ?: continue
                        val value = plain.removePrefix(key).trim(' ', ':', '：', '\t')
                        if (value.isNotBlank() && seenKeys.add(key)) {
                            stats.add(key to value)
                        }
                    }
                    val groupName = stats.firstOrNull { it.first == "用户组" }?.second.orEmpty()
                    if (stats.isNotEmpty() || url == candidates.last()) {
                        return LoadResult.Success(
                            com.example.data.model.UserProfileInfo(
                                uid = uid,
                                username = parsedName,
                                avatarUrl = avatarUrl,
                                groupName = groupName,
                                stats = stats,
                            ),
                        )
                    }
                }
            }
        }
        return lastError ?: LoadResult.Error("未能加载用户资料", url = candidates.first())
    }

    suspend fun fetchCloudFavorites(page: Int = 1): LoadResult<NoticeListPayload> {
        val candidates = listOf(
            DiscuzUrls.myFavoritesUrl(page),
            DiscuzUrls.myFavoritesUrl(page).replace("&mobile=2", ""),
        )
        var lastError: LoadResult.Error? = null
        for (url in candidates) {
            when (val http = DiscuzHttpClient.fetchHtml(url)) {
                is HttpFetchResult.Failure -> {
                    lastError = LoadResult.Error(http.message, url = url)
                    if (http.isSslError) return lastError
                }
                is HttpFetchResult.Success -> {
                    val (payload, isChallenge) = withContext(Dispatchers.Default) {
                        DiscuzInteractionParser.parseNotices(http.html, http.finalUrl, isPm = false)
                    }
                    if (isChallenge) return LoadResult.Error("收藏页触发安全验证，可切换原网页查看", url = url, isChallenge = true)
                    if (payload.requiresLogin) return LoadResult.Success(payload)
                    if (payload.items.isNotEmpty() || url == candidates.last()) return LoadResult.Success(payload)
                }
            }
        }
        return lastError ?: LoadResult.Error("未能加载云端收藏", url = candidates.first())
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
