package com.example.data.remote

object DiscuzScripts {

    /**
     * Extracts logged-in account info + thread summaries from Discuz! guide,
     * forumdisplay, or search result pages (supports mobile & desktop markup).
     */
    const val EXTRACT_THREAD_LIST_JS = """
(function() {
  try {
    var txt = (document.body && document.body.innerText) ? document.body.innerText : '';
    var title = document.title || '';
    var isChallenge = /Checking your browser|Attention Required|Verify you are human|人机验证|安全验证|访问过于频繁|Just a moment/i.test(title + ' ' + txt.slice(0, 600));
    var abs = function(u) {
      if (!u) return '';
      try { return new URL(u, location.href).href; } catch (e) { return u; }
    };
    var clean = function(s) {
      return (s || '').replace(/\s+/g, ' ').trim();
    };
    var extractTid = function(u) {
      if (!u) return '';
      var m1 = u.match(/[?&]tid=(\d+)/);
      if (m1) return m1[1];
      var m2 = u.match(/thread-(\d+)-\d+-\d+\.html/);
      return m2 ? m2[1] : '';
    };

    // Account info
    var account = { isLoggedIn: false, username: '', uid: '', noticeCount: 0, avatarUrl: '' };
    var spaceLinks = document.querySelectorAll('a[href*="mod=space"]');
    for (var si = 0; si < spaceLinks.length; si++) {
      var sl = spaceLinks[si];
      var sh = sl.getAttribute('href') || '';
      var st = clean(sl.textContent);
      var um = sh.match(/uid=(\d+)/);
      if (um && sh.indexOf('do=profile') !== -1 && st && st.length < 30 && !/登录|注册|个人中心|空间|设置/.test(st)) {
        account.isLoggedIn = true;
        account.uid = um[1];
        account.username = st;
        break;
      }
    }
    if (!account.isLoggedIn) {
      var logoutEl = document.querySelector('a[href*="action=logout"]');
      if (logoutEl) {
        account.isLoggedIn = true;
        var nameCandidate = document.querySelector('.vwmy a, .user_info .name, #um strong a, .name_box a');
        if (nameCandidate) {
          account.username = clean(nameCandidate.textContent);
          var um2 = (nameCandidate.getAttribute('href') || '').match(/uid=(\d+)/);
          if (um2) account.uid = um2[1];
        }
      }
    }
    var noticeEl = document.querySelector('a[href*="do=notice"], #myprompt');
    if (noticeEl) {
      var nm = clean(noticeEl.textContent).match(/(\d+)/);
      if (nm) account.noticeCount = parseInt(nm[1], 10) || 0;
    }

    var seen = {};
    var items = [];
    var pushItem = function(obj) {
      if (!obj || !obj.tid || !obj.title) return;
      if (seen[obj.tid]) return;
      if (obj.title.length < 2) return;
      seen[obj.tid] = true;
      items.push(obj);
    };

    // 1. Mobile Discuz threadlist (.threadlist li)
    var mRows = document.querySelectorAll('.threadlist li, .thread_list li, .list_box li, .slst li');
    for (var i = 0; i < mRows.length; i++) {
      var row = mRows[i];
      var link = row.querySelector('a[href*="viewthread"], a[href*="thread-"]');
      if (!link) continue;
      var href = abs(link.getAttribute('href'));
      var tid = extractTid(href);
      if (!tid) continue;

      // Build clean title (skip child counter spans if nested)
      var clone = link.cloneNode(true);
      var badges = clone.querySelectorAll('.num, .reply_num, .by, .icon_tu, .icon_top');
      for (var b = 0; b < badges.length; b++) badges[b].remove();
      var itemTitle = clean(clone.textContent);
      if (!itemTitle) itemTitle = clean(link.textContent);

      var byEl = row.querySelector('.by, .author, .xg1');
      var author = '';
      var timeText = '';
      if (byEl) {
        var authorLink = byEl.querySelector('a[href*="space"], .author');
        author = authorLink ? clean(authorLink.textContent) : clean(byEl.textContent).split(' ')[0] || '';
      }
      var numEl = row.querySelector('.num, .reply, .replies');
      var replies = numEl ? clean(numEl.textContent).replace(/[^\d]/g, '') : '';
      var boardEl = row.querySelector('a[href*="forumdisplay"], a[href*="forum-"]');
      var boardName = boardEl ? clean(boardEl.textContent) : '';
      var catEl = row.querySelector('em a, .type, .tag');
      var categoryTag = catEl ? clean(catEl.textContent).replace(/[\[\]]/g, '') : '';
      var html = row.innerHTML || '';
      var isPinned = /top|置顶|icon_top/i.test(html);
      var isDigest = /digest|精华/i.test(html);
      var hasImage = /icon_tu|image_s|附图/i.test(html);
      var dateMatch = clean(row.textContent).match(/(\d{4}-\d{1,2}-\d{1,2}|\d+\s*(?:分钟|小时|天|秒)前|昨天|前天|半小时前)/);
      if (dateMatch) timeText = dateMatch[1];

      pushItem({
        tid: tid,
        url: href,
        title: itemTitle,
        boardName: boardName,
        categoryTag: categoryTag,
        author: author,
        authorId: '',
        timeText: timeText,
        replies: replies,
        views: '',
        isPinned: isPinned,
        isDigest: isDigest,
        hasImage: hasImage
      });
    }

    // 2. Desktop Discuz tbody rows fallback
    if (items.length === 0) {
      var tbodies = document.querySelectorAll('tbody[id^="normalthread_"], tbody[id^="stickthread_"]');
      for (var j = 0; j < tbodies.length; j++) {
        var tb = tbodies[j];
        var tLink = tb.querySelector('a.s.xst, th a[href*="viewthread"], th a[href*="thread-"]');
        if (!tLink) continue;
        var thref = abs(tLink.getAttribute('href'));
        var ttid = extractTid(thref);
        if (!ttid) continue;
        var authorEl = tb.querySelector('td.by cite a');
        var timeEl = tb.querySelector('td.by em span, td.by em');
        var replyEl = tb.querySelector('td.num a');
        var viewEl = tb.querySelector('td.num em');
        var catEl2 = tb.querySelector('th em a');
        var bEl = tb.querySelector('td.by a[href*="forumdisplay"], td.by a[href*="forum-"]');
        pushItem({
          tid: ttid,
          url: thref,
          title: clean(tLink.textContent),
          boardName: bEl ? clean(bEl.textContent) : '',
          categoryTag: catEl2 ? clean(catEl2.textContent).replace(/[\[\]]/g, '') : '',
          author: authorEl ? clean(authorEl.textContent) : '',
          authorId: '',
          timeText: timeEl ? clean(timeEl.textContent) : '',
          replies: replyEl ? clean(replyEl.textContent) : '',
          views: viewEl ? clean(viewEl.textContent) : '',
          isPinned: tb.id.indexOf('stickthread_') === 0,
          isDigest: /digest/i.test(tb.innerHTML || ''),
          hasImage: /image_s|filetype/i.test(tb.innerHTML || '')
        });
      }
    }

    // 3. Generic fallback: scan viewthread anchors on page
    if (items.length === 0) {
      var anchors = document.querySelectorAll('a[href*="viewthread"], a[href*="thread-"]');
      for (var k = 0; k < anchors.length; k++) {
        var a = anchors[k];
        var ah = abs(a.getAttribute('href'));
        var atid = extractTid(ah);
        var atitle = clean(a.textContent);
        if (!atid || atitle.length < 4 || /^\d+$/.test(atitle)) continue;
        pushItem({
          tid: atid,
          url: ah,
          title: atitle,
          boardName: '',
          categoryTag: '',
          author: '',
          authorId: '',
          timeText: '',
          replies: '',
          views: '',
          isPinned: false,
          isDigest: false,
          hasImage: false
        });
        if (items.length >= 40) break;
      }
    }

    // Detect pagination
    var totalPages = 1;
    var pgEl = document.querySelector('.pg, .pgbtn, .page');
    if (pgEl) {
      var pm = clean(pgEl.textContent).match(/\/\s*(\d+)/);
      if (pm) totalPages = parseInt(pm[1], 10) || 1;
      else {
        var pgLinks = pgEl.querySelectorAll('a');
        for (var p = 0; p < pgLinks.length; p++) {
          var pn = parseInt(clean(pgLinks[p].textContent), 10);
          if (pn > totalPages) totalPages = pn;
        }
      }
    }

    return JSON.stringify({
      isChallenge: isChallenge && items.length === 0,
      hasNextPage: !!document.querySelector('.pg a.nxt, .nxt, a.next'),
      totalPages: totalPages,
      boardTitle: clean((document.querySelector('h1, h2.title, .header .name, .nvhm + a + em + a') || {}).textContent || ''),
      account: account,
      items: items
    });
  } catch (err) {
    return JSON.stringify({ isChallenge: false, items: [], error: String(err) });
  }
})();
"""

