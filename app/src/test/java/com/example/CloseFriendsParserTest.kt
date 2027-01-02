package com.example

import com.example.data.db.FollowerEntity
import com.example.parser.FollowersParser
import java.io.ByteArrayInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloseFriendsParserTest {

    @Test
    fun `parse close friends html table format with nested blocks and arabic dates`() = runBlocking {
        val html = """
            <html><head><title>الأصدقاء المقربون</title></head><body>
            <h1>الأصدقاء المقربون</h1>
            <p>الملفات الشخصية التي أضفتها إلى أصدقائك المقربين</p>
            <main class="_a706">
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_3-95 _a6-p"><div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_a6-p"><table style="table-layout: fixed;"><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">𝖒𝖎𝖗𝖆𝖞</td></tr><tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">_kim__miray_</td></tr></table></div></div></div><div class="_3-94 _a6-o">‏ديسمبر ٢٨, ٢٠٢٦ ٥:٥٢ م‎</div></div>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_3-95 _a6-p"><div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_a6-p"><table style="table-layout: fixed;"><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">𝑰𝒛 𝑰𝒔𝒓𝒂𝒂</td></tr><tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">esa81112</td></tr></table></div></div></div><div class="_3-94 _a6-o">‏أكتوبر ٣, ٢٠٢٦ ١٠:٠٥ ص‎</div></div>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_3-95 _a6-p"><div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_a6-p"><table style="table-layout: fixed;"><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">Øø Amel</td></tr><tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">amel.ai31</td></tr></table></div></div></div><div class="_3-94 _a6-o">‏ديسمبر ٢٧, ٢٠٢٦ ٩:٣٠ م‎</div></div>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_3-95 _a6-p"><div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_a6-p"><table style="table-layout: fixed;"><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">☆Elis☆</td></tr><tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">elis_1dk</td></tr></table></div></div></div><div class="_3-94 _a6-o">‏ديسمبر ٢٥, ٢٠٢٦ ٨:١٠ م‎</div></div>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_3-95 _a6-p"><div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_a6-p"><table style="table-layout: fixed;"><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">marii</td></tr><tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">_ol__maria_</td></tr></table></div></div></div><div class="_3-94 _a6-o">‏أكتوبر ١, ٢٠٢٦ ١٠:٤٥ م‎</div></div>
            </main></body></html>
        """.trimIndent()

        val parsed = mutableListOf<FollowerEntity>()
        val kind = FollowersParser.kindForPath("connections/followers_and_following/close_friends.html")
        assertEquals("close", kind)
        val count = FollowersParser.parseStream(
            ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)),
            kind = kind ?: "close"
        ) { parsed.addAll(it) }

        assertEquals(5, count)
        assertEquals(
            listOf("_kim__miray_", "esa81112", "amel.ai31", "elis_1dk", "_ol__maria_"),
            parsed.map { it.username }
        )
        assertEquals("𝖒𝖎𝖗𝖆𝖞", parsed[0].displayName)
        assertEquals("𝑰𝒛 𝑰𝒔𝒓𝒂𝒂", parsed[1].displayName)
        assertEquals("Øø Amel", parsed[2].displayName)
        assertEquals("☆Elis☆", parsed[3].displayName)
        assertEquals("marii", parsed[4].displayName)
        assertTrue(parsed.all { it.kind == "close" })
        assertTrue(parsed.all { it.timestamp > 0L })
        assertTrue(parsed.all { it.profileUrl == "https://www.instagram.com/${it.username}/" })
    }

    @Test
    fun `close friends block with english labels is parsed`() {
        val block = """
            <div class="_a6-g">
              <div class="_a6-p"><table>
                <tr><td class="_a6_q">Name</td><td class="_2piu _a6_r">Some Name</td></tr>
                <tr><td class="_a6_q">Username</td><td class="_2piu _a6_r">some_user</td></tr>
              </table></div>
              <div class="_a6-o">Dec 28, 2026 5:52 pm</div>
            </div>
        """.trimIndent()
        val follower = FollowersParser.parseBlock(block, "close")
        assertEquals("some_user", follower?.username)
        assertEquals("Some Name", follower?.displayName)
        assertTrue((follower?.timestamp ?: 0L) > 0L)
    }
}
