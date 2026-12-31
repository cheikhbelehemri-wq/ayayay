package com.example

import com.example.data.db.FollowerEntity
import com.example.data.db.MediaPathId
import com.example.parser.ActivityParser
import com.example.parser.ArabicDateParser
import com.example.parser.FollowersParser
import com.example.parser.MediaClassifier
import com.example.parser.MediaLinkResolver
import com.example.parser.MessagesParser
import com.example.parser.TextEncodingUtils
import com.example.parser.ZipExportScanner
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstaVaultParsersTest {

    @Test
    fun `parse Arabic date with Hindi digits bidi marks and AM PM`() {
        val tz = TimeZone.getTimeZone("UTC")
        val amMillis = ArabicDateParser.parseToEpochMillis("\u200Fديسمبر ٢٩, ٢٠٢٦ ٤:١٦ ص\u200E", tz)
        val calAm = Calendar.getInstance(tz).apply { timeInMillis = amMillis }
        assertEquals(2026, calAm.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, calAm.get(Calendar.MONTH))
        assertEquals(29, calAm.get(Calendar.DAY_OF_MONTH))
        assertEquals(4, calAm.get(Calendar.HOUR_OF_DAY))
        assertEquals(16, calAm.get(Calendar.MINUTE))

        val pmMillis = ArabicDateParser.parseToEpochMillis("ديسمبر ٣٠, ٢٠٢٦ ١:٥٠ م", tz)
        val calPm = Calendar.getInstance(tz).apply { timeInMillis = pmMillis }
        assertEquals(13, calPm.get(Calendar.HOUR_OF_DAY))
        assertEquals(50, calPm.get(Calendar.MINUTE))
    }

    @Test
    fun `parse followers_1 and following html formats`() = runTest {
        val followersHtml = """
            <html><body>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
              <div class="_a6-p"><div><div>
                <a target="_blank" href="https://www.instagram.com/alice_dz">alice_dz</a>
              </div><div>ديسمبر ٣٠, ٢٠٢٦ ١:٥٠ م</div></div></div>
            </div>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
              <div class="_a6-p"><div><div>
                <a target="_blank" href="https://www.instagram.com/bob_99">bob_99</a>
              </div><div>نوفمبر ١٥, ٢٠٢٦ ٩:٠٥ ص</div></div></div>
            </div>
            </body></html>
        """.trimIndent()

        val followers = mutableListOf<FollowerEntity>()
        val fCount = FollowersParser.parseStream(
            ByteArrayInputStream(followersHtml.toByteArray(Charsets.UTF_8)),
            kind = "follower"
        ) { followers.addAll(it) }

        assertEquals(2, fCount)
        assertEquals("alice_dz", followers[0].username)
        assertTrue(followers[0].timestamp > 0L)
        assertEquals("bob_99", followers[1].username)

        val followingHtml = """
            <html><body>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
              <h2 class="_3-95 _2pim _a6-h _a6-i">xei5h_friend</h2>
              <div class="_a6-p"><div><div>
                <a target="_blank" href="https://www.instagram.com/_u/xei5h_friend">https://www.instagram.com/_u/xei5h_friend</a>
              </div><div>ديسمبر ٣٠, ٢٠٢٦ ١:٥٠ م</div></div></div>
            </div>
            </body></html>
        """.trimIndent()

        val following = mutableListOf<FollowerEntity>()
        val gCount = FollowersParser.parseStream(
            ByteArrayInputStream(followingHtml.toByteArray(Charsets.UTF_8)),
            kind = "following"
        ) { following.addAll(it) }

        assertEquals(1, gCount)
        assertEquals("xei5h_friend", following[0].username)
        assertFalse(following[0].profileUrl.contains("/_u/"))
    }

    @Test
    fun `parse message thread with verbatim sender reactions system lines audio and reversed order`() = runTest {
        val html = """
            <html><body>
            <h1>Alaa •_ Boudjamaa</h1>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
              <h2 class="_3-95 _2pim _a6-h _a6-i">✖️</h2>
              <div class="_3-95 _a6-p"><div>
                <div></div>
                <div>Liked a message</div>
              </div></div>
              <div class="_3-94 _a6-o">ديسمبر ٢٩, ٢٠٢٦ ٤:١٨ ص</div>
            </div>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
              <h2 class="_3-95 _2pim _a6-h _a6-i">Alaa •_ Boudjamaa</h2>
              <div class="_3-95 _a6-p"><div>
                <div>مرحبا يا صديقي</div>
                <div><audio src="your_instagram_activity/messages/inbox/abc/audio/1028911386543067" controls="1"></audio></div>
                <ul class="_a6-q"><li><span>❤✖️</span></li></ul>
              </div></div>
              <div class="_3-94 _a6-o">ديسمبر ٢٩, ٢٠٢٦ ٤:١٦ ص</div>
            </div>
            <div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder">
              <h2 class="_3-95 _2pim _a6-h _a6-i">✖️</h2>
              <div class="_3-95 _a6-p"><div>
                <div>سلام</div>
                <div><a href="https://www.instagram.com/reel/XYZ123/">reel</a></div>
              </div></div>
              <div class="_3-94 _a6-o">ديسمبر ٢٩, ٢٠٢٦ ٤:١٠ ص</div>
            </div>
            </body></html>
        """.trimIndent()

        val parsed = MessagesParser.parseMessageFile(
            inputStream = ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)),
            threadId = "inbox/abc",
            fileOrder = 1,
            fallbackTitle = "fallback",
            myNames = emptySet()
        )

        assertEquals("Alaa •_ Boudjamaa", parsed.threadTitle)
        assertEquals(3, parsed.messagesOldestFirst.size)
        assertTrue(parsed.hasAudio)

        // Oldest first (reversed!)
        val m0 = parsed.messagesOldestFirst[0]
        assertEquals("✖️", m0.entity.sender)
        assertTrue(m0.entity.isMine)
        assertEquals("share", m0.entity.kind)

        val m1 = parsed.messagesOldestFirst[1]
        assertEquals("Alaa •_ Boudjamaa", m1.entity.sender)
        assertFalse(m1.entity.isMine)
        assertEquals(1, m1.mediaRefs.size)
        assertEquals(1, m1.reactions.size)
        assertEquals("❤", m1.reactions[0].emoji)
        assertEquals("✖️", m1.reactions[0].reactor)

        val m2 = parsed.messagesOldestFirst[2]
        assertEquals("system", m2.entity.kind)
    }

    @Test
    fun `detect extensionless audio files in audio folder`() {
        assertTrue(
            TextEncodingUtils.isAudioFileWithoutExtension(
                "your_instagram_activity/messages/inbox/123/audio/1028911386543067",
                "1028911386543067"
            )
        )
        assertFalse(
            TextEncodingUtils.isAudioFileWithoutExtension(
                "media/posts/photo.jpg",
                "photo.jpg"
            )
        )
    }

    @Test
    fun `stream large saved_posts style HTML with 2000 blocks safely`() = runTest {
        val sb = StringBuilder()
        sb.append("<html><body><h1>Saved Posts</h1>")
        repeat(2000) { i ->
            sb.append(
                """<div class="pam _3-95 _2ph- _a6-g uiBoxWhite noborder"><h2 class="_3-95 _2pim _a6-h _a6-i">author_$i</h2><div class="_a6-p"><div><a href="https://www.instagram.com/p/code_$i/">post $i</a></div><div>ديسمبر ١, ٢٠٢٦ ١٠:٠٠ ص</div></div></div>"""
            )
        }
        sb.append("</body></html>")

        var count = 0
        val parsed = ActivityParser.parseStream(
            inputStream = ByteArrayInputStream(sb.toString().toByteArray(Charsets.UTF_8)),
            relativePath = "your_instagram_activity/saved/saved_posts.html",
            category = "saved_post",
            onActivityBatch = { count += it.size }
        )

        assertEquals(2000, parsed)
        assertEquals(2000, count)
    }

    @Test
    fun `sanitize zip paths block Zip-Slip and strip Instagram wrapper folder`() {
        // Safe path with top-level Meta wrapper directory
        val raw = "instagram-xei5h-2026-12-31-abc123/connections/followers_and_following/followers_1.html"
        val sanitized = ZipExportScanner.sanitizeEntryPath(raw)
        assertEquals(raw, sanitized)
        assertEquals(
            "connections/followers_and_following/followers_1.html",
            ZipExportScanner.stripTopWrapperFolder(sanitized!!)
        )

        // Block Zip-Slip traversal attempts
        assertEquals(null, ZipExportScanner.sanitizeEntryPath("../../etc/passwd"))
        assertEquals(null, ZipExportScanner.sanitizeEntryPath("folder/../secret.txt"))
        assertEquals(null, ZipExportScanner.sanitizeEntryPath("a\\..\\b"))

        // Safe child file check
        val baseDir = File(System.getProperty("java.io.tmpdir"), "instavault_test_base")
        val okFile = ZipExportScanner.safeChildFile(baseDir, "media/posts/img.jpg")
        assertTrue(okFile != null)
        assertEquals(null, ZipExportScanner.safeChildFile(baseDir, "../outside.jpg"))
    }

    @Test
    fun `MediaClassifier accurately classifies real insta_scan paths`() {
        val now = 1767000000000L

        // 1. Template asset Instagram-Logo.png must be skipped from personal gallery
        assertNull(
            MediaClassifier.classify("files/Instagram-Logo.png", "Instagram-Logo.png", now)
        )

        // 2. Audio .mp4 inside inbox/*/audio/ MUST be audio (2,546 real files!)
        val audioMp4 = MediaClassifier.classify(
            "your_instagram_activity/messages/inbox/alaa_123/audio/123456.mp4",
            "123456.mp4",
            now
        )
        assertNotNull(audioMp4)
        assertEquals("audio", audioMp4!!.type)
        assertEquals("message", audioMp4.source)

        // 3. Extensionless audio inside inbox/*/audio/ (40 real files!)
        val extlessAudio = MediaClassifier.classify(
            "your_instagram_activity/messages/inbox/alaa_123/audio/1028911386543067",
            "1028911386543067",
            now
        )
        assertNotNull(extlessAudio)
        assertEquals("audio", extlessAudio!!.type)
        assertFalse(extlessAudio.hasExtension)

        // 4. Extensionless photo inside inbox/*/photos/ (104 real files!)
        val extlessPhoto = MediaClassifier.classify(
            "your_instagram_activity/messages/inbox/alaa_123/photos/9988776655",
            "9988776655",
            now,
            detectedFormat = MediaClassifier.DetectedFormat("jpg", "image/jpeg")
        )
        assertNotNull(extlessPhoto)
        assertEquals("photo", extlessPhoto!!.type)
        assertEquals("message", extlessPhoto.source)
        assertFalse(extlessPhoto.hasExtension)
        assertEquals("9988776655.jpg", MediaClassifier.suggestedExportName("9988776655", false, extlessPhoto.mimeType, extlessPhoto.type))

        // 5. .webp inside messages/photos/ (22 shared stickers) => sticker + message_shared
        val sharedSticker = MediaClassifier.classify(
            "your_instagram_activity/messages/photos/445566.webp",
            "445566.webp",
            now
        )
        assertNotNull(sharedSticker)
        assertEquals("sticker", sharedSticker!!.type)
        assertEquals("message_shared", sharedSticker.source)

        // 6. .webp inside messages/inbox/*/photos/ (19 stickers) => sticker + message
        val inboxSticker = MediaClassifier.classify(
            "your_instagram_activity/messages/inbox/alaa_123/photos/778899.webp",
            "778899.webp",
            now
        )
        assertNotNull(inboxSticker)
        assertEquals("sticker", inboxSticker!!.type)
        assertEquals("message", inboxSticker.source)

        // 7. .webp inside media/stories/ or media/posts/ MUST NOT be sticker!
        val storyWebp = MediaClassifier.classify(
            "media/stories/202612/story_1.webp",
            "story_1.webp",
            now
        )
        assertNotNull(storyWebp)
        assertEquals("photo", storyWebp!!.type)
        assertEquals("story", storyWebp.source)
        assertEquals("202612", storyWebp.monthBucket)

        val postWebp = MediaClassifier.classify(
            "media/posts/202611/post_1.webp",
            "post_1.webp",
            now
        )
        assertNotNull(postWebp)
        assertEquals("photo", postWebp!!.type)
        assertEquals("post", postWebp.source)

        // 8. Magic-byte detection for JPEG, PNG, OGG, WebP
        assertEquals("jpg", MediaClassifier.detectFormatFromHeader(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()))?.ext)
        assertEquals("png", MediaClassifier.detectFormatFromHeader(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))?.ext)
        assertEquals("ogg", MediaClassifier.detectFormatFromHeader("OggS\u0000".toByteArray(Charsets.US_ASCII))?.ext)
        assertEquals("webp", MediaClassifier.detectFormatFromHeader("RIFF1234WEBP".toByteArray(Charsets.US_ASCII))?.ext)

        // 9. AI conversation regex matches real export filenames
        val aiPath = "your_instagram_activity/messages/ai_conversations/threadformailbox2671305516573963_944222591609296.html"
        assertTrue(MediaClassifier.AI_CONVERSATION_REGEX.containsMatchIn(aiPath))
    }

    @Test
    fun `MediaLinkResolver resolves exact folder and shared stickers without cross-thread collision`() {
        val entries = listOf(
            MediaPathId(1L, "your_instagram_activity/messages/inbox/thread_a/photos/dup.jpg"),
            MediaPathId(2L, "your_instagram_activity/messages/inbox/thread_b/photos/dup.jpg"),
            MediaPathId(3L, "your_instagram_activity/messages/photos/shared_sticker.webp"),
            MediaPathId(4L, "your_instagram_activity/messages/inbox/thread_a/audio/unique_voice")
        )
        val resolver = MediaLinkResolver(entries)

        // Same filename in two threads resolves to the CURRENT thread's copy
        assertEquals(1L, resolver.resolve("photos/dup.jpg", "your_instagram_activity/messages/inbox/thread_a"))
        assertEquals(2L, resolver.resolve("photos/dup.jpg", "your_instagram_activity/messages/inbox/thread_b"))

        // Shared messages/photos sticker resolves from any thread
        assertEquals(3L, resolver.resolve("shared_sticker.webp", "your_instagram_activity/messages/inbox/thread_b"))

        // Globally unique filename resolves cleanly
        assertEquals(4L, resolver.resolve("unique_voice", "your_instagram_activity/messages/inbox/other"))

        // Unknown file returns null safely
        assertNull(resolver.resolve("does_not_exist.jpg", "your_instagram_activity/messages/inbox/thread_a"))
    }
}
