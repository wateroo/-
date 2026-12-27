package com.example.data.remote

import androidx.core.text.HtmlCompat
import com.example.data.model.AccountInfo
import com.example.data.model.ForumBoard
import com.example.data.model.PostBlock
import com.example.data.model.PostFloor
import com.example.data.model.ThreadDetail
import com.example.data.model.ThreadSummary

/**
 * Pure-Kotlin Discuz! HTML parser for right.com.cn mobile & desktop pages.
 * Used as the primary fast-path parser alongside OkHttp, before any WebView JS fallback.
 */
object DiscuzHtmlParser {

    private val CHALLENGE_SCRIPT_REGEX = Regex(
        "cf-browser-verification|__jsluid|acw_sc__v2|Just a moment|tcaptcha|geetest|nc_1_n1z|awsc\\.js",
        RegexOption.IGNORE_CASE,
    )
    private val CHALLENGE_TEXT_REGEX = Regex(
        "Checking your browser|Attention Required|Verify you are human|人机验证|安全验证|安全检测|滑块验证|滑动验证|拖动滑块|访问过于频繁|请开启\\s*JavaScript|正在跳转",
        RegexOption.IGNORE_CASE,
    )
    private val TAG_REGEX = Regex("<[^>]+>", RegexOption.DOT_MATCHES_ALL)
    private val SCRIPT_STYLE_REGEX = Regex("<(script|style|noscript)[^>]*>.*?</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val ANCHOR_REGEX = Regex("""<a\b[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val LI_REGEX = Regex("""<li\b[^>]*>(.*?)</li>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TBODY_REGEX = Regex("""<tbody\b[^>]*id=["'](normalthread_|stickthread_)[^"']*["'][^>]*>(.*?)</tbody>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val DATE_REGEX = Regex("""(\d{4}-\d{1,2}-\d{1,2}(?:\s+\d{1,2}:\d{2})?|\d+\s*(?:分钟|小时|天|秒)前|昨天|前天|半小时前)""")
    private val NUM_SPAN_REGEX = Regex("""<(?:span|em)[^>]*class=["'][^"']*(?:num|reply|replies)[^"']*["'][^>]*>(.*?)</(?:span|em)>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val IMG_TAG_REGEX = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)

    fun isChallengePage(html: String): Boolean {
        if (CHALLENGE_SCRIPT_REGEX.containsMatchIn(html.take(6000))) return true
        val stripped = SCRIPT_STYLE_REGEX.replace(html, "")
        val visibleText = cleanText(stripped.take(4000))
        if (visibleText.length < 600 && CHALLENGE_TEXT_REGEX.containsMatchIn(visibleText)) {
            return true
        }
        return false
    }

    fun extractPageTitle(html: String): String =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { cleanText(it).substringBefore(" - ") }
            .orEmpty()

    fun parseThreadList(html: String, baseUrl: String): Pair<ThreadListPayload, Boolean> {
        val account = extractAccount(html)
        val bodyHtml = SCRIPT_STYLE_REGEX.replace(html, "")
        val seen = HashSet<String>()
        val items = mutableListOf<ThreadSummary>()

        fun push(summary: ThreadSummary) {
            if (summary.tid.isBlank() || summary.title.length < 2) return
            if (!seen.add(summary.tid)) return
            items.add(summary)
        }

        // 1. Mobile list rows (<li> containing viewthread/thread- link)
        for (match in LI_REGEX.findAll(bodyHtml)) {
            val row = match.groupValues[1]
            val linkMatch = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                val href = a.groupValues[1]
                href.contains("viewthread") || href.contains("thread-")
            } ?: continue

            val rawHref = decodeHtml(linkMatch.groupValues[1])
            val absUrl = resolveUrl(rawHref, baseUrl)
            val tid = DiscuzUrls.extractTid(absUrl) ?: continue

            val titleHtml = NUM_SPAN_REGEX.replace(linkMatch.groupValues[2], "")
            val title = cleanText(titleHtml)
            if (title.length < 2 || title.all { it.isDigit() }) continue

            val numMatch = NUM_SPAN_REGEX.find(row)?.groupValues?.getOrNull(1)
            val replies = numMatch?.let { cleanText(it).filter(Char::isDigit) }.orEmpty()

            val authorAnchor = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                val href = a.groupValues[1]
                href.contains("mod=space") || href.contains("space-uid")
            }
            val author = authorAnchor?.let { cleanText(it.groupValues[2]) }.orEmpty()

            val boardAnchor = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                val href = a.groupValues[1]
                href.contains("forumdisplay") || href.contains("forum-")
            }
            val boardName = boardAnchor?.let { cleanText(it.groupValues[2]) }.orEmpty()

            val timeText = DATE_REGEX.find(cleanText(row))?.groupValues?.getOrNull(1).orEmpty()
            val isPinned = row.contains("icon_top", true) || row.contains("置顶")
            val isDigest = row.contains("digest", true) || row.contains("精华")
            val hasImage = row.contains("icon_tu", true) || row.contains("image_s", true)

            push(
                ThreadSummary(
                    tid = tid,
                    url = absUrl,
                    title = title,
                    boardName = boardName,
                    author = author,
                    timeText = timeText,
                    replies = replies,
                    isPinned = isPinned,
                    isDigest = isDigest,
                    hasImage = hasImage,
                ),
            )
        }

        // 2. Desktop tbody fallback
        if (items.isEmpty()) {
            for (match in TBODY_REGEX.findAll(bodyHtml)) {
                val isPinned = match.groupValues[1].equals("stickthread_", true)
                val row = match.groupValues[2]
                val linkMatch = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                    val href = a.groupValues[1]
                    href.contains("viewthread") || href.contains("thread-")
                } ?: continue
                val absUrl = resolveUrl(decodeHtml(linkMatch.groupValues[1]), baseUrl)
                val tid = DiscuzUrls.extractTid(absUrl) ?: continue
                val title = cleanText(linkMatch.groupValues[2])
                if (title.length < 2) continue
                val author = ANCHOR_REGEX.findAll(row).firstOrNull {
                    it.groupValues[1].contains("space-uid") || it.groupValues[1].contains("mod=space")
                }?.let { cleanText(it.groupValues[2]) }.orEmpty()
                val timeText = DATE_REGEX.find(cleanText(row))?.groupValues?.getOrNull(1).orEmpty()
                push(
                    ThreadSummary(
                        tid = tid,
                        url = absUrl,
                        title = title,
                        author = author,
                        timeText = timeText,
                        isPinned = isPinned,
                        isDigest = row.contains("digest", true),
                        hasImage = row.contains("image_s", true),
                    ),
                )
            }
        }

        // 3. Generic anchor fallback for mobile templates not wrapped in <li> or <tbody>
        if (items.isEmpty()) {
            for (linkMatch in ANCHOR_REGEX.findAll(bodyHtml)) {
                val rawHref = linkMatch.groupValues[1]
                if (!rawHref.contains("viewthread") && !rawHref.contains("thread-")) continue
                val absUrl = resolveUrl(decodeHtml(rawHref), baseUrl)
                val tid = DiscuzUrls.extractTid(absUrl) ?: continue
                val titleHtml = NUM_SPAN_REGEX.replace(linkMatch.groupValues[2], "")
                val title = cleanText(titleHtml)
                if (title.length < 4 || title.all { it.isDigit() }) continue
                push(
                    ThreadSummary(
                        tid = tid,
                        url = absUrl,
                        title = title,
                    ),
                )
            }
        }

        val hasNextPage = bodyHtml.contains("class=\"nxt\"", true) ||
            bodyHtml.contains("class='nxt'", true) ||
            bodyHtml.contains("下一页")
        val totalPages = Regex("""/\s*(\d+)\s*页""").find(cleanText(bodyHtml))
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val boardTitle = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.getOrNull(1)?.let { cleanText(it).substringBefore(" - ") }.orEmpty()
        val challenge = isChallengePage(html) && items.isEmpty()

        return Pair(
            ThreadListPayload(
                items = items,
                boardTitle = boardTitle,
                hasNextPage = hasNextPage,
                totalPages = totalPages,
                account = account,
            ),
            challenge,
        )
    }

    fun parseBoards(html: String, baseUrl: String): Pair<List<ForumBoard>, Boolean> {
        val bodyHtml = SCRIPT_STYLE_REGEX.replace(html, "")
        val seen = HashSet<String>()
        val boards = mutableListOf<ForumBoard>()
        val now = System.currentTimeMillis()

        val ignoredNames = setOf(
            "首页", "论坛", "板块", "版块", "更多", "返回", "发帖", "登录", "注册", "导读", "热帖", "最新", "精华",
        )
        val headerBlockRegex = Regex(
            """<div\b[^>]*class=["'][^"']*\b(?:subforumshow|bm_h|cat_title|catlist_h|forumlist_h)\b[^"']*["'][^>]*>(.*?)</div>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val headingRegex = Regex(
            """<h[1-4][^>]*>(.*?)</h[1-4]>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val innerTitleRegex = Regex(
            """<(?:h[2-4]|strong|b)\b[^>]*>(.*?)</(?:h[2-4]|strong|b)>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val innerDescRegex = Regex(
            """<(?:p|small)\b[^>]*>(.*?)</(?:p|small)>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val noiseTagRegex = Regex(
            """<(?:span|em|p|small)\b[^>]*class=["'][^"']*(?:num|today|reply|desc|xg1|sub_num)[^"']*["'][^>]*>.*?</(?:span|em|p|small)>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )

        fun isBoardHref(rawHref: String): Boolean {
            val h = rawHref.lowercase()
            if (h.startsWith("javascript:") || h.startsWith("#")) return false
            return h.contains("mod=forumdisplay") || h.contains("forum-")
        }

        fun extractGroupName(headerInner: String): String {
            val fromHeading = headingRegex.find(headerInner)?.groupValues?.getOrNull(1)
            val candidate = (fromHeading ?: headerInner)
                .let(::cleanText)
                .replace(">", "")
                .replace("»", "")
                .replace("+", "")
                .trim()
            return if (candidate.length in 1..32 && candidate !in ignoredNames) candidate else "综合版块"
        }

        fun addBoard(href: String, rawLabel: String, group: String, extraSummary: String = "") {
            if (!isBoardHref(href)) return
            val absUrl = resolveUrl(decodeHtml(href), baseUrl)
            val fid = DiscuzUrls.extractFid(absUrl) ?: return
            if (fid == "0" || !seen.add(fid)) return

            val summaryFromNum = NUM_SPAN_REGEX.find(rawLabel)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()
            val summaryFromDesc = innerDescRegex.find(rawLabel)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()
            val summary = summaryFromNum.ifBlank { summaryFromDesc }.ifBlank { extraSummary }

            val headingTitle = innerTitleRegex.find(rawLabel)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()
            val strippedLabel = noiseTagRegex.replace(NUM_SPAN_REGEX.replace(rawLabel, ""), "")
            val rawName = headingTitle.ifBlank { cleanText(innerDescRegex.replace(strippedLabel, "")) }
            val name = rawName
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
                .take(60)
                .trim()

            if (name.length < 2 || name in ignoredNames || name.all { it.isDigit() }) return
            boards.add(
                ForumBoard(
                    fid = fid,
                    url = absUrl,
                    name = name,
                    groupName = group.ifBlank { "综合版块" },
                    summary = if (summary == name) "" else summary,
                    lastSyncedAt = now,
                ),
            )
        }

        // Strategy 1: Walk Discuz header blocks (<div class="subforumshow|bm_h|...">) and slice until next header
        val headers = headerBlockRegex.findAll(bodyHtml).toList()
        if (headers.isNotEmpty()) {
            for (i in headers.indices) {
                val hdr = headers[i]
                val groupName = extractGroupName(hdr.groupValues[1])
                val sliceStart = hdr.range.last + 1
                val sliceEnd = if (i + 1 < headers.size) headers[i + 1].range.first else bodyHtml.length
                if (sliceStart >= sliceEnd) continue
                val chunk = bodyHtml.substring(sliceStart, sliceEnd)

                for (a in ANCHOR_REGEX.findAll(chunk)) {
                    val href = a.groupValues[1]
                    if (isBoardHref(href)) {
                        addBoard(href, a.groupValues[2], groupName)
                    }
                }
            }
        }

        // Strategy 2: Catch-all scan across entire body HTML (handles X3.5/custom/simple mobile templates)
        for (a in ANCHOR_REGEX.findAll(bodyHtml)) {
            val href = a.groupValues[1]
            if (isBoardHref(href)) {
                addBoard(href, a.groupValues[2], if (boards.isEmpty()) "全部版块" else "其他版块")
            }
        }

        val challenge = isChallengePage(html) && boards.isEmpty()
        return Pair(boards, challenge)
    }

    fun parseThreadDetail(
        html: String,
        tid: String,
        baseUrl: String,
        isOnlyAuthor: Boolean,
    ): Pair<ThreadDetail, Boolean> {
        val bodyHtml = SCRIPT_STYLE_REGEX.replace(html, "")
        val rawTitle = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)?.groupValues?.getOrNull(1)?.let { cleanText(it).substringBefore(" - ") }.orEmpty()
        val subjectMatch = Regex("""id=["']thread_subject["'][^>]*>(.*?)</""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(bodyHtml)?.groupValues?.getOrNull(1)?.let(::cleanText)
        val threadTitle = subjectMatch?.takeIf { it.isNotBlank() } ?: rawTitle.ifBlank { "恩山帖子 #$tid" }

        val boardAnchor = ANCHOR_REGEX.findAll(bodyHtml).firstOrNull { a ->
            val href = a.groupValues[1]
            (href.contains("forumdisplay") || href.contains("forum-")) && cleanText(a.groupValues[2]).length in 2..30
        }
        val boardName = boardAnchor?.let { cleanText(it.groupValues[2]) }.orEmpty()
        val boardUrl = boardAnchor?.let { resolveUrl(decodeHtml(it.groupValues[1]), baseUrl) }.orEmpty()

        val allImages = mutableListOf<String>()
        val seenImg = HashSet<String>()

        fun registerImage(src: String): String? {
            val trimmed = decodeHtml(src).trim()
            if (trimmed.isEmpty()) return null
            val low = trimmed.lowercase()
            if (low.contains("smiley") || low.contains("static/image/common") ||
                low.contains("avatar") || low.contains("none.gif") || low.contains("blank.gif") ||
                low.startsWith("data:image/gif") || low.startsWith("data:image/svg")
            ) return null
            val abs = resolveUrl(trimmed, baseUrl)
            if (seenImg.add(abs)) allImages.add(abs)
            return abs
        }

        // Split posts using Discuz! postmessage blocks
        val msgRegex = Regex(
            """<div\b[^>]*class=["'][^"']*\b(?:message|t_f)\b[^"']*["'][^>]*>(.*?)</div>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val postIdRegex = Regex("""(?:id=["']postmessage_(\d+)["']|id=["']post_(\d+)["'])""")
        val postChunks = bodyHtml.split(Regex("""(?=<div[^>]+class=["'][^"']*\bplc\b|<div[^>]+id=["']post_\d+["'])""", RegexOption.IGNORE_CASE))
            .drop(1)

        val floors = mutableListOf<PostFloor>()
        var opAuthorId = ""

        postChunks.forEachIndexed { idx, chunk ->
            val msgMatch = msgRegex.find(chunk) ?: return@forEachIndexed
            val pid = postIdRegex.find(chunk)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } } ?: "floor_$idx"

            val authorAnchor = ANCHOR_REGEX.findAll(chunk).firstOrNull { a ->
                val href = a.groupValues[1]
                (href.contains("mod=space") || href.contains("space-uid")) && cleanText(a.groupValues[2]).isNotBlank()
            }
            val author = authorAnchor?.let { cleanText(it.groupValues[2]) } ?: "论坛用户"
            val uidMatch = authorAnchor?.groupValues?.getOrNull(1)?.let {
                Regex("""(?:uid=|space-uid-)(\d+)""").find(it)?.groupValues?.getOrNull(1)
            }.orEmpty()
            if (idx == 0 && uidMatch.isNotBlank()) opAuthorId = uidMatch

            val timeText = DATE_REGEX.find(cleanText(chunk.take(1200)))?.groupValues?.getOrNull(1).orEmpty()
            val blocks = parseBlocks(msgMatch.groupValues[1], baseUrl, ::registerImage)
            if (blocks.isEmpty()) return@forEachIndexed

            floors.add(
                PostFloor(
                    pid = pid,
                    floorLabel = if (idx == 0) "楼主" else "${idx + 1}楼",
                    author = author,
                    authorId = uidMatch,
                    timeText = timeText,
                    isAuthor = (opAuthorId.isNotBlank() && uidMatch == opAuthorId) || idx == 0,
                    blocks = blocks,
                ),
            )
        }

        val currentPage = Regex("""<strong[^>]*>(\d+)</strong>""").find(
            Regex("""class=["']pg["'][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(bodyHtml)?.groupValues?.getOrNull(1).orEmpty(),
        )?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

        val totalPages = Regex("""/\s*(\d+)\s*页""").find(cleanText(bodyHtml))
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(currentPage) ?: currentPage

        val replyUrl = ANCHOR_REGEX.findAll(bodyHtml)
            .firstOrNull { it.groupValues[1].contains("action=reply") }
            ?.let { resolveUrl(decodeHtml(it.groupValues[1]), baseUrl) }.orEmpty()

        val challenge = isChallengePage(html) && floors.isEmpty()

        return Pair(
            ThreadDetail(
                tid = tid,
                title = threadTitle,
                canonicalUrl = DiscuzUrls.canonicalThreadUrl(tid),
                boardName = boardName,
                boardUrl = boardUrl,
                authorId = opAuthorId,
                currentPage = currentPage,
                totalPages = totalPages,
                isOnlyAuthor = isOnlyAuthor,
                posts = floors,
                replyUrl = replyUrl,
                allImageUrls = allImages,
                requiresWebFallback = floors.isEmpty(),
                fallbackReason = if (floors.isEmpty()) "未检测到标准楼层结构，可一键切换原网页查看" else "",
            ),
            challenge,
        )
    }

    private fun parseBlocks(
        messageHtml: String,
        baseUrl: String,
        registerImage: (String) -> String?,
    ): List<PostBlock> {
        val blocks = mutableListOf<PostBlock>()
        var remaining = messageHtml

        // Extract code blocks first
        val codeRegex = Regex("""<(?:pre|code)[^>]*>(.*?)</(?:pre|code)>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val tokens = mutableListOf<Pair<String, String>>() // ("html"|"code"|"quote"|"notice", content)

        // Replace special blocks with placeholders
        val specialMap = mutableMapOf<String, PostBlock>()
        var counter = 0

        remaining = codeRegex.replace(remaining) { m ->
            val text = cleanCode(m.groupValues[1])
            if (text.isBlank()) ""
            else {
                val key = "[[ENSHAN_BLOCK_${counter++}]]"
                specialMap[key] = PostBlock.Code(text)
                "\n$key\n"
            }
        }

        val quoteRegex = Regex("""<blockquote[^>]*>(.*?)</blockquote>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        remaining = quoteRegex.replace(remaining) { m ->
            val text = cleanText(m.groupValues[1])
            if (text.isBlank()) ""
            else {
                val key = "[[ENSHAN_BLOCK_${counter++}]]"
                specialMap[key] = PostBlock.Quote(author = "", text = text)
                "\n$key\n"
            }
        }

        val lockedRegex = Regex("""<div[^>]*class=["'][^"']*(?:locked|showhide)[^"']*["'][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        remaining = lockedRegex.replace(remaining) { m ->
            val text = cleanText(m.groupValues[1])
            if (text.isBlank()) ""
            else {
                val key = "[[ENSHAN_BLOCK_${counter++}]]"
                specialMap[key] = PostBlock.Notice(text)
                "\n$key\n"
            }
        }

        remaining = IMG_TAG_REGEX.replace(remaining) { m ->
            val tag = m.value
            val src = Regex("""(?:zoomfile|file|data-original|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(tag)?.groupValues?.getOrNull(1).orEmpty()
            val valid = registerImage(src)
            if (valid != null) {
                val key = "[[ENSHAN_BLOCK_${counter++}]]"
                specialMap[key] = PostBlock.Image(valid)
                "\n$key\n"
            } else ""
        }

        // Convert attachment links
        remaining = ANCHOR_REGEX.replace(remaining) { m ->
            val href = m.groupValues[1]
            if (href.contains("mod=attachment")) {
                val key = "[[ENSHAN_BLOCK_${counter++}]]"
                specialMap[key] = PostBlock.Attachment(
                    name = cleanText(m.groupValues[2]).ifBlank { "论坛附件" },
                    meta = "",
                    url = resolveUrl(decodeHtml(href), baseUrl),
                )
                "\n$key\n"
            } else {
                m.groupValues[2]
            }
        }

        // Preserve line breaks
        remaining = remaining
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</(?:p|div|li|tr)>""", RegexOption.IGNORE_CASE), "\n")
        val plain = decodeHtml(TAG_REGEX.replace(remaining, ""))

        val placeholderRegex = Regex("""\[\[ENSHAN_BLOCK_\d+]]""")
        var cursor = 0
        for (match in placeholderRegex.findAll(plain)) {
            val textBefore = plain.substring(cursor, match.range.first).trim()
            if (textBefore.isNotEmpty()) {
                blocks.add(PostBlock.Paragraph(collapseBlankLines(textBefore)))
            }
            specialMap[match.value]?.let(blocks::add)
            cursor = match.range.last + 1
        }
        val tail = plain.substring(cursor).trim()
        if (tail.isNotEmpty()) {
            blocks.add(PostBlock.Paragraph(collapseBlankLines(tail)))
        }
        return blocks
    }

    fun extractAccount(html: String): AccountInfo {
        val discuzUid = Regex("""\bdiscuz_uid\s*=\s*['"]?(\d+)['"]?""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it != "0" && it.isNotBlank() }.orEmpty()
        val logoutPresent = html.contains("action=logout", ignoreCase = true)
        val hasMyCenterHeader = html.contains("user_avatar", ignoreCase = true) &&
            html.contains("mycenter", ignoreCase = true)

        if (!logoutPresent && discuzUid.isBlank() && !hasMyCenterHeader) {
            return AccountInfo()
        }

        val uid = discuzUid
            .ifBlank {
                Regex("""avatar\.php\?[^"']*uid=(\d+)""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.takeIf { it != "0" }.orEmpty()
            }
            .ifBlank {
                Regex("""mod=space[^"']*uid=(\d+)""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.takeIf { it != "0" }.orEmpty()
            }
            .ifBlank {
                Regex("""space-uid-(\d+)\.html""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.takeIf { it != "0" }.orEmpty()
            }

        val invalidNames = setOf(
            "登录", "注册", "退出", "空间", "我的", "个人中心", "资料", "头像", "游客", "返回", "首页",
        )
        fun acceptName(raw: String?): String {
            val cleaned = raw?.let(::cleanText).orEmpty()
            return if (cleaned.length in 1..32 && cleaned !in invalidNames) cleaned else ""
        }

        val name = acceptName(
            Regex("""<h2[^>]*class=["'][^"']*\bname\b[^"']*["'][^>]*>(.*?)</h2>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(html)?.groupValues?.getOrNull(1),
        ).ifBlank {
            acceptName(
                Regex("""class=["'][^"']*\b(?:vwmy|user_name|userinfo_name|myname|user_title)\b[^"']*["'][^>]*>\s*(?:<a[^>]*>)?([^<]+)""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1),
            )
        }.ifBlank {
            acceptName(
                Regex("""\bdiscuz_username\s*=\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1),
            )
        }.ifBlank {
            if (uid.isNotBlank()) {
                ANCHOR_REGEX.findAll(html).firstOrNull { a ->
                    val href = a.groupValues[1]
                    (href.contains("uid=$uid") || href.contains("space-uid-$uid")) &&
                        acceptName(a.groupValues[2]).isNotBlank()
                }?.let { acceptName(it.groupValues[2]) }.orEmpty()
            } else {
                ""
            }
        }

        val noticeCount = Regex("""do=(?:notice|pm)[^>]*>[^<]{0,20}?(\d+)""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val avatarRaw = Regex("""<img[^>]+src=["']([^"']*avatar\.php\?[^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.let(::decodeHtml).orEmpty()
        val avatarUrl = when {
            avatarRaw.isNotBlank() -> DiscuzUrls.resolveAbsolute(avatarRaw)
            uid.isNotBlank() -> "${DiscuzUrls.FORUM_BASE}uc_server/avatar.php?uid=$uid&size=middle"
            else -> ""
        }

        if (uid.isBlank() && name.isBlank() && !logoutPresent) {
            return AccountInfo()
        }

        return AccountInfo(
            isLoggedIn = true,
            username = name,
            uid = uid,
            noticeCount = noticeCount,
            avatarUrl = avatarUrl,
        )
    }

    private fun resolveUrl(raw: String, baseUrl: String): String =
        if (raw.startsWith("http://") || raw.startsWith("https://")) raw
        else DiscuzUrls.resolveAbsolute(raw)

    private fun decodeHtml(input: String): String =
        HtmlCompat.fromHtml(input, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

    private fun cleanText(html: String): String =
        decodeHtml(TAG_REGEX.replace(html, " "))
            .replace('\u00A0', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun cleanCode(html: String): String =
        decodeHtml(
            TAG_REGEX.replace(
                html.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n"),
                "",
            ),
        )
            .replace(Regex("""复制代码\s*$"""), "")
            .trim()

    private fun collapseBlankLines(text: String): String =
        text.replace(Regex("""[ \t]+\n"""), "\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
}
