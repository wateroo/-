package com.example.data.remote

import android.net.Uri
import com.example.data.model.BoardFilterTab
import com.example.data.model.FeedTab

object DiscuzUrls {
    const val BASE_ORIGIN = "https://www.right.com.cn"
    const val FORUM_BASE = "$BASE_ORIGIN/forum/"
    const val FORUM_HOME = "${FORUM_BASE}forum.php"
    const val BOARD_LIST_URL = "$BASE_ORIGIN/"
    const val BOARD_LIST_LEGACY_URL = "${FORUM_BASE}forum.php?forumlist=1&mobile=2"
    const val BOARD_LIST_SIMPLE_URL = "${FORUM_BASE}forum.php?forumlist=1&mobile=1"
    const val BOARD_LIST_DESKTOP_URL = "${FORUM_BASE}forum.php?forumlist=1&mobile=no"
    const val MOBILE_API_FORUM_INDEX = "${FORUM_BASE}api/mobile/index.php?version=4&module=forumindex"
    const val LOGIN_URL = "${FORUM_BASE}member.php?mod=logging&action=login&mobile=2"
    const val NOTICE_URL = "${FORUM_BASE}home.php?mod=space&do=notice&mobile=2"
    const val MY_THREADS_URL = "${FORUM_BASE}home.php?mod=space&do=thread&view=me&mobile=2"
    const val MY_FAVORITES_URL = "${FORUM_BASE}home.php?mod=space&do=favorite&view=me&mobile=2"
    const val MY_PROFILE_URL = "${FORUM_BASE}home.php?mod=space&do=profile&mycenter=1&mobile=2"
    const val SEARCH_WEB_URL = "${FORUM_BASE}search.php?mod=forum&mobile=2"

    fun canonicalFeedUrl(tab: FeedTab, page: Int = 1): String {
        val safePage = page.coerceAtLeast(1)
        return "${FORUM_BASE}forum.php?mod=guide&view=${tab.key}&page=$safePage"
    }

    fun feedUrl(tab: FeedTab, page: Int = 1): String {
        val safePage = page.coerceAtLeast(1)
        return "${FORUM_BASE}forum.php?mod=guide&view=${tab.key}&page=$safePage&mobile=2"
    }

    fun boardUrl(fid: String, page: Int = 1): String {
        val safePage = page.coerceAtLeast(1)
        return "${FORUM_BASE}forum.php?mod=forumdisplay&fid=${Uri.encode(fid)}&page=$safePage&mobile=2"
    }

    fun boardUrlVariant(fid: String, page: Int = 1, mobileParam: String): String {
        val safePage = page.coerceAtLeast(1)
        return "${FORUM_BASE}forum.php?mod=forumdisplay&fid=${Uri.encode(fid)}&page=$safePage&mobile=$mobileParam"
    }

    fun threadUrl(tid: String, page: Int = 1, authorId: String? = null): String {
        val safePage = page.coerceAtLeast(1)
        val authorParam = if (!authorId.isNullOrBlank()) "&authorid=${Uri.encode(authorId)}" else ""
        return "${FORUM_BASE}forum.php?mod=viewthread&tid=${Uri.encode(tid)}&extra=&page=$safePage$authorParam&mobile=2"
    }

    fun searchUrl(keyword: String, page: Int = 1): String {
        val safePage = page.coerceAtLeast(1)
        return "${FORUM_BASE}search.php?mod=forum&searchsubmit=yes&srchtxt=${Uri.encode(keyword)}&page=$safePage&mobile=2"
    }

