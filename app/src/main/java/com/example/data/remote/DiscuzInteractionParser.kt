package com.example.data.remote

import com.example.data.model.ForumNotice
import com.example.data.model.ThreadSummary

data class ReplyPostOutcome(
    val success: Boolean,
    val message: String,
    val requiresLogin: Boolean = false,
    val requiresWebFallback: Boolean = false,
)

data class NoticeListPayload(
    val items: List<ForumNotice>,
    val hasNextPage: Boolean,
    val requiresLogin: Boolean = false,
)

object DiscuzInteractionParser {

    private val ANCHOR_REGEX = Regex(
        """<a\b[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val INPUT_REGEX = Regex(
        """<input\b[^>]*>""",
        RegexOption.IGNORE_CASE,
    )
    private val DATE_REGEX = Regex(
        """(\d{4}-\d{1,2}-\d{1,2}(?:\s+\d{1,2}:\d{2})?|\d+\s*(?:分钟|小时|天|秒)前|昨天|前天|半小时前)""",
    )

    fun isLoginGateHtml(html: String, finalUrl: String): Boolean {
        if (finalUrl.contains("mod=logging", ignoreCase = true) ||
            finalUrl.contains("action=login", ignoreCase = true)
        ) {
            return true
        }
        val text = DiscuzHtmlParser.cleanPlainText(DiscuzHtmlParser.stripScriptsAndStyles(html).take(8000))
        return text.contains("您需要先登录") ||
            text.contains("请先登录") ||
            text.contains("抱歉，您尚未登录") ||
            (text.contains("登录") && text.contains("用户名") && text.contains("密码") && text.length < 2500)
    }

    fun parseQuoteFormFields(html: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val targetNames = setOf(
            "formhash",
            "posttime",
            "noticeauthormsg",
            "noticetrimstr",
            "reppost",
            "repquote",
            "usesig",
        )
        for (input in INPUT_REGEX.findAll(html)) {
            val tag = input.value
            val name = extractAttr(tag, "name") ?: continue
            if (name.lowercase() !in targetNames) continue
            val value = DiscuzHtmlParser.decodeText(extractAttr(tag, "value").orEmpty())
            result[name] = value
        }
        if (result["formhash"].isNullOrBlank()) {
            val hash = DiscuzHtmlParser.extractFormhash(html)
            if (hash.isNotBlank()) result["formhash"] = hash
        }
        return result
    }

    fun parseReplyOutcome(html: String, finalUrl: String): ReplyPostOutcome {
        if (isLoginGateHtml(html, finalUrl)) {
            return ReplyPostOutcome(
                success = false,
                message = "请先登录恩山账号后再回复",
                requiresLogin = true,
            )
        }
        if (DiscuzHtmlParser.isChallengePage(html)) {
            return ReplyPostOutcome(
                success = false,
                message = "触发了安全验证，请切换原网页完成验证后回复",
                requiresWebFallback = true,
            )
        }

        // 1. Discuz! ajax callbacks: succeedhandle_fastpost('url', 'msg', {...}) / errorhandle_fastpost('msg', {...})
        val succeedMatch = Regex(
            """succeedhandle_[^(\s]+\(\s*['"][^'"]*['"]\s*,\s*['"]([^'"]+)['"]""",
            RegexOption.IGNORE_CASE,
        ).find(html)
        if (succeedMatch != null) {
            return ReplyPostOutcome(
                success = true,
                message = DiscuzHtmlParser.decodeText(succeedMatch.groupValues[1]).ifBlank { "回复已发布" },
            )
        }

        val errorMatch = Regex(
            """errorhandle_[^(\s]+\(\s*['"]([^'"]+)['"]""",
            RegexOption.IGNORE_CASE,
        ).find(html)
        if (errorMatch != null) {
            val msg = DiscuzHtmlParser.decodeText(errorMatch.groupValues[1])
            val needWeb = msg.contains("验证码") || msg.contains("安全问答") || msg.contains("验证")
            val needLogin = msg.contains("登录")
            return ReplyPostOutcome(
                success = false,
                message = msg.ifBlank { "回复提交失败" },
                requiresLogin = needLogin,
                requiresWebFallback = needWeb,
            )
        }

        val cleanMsg = DiscuzHtmlParser.cleanPlainText(
            Regex("""<div\b[^>]*id=["']messagetext["'][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(html)?.groupValues?.getOrNull(1)
                ?: Regex("""<div\b[^>]*class=["'][^"']*\balert_(?:info|error|right)\b[^"']*["'][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    .find(html)?.groupValues?.getOrNull(1)
                ?: "",
        )

        val lowerBody = DiscuzHtmlParser.cleanPlainText(DiscuzHtmlParser.stripScriptsAndStyles(html))
        val successKeywords = listOf("非常感谢", "您的回复已经发布", "回复发布成功", "发表成功", "回复成功")
        if (successKeywords.any { cleanMsg.contains(it) || lowerBody.contains(it) } ||
            finalUrl.contains("mod=viewthread", ignoreCase = true)
        ) {
            return ReplyPostOutcome(
                success = true,
                message = cleanMsg.ifBlank { "回复已发布" },
            )
        }

        val errorKeywords = listOf("抱歉", "验证码", "安全问答", "太短", "灌水", "间隔", "权限", "禁言", "不存在", "未定义操作")
        val matchedError = cleanMsg.ifBlank {
            errorKeywords.firstOrNull { lowerBody.contains(it) }?.let { kw ->
                val idx = lowerBody.indexOf(kw)
                lowerBody.substring(idx, (idx + 80).coerceAtMost(lowerBody.length))
            }.orEmpty()
        }
        if (matchedError.isNotBlank()) {
            val needWeb = matchedError.contains("验证码") || matchedError.contains("安全问答") || matchedError.contains("验证")
            val needLogin = matchedError.contains("登录")
            return ReplyPostOutcome(
                success = false,
                message = matchedError,
                requiresLogin = needLogin,
                requiresWebFallback = needWeb,
            )
        }

        return ReplyPostOutcome(
            success = false,
            message = "未能确认是否发布成功，可切换原网页确认",
            requiresWebFallback = true,
        )
    }

    fun parseNotices(html: String, baseUrl: String, isPm: Boolean): Pair<NoticeListPayload, Boolean> {
        if (isLoginGateHtml(html, baseUrl)) {
            return NoticeListPayload(emptyList(), hasNextPage = false, requiresLogin = true) to false
        }
        if (DiscuzHtmlParser.isChallengePage(html)) {
            return NoticeListPayload(emptyList(), hasNextPage = false, requiresLogin = false) to true
        }

        val bodyHtml = DiscuzHtmlParser.stripScriptsAndStyles(html)
        val items = mutableListOf<ForumNotice>()
        val seen = HashSet<String>()

        fun extractNoticeFromChunk(chunk: String, idx: Int, forcePm: Boolean) {
            val anchors = ANCHOR_REGEX.findAll(chunk).toList()
            val threadAnchor = anchors.firstOrNull { a ->
                val href = a.groupValues[1]
                href.contains("viewthread", true) ||
                    href.contains("findpost", true) ||
                    href.contains("thread-", true) ||
                    (forcePm && href.contains("do=pm", true))
            } ?: anchors.firstOrNull { a ->
                val href = a.groupValues[1]
                !href.startsWith("javascript:", true) &&
                    !href.startsWith("#") &&
                    !href.contains("mod=space&uid=", true) &&
                    !href.contains("action=ignore", true) &&
                    !href.contains("delete", true) &&
                    DiscuzHtmlParser.cleanPlainText(a.groupValues[2]).length >= 2
            }

            val rawText = DiscuzHtmlParser.cleanPlainText(
                chunk.replace(Regex("""<span\b[^>]*class=["'][^"']*(?:xg1|time|mtime)[^"']*["'][^>]*>.*?</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), ""),
            )
            if (rawText.length < 4) return
            if (rawText.contains("清空") && rawText.length < 15) return

            val timeText = DATE_REGEX.find(DiscuzHtmlParser.cleanPlainText(chunk))?.groupValues?.getOrNull(1).orEmpty()
            val targetUrl = threadAnchor?.let {
                val raw = DiscuzHtmlParser.decodeText(it.groupValues[1])
                if (raw.startsWith("http")) raw else DiscuzUrls.resolveAbsolute(raw)
            }.orEmpty()
            val tid = if (targetUrl.isNotBlank()) DiscuzUrls.extractTid(targetUrl).orEmpty() else ""

            val title = threadAnchor?.let { DiscuzHtmlParser.cleanPlainText(it.groupValues[2]) }
                ?.takeIf { it.length >= 2 }
                ?: rawText.take(44)
            val summary = if (rawText == title) "" else rawText
            val isUnread = chunk.contains("ntc_new", true) ||
                chunk.contains("new", true) && chunk.contains("style=\"color", true) ||
                chunk.contains("未读")

            val dedupKey = "${targetUrl}_$rawText".take(100)
            if (!seen.add(dedupKey)) return
            items.add(
                ForumNotice(
                    id = "notice_${idx}_${items.size}",
                    title = title,
                    summary = summary,
                    timeText = timeText,
                    targetUrl = targetUrl,
                    tid = tid,
                    isUnread = isUnread,
                ),
            )
        }

        // Strategy 1: Discuz! <dl class="cl ..."> (desktop/mobile notice rows)
        val dlRegex = Regex("""<dl\b[^>]*>(.*?)</dl>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        dlRegex.findAll(bodyHtml).forEachIndexed { idx, m ->
            val chunk = m.groupValues[1]
            if (chunk.contains("<dd", ignoreCase = true) || chunk.contains("viewthread", true) || chunk.contains("do=pm", true)) {
                extractNoticeFromChunk(chunk, idx, isPm)
            }
        }

        // Strategy 2: Mobile <li> rows inside .nts / .pm_list / .threadlist
        if (items.isEmpty()) {
            val liRegex = Regex("""<li\b[^>]*>(.*?)</li>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            liRegex.findAll(bodyHtml).forEachIndexed { idx, m ->
                val chunk = m.groupValues[1]
                val hasNoticeHint = chunk.contains("viewthread", true) ||
                    chunk.contains("findpost", true) ||
                    chunk.contains("do=pm", true) ||
                    DATE_REGEX.containsMatchIn(chunk)
                if (hasNoticeHint && !chunk.contains("mod=logging", true)) {
                    extractNoticeFromChunk(chunk, idx, isPm)
                }
            }
        }

        val hasNextPage = bodyHtml.contains("class=\"nxt\"", true) ||
            bodyHtml.contains("class='nxt'", true) ||
            bodyHtml.contains("下一页")
        return NoticeListPayload(items = items, hasNextPage = hasNextPage, requiresLogin = false) to false
    }

    fun parseMyThreads(html: String, baseUrl: String): Pair<ThreadListPayload, Boolean> {
        if (isLoginGateHtml(html, baseUrl)) {
            return ThreadListPayload(
                items = emptyList(),
                boardTitle = "我的主题",
                hasNextPage = false,
                totalPages = 1,
                account = DiscuzHtmlParser.extractAccount(html),
            ) to false
        }

        // First try standard list parser
        val (standardPayload, standardChallenge) = DiscuzHtmlParser.parseThreadList(html, baseUrl)
        if (standardPayload.items.isNotEmpty() || standardChallenge) {
            return standardPayload to standardChallenge
        }

        // Fallback: Discuz! home.php?mod=space&do=thread table rows (<tr ...><th><a href="...tid=...">)
        val bodyHtml = DiscuzHtmlParser.stripScriptsAndStyles(html)
        val rows = mutableListOf<ThreadSummary>()
        val seenTids = HashSet<String>()
        val trRegex = Regex("""<tr\b[^>]*>(.*?)</tr>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        for (trMatch in trRegex.findAll(bodyHtml)) {
            val row = trMatch.groupValues[1]
            val link = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                val href = a.groupValues[1]
                (href.contains("viewthread", true) || href.contains("thread-", true)) &&
                    !href.contains("goto=lastpost", true)
            } ?: continue
            val absUrl = DiscuzUrls.resolveAbsolute(DiscuzHtmlParser.decodeText(link.groupValues[1]))
            val tid = DiscuzUrls.extractTid(absUrl) ?: continue
            if (!seenTids.add(tid)) continue
            val title = DiscuzHtmlParser.cleanPlainText(link.groupValues[2])
            if (title.length < 2) continue

            val boardAnchor = ANCHOR_REGEX.findAll(row).firstOrNull { a ->
                val href = a.groupValues[1]
                href.contains("forumdisplay", true) || href.contains("forum-", true)
            }
            val boardName = boardAnchor?.let { DiscuzHtmlParser.cleanPlainText(it.groupValues[2]) }.orEmpty()
            val timeText = DATE_REGEX.find(DiscuzHtmlParser.cleanPlainText(row))?.groupValues?.getOrNull(1).orEmpty()

            rows.add(
                ThreadSummary(
                    tid = tid,
                    url = absUrl,
                    title = title,
                    boardName = boardName,
                    timeText = timeText,
                ),
            )
        }

        val hasNextPage = bodyHtml.contains("class=\"nxt\"", true) ||
            bodyHtml.contains("class='nxt'", true) ||
            bodyHtml.contains("下一页")
        return ThreadListPayload(
            items = rows,
            boardTitle = "我的主题",
            hasNextPage = hasNextPage,
            totalPages = standardPayload.totalPages,
            account = standardPayload.account,
        ) to false
    }

    private fun extractAttr(tag: String, attrName: String): String? {
        val m = Regex("""(?:^|\s)$attrName\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(tag)
        return m?.groupValues?.getOrNull(1)
    }
}