    /**
     * Dynamically extracts categorized forum boards (groups + names + real fid/url)
     * straight from the live forum index so no hardcoded fids can break.
     */
    const val EXTRACT_BOARDS_JS = """
(function() {
  try {
    var clean = function(s) { return (s || '').replace(/\s+/g, ' ').trim(); };
    var abs = function(u) {
      if (!u) return '';
      try { return new URL(u, location.href).href; } catch (e) { return u; }
    };
    var extractFid = function(u) {
      if (!u) return '';
      var m1 = u.match(/[?&]fid=(\d+)/);
      if (m1) return m1[1];
      var m2 = u.match(/forum-(\d+)-\d+\.html/);
      return m2 ? m2[1] : '';
    };
    var seen = {};
    var boards = [];

    // Mobile & Desktop categorized blocks
    var sections = document.querySelectorAll('.bm, .fl_tb, .category, .forumlist');
    for (var s = 0; s < sections.length; s++) {
      var sec = sections[s];
      var header = sec.querySelector('.bm_h h2, .bm_h a, h2, .title');
      var groupName = header ? clean(header.textContent).replace(/[>»]/g, '').trim() : '综合版块';
      if (!groupName || groupName.length > 24) groupName = '综合版块';

      var links = sec.querySelectorAll('a[href*="forumdisplay"], a[href*="forum-"]');
      for (var i = 0; i < links.length; i++) {
        var a = links[i];
        var href = abs(a.getAttribute('href'));
        var fid = extractFid(href);
        if (!fid || seen[fid]) continue;
        var clone = a.cloneNode(true);
        var nums = clone.querySelectorAll('.num, span.xg1');
        var summary = '';
        if (nums.length > 0) {
          summary = clean(nums[0].textContent);
          for (var n = 0; n < nums.length; n++) nums[n].remove();
        }
        var name = clean(clone.textContent);
        if (!name || name.length < 2 || /^(首页|论坛|板块|更多|版块|返回)$/.test(name)) continue;
        seen[fid] = true;
        boards.push({
          fid: fid,
          url: href,
          name: name,
          groupName: groupName,
          summary: summary
        });
      }
    }

    // Fallback scan across whole document
    if (boards.length < 3) {
      var allLinks = document.querySelectorAll('a[href*="forumdisplay"], a[href*="forum-"]');
      for (var k = 0; k < allLinks.length; k++) {
        var al = allLinks[k];
        var ah = abs(al.getAttribute('href'));
        var afid = extractFid(ah);
        if (!afid || seen[afid]) continue;
        var aname = clean(al.textContent);
        if (!aname || aname.length < 2 || aname.length > 36) continue;
        seen[afid] = true;
        boards.push({
          fid: afid,
          url: ah,
          name: aname,
          groupName: '全部版块',
          summary: ''
        });
      }
    }

    return JSON.stringify({
      isChallenge: /Checking your browser|Attention Required|Just a moment|人机验证/i.test(document.title || '') && boards.length === 0,
      boards: boards
    });
  } catch (err) {
    return JSON.stringify({ isChallenge: false, boards: [], error: String(err) });
  }
})();
"""

