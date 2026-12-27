package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.DiscuzHtmlParser
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `parseBoards extracts nested Discuz mobile categories and long names`() {
    val html = """
      <html><head><title>恩山无线论坛</title></head><body>
      <noscript>请开启 JavaScript 以获得完整体验</noscript>
      <div class="bm bmw fl">
        <div class="subforumshow bm_h cl" href="#sub_forum_1">
          <h2><a href="javascript:;">无线设备硬件相关板块</a></h2>
        </div>
        <div id="sub_forum_1" class="sub_forum bm_c">
          <ul>
            <li><a href="forum.php?mod=forumdisplay&amp;fid=72&amp;mobile=2"><span class="num">128</span>OPENWRT 专版</a></li>
            <li><a href="forum-160-1.html"><span class="num">45</span>小米/红米无线路由器及网络设备</a></li>
          </ul>
        </div>
      </div>
      <div class="bm bmw fl">
        <div class="subforumshow bm_h cl" href="#sub_forum_2">
          <h2><a href="javascript:;">智能电视与盒子</a></h2>
        </div>
        <div id="sub_forum_2" class="sub_forum bm_c">
          <ul>
            <li><a href="forum.php?mod=forumdisplay&amp;fid=201&amp;mobile=2"><strong>智能电视、机顶盒刷机与外贸盒子魔改区（超长标题测试板块名称不会丢失）</strong><p>今日: 99</p></a></li>
          </ul>
        </div>
      </div>
      </body></html>
    """.trimIndent()

    val (boards, isChallenge) = DiscuzHtmlParser.parseBoards(
      html,
      "https://www.right.com.cn/forum/forum.php?forumlist=1&mobile=2",
    )
    assertFalse(isChallenge)
    assertEquals(3, boards.size)
    assertEquals("72", boards[0].fid)
    assertEquals("OPENWRT 专版", boards[0].name)
    assertEquals("无线设备硬件相关板块", boards[0].groupName)
    assertEquals("128", boards[0].summary)
    assertEquals("160", boards[1].fid)
    assertEquals("201", boards[2].fid)
    assertEquals("智能电视与盒子", boards[2].groupName)
    assertTrue(boards[2].name.startsWith("智能电视、机顶盒刷机"))
    assertEquals("今日: 99", boards[2].summary)
  }

  @Test
  fun `parseBoards handles simple anchor list without section headers`() {
    val html = """
      <html><body>
        <a href="forum.php?mod=forumdisplay&amp;fid=10&amp;mobile=1">华硕路由器</a>
        <a href="forum.php?mod=forumdisplay&amp;fid=20&amp;mobile=1">网件路由器</a>
        <a href="forum.php?mod=forumdisplay&amp;fid=30&amp;mobile=1">软路由专区</a>
      </body></html>
    """.trimIndent()

    val (boards, isChallenge) = DiscuzHtmlParser.parseBoards(
      html,
      "https://www.right.com.cn/forum/forum.php?forumlist=1&mobile=1",
    )
    assertFalse(isChallenge)
    assertEquals(3, boards.size)
    assertEquals("全部版块", boards[0].groupName)
  }

  @Test
  fun `parseBoardsJson parses Discuz mobile API catlist and forumlist`() {
    val json = """
      {
        "Variables": {
          "catlist": [
            { "fid": "1", "name": "无线硬件", "forums": ["72", "160"] }
          ],
          "forumlist": [
            { "fid": "72", "name": "OPENWRT &amp; 固件", "todayposts": "12", "threads": "3400" },
            { "fid": "160", "name": "小米路由器", "todayposts": "0", "threads": "500" }
          ]
        }
      }
    """.trimIndent()

    val boards = DiscuzHtmlParser.parseBoardsJson(json)
    assertEquals(2, boards.size)
    assertEquals("72", boards[0].fid)
    assertEquals("OPENWRT & 固件", boards[0].name)
    assertEquals("无线硬件", boards[0].groupName)
    assertEquals("今日 12 · 主题 3400", boards[0].summary)
    assertEquals("主题 500", boards[1].summary)
    assertTrue(DiscuzHtmlParser.parseBoardsJson("<html>not json</html>").isEmpty())
  }

  @Test
  fun `parseBoards extracts Discuz X3_5 right_com_cn board cards with post and today counts`() {
    val html = """
      <html><head><title>恩山无线论坛 - Powered by Discuz!</title></head><body>
      <div class="bm">
        <div class="subforumshow bm_h cl"><h2><a href="javascript:;">无线设备硬件相关板块</a></h2></div>
        <div class="sub_forum bm_c">
          <ul>
            <li><a href="forum-72-1.html">OpenWrt 专版<span>帖数: 167万 今日: 20</span></a></li>
            <li><a href="forum.php?mod=forumdisplay&amp;fid=160">小米 / 红米无线路由器<p>帖数: 87万 今日: 152</p></a></li>
          </ul>
        </div>
      </div>
      </body></html>
    """.trimIndent()

    val (boards, isChallenge) = DiscuzHtmlParser.parseBoards(html, "https://www.right.com.cn/forum/")
    assertFalse(isChallenge)
    assertEquals(2, boards.size)
    assertEquals("OpenWrt 专版", boards[0].name)
    assertEquals("帖数: 167万 今日: 20", boards[0].summary)
    assertEquals("无线设备硬件相关板块", boards[0].groupName)
    assertEquals("小米 / 红米无线路由器", boards[1].name)
    assertEquals("帖数: 87万 今日: 152", boards[1].summary)
  }

  @Test
  fun `parseBoards extracts official Discuz X3_5 template with icon anchor before murl and p_mtit`() {
    val html = """
      <html><head><title>恩山无线论坛 - Powered by Discuz!</title></head><body>
      <div class="forumlist cl">
        <div class="subforumshow cl" href="#sub-forum_1">
          <i class="dm-minus-c"></i>
          <h2><a href="javascript:;">无线设备软件相关板块</a></h2>
        </div>
        <div id="sub-forum_1" class="sub-forum mlist2 cl">
          <ul>
            <li>
              <span class="micon"><a href="forum.php?mod=forumdisplay&amp;fid=72"><svg width="48" height="44"></svg></a></span>
              <a href="forum.php?mod=forumdisplay&amp;fid=72" class="murl">
                <p class="mtit">OPENWRT专版</p>
                <p class="mtxt">帖数: 167万<span class="mnum">今日: 20</span></p>
              </a>
            </li>
            <li>
              <span class="micon"><a href="forum.php?mod=forumdisplay&amp;fid=74"><img src="icon.png" /></a></span>
              <a href="forum.php?mod=forumdisplay&amp;fid=74" class="murl">
                <p class="mtit">Padavan</p>
                <p class="mtxt">帖数: 24万<span class="mnum">今日: 3</span></p>
              </a>
            </li>
          </ul>
        </div>
      </div>
      </body></html>
    """.trimIndent()

    val (boards, isChallenge) = DiscuzHtmlParser.parseBoards(html, "https://www.right.com.cn/")
    assertFalse(isChallenge)
    assertEquals(2, boards.size)
    assertEquals("72", boards[0].fid)
    assertEquals("OPENWRT专版", boards[0].name)
    assertEquals("无线设备软件相关板块", boards[0].groupName)
    assertEquals("帖数: 167万 今日: 20", boards[0].summary)
    assertEquals("74", boards[1].fid)
    assertEquals("Padavan", boards[1].name)
    assertEquals("帖数: 24万 今日: 3", boards[1].summary)
  }

  @Test
  fun `parseThreadList extracts Discuz X3_5 homepage tabs-box and nested list cards`() {
    val homeHtml = """
      <html><head><title>恩山无线论坛</title></head><body>
      <div id="tabs-box" class="swiper-container listbox cl">
        <div class="swiper-wrapper">
          <div class="swiper-slide"><ul>
            <li><a href="forum.php?mod=viewthread&amp;tid=8400001"><span class="mybk">5分钟前</span><span class="mico"></span>最新刷机教程测试</a></li>
          </ul></div>
          <div class="swiper-slide"><ul>
            <li><a href="forum.php?mod=viewthread&amp;tid=8400002"><span class="mybk">18 回复</span><span class="mico"></span>最新回复无线帖子</a></li>
          </ul></div>
          <div class="swiper-slide"><ul>
            <li><a href="forum.php?mod=viewthread&amp;tid=8400003"><span class="mybk">920 人气</span><span class="mnum">1</span>热帖排行榜第一名</a></li>
          </ul></div>
          <div class="swiper-slide"><ul>
            <li><a href="forum.php?mod=viewthread&amp;tid=8400004"><span class="mybk">大神作者</span><span class="mico"></span>精华固件长期维护</a></li>
          </ul></div>
        </div>
      </div>
      </body></html>
    """.trimIndent()

    val (hotPayload, _) = DiscuzHtmlParser.parseThreadList(homeHtml, "https://www.right.com.cn/", com.example.data.model.FeedTab.HOT)
    assertEquals(1, hotPayload.items.size)
    assertEquals("8400003", hotPayload.items[0].tid)
    assertEquals("热帖排行榜第一名", hotPayload.items[0].title)

    val (digestPayload, _) = DiscuzHtmlParser.parseThreadList(homeHtml, "https://www.right.com.cn/", com.example.data.model.FeedTab.DIGEST)
    assertEquals("8400004", digestPayload.items[0].tid)
    assertEquals("大神作者", digestPayload.items[0].author)

    val boardHtml = """
      <html><head><title>OPENWRT专版 - 恩山无线论坛</title></head><body>
      <div class="threadlist cl">
        <ul>
          <li class="list_top">
            <a href="forum.php?mod=viewthread&amp;tid=1001"><span class="micon">置顶</span><em>[公告] 版规必看</em></a>
          </li>
          <li class="list">
            <div class="threadlist_top cl">
              <a href="home.php?mod=space&amp;uid=42" class="mimg"><img src="av.jpg"></a>
              <div class="muser">
                <h3><a href="home.php?mod=space&amp;uid=42" class="mmc">路由器玩家</a></h3>
                <span class="mtime">2026-12-27 11:30</span>
              </div>
            </div>
            <a href="forum.php?mod=viewthread&amp;tid=2002&amp;extra=page%3D1">
              <div class="threadlist_tit cl">
                <span class="micon digest">精华</span>
                <em>Xiaomi AX3000T OpenWrt 完整固件</em>
              </div>
            </a>
            <div class="threadlist_imgs cl"><ul><li><img src="pic1.jpg" class="vm"></li></ul></div>
            <div class="threadlist_foot cl">
              <ul>
                <li class="mr"><a href="forum.php?mod=forumdisplay&amp;fid=72">#OPENWRT专版</a></li>
                <li><i class="dm-eye-fill"></i>3500</li>
                <li><i class="dm-chat-s-fill"></i>86</li>
              </ul>
            </div>
          </li>
        </ul>
      </div>
      </body></html>
    """.trimIndent()

    val (boardPayload, challenge) = DiscuzHtmlParser.parseThreadList(boardHtml, "https://www.right.com.cn/forum/forum.php?mod=forumdisplay&fid=72")
    assertFalse(challenge)
    assertEquals(2, boardPayload.items.size)
    assertTrue(boardPayload.items[0].isPinned)
    assertEquals("[公告] 版规必看", boardPayload.items[0].title)
    val item = boardPayload.items[1]
    assertEquals("2002", item.tid)
    assertEquals("Xiaomi AX3000T OpenWrt 完整固件", item.title)
    assertEquals("路由器玩家", item.author)
    assertEquals("2026-12-27 11:30", item.timeText)
    assertEquals("OPENWRT专版", item.boardName)
    assertEquals("86", item.replies)
    assertTrue(item.isDigest)
    assertTrue(item.hasImage)
  }

  @Test
  fun `parseThreadDetail extracts nested divs and X3_5 external img_one and post_attlist`() {
    val html = """
      <html><head><title>测试帖子详情 - 恩山无线论坛</title></head><body>
      <div class="postlist">
        <div class="plc cl" id="pid9001">
          <span class="avatar"><img src="https://www.right.com.cn/forum/uc_server/avatar.php?uid=42&amp;size=small" /></span>
          <div class="display pi">
            <ul class="authi">
              <li class="grey"><em>楼主</em><b><a href="home.php?mod=space&amp;uid=42" class="blue">开发者A</a></b></li>
              <li class="grey rela">2026-12-27 12:00</li>
            </ul>
            <div class="message">
              <div class="quote">这里是嵌套的div提示</div>
              这是提示块之后的真实正文内容，不应该被截断。
            </div>
            <ul class="img_one"><li><img src="https://www.right.com.cn/forum/data/attachment/forum/demo.jpg"></li></ul>
            <ul class="post_attlist"><li><a href="forum.php?mod=attachment&amp;aid=555">openwrt-sysupgrade.bin</a></li></ul>
          </div>
        </div>
      </div>
      </body></html>
    """.trimIndent()

    val (detail, isChallenge) = DiscuzHtmlParser.parseThreadDetail(
      html = html,
      tid = "2002",
      baseUrl = "https://www.right.com.cn/forum/forum.php?mod=viewthread&tid=2002",
      isOnlyAuthor = false,
    )
    assertFalse(isChallenge)
    assertEquals(1, detail.posts.size)
    val op = detail.posts[0]
    assertEquals("楼主", op.floorLabel)
    assertEquals("开发者A", op.author)
    assertTrue(op.avatarUrl.contains("avatar.php?uid=42"))
    assertTrue(op.blocks.any { it is com.example.data.model.PostBlock.Paragraph && it.text.contains("真实正文内容") })
    assertTrue(op.blocks.any { it is com.example.data.model.PostBlock.Image && it.url.endsWith("demo.jpg") })
    assertTrue(op.blocks.any { it is com.example.data.model.PostBlock.Attachment && it.name == "openwrt-sysupgrade.bin" })
  }

  @Test
  fun `parseThreadDetail preserves OP and reply line breaks lists blockcode quotes and strips tooltips`() {
    val html = """
      <html><head><title>格式排版测试 - 恩山无线论坛</title></head><body>
      <div class="postlist">
        <div class="plc cl" id="pid10001">
          <div class="display pi">
            <ul class="authi">
              <li class="grey"><em>楼主</em><b><a href="home.php?mod=space&amp;uid=7" class="blue">固件作者</a></b></li>
              <li class="grey rela">2026-12-27 14:00</li>
            </ul>
            <div class="message" id="postmessage_10001">
              <i class="pstatus"> 本帖最后由 固件作者 于 2026-12-27 14:05 编辑 </i><br />
              第一行说明 &amp; 注意事项<br />
              第二行说明<br /><br />
              <p>段落一：支持 <code>opkg update</code> 行内命令。</p>
              <p>段落二：包含多行列表：</p>
              <ol>
                <li>刷入底包</li>
                <li>重启路由</li>
              </ol>
              <table><tr><td>型号</td><td>MT7981</td></tr><tr><td>内存</td><td>512MB</td></tr></table>
              <div class="blockcode"><div id="code_abc"><ol><li>uci set network.lan.ipaddr='192.168.6.1'</li><li>    uci commit network</li></ol></div><em>复制代码</em></div>
              <ignore_js_op>
                <img src="static/image/common/none.gif" zoomfile="https://www.right.com.cn/forum/data/attachment/forum/screen.png" />
                <div class="tip tip_4 aimg_tip"><div class="xs0"><p>screen.png (88 KB, 下载次数: 12)</p><p>下载附件 保存到相册</p></div></div>
              </ignore_js_op>
              <div class="showhide"><h4>本帖隐藏的内容</h4>隐藏教程第一行<br />隐藏教程第二行</div>
              <div class="locked">游客，如果您要查看本帖隐藏内容请回复</div>
            </div>
          </div>
        </div>
        <div class="plc cl" id="pid10002">
          <div class="display pi">
            <ul class="authi">
              <li class="grey"><em>沙发</em><b><a href="home.php?mod=space&amp;uid=8" class="blue">回帖坛友</a></b></li>
              <li class="grey rela">2026-12-27 14:10</li>
            </ul>
            <div class="message" id="postmessage_10002">
              <div class="quote"><blockquote><font size="2"><a href="forum.php?mod=redirect"><font color="#999999">固件作者 发表于 2026-12-27 14:00</font></a></font><br />
              引用第一行<br />
              引用第二行</blockquote></div>
              回复第一行<br />
              回复第二行
            </div>
          </div>
        </div>
      </div>
      </body></html>
    """.trimIndent()

    val (detail, isChallenge) = DiscuzHtmlParser.parseThreadDetail(
      html = html,
      tid = "8888",
      baseUrl = "https://www.right.com.cn/forum/forum.php?mod=viewthread&tid=8888",
      isOnlyAuthor = false,
    )
    assertFalse(isChallenge)
    assertEquals(2, detail.posts.size)

    val opBlocks = detail.posts[0].blocks
    val opText = opBlocks.filterIsInstance<com.example.data.model.PostBlock.Paragraph>()
      .joinToString("\n\n") { it.text }
    assertTrue("Should preserve line break after 第一行说明", opText.contains("第一行说明 & 注意事项\n第二行说明"))
    assertTrue("Should keep inline code backticks", opText.contains("`opkg update`"))
    assertTrue("Should preserve ordered list lines", opText.contains("1. 刷入底包\n2. 重启路由"))
    assertTrue("Should preserve table row breaks and columns", opText.contains("型号 | MT7981\n内存 | 512MB"))
    assertTrue("Should unwrap unlocked showhide with line breaks", opText.contains("隐藏教程第一行\n隐藏教程第二行"))
    assertFalse("Should strip Discuz attachment tip menu clutter", opText.contains("保存到相册"))

    val codeBlock = opBlocks.filterIsInstance<com.example.data.model.PostBlock.Code>().firstOrNull()
    assertTrue("Should extract blockcode with indentation & line breaks", codeBlock != null && codeBlock.content.contains("uci set network.lan.ipaddr='192.168.6.1'\n    uci commit network"))
    assertFalse("Should strip 复制代码 suffix", codeBlock?.content?.contains("复制代码") == true)

    assertTrue(opBlocks.any { it is com.example.data.model.PostBlock.Image && it.url.endsWith("screen.png") })
    assertTrue(opBlocks.any { it is com.example.data.model.PostBlock.Notice && it.text.contains("请回复") })

    val replyBlocks = detail.posts[1].blocks
    val quoteBlock = replyBlocks.filterIsInstance<com.example.data.model.PostBlock.Quote>().firstOrNull()
    assertTrue("Should split quote author", quoteBlock != null && quoteBlock.author.contains("固件作者 发表于"))
    assertTrue("Should preserve multi-line quote body", quoteBlock != null && quoteBlock.text == "引用第一行\n引用第二行")
    val replyPara = replyBlocks.filterIsInstance<com.example.data.model.PostBlock.Paragraph>().firstOrNull()
    assertTrue("Should preserve reply line breaks", replyPara != null && replyPara.text == "回复第一行\n回复第二行")
  }

  @Test
  fun `board order in Room DAO and parsers strictly matches webpage sequence instead of alphabetical`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = db.forumDao()
      // Notice names & groups intentionally NOT in alphabetical order (Z group before A group, 小米 before OpenWrt)
      val entities = listOf(
        com.example.data.local.ForumBoardEntity(fid = "160", url = "u1", name = "小米路由", groupName = "桌面硬件区", sortOrder = 0),
        com.example.data.local.ForumBoardEntity(fid = "72", url = "u2", name = "OpenWrt 专版", groupName = "桌面硬件区", sortOrder = 1),
        com.example.data.local.ForumBoardEntity(fid = "99", url = "u3", name = "A固件讨论", groupName = "软件开发区", sortOrder = 2),
      )
      dao.replaceBoards(entities)
      val observed = dao.observeBoards().first()
      assertEquals(listOf("160", "72", "99"), observed.map { it.fid })
    } finally {
      db.close()
    }

    val htmlWithHashtagFirst = """
      <html><body>
        <div class="threadlist_foot"><li class="mr"><a href="forum.php?mod=forumdisplay&amp;fid=72">#OPENWRT专版</a></li></div>
        <div class="subforumshow cl"><h2><a href="javascript:;">硬件相关板块</a></h2></div>
        <div class="sub-forum cl">
          <ul>
            <li><a href="forum.php?mod=forumdisplay&amp;fid=160" class="murl"><p class="mtit">小米路由器</p></a></li>
            <li><a href="forum.php?mod=forumdisplay&amp;fid=72" class="murl"><p class="mtit">OPENWRT专版</p></a></li>
          </ul>
        </div>
        <div class="subforumshow cl"><h2><a href="javascript:;">软件相关板块</a></h2></div>
        <div class="sub-forum cl">
          <ul>
            <li><a href="forum.php?mod=forumdisplay&amp;fid=74" class="murl"><p class="mtit">Padavan</p></a></li>
          </ul>
        </div>
      </body></html>
    """.trimIndent()
    val (parsedBoards, _) = DiscuzHtmlParser.parseBoards(htmlWithHashtagFirst, "https://www.right.com.cn/")
    assertEquals(listOf("160", "72", "74"), parsedBoards.map { it.fid })
    assertEquals(listOf("硬件相关板块", "硬件相关板块", "软件相关板块"), parsedBoards.map { it.groupName })
    assertEquals(listOf(0, 1, 2), parsedBoards.map { it.sortOrder })

    val json = """
      {
        "Variables": {
          "catlist": [
            { "fid": "2", "name": "第二分类其实在前面", "forums": ["200"] },
            { "fid": "1", "name": "A分类在后面", "forums": ["100", "101"] }
          ],
          "forumlist": [
            { "fid": "101", "name": "子版101" },
            { "fid": "100", "name": "子版100" },
            { "fid": "200", "name": "子版200" }
          ]
        }
      }
    """.trimIndent()
    val jsonBoards = DiscuzHtmlParser.parseBoardsJson(json)
    assertEquals(listOf("200", "100", "101"), jsonBoards.map { it.fid })
  }

  @Test
  fun `parseBoardStats separates total posts and today new posts cleanly`() {
    val stats1 = com.example.ui.screens.parseBoardStats("帖数: 167万 今日: 20")
    assertEquals(2, stats1.size)
    assertEquals("总帖 167万", stats1[0].label)
    assertFalse(stats1[0].isToday)
    assertEquals("今日 +20", stats1[1].label)
    assertTrue(stats1[1].isToday && stats1[1].hasPositiveValue)

    val statsGlued = com.example.ui.screens.parseBoardStats("帖数: 24万今日: 0")
    assertEquals(2, statsGlued.size)
    assertEquals("总帖 24万", statsGlued[0].label)
    assertEquals("今日 0", statsGlued[1].label)
    assertTrue(statsGlued[1].isToday && !statsGlued[1].hasPositiveValue)

    val statsApi = com.example.ui.screens.parseBoardStats("今日 12 · 主题 3400")
    assertEquals(2, statsApi.size)
    assertEquals("主题 3400", statsApi[0].label)
    assertEquals("今日 +12", statsApi[1].label)
  }

  @Test
  fun `parseThreadList extracts board quick filters and topic typeid chips`() {
    val html = """
      <html><head><title>OpenWrt 纯净硬路由固件与编译专区 - 恩山无线论坛</title></head><body>
      <div class="forumdisplay_nav">
        <a href="forum.php?mod=forumdisplay&amp;fid=72">全部</a>
        <a href="forum.php?mod=forumdisplay&amp;fid=72&amp;filter=lastpost&amp;orderby=lastpost">最新</a>
        <a href="forum.php?mod=forumdisplay&amp;fid=72&amp;filter=heat&amp;orderby=heats">热门</a>
        <a href="forum.php?mod=forumdisplay&amp;fid=72&amp;filter=reply&amp;orderby=replies">热帖</a>
        <a href="forum.php?mod=forumdisplay&amp;fid=72&amp;filter=digest&amp;digest=1">精华</a>
      </div>
      <ul id="thread_types" class="ttp bm cl">
        <li><a href="forum.php?mod=forumdisplay&amp;fid=72&amp;filter=typeid&amp;typeid=12">固件分享<span>88</span></a></li>
        <li><a href="forum.php?mod=forumdisplay&amp;fid=72&amp;filter=typeid&amp;typeid=15">求助问答<span>41</span></a></li>
      </ul>
      <div class="threadlist cl">
        <ul>
          <li class="list">
            <a href="forum.php?mod=viewthread&amp;tid=5001"><div class="threadlist_tit"><em>求推荐86型ap面板</em></div></a>
          </li>
        </ul>
      </div>
      </body></html>
    """.trimIndent()

    val (payload, isChallenge) = DiscuzHtmlParser.parseThreadList(
      html,
      "https://www.right.com.cn/forum/forum.php?mod=forumdisplay&fid=72&page=1",
    )
    assertFalse(isChallenge)
    assertEquals(
      listOf("全部", "最新", "热门", "热帖", "精华", "固件分享", "求助问答"),
      payload.filterTabs.map { it.label },
    )
    assertEquals("all", payload.filterTabs[0].id)
    assertTrue(payload.filterTabs[4].filterUrl.contains("filter=digest"))
    assertEquals("type_12", payload.filterTabs[5].id)

    val paged = com.example.data.remote.DiscuzUrls.withPage(payload.filterTabs[4].filterUrl, 3)
    assertTrue(paged.contains("filter=digest"))
    assertTrue(paged.contains("page=3"))
  }
}
