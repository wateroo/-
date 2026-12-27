package com.example.data.remote

import com.example.data.model.AccountInfo
import com.example.data.model.ForumBoard
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shared lightweight JS DOM extractors and JSON decoders used by both WebBrowserScreen
 * and EmbeddedForumWebView so account info and board directories are harvested directly
 * from the live authenticated Chromium DOM without dumping full outerHTML strings.
 */
object DiscuzDomExtractors {

    val EXTRACT_ACCOUNT_JS: String = """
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

    val EXTRACT_BOARDS_JS: String = """
(function() {
  try {
    var seen = {};
    var ignored = {'首页':1,'论坛':1,'板块':1,'版块':1,'更多':1,'返回':1,'发帖':1,'登录':1,'注册':1,'导读':1,'热帖':1,'最新':1,'精华':1};
    var out = [];
    function cleanTitle(s) {
      return (s || '').replace(/\s+/g, ' ').replace(/[>»+]/g, '').trim();
    }
    function findGroup(el) {
      var cur = el;
      for (var d = 0; d < 8 && cur; d++) {
        var prev = cur.previousElementSibling;
        while (prev) {
          var cls = (prev.className || '').toString();
          var tag = (prev.tagName || '').toLowerCase();
          if (/subforumshow|bm_h|cat_title|catlist_h|forumlist_h|hd|title/.test(cls) || tag === 'dt' || /^h[1-4]$/.test(tag)) {
            var h = prev.querySelector('h1,h2,h3,h4,a,span');
            var t = cleanTitle(h ? h.textContent : prev.textContent);
            if (t && t.length <= 32 && !ignored[t]) return t;
          }
          prev = prev.previousElementSibling;
        }
        if (cur.className && /\b(bm|fl|category|box)\b/.test(cur.className.toString())) {
          var directHdr = cur.querySelector(':scope > .bm_h, :scope > .subforumshow, :scope > h2, :scope > h3, :scope > caption');
          if (directHdr) {
            var ht = cleanTitle(directHdr.textContent);
            if (ht && ht.length <= 32 && !ignored[ht]) return ht;
          }
        }
        cur = cur.parentElement;
      }
      return '综合版块';
    }
    var dirCandidates = document.querySelectorAll('.forumlist a[href], .sub_forum a[href], .sub-forum a[href]');
    var candidates = dirCandidates.length >= 3 ? dirCandidates : document.querySelectorAll('a[href], [onclick*="forumdisplay"], [onclick*="forum-"], [data-fid]');
    for (var i = 0; i < candidates.length; i++) {
      var a = candidates[i];
      var href = a.getAttribute('href') || a.getAttribute('onclick') || '';
      var dataFid = a.getAttribute('data-fid') || '';
      if (!dataFid && (!href || /^javascript:|^#/i.test(href))) continue;
      if (!dataFid && !/mod=forumdisplay|forum-\d+-\d+\.html/i.test(href)) continue;
      var abs = a.href || href;
      var m = abs.match(/[?&]fid=(\d+)/i) || abs.match(/forum-(\d+)-\d+\.html/i);
      var fid = dataFid || (m ? m[1] : '');
      if (!fid || fid === '0' || seen[fid]) continue;
      var numEl = a.querySelector('.num, .today, .mnum, em');
      var descEl = a.querySelector('p.mtxt, p:not(.mtit), small');
      var rawAll = (a.textContent || '').replace(/\s+/g, ' ').trim();
      if (rawAll.charAt(0) === '#') continue;
      var statsMatch = rawAll.match(/(?:帖数|主题|今日)\s*[:：].*$/);
      var summary = statsMatch ? statsMatch[0].trim() : (numEl ? (numEl.textContent || '').trim() : (descEl ? (descEl.textContent || '').trim() : ''));
      var titleEl = a.querySelector('.mtit, h2, h3, h4, strong, b, .forum_name, .title');
      var name = '';
      if (titleEl) {
        name = (titleEl.textContent || '').replace(/\s+/g, ' ').trim();
      } else {
        var clone = a.cloneNode(true);
        var noise = clone.querySelectorAll('.num, .today, .mnum, .mtxt, p:not(.mtit), small');
        for (var j = 0; j < noise.length; j++) noise[j].remove();
        name = (clone.textContent || '').replace(/\s+/g, ' ').trim();
      }
      name = name.replace(/\s*(?:帖数|主题|今日)\s*[:：].*$/, '').trim();
      if (!name || name.length < 2 || name.charAt(0) === '#' || ignored[name] || /^\d+$/.test(name)) continue;
      seen[fid] = 1;
      out.push({
        fid: fid,
        name: name.slice(0, 60),
        group: findGroup(a),
        url: /^https?:/i.test(abs) ? abs : ('https://www.right.com.cn/forum/forum.php?mod=forumdisplay&fid=' + fid),
        summary: summary === name ? '' : summary.slice(0, 48)
      });
    }
    return JSON.stringify(out);
  } catch (e) {
    return '[]';
  }
})();
""".trimIndent()

    fun decodeJsString(rawJsResult: String?): String? {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return null
        return try {
            JSONObject("{\"v\":$rawJsResult}").getString("v")
        } catch (_: Exception) {
            null
        }
    }

    fun parseDomAccount(rawJsResult: String?): AccountInfo? {
        val decoded = decodeJsString(rawJsResult) ?: return null
        return try {
            val obj = JSONObject(decoded)
            if (!obj.optBoolean("isLoggedIn", false)) return null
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

    fun parseDomBoards(rawJsResult: String?): List<ForumBoard> {
        val decoded = decodeJsString(rawJsResult) ?: return emptyList()
        return try {
            val arr = JSONArray(decoded)
            val now = System.currentTimeMillis()
            val list = ArrayList<ForumBoard>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val fid = obj.optString("fid").trim()
                val name = obj.optString("name").trim()
                if (fid.isBlank() || name.length < 2) continue
                list.add(
                    ForumBoard(
                        fid = fid,
                        url = DiscuzUrls.resolveAbsolute(obj.optString("url")).ifBlank { DiscuzUrls.boardUrl(fid, 1) },
                        name = name,
                        groupName = obj.optString("group").trim().ifBlank { "综合版块" },
                        summary = obj.optString("summary").trim(),
                        sortOrder = list.size,
                        lastSyncedAt = now,
                    ),
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
