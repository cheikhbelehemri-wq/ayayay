package com.example

import com.example.data.db.FollowerEntity
import com.example.parser.FollowersParser
import java.io.ByteArrayInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowerPagesParserTest {

    private fun tableCard(name: String, username: String, date: String): String =
        """<div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_3-95 _a6-p"><div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_a6-p"><table style="table-layout: fixed;"><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">$name</td></tr><tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">$username</td></tr></table></div></div></div><div class="_3-94 _a6-o">$date</div></div>"""

    private fun page(vararg cards: String): String =
        "<html><body><h1>قائمة</h1><main class=\"_a706\">${cards.joinToString("\n")}</main></body></html>"

    private suspend fun parse(html: String, path: String): List<FollowerEntity> {
        val kind = FollowersParser.kindForPath("connections/followers_and_following/$path")
        val out = mutableListOf<FollowerEntity>()
        FollowersParser.parseStream(
            inputStream = ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)),
            kind = kind ?: error("kind not found for $path")
        ) { out.addAll(it) }
        return out
    }

    @Test
    fun `all five follower pages in close friends table format are parsed`() = runBlocking {
        val cases = listOf(
            "recent_follow_requests.html" to "recent_request",
            "pending_follow_requests.html" to "pending",
            "blocked_profiles.html" to "blocked",
            "recently_unfollowed_profiles.html" to "unfollowed",
            "restricted_profiles.html" to "restricted"
        )
        for ((file, expectedKind) in cases) {
            val html = page(
                tableCard("اسم أول", "first_user", "ديسمبر ٢٨, ٢٠٢٦ ٥:٥٢ م"),
                tableCard("Second Name", "second.user", "أكتوبر ٣, ٢٠٢٦ ١٠:٠٥ ص")
            )
            val items = parse(html, file)
            assertEquals("$file count", 2, items.size)
            assertEquals("$file kind", expectedKind, items[0].kind)
            assertEquals("$file username", "first_user", items[0].username)
            assertEquals("$file display", "اسم أول", items[0].displayName)
            assertTrue("$file date", items[0].timestamp > 0L)
            assertEquals("second.user", items[1].username)
            assertTrue("$file date 2", items[1].timestamp > 0L)
        }
    }

    @Test
    fun `single level table block without nested _a6-g is parsed`() = runBlocking {
        val html = page(
            """<div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><div class="_a6-p"><table><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">Øø Amel</td></tr><tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">amel.ai31</td></tr></table></div><div class="_3-94 _a6-o">‏ديسمبر ٢٧, ٢٠٢٦ ٩:٣٠ م‎</div></div>"""
        )
        val items = parse(html, "pending_follow_requests.html")
        assertEquals(1, items.size)
        assertEquals("amel.ai31", items[0].username)
        assertEquals("Øø Amel", items[0].displayName)
        assertTrue(items[0].timestamp > 0L)
    }

    @Test
    fun `english labels four cells per row and username URL are parsed`() = runBlocking {
        val html = page(
            """<div class="_a6-g"><table>
                <tr><td>Name</td><td>Some Name</td><td>Username</td><td>https://www.instagram.com/_u/url_user</td></tr>
              </table><div class="_a6-o">Dec 28, 2026 5:52 pm</div></div>"""
        )
        val items = parse(html, "blocked_profiles.html")
        assertEquals(1, items.size)
        assertEquals("url_user", items[0].username)
        assertEquals("Some Name", items[0].displayName)
        assertTrue(items[0].timestamp > 0L)
    }

    @Test
    fun `table with only display name still yields an item`() = runBlocking {
        val html = page(
            """<div class="_a6-g"><div class="_a6-p"><table><tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">marii</td></tr></table></div></div>"""
        )
        val items = parse(html, "restricted_profiles.html")
        assertEquals(1, items.size)
        assertEquals("marii", items[0].username)
    }

    @Test
    fun `pages without _a6-g blocks fall back to whole page tables`() = runBlocking {
        // No _a6-g class at all: streaming finds zero blocks, fallback must read the tables.
        val html = """<html><body><h1>Blocked profiles</h1>
            <div class="card"><table>
              <tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">First</td></tr>
              <tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">blocked_one</td></tr>
            </table><div class="_3-94 _a6-o">ديسمبر ٢٨, ٢٠٢٦ ٥:٥٢ م</div></div>
            <div class="card"><table>
              <tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">Second</td></tr>
              <tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">blocked_two</td></tr>
            </table><div class="_3-94 _a6-o">أكتوبر ١, ٢٠٢٦ ١٠:٤٥ م</div></div>
            </body></html>"""
        val items = parse(html, "blocked_profiles.html")
        assertEquals(2, items.size)
        assertEquals(listOf("blocked_one", "blocked_two"), items.map { it.username })
        assertEquals(listOf("First", "Second"), items.map { it.displayName })
        assertTrue(items.all { it.kind == "blocked" && it.timestamp > 0L })
    }

    @Test
    fun `pages without _a6-g blocks fall back to plain profile links`() = runBlocking {
        val html = """<html><body>
            <a href="https://www.instagram.com/_u/linked_one">linked_one</a>
            <a href="https://www.instagram.com/linked_two/">linked_two</a>
            <a href="https://www.instagram.com/explore/">Explore</a>
            <a href="https://help.instagram.com/">Help</a>
            </body></html>"""
        val items = parse(html, "recently_unfollowed_profiles.html")
        assertEquals(listOf("linked_one", "linked_two"), items.map { it.username })
        assertTrue(items.all { it.kind == "unfollowed" })
    }

    @Test
    fun `empty follower page stays empty`() = runBlocking {
        val items = parse("<html><body><h1>Empty</h1><main class=\"_a706\"></main></body></html>", "restricted_profiles.html")
        assertTrue(items.isEmpty())
    }
}