    /**
     * Extracts structured post floors from a Discuz! viewthread page:
     * paragraphs, scrollable code blocks, quotes, images (lazy-load aware),
     * attachments, and notices (locked/hidden content).
     */
    const val EXTRACT_THREAD_DETAIL_JS = """
(function() {
  try {
    var clean = function(s) {
      return (s || '').replace(/\u00a0/g, ' ').replace(/[ \t]+/g, ' ').trim();
    };
    var abs = function(u) {
      if (!u) return '';
      try { return new URL(u, location.href).href; } catch (e) { return u; }
    };
    var isSmileyOrUi = function(u) {
      if (!u) return true;
      var low = u.toLowerCase();
      return low.indexOf('static/image/smiley') !== -1 ||
             low.indexOf('static/image/common') !== -1 ||
             low.indexOf('static/image/magic') !== -1 ||
             low.indexOf('uc_server/avatar') !== -1 ||
             low.indexOf('none.gif') !== -1 ||
             low.indexOf('blank.gif') !== -1 ||
             low.indexOf('data:image/gif') === 0 ||
             low.indexOf('data:image/svg') === 0;
    };

    var txtAll = (document.body && document.body.innerText) ? document.body.innerText : '';
    var titleEl = document.querySelector('#thread_subject, .postlist h2, h2.thread_tit, h1.ts, h1');
    var threadTitle = titleEl ? clean(titleEl.textContent) : clean((document.title || '').split(' - ')[0]);
    threadTitle = threadTitle.replace(/\[\s*复制链接\s*\]|\[只看楼主\]/g, '').trim();

    var boardLink = document.querySelector('.nvhm ~ a[href*="forumdisplay"], .nvhm ~ a[href*="forum-"], .header a[href*="forumdisplay"], #pt a[href*="forumdisplay"], #pt a[href*="forum-"]');
    var boardName = boardLink ? clean(boardLink.textContent) : '';
    var boardUrl = boardLink ? abs(boardLink.getAttribute('href')) : '';

    var allImages = [];
    var seenImg = {};
    var addImg = function(u) {
      if (!u || isSmileyOrUi(u)) return null;
      var full = abs(u);
      if (!seenImg[full]) {
        seenImg[full] = true;
        allImages.push(full);
      }
      return full;
    };

    var parseMessageBlocks = function(root) {
      var blocks = [];
      if (!root) return blocks;
      var paraBuf = [];
      var flushPara = function() {
        var joined = paraBuf.join('').replace(/\n{3,}/g, '\n\n').trim();
        if (joined.length > 0) blocks.push({ type: 'paragraph', text: joined });
        paraBuf = [];
      };

      var walk = function(node) {
        if (!node) return;
        if (node.nodeType === 3) {
          var t = (node.nodeValue || '').replace(/\u00a0/g, ' ');
          if (t.trim().length > 0) paraBuf.push(t);
          else if (paraBuf.length > 0 && paraBuf[paraBuf.length - 1].slice(-1) !== '\n') paraBuf.push(' ');
          return;
        }
        if (node.nodeType !== 1) return;
        var tag = (node.tagName || '').toLowerCase();
        var cls = (node.className && typeof node.className === 'string') ? node.className : '';
        if (tag === 'script' || tag === 'style' || tag === 'noscript' || /pstatus|jammer|tip|aimg_tip/.test(cls)) return;
        if (tag === 'br') {
          paraBuf.push('\n');
          return;
        }
        if (tag === 'img') {
          var rawSrc = node.getAttribute('zoomfile') || node.getAttribute('file') || node.getAttribute('data-original') || node.getAttribute('src') || '';
          var valid = addImg(rawSrc);
          if (valid) {
            flushPara();
            blocks.push({ type: 'image', url: valid });
          }
          return;
        }
        if (tag === 'pre' || tag === 'code' || /blockcode/.test(cls)) {
          flushPara();
          var codeText = (node.innerText || node.textContent || '').replace(/复制代码\s*$/i, '').trim();
          if (codeText.length > 0) blocks.push({ type: 'code', content: codeText });
          return;
        }
        if (tag === 'blockquote' || /(?:\bquote\b)/.test(cls)) {
          flushPara();
          var qClone = node.cloneNode(true);
          var qAuthorEl = qClone.querySelector('font[color="#999999"], a[href*="goto=findpost"]');
          var qAuthor = qAuthorEl ? clean(qAuthorEl.textContent) : '';
          var qText = clean(qClone.textContent || '');
          if (qText.length > 0) blocks.push({ type: 'quote', author: qAuthor, text: qText });
          return;
        }
        if (/locked|showhide/.test(cls)) {
          flushPara();
          var nText = clean(node.textContent || '');
          if (nText.length > 0) blocks.push({ type: 'notice', text: nText });
          return;
        }
        if (/pattl|attnm|attach_box|ignore_js_op/.test(cls)) {
          var attLink = node.querySelector('a[href*="attachment"], a[href*="mod=attachment"]');
          var imgInside = node.querySelector('img');
          if (imgInside && !attLink) {
            var isrc = imgInside.getAttribute('zoomfile') || imgInside.getAttribute('file') || imgInside.getAttribute('src') || '';
            var vimg = addImg(isrc);
            if (vimg) { flushPara(); blocks.push({ type: 'image', url: vimg }); return; }
          }
          if (attLink) {
            flushPara();
            blocks.push({
              type: 'attachment',
              name: clean(attLink.textContent) || '论坛附件',
              meta: clean(node.textContent).replace(clean(attLink.textContent), '').trim().slice(0, 60),
              url: abs(attLink.getAttribute('href'))
            });
            return;
          }
        }
        if (tag === 'a') {
          var aHref = node.getAttribute('href') || '';
          if (/mod=attachment/.test(aHref)) {
            flushPara();
            blocks.push({
              type: 'attachment',
              name: clean(node.textContent) || '下载附件',
              meta: '',
              url: abs(aHref)
            });
            return;
          }
        }
        var isBlock = /^(div|p|li|tr|h[1-6]|section|article)$/.test(tag);
        if (isBlock && paraBuf.length > 0 && paraBuf[paraBuf.length - 1].slice(-1) !== '\n') {
          paraBuf.push('\n');
        }
        var children = node.childNodes;
        for (var c = 0; c < children.length; c++) walk(children[c]);
        if (isBlock && paraBuf.length > 0 && paraBuf[paraBuf.length - 1].slice(-1) !== '\n') {
          paraBuf.push('\n');
        }
      };

      walk(root);
      flushPara();
      return blocks;
    };

    var posts = [];
    var opAuthorId = '';
    var containers = document.querySelectorAll('.plc, div[id^="post_"]');
    var usedPid = {};
    for (var i = 0; i < containers.length; i++) {
      var box = containers[i];
      var msg = box.querySelector('.message, .t_f, td[id^="postmessage_"], div[id^="postmessage_"]');
      if (!msg) continue;
      var pid = (box.id || '').replace('post_', '') || (msg.id || '').replace('postmessage_', '') || ('idx_' + i);
      if (usedPid[pid]) continue;
      usedPid[pid] = true;

      var authorEl = box.querySelector('.authi a.xw1, .authi a, .pi .name a, a[href*="space"][href*="uid="]');
      var author = authorEl ? clean(authorEl.textContent) : '论坛用户';
      var aHref = authorEl ? (authorEl.getAttribute('href') || '') : '';
      var uidMatch = aHref.match(/uid=(\d+)/);
      var authorId = uidMatch ? uidMatch[1] : '';
      if (i === 0 && authorId) opAuthorId = authorId;

      var floorEl = box.querySelector('.pi em, .pi strong a, .authi em a, .y');
      var floorLabel = floorEl ? clean(floorEl.textContent).slice(0, 12) : ((i + 1) + '楼');
      if (/发表于/.test(floorLabel)) floorLabel = (i + 1) + '楼';

      var timeMatch = clean(box.textContent).match(/(\d{4}-\d{1,2}-\d{1,2}\s+\d{1,2}:\d{2}|\d+\s*(?:分钟|小时|天|秒)前|昨天\s*\d{0,2}:?\d{0,2}|前天\s*\d{0,2}:?\d{0,2})/);
      var timeText = timeMatch ? timeMatch[1] : '';

      var avatarEl = box.querySelector('.avatar img, .avt img');
      var avatarUrl = avatarEl ? abs(avatarEl.getAttribute('src')) : '';

      var titleBadgeEl = box.querySelector('.authi .xg1, .pls p em a');
      var authorTitle = titleBadgeEl ? clean(titleBadgeEl.textContent).slice(0, 20) : '';

      var blocks = parseMessageBlocks(msg);
      // Also pick up standalone attachment blocks outside .t_f
      var extraAtts = box.querySelectorAll('.pattl a[href*="attachment"], .attach a[href*="attachment"]');
      for (var ea = 0; ea < extraAtts.length; ea++) {
        var eLink = extraAtts[ea];
        var eUrl = abs(eLink.getAttribute('href'));
        var already = false;
        for (var bk = 0; bk < blocks.length; bk++) {
          if (blocks[bk].type === 'attachment' && blocks[bk].url === eUrl) { already = true; break; }
        }
        if (!already) {
          blocks.push({ type: 'attachment', name: clean(eLink.textContent) || '附件', meta: '', url: eUrl });
        }
      }

      posts.push({
        pid: pid,
        floorLabel: floorLabel || ((i + 1) + '楼'),
        author: author,
        authorId: authorId,
        authorTitle: authorTitle,
        avatarUrl: avatarUrl,
        timeText: timeText,
        isAuthor: (opAuthorId && authorId && opAuthorId === authorId) || /楼主/.test(floorLabel),
        blocks: blocks
      });
    }

    var currentPage = 1;
    var totalPages = 1;
    var pgCur = document.querySelector('.pg strong, .page strong, .page .cur');
    if (pgCur) currentPage = parseInt(clean(pgCur.textContent), 10) || 1;
    var pgBox = document.querySelector('.pg, .page');
    if (pgBox) {
      var tpMatch = clean(pgBox.textContent).match(/\/\s*(\d+)/);
      if (tpMatch) totalPages = parseInt(tpMatch[1], 10) || 1;
      else {
        var pLinks = pgBox.querySelectorAll('a');
        for (var pl = 0; pl < pLinks.length; pl++) {
          var pn = parseInt(clean(pLinks[pl].textContent), 10);
          if (pn > totalPages) totalPages = pn;
        }
      }
      if (currentPage > totalPages) totalPages = currentPage;
    }

    var replyEl = document.querySelector('a[href*="action=reply"], a[href*="mod=post&action=reply"]');
    var replyUrl = replyEl ? abs(replyEl.getAttribute('href')) : '';
    var isChallenge = /Checking your browser|Attention Required|Verify you are human|人机验证|安全验证|Just a moment/i.test((document.title || '') + ' ' + txtAll.slice(0, 600));

    return JSON.stringify({
      title: threadTitle || '恩山帖子',
      boardName: boardName,
      boardUrl: boardUrl,
      authorId: opAuthorId,
      currentPage: currentPage,
      totalPages: totalPages,
      replyUrl: replyUrl,
      posts: posts,
      allImageUrls: allImages,
      isChallenge: isChallenge && posts.length === 0
    });
  } catch (err) {
    return JSON.stringify({ title: '', posts: [], allImageUrls: [], isChallenge: false, error: String(err) });
  }
})();
"""

