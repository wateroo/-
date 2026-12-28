package com.example.data.remote

import com.example.data.model.AccountInfo
import com.example.data.model.BoardFilterTab
import com.example.data.model.FeedTab
import com.example.data.model.ForumBoard
import com.example.data.model.PollOption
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

    fun extractFormhash(html: String): String {
        val inputMatch = Regex(
            """<input\b[^>]*name=["']formhash["'][^>]*value=["']([a-zA-Z0-9]+)["']""",
            RegexOption.IGNORE_CASE,
        ).find(html)?.groupValues?.getOrNull(1)
        if (!inputMatch.isNullOrBlank()) return inputMatch
        val revInputMatch = Regex(
            """<input\b[^>]*value=["']([a-zA-Z0-9]+)["'][^>]*name=["']formhash["']""",
            RegexOption.IGNORE_CASE,
        ).find(html)?.groupValues?.getOrNull(1)
        if (!revInputMatch.isNullOrBlank()) return revInputMatch
        return Regex("""formhash=([a-zA-Z0-9]{6,16})""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1).orEmpty()
    }

    internal fun cleanPlainText(html: String): String = cleanText(html)
    internal fun decodeText(raw: String): String = decodeHtml(raw)
    internal fun stripScriptsAndStyles(html: String): String = SCRIPT_STYLE_REGEX.replace(html, "")

    fun extractPageTitle(html: String): String =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { cleanText(it).substringBefore(" - ") }
            .orEmpty()

    fun parseThreadList(
        html: String,
        baseUrl: String,
        targetTab: FeedTab? = null,
    ): Pair<ThreadListPayload, Boolean> {
        val account = extractAccount(html)
        val bodyHtml = SCRIPT_STYLE_REGEX.replace(html, "")
        val seen = HashSet<String>()
        val items = mutableListOf<ThreadSummary>()

        val badgeStripRegex = Regex(
            """<(?:span|em|i)\b[^>]*class=["'][^"']*\b(?:micon|mnum|mico|mybk|num|reply|replies)\b[^"']*["'][^>]*>.*?</(?:span|em|i)>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val mmcRegex = Regex("""<a\b[^>]*class=["'][^"']*\bmmc\b[^"']*["'][^>]*>(.*?)</a>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val mtimeRegex = Regex("""<span\b[^>]*class=["'][^"']*\bmtime\b[^"']*["'][^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val titDivRegex = Regex("""<div\b[^>]*class=["'][^"']*\bthreadlist_tit\b[^"']*["'][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val footDivRegex = Regex("""<div\b[^>]*class=["'][^"']*\bthreadlist_foot\b[^"']*["'][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val chatRepliesRegex = Regex("""dm-chat-s-fill[^"']*["'][^>]*>\s*</i>\s*(\d+)""", RegexOption.IGNORE_CASE)
        val mybkRegex = Regex("""<span\b[^>]*class=["'][^"']*\bmybk\b[^"']*["'][^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        fun push(summary: ThreadSummary) {
            if (summary.tid.isBlank() || summary.title.length < 2) return
            if (!seen.add(summary.tid)) return
            items.add(summary)
        }

        // 0. Discuz! X3.5 homepage #tabs-box swiper slides when browsing homepage directly
        val tabsBoxOpen = Regex("""<div\b[^>]*id=["']tabs-box["'][^>]*>""", RegexOption.IGNORE_CASE).find(bodyHtml)
        if (tabsBoxOpen != null) {
            val tabsContent = extractBalancedTagContent(bodyHtml, tabsBoxOpen.range.last + 1, "div")
            val slideOpenRegex = Regex("""<div\b[^>]*class=["'][^"']*\bswiper-slide\b[^"']*["'][^>]*>""", RegexOption.IGNORE_CASE)
            val slides = slideOpenRegex.findAll(tabsContent)
                .map { m -> extractBalancedTagContent(tabsContent, m.range.last + 1, "div") }
                .toList()
            val slideIdx = when (targetTab) {
                FeedTab.NEW_THREAD -> 0
                FeedTab.NEW_REPLY -> 1
                FeedTab.HOT -> 2
                FeedTab.DIGEST -> 3
                null -> 0
            }
            val selectedSlides = if (targetTab != null && slides.isNotEmpty()) {
                listOfNotNull(slides.getOrNull(slideIdx) ?: slides.firstOrNull())
            } else {
                slides
            }
            for (slideHtml in selectedSlides) {
                for (a in ANCHOR_REGEX.findAll(slideHtml)) {
                    val rawHref = a.groupValues[1]
                    if (!rawHref.contains("viewthread") && !rawHref.contains("thread-")) continue
                    val absUrl = resolveUrl(decodeHtml(rawHref), baseUrl)
                    val tid = DiscuzUrls.extractTid(absUrl) ?: continue
                    val anchorInner = a.groupValues[2]
                    val mybk = mybkRegex.find(anchorInner)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()
                    val title = cleanText(badgeStripRegex.replace(anchorInner, ""))
                    if (title.length < 2 || title.all { it.isDigit() }) continue
                    val replyFromMybk = Regex("""(\d+)\s*回复""").find(mybk)?.groupValues?.getOrNull(1).orEmpty()
                    val timeFromMybk = DATE_REGEX.find(mybk)?.groupValues?.getOrNull(1).orEmpty()
                    val authorFromMybk = if (
                        mybk.isNotBlank() &&
                        replyFromMybk.isBlank() &&
                        timeFromMybk.isBlank() &&
                        !mybk.contains("人气") &&
                        mybk.length <= 24
                    ) {
                        mybk
                    } else {
                        ""
                    }
                    push(
                        ThreadSummary(
                            tid = tid,
                            url = absUrl,
                            title = title,
                            author = authorFromMybk,
                            timeText = timeFromMybk,
                            replies = replyFromMybk,
                        ),
                    )
                }
            }
        }

        // 1. Discuz! X3.5 mobile card rows (<li class="list"> / <li class="list_top">) using balanced <li> scanning
        if (items.isEmpty()) {
            val cleanBody = bodyHtml.replace(Regex("""(<div\b[^>]*class=["'][^"']*\bthreadlist_imgs\b[^"']*["'][^>]*>)(.*?)(</div>)""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))) { m ->
                val inner = m.groupValues[2].replace("<li", "<div").replace("</li>", "</div>")
                m.groupValues[1] + inner + m.groupValues[3]
            }
            val x35LiOpen = Regex("""<li\b[^>]*class=["'][^"']*\blist(?:_top)?\b[^"']*["'][^>]*>""", RegexOption.IGNORE_CASE)
            for (openMatch in x35LiOpen.findAll(cleanBody)) {
                val isListTop = openMatch.value.contains("list_top", ignoreCase = true)
                val row = extractBalancedTagContent(cleanBody, openMatch.range.last + 1, "li")
                if (row.contains("micon gonggao") && !row.contains("viewthread") && !row.contains("thread-")) continue

                val linkMatch = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                    val href = a.groupValues[1]
                    href.contains("viewthread") || href.contains("thread-")
                } ?: continue

                val absUrl = resolveUrl(decodeHtml(linkMatch.groupValues[1]), baseUrl)
                val tid = DiscuzUrls.extractTid(absUrl) ?: continue

                val titInner = titDivRegex.find(row)?.groupValues?.getOrNull(1) ?: linkMatch.groupValues[2]
                val title = cleanText(badgeStripRegex.replace(titInner, ""))
                if (title.length < 2 || title.all { it.isDigit() }) continue

                val author = mmcRegex.find(row)?.groupValues?.getOrNull(1)?.let(::cleanText)?.takeIf { it.isNotBlank() }
                    ?: ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                        val href = a.groupValues[1]
                        (href.contains("mod=space") || href.contains("space-uid")) && cleanText(a.groupValues[2]).isNotBlank()
                    }?.let { cleanText(it.groupValues[2]) }.orEmpty()

                val timeText = mtimeRegex.find(row)?.groupValues?.getOrNull(1)?.let(::cleanText)?.takeIf { it.isNotBlank() }
                    ?: DATE_REGEX.find(cleanText(row))?.groupValues?.getOrNull(1).orEmpty()

                val footHtml = footDivRegex.find(row)?.groupValues?.getOrNull(1).orEmpty()
                val boardAnchor = ANCHOR_REGEX.findAll(footHtml.ifBlank { row }).firstOrNull { a ->
                    val href = a.groupValues[1]
                    href.contains("forumdisplay") || href.contains("forum-")
                }
                val boardName = boardAnchor?.let { cleanText(it.groupValues[2]).trimStart('#').trim() }.orEmpty()

                val replies = chatRepliesRegex.find(footHtml.ifBlank { row })?.groupValues?.getOrNull(1)
                    ?: NUM_SPAN_REGEX.find(row)?.groupValues?.getOrNull(1)?.let { cleanText(it).filter(Char::isDigit) }.orEmpty()

                val mesRegex = Regex("""<(?:div|p)\b[^>]*class=["'][^"']*\b(?:threadlist_mes|threadlist_con|mes|sub_tit)\b[^"']*["'][^>]*>(.*?)</(?:div|p)>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                val summaryText = mesRegex.find(row)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()

                val threadImgs = mutableListOf<String>()
                for (m in IMG_TAG_REGEX.findAll(row)) {
                    val tag = m.value
                    if (tag.contains("avatar", ignoreCase = true) || tag.contains("smiley", ignoreCase = true)) continue
                    val src = extractBestImageSrc(tag)
                    val valid = cleanImageUrl(src, baseUrl)
                    if (valid != null && valid !in threadImgs) {
                        threadImgs.add(valid)
                    }
                }
                val hasImage = row.contains("threadlist_imgs", true) || row.contains("icon_tu", true) || row.contains("image_s", true) || threadImgs.isNotEmpty()

                val isPinned = isListTop || row.contains("micon top", true) || row.contains("icon_top", true) || row.contains("置顶")
                val isDigest = row.contains("digest", true) || row.contains("精华")

                push(
                    ThreadSummary(
                        tid = tid,
                        url = absUrl,
                        title = title,
                        boardName = boardName,
                        author = author,
                        timeText = timeText,
                        replies = replies,
                        summary = summaryText,
                        imageUrls = threadImgs,
                        isPinned = isPinned,
                        isDigest = isDigest,
                        hasImage = hasImage,
                    ),
                )
            }
        }

        // 2. Classic Discuz! mobile list rows (<li> containing viewthread/thread- link)
        if (items.isEmpty()) {
            for (match in LI_REGEX.findAll(bodyHtml)) {
                val row = match.groupValues[1]
                val linkMatch = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                    val href = a.groupValues[1]
                    href.contains("viewthread") || href.contains("thread-")
                } ?: continue

                val rawHref = decodeHtml(linkMatch.groupValues[1])
                val absUrl = resolveUrl(rawHref, baseUrl)
                val tid = DiscuzUrls.extractTid(absUrl) ?: continue

                val titleHtml = badgeStripRegex.replace(linkMatch.groupValues[2], "")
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
                val boardName = boardAnchor?.let { cleanText(it.groupValues[2]).trimStart('#').trim() }.orEmpty()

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
        }

        // 3. Desktop tbody fallback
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

        // 4. Generic anchor fallback for mobile templates not wrapped in <li> or <tbody>
        if (items.isEmpty()) {
            for (linkMatch in ANCHOR_REGEX.findAll(bodyHtml)) {
                val rawHref = linkMatch.groupValues[1]
                if (!rawHref.contains("viewthread") && !rawHref.contains("thread-")) continue
                val absUrl = resolveUrl(decodeHtml(rawHref), baseUrl)
                val tid = DiscuzUrls.extractTid(absUrl) ?: continue
                val titleHtml = badgeStripRegex.replace(linkMatch.groupValues[2], "")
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
        val filterTabs = extractBoardFilterTabs(bodyHtml, baseUrl)

        return Pair(
            ThreadListPayload(
                items = items,
                boardTitle = boardTitle,
                hasNextPage = hasNextPage,
                totalPages = totalPages,
                account = account,
                filterTabs = filterTabs,
            ),
            challenge,
        )
    }

    private fun extractBoardFilterTabs(bodyHtml: String, baseUrl: String): List<BoardFilterTab> {
        val currentFid = DiscuzUrls.extractFid(baseUrl)?.takeIf { it.isNotBlank() } ?: return emptyList()
        val standardLabels = setOf("全部", "最新", "热门", "热帖", "精华")
        val ignoredLabels = setOf("下一页", "上一页", "返回", "发帖", "首页", "版块", "板块", "更多", "查看全部")
        val spanStripRegex = Regex("""<(?:span|em|i)\b[^>]*>.*?</(?:span|em|i)>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val pageStripRegex = Regex("""([?&])page=\d+""", RegexOption.IGNORE_CASE)

        val discovered = LinkedHashMap<String, BoardFilterTab>()
        for (a in ANCHOR_REGEX.findAll(bodyHtml)) {
            val rawHref = a.groupValues[1]
            if (rawHref.isBlank() || rawHref.startsWith("javascript:", true) || rawHref.startsWith("#")) continue
            if (rawHref.contains("viewthread", true) || rawHref.contains("tid=", true)) continue
            if (!rawHref.contains("forumdisplay", true) && !rawHref.contains("forum-", true)) continue

            val absUrl = resolveUrl(decodeHtml(rawHref), baseUrl)
            val hrefFid = DiscuzUrls.extractFid(absUrl)
            if (hrefFid != currentFid) continue

            val cleanUrl = pageStripRegex.replace(absUrl, "$1").replace("?&", "?").trimEnd('?', '&')
            val strippedLabel = cleanText(spanStripRegex.replace(a.groupValues[2], ""))
            val label = strippedLabel.ifBlank { cleanText(a.groupValues[2]) }
            if (label.isBlank() || label.length > 16 || label.startsWith("#") || label in ignoredLabels || label.all { it.isDigit() }) {
                continue
            }

            val isFilterLink = cleanUrl.contains("filter=", true) ||
                cleanUrl.contains("orderby=", true) ||
                cleanUrl.contains("typeid=", true) ||
                cleanUrl.contains("digest=", true) ||
                label in standardLabels
            if (!isFilterLink) continue

            val tabId = when {
                label == "全部" -> "all"
                else -> {
                    val typeId = Regex("""typeid=(\d+)""", RegexOption.IGNORE_CASE).find(cleanUrl)?.groupValues?.getOrNull(1)
                    val filter = Regex("""filter=([^&]+)""", RegexOption.IGNORE_CASE).find(cleanUrl)?.groupValues?.getOrNull(1)
                    val orderby = Regex("""orderby=([^&]+)""", RegexOption.IGNORE_CASE).find(cleanUrl)?.groupValues?.getOrNull(1)
                    when {
                        typeId != null -> "type_$typeId"
                        filter != null && orderby != null -> "filter_${filter}_$orderby"
                        filter != null -> "filter_$filter"
                        orderby != null -> "order_$orderby"
                        else -> "tab_${label.hashCode()}"
                    }
                }
            }
            discovered.putIfAbsent(label, BoardFilterTab(id = tabId, label = label, filterUrl = cleanUrl))
        }

        if (discovered.isEmpty()) return emptyList()

        val result = LinkedHashMap<String, BoardFilterTab>()
        // Always anchor "全部" first
        val allTab = discovered["全部"] ?: BoardFilterTab(
            id = "all",
            label = "全部",
            filterUrl = DiscuzUrls.canonicalBoardUrl(currentFid, 1),
        )
        result["全部"] = allTab

        // If page only exposed typeid tags (no 最新/热门/热帖/精华), prepend standard quick-sort tabs first
        val hasStandardSortTabs = discovered.keys.any { it in setOf("最新", "热门", "热帖", "精华") }
        if (!hasStandardSortTabs) {
            DiscuzUrls.defaultBoardFilterTabs(currentFid).forEach { def ->
                result.putIfAbsent(def.label, def)
            }
        }
        discovered.forEach { (label, tab) ->
            result.putIfAbsent(label, tab)
        }
        return result.values.toList()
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
        // Discuz! X3.5 uses <p class="mtit"> inside <a class="murl"> for board titles!
        val innerTitleRegex = Regex(
            """<(?:h[2-4]|strong|b)\b[^>]*>(.*?)</(?:h[2-4]|strong|b)>|<p\b[^>]*class=["'][^"']*\b(?:mtit|title|forum_name)\b[^"']*["'][^>]*>(.*?)</p>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        // Only strip description/subtitle <p class="mtxt"> / <small>, never <p class="mtit">
        val innerDescRegex = Regex(
            """<p\b[^>]*class=["'][^"']*\b(?:mtxt|desc|xg1)\b[^"']*["'][^>]*>(.*?)</p>|<small\b[^>]*>(.*?)</small>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val noiseTagRegex = Regex(
            """<(?:span|em|small)\b[^>]*class=["'][^"']*(?:num|today|reply|desc|xg1|sub_num|mnum)[^"']*["'][^>]*>.*?</(?:span|em|small)>""",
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

        val statsSplitRegex = Regex("""\s*(?:帖数|主题|今日)\s*[:：].*$""")

        fun addBoard(href: String, rawLabel: String, group: String, extraSummary: String = "") {
            if (!isBoardHref(href)) return
            val absUrl = resolveUrl(decodeHtml(href), baseUrl)
            val fid = DiscuzUrls.extractFid(absUrl) ?: return
            // Skip icon-only anchors (<span class="micon"><a href="...fid=X"><svg/></a></span>) BEFORE marking seen!
            if (fid == "0" || fid in seen) return

            val cleanAll = cleanText(rawLabel)
            // Ignore thread-card hashtags like "#OPENWRT专版" so they cannot hijack directory order
            if (cleanAll.startsWith("#")) return
            val statsInText = Regex("""(?:帖数|主题|今日)\s*[:：].*""").find(cleanAll)?.value
                ?.replace(Regex("""([^\s])\s*(今日\s*[:：])"""), "$1 $2")
                ?.trim().orEmpty()
            val summaryFromNum = NUM_SPAN_REGEX.find(rawLabel)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()
            val summaryFromMnum = Regex("""<(?:span|em)\b[^>]*class=["'][^"']*\bmnum\b[^"']*["'][^>]*>(.*?)</(?:span|em)>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(rawLabel)?.groupValues?.getOrNull(1)?.let(::cleanText).orEmpty()
            val descMatch = innerDescRegex.find(rawLabel)
            val summaryFromDesc = descMatch?.let { m ->
                cleanText(m.groupValues[1].ifBlank { m.groupValues[2] })
            }.orEmpty()
            val summary = statsInText
                .ifBlank { summaryFromDesc }
                .ifBlank { summaryFromMnum }
                .ifBlank { summaryFromNum }
                .ifBlank { extraSummary }

            val titleMatch = innerTitleRegex.find(rawLabel)
            val headingTitle = titleMatch?.let { m ->
                cleanText(m.groupValues[1].ifBlank { m.groupValues[2] })
            }.orEmpty()
            val strippedLabel = noiseTagRegex.replace(NUM_SPAN_REGEX.replace(rawLabel, ""), "")
            val rawName = headingTitle.ifBlank { cleanText(innerDescRegex.replace(strippedLabel, "")) }
            val name = statsSplitRegex.replace(rawName, "")
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
                .take(60)
                .trim()

            if (name.length < 2 || name.startsWith("#") || name in ignoredNames || name.all { it.isDigit() }) return
            seen.add(fid)
            boards.add(
                ForumBoard(
                    fid = fid,
                    url = absUrl,
                    name = name,
                    groupName = group.ifBlank { "综合版块" },
                    summary = if (summary == name) "" else summary.take(48),
                    sortOrder = boards.size,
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

    /**
     * Parses Discuz! official mobile JSON API response:
     * api/mobile/index.php?version=4&module=forumindex
     */
    fun parseBoardsJson(raw: String): List<ForumBoard> {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return emptyList()
        return try {
            val root = org.json.JSONObject(trimmed)
            val vars = root.optJSONObject("Variables") ?: return emptyList()
            val forumArr = vars.optJSONArray("forumlist") ?: return emptyList()
            val catArr = vars.optJSONArray("catlist")

            val forumByFid = LinkedHashMap<String, org.json.JSONObject>(forumArr.length())
            for (i in 0 until forumArr.length()) {
                val obj = forumArr.optJSONObject(i) ?: continue
                val fid = obj.optString("fid").trim()
                if (fid.isNotBlank() && fid != "0") {
                    forumByFid[fid] = obj
                }
            }

            val now = System.currentTimeMillis()
            val seen = HashSet<String>()
            val result = ArrayList<ForumBoard>(forumArr.length())

            fun appendBoard(obj: org.json.JSONObject, groupName: String) {
                val fid = obj.optString("fid").trim()
                val name = cleanText(obj.optString("name"))
                if (fid.isBlank() || fid == "0" || name.length < 2 || !seen.add(fid)) return
                val today = obj.optString("todayposts").trim().takeIf { it.isNotBlank() && it != "0" }
                val threads = obj.optString("threads").trim().takeIf { it.isNotBlank() && it != "0" }
                val summary = listOfNotNull(
                    today?.let { "今日 $it" },
                    threads?.let { "主题 $it" },
                ).joinToString(" · ")
                    .ifBlank { cleanText(obj.optString("description")).take(40) }
                result.add(
                    ForumBoard(
                        fid = fid,
                        url = DiscuzUrls.boardUrl(fid, 1),
                        name = name.take(60),
                        groupName = groupName,
                        summary = summary,
                        sortOrder = result.size,
                        lastSyncedAt = now,
                    ),
                )
            }

            // Follow catlist -> cat.forums order first to match webpage hierarchy
            if (catArr != null) {
                for (i in 0 until catArr.length()) {
                    val cat = catArr.optJSONObject(i) ?: continue
                    val catName = cleanText(cat.optString("name")).ifBlank { "综合版块" }
                    val fids = cat.optJSONArray("forums") ?: continue
                    for (j in 0 until fids.length()) {
                        val f = fids.optString(j).trim()
                        val obj = forumByFid[f] ?: continue
                        appendBoard(obj, catName)
                    }
                }
            }
            for ((_, obj) in forumByFid) {
                appendBoard(obj, "综合版块")
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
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
            val abs = cleanImageUrl(src, baseUrl) ?: return null
            if (seenImg.add(abs)) allImages.add(abs)
            return abs
        }

        // Split posts using Discuz! postmessage / plc blocks with balanced message container parsing
        val msgOpenRegex = Regex(
            """<(div|td)\b[^>]*class=["'][^"']*\b(?:message|t_f)\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        val postIdRegex = Regex("""(?:id=["']postmessage_(\d+)["']|id=["'](?:post_|pid)(\d+)["'])""")
        val avatarContainerRegex = Regex("""<(?:span|div)\b[^>]*class=["'][^"']*\bavatar\b[^"']*["'][^>]*>.*?<img\b[^>]*src=["']([^"']+)["']""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val avatarDirectRegex = Regex("""<img\b[^>]*src=["']([^"']*avatar\.php\?[^"']+)["']""", RegexOption.IGNORE_CASE)
        val floorEmRegex = Regex("""<ul\b[^>]*class=["'][^"']*\bauthi\b[^"']*["'][^>]*>.*?<em[^>]*>(.*?)</em>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val imgOneRegex = Regex("""<ul\b[^>]*class=["'][^"']*\bimg_one\b[^"']*["'][^>]*>(.*?)</ul>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val attListRegex = Regex("""<ul\b[^>]*class=["'][^"']*\bpost_attlist\b[^"']*["'][^>]*>(.*?)</ul>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        val rawChunks = bodyHtml.split(Regex("""(?=<div[^>]+class=["'][^"']*\bplc\b|<div[^>]+id=["']post_\d+["'])""", RegexOption.IGNORE_CASE))
        val postChunks = if (rawChunks.size > 1) rawChunks.drop(1) else listOf(bodyHtml)

        val floors = mutableListOf<PostFloor>()
        var opAuthorId = ""

        postChunks.forEachIndexed { idx, rawChunk ->
            // Ignore nested commentdetail_ blocks when collecting main post attachments/images
            val chunk = rawChunk.substringBefore("id=\"comment_").substringBefore("id='comment_")
            val msgOpenMatch = msgOpenRegex.find(chunk) ?: return@forEachIndexed
            val msgTag = msgOpenMatch.groupValues[1].lowercase()
            val messageInner = extractBalancedTagContent(chunk, msgOpenMatch.range.last + 1, msgTag)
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

            val avatarUrl = (avatarContainerRegex.find(chunk)?.groupValues?.getOrNull(1)
                ?: avatarDirectRegex.find(chunk)?.groupValues?.getOrNull(1))
                ?.let { raw -> resolveUrl(decodeHtml(raw), baseUrl) }
                ?.takeIf { it.isNotBlank() }
                ?: if (uidMatch.isNotBlank()) "${DiscuzUrls.FORUM_BASE}uc_server/avatar.php?uid=$uidMatch&size=small" else ""
            val parsedLabel = floorEmRegex.find(chunk)?.groupValues?.getOrNull(1)?.let(::cleanText)
                ?.takeIf { it.length in 1..10 && !it.contains("管理") }
            val floorLabel = parsedLabel ?: if (idx == 0) "楼主" else "${idx + 1}楼"

            val timeText = DATE_REGEX.find(cleanText(chunk.take(1200)))?.groupValues?.getOrNull(1).orEmpty()
            val blocks = parseBlocks(messageInner, baseUrl, ::registerImage).toMutableList()

            // Discuz! X3.5 renders post imagelist & attachlist outside .message inside ul.img_one / ul.post_attlist
            val imgOneBlock = imgOneRegex.find(chunk)?.groupValues?.getOrNull(1).orEmpty()
            if (imgOneBlock.isNotBlank()) {
                for (imgMatch in IMG_TAG_REGEX.findAll(imgOneBlock)) {
                    val src = extractBestImageSrc(imgMatch.value)
                    registerImage(src)?.let { valid ->
                        if (blocks.none { it is PostBlock.Image && it.url == valid }) {
                            blocks.add(PostBlock.Image(valid))
                        }
                    }
                }
            }
            val attListBlock = attListRegex.find(chunk)?.groupValues?.getOrNull(1).orEmpty()
            if (attListBlock.isNotBlank()) {
                for (attAnchor in ANCHOR_REGEX.findAll(attListBlock)) {
                    val href = attAnchor.groupValues[1]
                    if (href.contains("mod=attachment")) {
                        val absAtt = resolveUrl(decodeHtml(href), baseUrl)
                        if (blocks.none { it is PostBlock.Attachment && it.url == absAtt }) {
                            blocks.add(
                                PostBlock.Attachment(
                                    name = cleanText(attAnchor.groupValues[2]).ifBlank { "论坛附件" },
                                    meta = "",
                                    url = absAtt,
                                ),
                            )
                        }
                    }
                }
            }

            if (blocks.isEmpty()) return@forEachIndexed

            floors.add(
                PostFloor(
                    pid = pid,
                    floorLabel = floorLabel,
                    author = author,
                    authorId = uidMatch,
                    avatarUrl = avatarUrl,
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

        val fid = DiscuzUrls.extractFid(boardUrl)
            ?: DiscuzUrls.extractFid(replyUrl)
            ?: Regex("""\bfid\s*=\s*['"]?(\d+)['"]?""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
                ?.takeIf { it != "0" }.orEmpty()
        val formhash = extractFormhash(html)

        // Recommend (like) count
        val recommendCount = Regex(
            """(?:id=["']recommendv_add["'][^>]*>|action=recommend[^>]*>.*?<span[^>]*>)\s*(\d+)""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ).find(bodyHtml)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        // Reward bounty text (e.g. 悬赏 50 恩山币 / 已解决)
        val rewardText = Regex(
            """(悬赏\s*\d+\s*[^\s<，。]{1,8}|已解决)""",
            RegexOption.IGNORE_CASE,
        ).find(cleanText(bodyHtml.take(12000)))?.groupValues?.getOrNull(1).orEmpty()

        // Poll form & options
        val pollOptions = mutableListOf<PollOption>()
        var pollIsMultiple = false
        var pollCanVote = false
        val pollOpen = Regex("""<form\b[^>]*id=["']poll["'][^>]*>""", RegexOption.IGNORE_CASE).find(bodyHtml)
        if (pollOpen != null) {
            val pollInner = extractBalancedTagContent(bodyHtml, pollOpen.range.last + 1, "form")
            pollIsMultiple = pollInner.contains("type=\"checkbox\"", true) || pollInner.contains("type='checkbox'", true)
            pollCanVote = pollInner.contains("pollanswers", true) && pollInner.contains("type=", true)
            val rowRegex = Regex("""<(?:tr|li|div|p)\b[^>]*>(.*?)</(?:tr|li|div|p)>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            val seenOpt = HashSet<String>()
            for (rm in rowRegex.findAll(pollInner)) {
                val seg = rm.groupValues[1]
                val idMatch = Regex("""name=["']pollanswers\[\]["'][^>]*value=["'](\d+)["']|value=["'](\d+)["'][^>]*name=["']pollanswers\[\]["']""", RegexOption.IGNORE_CASE).find(seg)
                    ?: continue
                val optId = idMatch.groupValues[1].ifBlank { idMatch.groupValues[2] }
                if (optId.isBlank() || !seenOpt.add(optId)) continue
                val label = Regex("""<label\b[^>]*>(.*?)</label>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    .find(seg)?.groupValues?.getOrNull(1)?.let(::cleanText)
                    ?: cleanText(seg).take(60)
                if (label.isBlank()) continue
                val pctMatch = Regex("""(\d+(?:\.\d+)?)\s*%""").find(cleanText(seg))?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
                val votesMatch = Regex("""\((\d+)\)""").find(cleanText(seg))?.groupValues?.getOrNull(1).orEmpty()
                pollOptions.add(
                    PollOption(
                        id = optId,
                        label = label,
                        votes = votesMatch,
                        percent = (pctMatch / 100f).coerceIn(0f, 1f),
                    ),
                )
            }
        }
        val isPoll = pollOpen != null || pollOptions.isNotEmpty()

        val challenge = isChallengePage(html) && floors.isEmpty()

        return Pair(
            ThreadDetail(
                tid = tid,
                title = threadTitle,
                canonicalUrl = DiscuzUrls.canonicalThreadUrl(tid),
                fid = fid,
                formhash = formhash,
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
                recommendCount = recommendCount,
                rewardText = rewardText,
                isPoll = isPoll,
                pollIsMultiple = pollIsMultiple,
                pollOptions = pollOptions,
                pollCanVote = pollCanVote,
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

        val specialMap = mutableMapOf<String, PostBlock>()
        var counter = 0
        fun putPlaceholder(block: PostBlock): String {
            val key = "[[ENSHAN_BLOCK_${counter++}]]"
            specialMap[key] = block
            return " $key "
        }

        // 1. Extract code blocks BEFORE normalizing raw HTML source newlines
        val blockcodeOpenRegex = Regex(
            """<div\b[^>]*class=["'][^"']*\bblockcode\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        remaining = replaceBalancedTagBlocks(remaining, "div", blockcodeOpenRegex) { _, inner ->
            val cleaned = cleanCode(inner)
            if (cleaned.isBlank()) "" else putPlaceholder(PostBlock.Code(cleaned))
        }

        val preRegex = Regex("""<pre\b[^>]*>(.*?)</pre>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        remaining = preRegex.replace(remaining) { m ->
            val text = cleanCode(m.groupValues[1])
            if (text.isBlank()) "" else putPlaceholder(PostBlock.Code(text))
        }

        val codeRegex = Regex("""<code\b[^>]*>(.*?)</code>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        remaining = codeRegex.replace(remaining) { m ->
            val rawInner = m.groupValues[1]
            val plainInline = cleanText(rawInner)
            val isMultiline = rawInner.contains('\n') ||
                rawInner.contains("<br", ignoreCase = true) ||
                rawInner.contains("<li", ignoreCase = true) ||
                plainInline.length > 60
            if (plainInline.isBlank()) {
                ""
            } else if (isMultiline) {
                putPlaceholder(PostBlock.Code(cleanCode(rawInner)))
            } else {
                "`$plainInline`"
            }
        }

        // 2. Collapse raw HTML template source newlines outside code blocks (matching browser HTML layout)
        remaining = remaining.replace(Regex("""\r?\n"""), " ")

        // 3. Strip Discuz! attachment tooltip menus (tip/aimg_tip) while keeping <ignore_js_op> inner <img>/<a>
        val tipOpenRegex = Regex(
            """<div\b[^>]*class=["'][^"']*\b(?:tip|aimg_tip|tip_4|aimg_ctrl)\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        remaining = replaceBalancedTagBlocks(remaining, "div", tipOpenRegex) { _, _ -> "" }
        remaining = remaining.replace(Regex("""</?ignore_js_op\b[^>]*>""", RegexOption.IGNORE_CASE), "")

        // 4. Extract Discuz! quote blocks (<div class="quote">...</div> and standalone <blockquote>...</blockquote>)
        fun createQuoteBlock(innerHtml: String): PostBlock.Quote? {
            val formatted = cleanMultilineText(innerHtml)
            if (formatted.isBlank()) return null
            val firstNl = formatted.indexOf('\n')
            if (firstNl in 1..60) {
                val firstLine = formatted.substring(0, firstNl).trim()
                val rest = formatted.substring(firstNl + 1).trim()
                if (rest.isNotBlank() && (firstLine.contains("发表于") || firstLine.contains("回复"))) {
                    return PostBlock.Quote(author = firstLine, text = rest)
                }
            }
            return PostBlock.Quote(author = "", text = formatted)
        }

        val quoteDivRegex = Regex(
            """<div\b[^>]*class=["'][^"']*\bquote\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        remaining = replaceBalancedTagBlocks(remaining, "div", quoteDivRegex) { _, inner ->
            createQuoteBlock(inner)?.let(::putPlaceholder).orEmpty()
        }

        val blockquoteRegex = Regex("""<blockquote\b[^>]*>""", RegexOption.IGNORE_CASE)
        remaining = replaceBalancedTagBlocks(remaining, "blockquote", blockquoteRegex) { _, inner ->
            createQuoteBlock(inner)?.let(::putPlaceholder).orEmpty()
        }

        // 5. Extract locked notices; unwrap already-unlocked showhide blocks so their tutorials/images/code stay readable
        val lockedOrHideRegex = Regex(
            """<div\b[^>]*class=["'][^"']*\b(?:locked|showhide)\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        remaining = replaceBalancedTagBlocks(remaining, "div", lockedOrHideRegex) { openTag, inner ->
            val isShowHide = openTag.contains("showhide", ignoreCase = true)
            val plain = cleanMultilineText(inner)
            if (plain.isBlank()) {
                ""
            } else if (!isShowHide || (plain.contains("隐藏内容") && plain.contains("回复") && !inner.contains("<img", ignoreCase = true))) {
                putPlaceholder(PostBlock.Notice(plain))
            } else {
                "<p>$inner</p>"
            }
        }

        // 6. Replace images with image blocks
        remaining = IMG_TAG_REGEX.replace(remaining) { m ->
            val src = extractBestImageSrc(m.value)
            val valid = registerImage(src)
            if (valid != null) putPlaceholder(PostBlock.Image(valid)) else ""
        }

        // 7. Convert attachment links & readable external links
        remaining = ANCHOR_REGEX.replace(remaining) { m ->
            val href = m.groupValues[1]
            val inner = m.groupValues[2]
            if (href.contains("mod=attachment")) {
                putPlaceholder(
                    PostBlock.Attachment(
                        name = cleanText(inner).ifBlank { "论坛附件" },
                        meta = "",
                        url = resolveUrl(decodeHtml(href), baseUrl),
                    ),
                )
            } else if (inner.contains("[[ENSHAN_BLOCK_")) {
                inner
            } else {
                val label = cleanText(inner)
                val absHref = resolveUrl(decodeHtml(href), baseUrl)
                when {
                    label.isBlank() -> ""
                    absHref.startsWith("http", ignoreCase = true) &&
                        !label.contains("http", ignoreCase = true) &&
                        !absHref.contains("right.com.cn/forum/home.php", ignoreCase = true) &&
                        !absHref.contains("right.com.cn/forum/forum.php?mod=redirect", ignoreCase = true) ->
                        "<a href=\"$absHref\">$label ($absHref)</a>"
                    else -> label
                }
            }
        }

        // 8. Slice HTML by placeholders so each Paragraph keeps BOTH plain text AND inline rich HTML
        val placeholderRegex = Regex("""\[\[ENSHAN_BLOCK_\d+]]""")
        var cursor = 0
        for (match in placeholderRegex.findAll(remaining)) {
            val htmlSeg = remaining.substring(cursor, match.range.first).trim()
            val plainSeg = collapseBlankLines(cleanMultilineText(htmlSeg))
            if (plainSeg.isNotEmpty()) {
                blocks.add(PostBlock.Paragraph(text = plainSeg, html = htmlSeg))
            }
            specialMap[match.value]?.let(blocks::add)
            cursor = match.range.last + 1
        }
        val tailHtml = remaining.substring(cursor).trim()
        val tailPlain = collapseBlankLines(cleanMultilineText(tailHtml))
        if (tailPlain.isNotEmpty()) {
            blocks.add(PostBlock.Paragraph(text = tailPlain, html = tailHtml))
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

    private fun replaceBalancedTagBlocks(
        html: String,
        tagName: String,
        openTagRegex: Regex,
        transform: (openTag: String, innerHtml: String) -> String,
    ): String {
        val sb = StringBuilder(html.length)
        val scan = Regex("""<(/?)$tagName\b[^>]*>""", RegexOption.IGNORE_CASE)
        var cursor = 0
        while (cursor < html.length) {
            val openMatch = openTagRegex.find(html, cursor) ?: break
            sb.append(html, cursor, openMatch.range.first)
            val contentStart = openMatch.range.last + 1
            var depth = 1
            var closeEnd = -1
            var innerEnd = html.length
            for (m in scan.findAll(html, contentStart)) {
                if (m.groupValues[1] == "/") {
                    depth--
                    if (depth == 0) {
                        innerEnd = m.range.first
                        closeEnd = m.range.last + 1
                        break
                    }
                } else if (!m.value.endsWith("/>")) {
                    depth++
                }
            }
            val innerHtml = html.substring(contentStart, innerEnd)
            sb.append(transform(openMatch.value, innerHtml))
            cursor = if (closeEnd > 0) closeEnd else html.length
        }
        if (cursor < html.length) {
            sb.append(html, cursor, html.length)
        }
        return sb.toString()
    }

    private fun extractBalancedTagContent(html: String, contentStart: Int, tagName: String): String {
        if (contentStart >= html.length) return ""
        var depth = 1
        val scan = Regex("""<(/?)$tagName\b[^>]*>""", RegexOption.IGNORE_CASE)
        for (m in scan.findAll(html, contentStart)) {
            val isClosing = m.groupValues[1] == "/"
            if (isClosing) {
                depth--
                if (depth == 0) {
                    return html.substring(contentStart, m.range.first)
                }
            } else if (!m.value.endsWith("/>")) {
                depth++
            }
        }
        return html.substring(contentStart, (contentStart + 24000).coerceAtMost(html.length))
    }

    private fun extractBestImageSrc(imgTag: String): String {
        val attrPriority = listOf("zoomfile", "file", "data-original", "src")
        for (attr in attrPriority) {
            val match = Regex("""(?:^|\s)$attr\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(imgTag)
            val value = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (value.isNotEmpty() && !value.contains("none.gif", ignoreCase = true) && !value.contains("blank.gif", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    fun cleanImageUrl(src: String, baseUrl: String): String? {
        val trimmed = decodeHtml(src).trim()
        if (trimmed.isEmpty()) return null
        val low = trimmed.lowercase()
        if (low.contains("smiley") || low.contains("static/image/common") ||
            low.contains("avatar") || low.contains("none.gif") || low.contains("blank.gif") ||
            low.startsWith("data:image/gif") || low.startsWith("data:image/svg")
        ) return null
        return resolveUrl(trimmed, baseUrl)
    }

    private fun resolveUrl(raw: String, baseUrl: String): String =
        if (raw.startsWith("http://") || raw.startsWith("https://")) raw
        else DiscuzUrls.resolveAbsolute(raw)

    private val NAMED_ENTITIES = mapOf(
        "nbsp" to "\u00A0",
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "#39" to "'",
        "ldquo" to "“",
        "rdquo" to "”",
        "lsquo" to "‘",
        "rsquo" to "’",
        "mdash" to "—",
        "ndash" to "–",
        "hellip" to "…",
        "middot" to "·",
        "bull" to "•",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
        "times" to "×",
        "divide" to "÷",
        "plusmn" to "±",
        "deg" to "°",
        "yen" to "¥",
        "euro" to "€",
        "larr" to "←",
        "rarr" to "→",
        "uarr" to "↑",
        "darr" to "↓",
        "harr" to "↔",
        "ensp" to " ",
        "emsp" to "　",
        "thinsp" to " ",
        "laquo" to "«",
        "raquo" to "»",
        "lsaquo" to "‹",
        "rsaquo" to "›",
        "sect" to "§",
        "para" to "¶",
        "iexcl" to "¡",
        "iquest" to "¿",
        "brvbar" to "¦",
        "shy" to "",
    )

    private fun unescapeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        val sb = StringBuilder(input.length)
        var i = 0
        val len = input.length
        while (i < len) {
            val ch = input[i]
            if (ch == '&') {
                val semi = input.indexOf(';', i + 1)
                if (semi in (i + 2)..(i + 12)) {
                    val entity = input.substring(i + 1, semi)
                    val decoded = when {
                        entity.startsWith("#x", ignoreCase = true) -> {
                            entity.substring(2).toIntOrNull(16)?.takeIf { it in 1..0x10FFFF }?.let {
                                String(Character.toChars(it))
                            }
                        }
                        entity.startsWith("#") -> {
                            entity.substring(1).toIntOrNull()?.takeIf { it in 1..0x10FFFF }?.let {
                                String(Character.toChars(it))
                            }
                        }
                        else -> NAMED_ENTITIES[entity] ?: NAMED_ENTITIES[entity.lowercase()]
                    }
                    if (decoded != null) {
                        sb.append(decoded)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun decodeHtml(input: String): String = unescapeHtmlEntities(input)

    private fun cleanText(html: String): String =
        unescapeHtmlEntities(TAG_REGEX.replace(html, " "))
            .replace('\u00A0', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun cleanMultilineText(html: String): String {
        var work = html.replace(Regex("""\r?\n"""), " ")
        work = work.replace(
            Regex("""<i\b[^>]*class=["'][^"']*\bpstatus\b[^"']*["'][^>]*>(.*?)</i>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)),
            "\n$1\n\n",
        )
        work = work.replace(Regex("""<hr\b[^>]*>""", RegexOption.IGNORE_CASE), "\n────────\n")

        // Number <ol> list items before generic <li> bullets
        val olRegex = Regex("""<ol\b[^>]*>(.*?)</ol>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        work = olRegex.replace(work) { olMatch ->
            var idx = 1
            val withoutClose = olMatch.groupValues[1].replace(Regex("""\s*</li>\s*""", RegexOption.IGNORE_CASE), "")
            val numbered = Regex("""<li\b[^>]*>""", RegexOption.IGNORE_CASE).replace(withoutClose) {
                "\n${idx++}. "
            }
            "\n$numbered\n\n"
        }

        work = work
            .replace(Regex("""\s*</li>\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<li\b[^>]*>""", RegexOption.IGNORE_CASE), "\n• ")
            .replace(Regex("""<(?:ul|ol)\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</(?:ul|ol)>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""</t[dh]>\s*<t[dh]\b[^>]*>""", RegexOption.IGNORE_CASE), " | ")
            .replace(Regex("""\s*</tr>\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<tr\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<table\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</table>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""<h[1-6]\b[^>]*>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""</h[1-6]>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""<br\b[^>]*\/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<p\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</p>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""</div>\s*<div\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<div\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</div>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</?blockquote\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<dt\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<dd\b[^>]*>""", RegexOption.IGNORE_CASE), "\n  ")
            .replace(Regex("""</(?:dt|dd|dl)>""", RegexOption.IGNORE_CASE), "\n")

        val stripped = unescapeHtmlEntities(TAG_REGEX.replace(work, ""))
        return collapseBlankLines(stripped)
    }

    private fun cleanCode(html: String): String {
        val work = html
            .replace(Regex("""<em\b[^>]*>\s*复制代码\s*</em>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
            .replace(Regex("""\r\n|\r"""), "\n")
            .replace(Regex("""</?ol\b[^>]*>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""(?:</li>)?\s*<li\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</li>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</(?:p|div)>""", RegexOption.IGNORE_CASE), "\n")
        return unescapeHtmlEntities(TAG_REGEX.replace(work, ""))
            .replace('\u00A0', ' ')
            .replace(Regex("""复制代码\s*$"""), "")
            .trim('\n', '\r')
    }

    private fun collapseBlankLines(text: String): String =
        text.replace('\u00A0', ' ')
            .replace('\t', ' ')
            .replace(Regex("""\r\n|\r"""), "\n")
            .replace(Regex(""" {2,}"""), " ")
            .replace(Regex(""" *\n *"""), "\n")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
}