    fun isForumHost(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val host = Uri.parse(url).host?.lowercase() ?: return false
            host == "right.com.cn" || host.endsWith(".right.com.cn")
        } catch (_: Exception) {
            false
        }
    }

    fun resolveAbsolute(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "$BASE_ORIGIN$trimmed"
            else -> "$FORUM_BASE$trimmed"
        }
    }

    fun extractTid(url: String): String? {
        val uri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return null
        }
        uri.getQueryParameter("tid")?.takeIf { it.isNotBlank() }?.let { return it }
        uri.getQueryParameter("ptid")?.takeIf { it.isNotBlank() }?.let { return it }
        val match = Regex("thread-(\\d+)-\\d+-\\d+\\.html").find(url)
        return match?.groupValues?.getOrNull(1)
    }

    fun extractFid(url: String): String? {
        val uri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return null
        }
        uri.getQueryParameter("fid")?.takeIf { it.isNotBlank() }?.let { return it }
        val match = Regex("forum-(\\d+)-\\d+\\.html").find(url)
        return match?.groupValues?.getOrNull(1)
    }

    fun ensureMobile(url: String): String {
        val absolute = resolveAbsolute(url)
        if (!isForumHost(absolute)) return absolute
        return try {
            val uri = Uri.parse(absolute)
            if (uri.getQueryParameter("mobile") != null) absolute
            else uri.buildUpon().appendQueryParameter("mobile", "2").build().toString()
        } catch (_: Exception) {
            absolute
        }
    }

    fun canonicalThreadUrl(tid: String): String =
        "${FORUM_BASE}forum.php?mod=viewthread&tid=${Uri.encode(tid)}"

    fun canonicalThreadPageUrl(tid: String, page: Int = 1, authorId: String? = null): String {
        val safePage = page.coerceAtLeast(1)
        val authorParam = if (!authorId.isNullOrBlank()) "&authorid=${Uri.encode(authorId)}" else ""
        return "${FORUM_BASE}forum.php?mod=viewthread&tid=${Uri.encode(tid)}&page=$safePage$authorParam"
    }

    fun canonicalBoardUrl(fid: String, page: Int = 1): String {
        val safePage = page.coerceAtLeast(1)
        return "${FORUM_BASE}forum.php?mod=forumdisplay&fid=${Uri.encode(fid)}&page=$safePage"
    }

    fun defaultBoardFilterTabs(fid: String): List<BoardFilterTab> {
        val encodedFid = Uri.encode(fid)
        val base = "${FORUM_BASE}forum.php?mod=forumdisplay&fid=$encodedFid"
        return listOf(
            BoardFilterTab(id = "all", label = "全部", filterUrl = base),
            BoardFilterTab(id = "latest", label = "最新", filterUrl = "$base&filter=lastpost&orderby=lastpost"),
            BoardFilterTab(id = "hot", label = "热门", filterUrl = "$base&filter=heat&orderby=heats"),
            BoardFilterTab(id = "replies", label = "热帖", filterUrl = "$base&filter=reply&orderby=replies"),
            BoardFilterTab(id = "digest", label = "精华", filterUrl = "$base&filter=digest&digest=1"),
        )
    }

    fun withPage(url: String, page: Int): String {
        val safePage = page.coerceAtLeast(1)
        return try {
            val uri = Uri.parse(url)
            val builder = uri.buildUpon().clearQuery()
            for (name in uri.queryParameterNames) {
                if (!name.equals("page", ignoreCase = true)) {
                    for (value in uri.getQueryParameters(name)) {
                        builder.appendQueryParameter(name, value)
                    }
                }
            }
            builder.appendQueryParameter("page", safePage.toString())
            builder.build().toString()
        } catch (_: Exception) {
            url
        }
    }

    fun withQueryParam(url: String, key: String, value: String): String {
        return try {
            val uri = Uri.parse(url)
            val builder = uri.buildUpon().clearQuery()
            for (name in uri.queryParameterNames) {
                if (!name.equals(key, ignoreCase = true)) {
                    for (v in uri.getQueryParameters(name)) {
                        builder.appendQueryParameter(name, v)
                    }
                }
            }
            builder.appendQueryParameter(key, value)
            builder.build().toString()
        } catch (_: Exception) {
            url
        }
    }

    fun replySubmitUrl(fid: String, tid: String): String {
        val fidParam = if (fid.isNotBlank()) "fid=${Uri.encode(fid)}&" else ""
        return "${FORUM_BASE}forum.php?mod=post&action=reply&${fidParam}tid=${Uri.encode(tid)}&extra=&replysubmit=yes&infloat=yes&handlekey=fastpost&inajax=1"
    }

    fun quotePrepUrl(fid: String, tid: String, pid: String): String {
        val fidParam = if (fid.isNotBlank()) "fid=${Uri.encode(fid)}&" else ""
        return "${FORUM_BASE}forum.php?mod=post&action=reply&${fidParam}tid=${Uri.encode(tid)}&repquote=${Uri.encode(pid)}&mobile=2"
    }

    fun myThreadsUrl(type: String = "thread", page: Int = 1): String {
        val safePage = page.coerceAtLeast(1)
        return "${FORUM_BASE}home.php?mod=space&do=thread&view=me&type=${Uri.encode(type)}&page=$safePage&mobile=2"
    }

    fun myNoticesUrl(isPm: Boolean = false, page: Int = 1): String {
        val safePage = page.coerceAtLeast(1)
        return if (isPm) {
            "${FORUM_BASE}home.php?mod=space&do=pm&page=$safePage&mobile=2"
        } else {
            "${FORUM_BASE}home.php?mod=space&do=notice&page=$safePage&mobile=2"
        }
    }

    fun recommendThreadUrl(tid: String, formhash: String, doAdd: Boolean = true): String {
        val action = if (doAdd) "add" else "subtract"
        return "${FORUM_BASE}forum.php?mod=misc&action=recommend&do=$action&tid=${Uri.encode(tid)}&hash=${Uri.encode(formhash)}&inajax=1"
    }

    fun cloudFavoriteThreadUrl(tid: String, formhash: String): String =
        "${FORUM_BASE}home.php?mod=spacecp&ac=favorite&type=thread&id=${Uri.encode(tid)}&formhash=${Uri.encode(formhash)}&inajax=1"

    fun commentSubmitUrl(tid: String, pid: String): String =
        "${FORUM_BASE}forum.php?mod=post&action=reply&comment=yes&tid=${Uri.encode(tid)}&pid=${Uri.encode(pid)}&commentsubmit=yes&infloat=yes&inajax=1"

    fun rateUrl(tid: String, pid: String): String =
        "${FORUM_BASE}forum.php?mod=misc&action=rate&tid=${Uri.encode(tid)}&pid=${Uri.encode(pid)}&mobile=no"

    fun rateSubmitUrl(): String =
        "${FORUM_BASE}forum.php?mod=misc&action=rate&ratesubmit=yes&infloat=yes&inajax=1"

    fun myFavoritesUrl(page: Int = 1): String =
        "${FORUM_BASE}home.php?mod=space&do=favorite&view=me&page=${page.coerceAtLeast(1)}&mobile=2"

    fun votePollUrl(fid: String, tid: String): String {
        val fidParam = if (fid.isNotBlank()) "fid=${Uri.encode(fid)}&" else ""
        return "${FORUM_BASE}forum.php?mod=misc&action=votepoll&${fidParam}tid=${Uri.encode(tid)}&pollsubmit=yes&quickforward=yes&inajax=1"
    }

    fun newThreadPageUrl(fid: String): String =
        "${FORUM_BASE}forum.php?mod=post&action=newthread&fid=${Uri.encode(fid)}&mobile=2"

    fun newThreadSubmitUrl(fid: String): String =
        "${FORUM_BASE}forum.php?mod=post&action=newthread&fid=${Uri.encode(fid)}&topicsubmit=yes&inajax=1"

    fun userSpaceUrl(uid: String): String =
        "${FORUM_BASE}home.php?mod=space&uid=${Uri.encode(uid)}&do=profile&mobile=2"

    fun userSpaceDesktopUrl(uid: String): String =
        "${FORUM_BASE}home.php?mod=space&uid=${Uri.encode(uid)}&do=profile&mobile=no"
}