    fun buildWebCssInjectionJs(isDark: Boolean, enhanceCss: Boolean): String {
        if (!enhanceCss) return "(function(){var e=document.getElementById('enshan_glass_css');if(e)e.remove();})();"
        val bg = if (isDark) "#000000" else "#F2F2F7"
        val card = if (isDark) "#1C1C1E" else "#FFFFFF"
        val text = if (isDark) "#F5F5F7" else "#1C1C1E"
        val sub = if (isDark) "#98989D" else "#636366"
        val border = if (isDark) "rgba(255,255,255,0.12)" else "rgba(0,0,0,0.08)"
        val link = if (isDark) "#F5F5F7" else "#1C1C1E"
        val codeBg = if (isDark) "#141416" else "#F4F4F6"
        val quoteBg = if (isDark) "#222224" else "#F5F5F7"
        val css = """
            html, body {
                background: $bg !important;
                color: $text !important;
                -webkit-text-size-adjust: 100%;
                font-family: -apple-system, BlinkMacSystemFont, "SF Pro Text", sans-serif !important;
            }
            .threadlist li, .plc, .postlist, .bm, .box, .forumlist li, .loginbox, .registerbox {
                background: $card !important;
                color: $text !important;
                border-color: $border !important;
                border-radius: 16px !important;
                margin-bottom: 8px !important;
            }
            .bm_c, .message, .t_f, .pi, .authi, p, li, td, th, div {
                color: $text !important;
                border-color: $border !important;
            }
            a { color: $link !important; }
            .xg1, .by, .num, .grey { color: $sub !important; }
            pre, code, .blockcode {
                background: $codeBg !important;
                color: $text !important;
                border: 1px solid $border !important;
                border-radius: 12px !important;
                padding: 10px !important;
                overflow-x: auto !important;
                font-family: monospace !important;
            }
            blockquote, .quote {
                background: $quoteBg !important;
                border-left: 3px solid $sub !important;
                border-radius: 10px !important;
                padding: 8px 12px !important;
            }
            img { max-width: 100% !important; height: auto !important; border-radius: 12px; }
            input, textarea, select {
                background: $card !important;
                color: $text !important;
                border: 1px solid $border !important;
                border-radius: 12px !important;
            }
            .btn_pn, .pn { background: $text !important; color: $card !important; border-radius: 999px !important; border: none !important; }
            .header, .nav { background: $card !important; border-bottom: 1px solid $border !important; }
            .footer, .foot { display: none !important; }
        """.trimIndent().replace("\n", " ").replace("'", "\\'")
        return """
            (function(){
              var id = 'enshan_glass_css';
              var el = document.getElementById(id);
              if (!el) { el = document.createElement('style'); el.id = id; document.head.appendChild(el); }
              el.innerHTML = '$css';
            })();
        """.trimIndent()
    }
}
