package com.example

import com.example.data.remote.DiscuzHtmlParser
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun isChallengePage_flagsRealWafScriptOnly() {
        val realWaf = "<html><script>var a='acw_sc__v2';</script><body>Loading...</body></html>"
        assertTrue(DiscuzHtmlParser.isChallengePage(realWaf))
    }
}
