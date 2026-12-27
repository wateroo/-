package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.DiscuzHtmlParser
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
}
