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
}
