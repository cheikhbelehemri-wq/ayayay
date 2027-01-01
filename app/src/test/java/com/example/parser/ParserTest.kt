package com.example.parser

import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lightweight JVM unit tests for the local parsers (no Android runtime needed).
 */
class ParserTest {

    // ---------- ArabicDateParser ----------

    @Test
    fun arabicDateWithHindiDigitsIsParsed() {
        val ts = ArabicDateParser.parseToEpochMillis("ديسمبر ٢٩, ٢٠٢٦ ٤:١٦ ص", TimeZone.getTimeZone("UTC"))
        assertTrue(ts > 0L)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = ts
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(29, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(4, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(16, cal.get(Calendar.MINUTE))
    }

    @Test
    fun englishDateWithPmIsParsed() {
        val ts = ArabicDateParser.parseToEpochMillis("Dec 30, 2026 1:50 pm", TimeZone.getTimeZone("UTC"))
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = ts
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(13, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(50, cal.get(Calendar.MINUTE))
    }

    @Test
    fun garbageDateReturnsZero() {
        assertEquals(0L, ArabicDateParser.parseToEpochMillis("not a date"))
        assertEquals(0L, ArabicDateParser.parseToEpochMillis(null))
    }

    // ---------- TextEncodingUtils ----------

    @Test
    fun bidiMarksAndIndicDigitsAreCleaned() {
        assertEquals("123", TextEncodingUtils.convertIndicDigitsToLatin("١٢٣"))
        assertEquals("hello", TextEncodingUtils.stripBidi("\u200Fhello\u200E"))
        assertEquals("alice", TextEncodingUtils.extractUsernameFromUrl("https://www.instagram.com/_u/alice/"))
    }

    // ---------- MediaClassifier ----------

    @Test
    fun webpInMessagePhotosIsSticker() {
        val meta = MediaClassifier.classify(
            relPath = "your_instagram_activity/messages/inbox/bob_123/photos/sticker.webp",
            fileName = "sticker.webp",
            modified = 0L
        )
        assertNotNull(meta)
        assertEquals("sticker", meta!!.type)
        assertEquals("message", meta.source)
    }

    @Test
    fun storyPhotoKeepsStorySourceAndMonth() {
        val meta = MediaClassifier.classify(
            relPath = "your_instagram_activity/media/stories/202612/story.jpg",
            fileName = "story.jpg",
            modified = 0L
        )
        assertNotNull(meta)
        assertEquals("photo", meta!!.type)
        assertEquals("story", meta.source)
        assertEquals("202612", meta.monthBucket)
    }

    @Test
    fun extensionlessAudioInAudioFolderIsAudio() {
        val meta = MediaClassifier.classify(
            relPath = "your_instagram_activity/messages/inbox/bob_123/audio/audio_1",
            fileName = "audio_1",
            modified = 0L
        )
        assertNotNull(meta)
        assertEquals("audio", meta!!.type)
        assertFalse(meta.hasExtension)
    }

    @Test
    fun magicBytesDetectJpeg() {
        val header = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val detected = MediaClassifier.detectFormatFromHeader(header, header.size)
        assertEquals("jpg", detected?.ext)
    }

    // ---------- HtmlBlockStreamer ----------

    @Test
    fun streamerSplitsUnderscoreA6gBlocks() = runBlocking {
        val html = """
            <html><body><h1>Followers</h1>
            <div class="_a6-g"><h2>alice</h2></div>
            <div class="_a6-g _other"><h2>bob</h2></div>
            </main></body></html>
        """.trimIndent()
        val blocks = mutableListOf<String>()
        var headerH1 = ""
        HtmlBlockStreamer.streamBlocks(
            inputStream = ByteArrayInputStream(html.toByteArray()),
            isCancelled = { false },
            onHeader = { _, h1 -> headerH1 = h1 },
            onBlock = { block, _ -> blocks.add(block) }
        )
        assertEquals("Followers", headerH1)
        assertEquals(2, blocks.size)
        assertTrue(blocks[0].contains("alice"))
        assertTrue(blocks[1].contains("bob"))
    }

    // ---------- MessagesParser ----------

    @Test
    fun ownMessageIsMineOnlyWithKnownName() {
        val myNames = setOf("me_user")
        assertTrue(MessagesParser.resolveIsMine("me_user", "Alice", myNames))
        // Unknown sender is NOT me
        assertFalse(MessagesParser.resolveIsMine("Bob", "Alice", myNames))
        // Counterpart (thread title) is never me
        assertFalse(MessagesParser.resolveIsMine("Alice", "Alice", myNames))
    }

    @Test
    fun groupChatDoesNotAttributeOthersToMe() {
        val myNames = setOf("me_user")
        assertFalse(MessagesParser.resolveIsMine("Charlie", "Group Chat", myNames))
        assertFalse(MessagesParser.resolveIsMine("Dave", "Group Chat", myNames))
        assertTrue(MessagesParser.resolveIsMine("Me_User", "Group Chat", myNames))
    }

    @Test
    fun legacyFallbackStillWorksWithoutAnyKnownName() {
        // No profile and no custom names: 1:1 heuristic keeps chats readable
        assertTrue(MessagesParser.resolveIsMine("me", "Alice", emptySet()))
        assertFalse(MessagesParser.resolveIsMine("Alice", "Alice", emptySet()))
    }

    @Test
    fun emojiAndReactorAreSplit() {
        val (emoji, reactor) = MessagesParser.splitEmojiAndReactor("❤️Alaa")
        assertEquals("❤️", emoji)
        assertEquals("Alaa", reactor)

        val (emoji2, reactor2) = MessagesParser.splitEmojiAndReactor("❤✖️")
        assertEquals("❤", emoji2)
        assertEquals("✖️", reactor2)
    }

    @Test
    fun messageBlockWithReactionAndMediaIsParsed() {
        val block = """
            <div class="_a6-g">
              <h2>Alice</h2>
              <div class="_a6-o">Dec 29, 2026 4:16 am</div>
              <div class="_a6-p">
                <div><div>Hello there</div></div>
                <ul class="_a6-q"><li><span>❤me_user</span></li></ul>
                <img src="your_instagram_activity/messages/inbox/x/photos/1.jpg">
              </div>
            </div>
        """.trimIndent()
        val parsed = MessagesParser.parseBlock(
            blockHtml = block,
            threadId = "inbox/alice_1",
            threadTitle = "Alice",
            normalizedMyNames = setOf("me_user")
        )
        assertNotNull(parsed)
        val p = parsed!!
        assertEquals("Alice", p.entity.sender)
        assertFalse(p.entity.isMine)
        assertEquals("media", p.entity.kind)
        assertEquals(1, p.reactions.size)
        assertEquals("me_user", p.reactions[0].reactor)
        assertEquals("❤", p.reactions[0].emoji)
        assertEquals(1, p.mediaRefs.size)
    }

    // ---------- FollowersParser ----------

    @Test
    fun followerBlockIsParsed() {
        val block = """
            <div class="_a6-g">
              <h2>alice</h2>
              <a href="https://www.instagram.com/_u/alice">alice</a>
              <div class="_a6-p"><div>Dec 20, 2026</div></div>
            </div>
        """.trimIndent()
        val follower = FollowersParser.parseBlock(block, "follower")
        assertNotNull(follower)
        assertEquals("alice", follower!!.username)
        assertEquals("follower", follower.kind)
        assertEquals("https://www.instagram.com/alice", follower.profileUrl)
    }

    // ---------- ActivityParser + GenericHtmlParser ----------

    @Test
    fun activityCategoriesAreDetected() {
        assertEquals("saved_post", ActivityParser.categoryForPath("your_instagram_activity/saved/saved_posts.html"))
        assertEquals("comment", ActivityParser.categoryForPath("your_instagram_activity/comments/post_comments_1.html"))
        assertEquals("story_view", ActivityParser.categoryForPath("your_instagram_activity/story_interactions/stories_viewed.html"))
        assertEquals("ad_viewed", ActivityParser.categoryForPath("ads_information/advertisers_you've_interacted_with/ads_viewed.html"))
        assertEquals("note", ActivityParser.categoryForPath("your_instagram_activity/notes/notes.html"))
    }

    @Test
    fun savedPostBlockIsParsed() {
        val block = """
            <div class="_a6-g">
              <h2>Some caption</h2>
              <div class="_a6-p"><div><a href="https://www.instagram.com/p/ABC123/">instagram.com/p/ABC123</a></div></div>
            </div>
        """.trimIndent()
        val entity = ActivityParser.parseBlock(
            blockHtml = block,
            sourceFile = "your_instagram_activity/saved/saved_posts.html",
            category = "saved_post",
            pageHeading = "Saved posts"
        )
        assertNotNull(entity)
        assertEquals("Some caption", entity!!.title)
        assertEquals("https://www.instagram.com/p/ABC123/", entity.url)
    }

    @Test
    fun savedMusicBlockGetsSearchLinkForResave() {
        val block = """
            <div class="_a6-g">
              <div class="_a6-p"><table>
                <tr><td>Title</td><td>Some Song</td></tr>
                <tr><td>Artist</td><td>Some Artist</td></tr>
              </table></div>
            </div>
        """.trimIndent()
        val entity = ActivityParser.parseBlock(
            blockHtml = block,
            sourceFile = "your_instagram_activity/saved/saved_music.html",
            category = "saved_music",
            pageHeading = "Saved music"
        )
        assertNotNull(entity)
        assertTrue(entity!!.url.startsWith("https://www.instagram.com/explore/search/keyword/?q="))
        assertTrue(entity.url.contains("Some%20Song"))
        assertTrue(entity.url.contains("Some%20Artist"))
    }

    @Test
    fun activityFallbackHandlesUnstructuredBlock() {
        val block = "<div class=\"_a6-g\"><table><tr><td>Advertiser</td><td>Shop</td></tr></table></div>"
        val entity = ActivityParser.parseBlockFallback(block, "ads.html", "advertiser", "Advertisers")
        assertNotNull(entity)
        assertTrue(entity!!.subtitle.contains("Shop") || entity.title.contains("Shop"))
    }

    @Test
    fun genericFallbackReadsTableRows() {
        val html = """
            <html><body><h1>Notes</h1><table>
            <tr><td>Note text</td><td>Dec 29, 2026</td></tr>
            </table></body></html>
        """.trimIndent()
        val (activities, rows) = GenericHtmlParser.parseFallback(
            inputStream = ByteArrayInputStream(html.toByteArray()),
            relativePath = "your_instagram_activity/notes/notes.html",
            category = "note"
        )
        assertEquals(1, activities.size)
        assertEquals(1, rows.size)
        assertEquals("Notes", rows[0].heading)
    }
}
