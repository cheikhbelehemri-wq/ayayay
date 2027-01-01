package com.example.parser

import com.example.data.db.ActivityEntity
import com.example.data.db.GenericRowEntity
import java.io.InputStream
import org.jsoup.Jsoup

/**
 * Universal streaming parser for all remaining Instagram export HTML pages:
 * ads_information, apps_and_websites_off_of_instagram, logged_information, personal_information,
 * preferences, security_and_login_information, and your_instagram_activity (likes, comments, saved,
 * story_interactions, media html, edits, gifts, instants, monetization, reports, shopping, ai_conversations).
 */
object ActivityParser {

    fun categoryForPath(relativePath: String): String {
        val lower = relativePath.lowercase()
        return when {
            // Saved
            lower.contains("/saved/saved_posts") -> "saved_post"
            lower.contains("/saved/saved_music") -> "saved_music"
            // Likes & Comments
            lower.contains("/likes/liked_comments") -> "like_comment"
            lower.contains("/likes/") -> "like"
            lower.contains("/comments/") -> "comment"
            // Story interactions
            lower.contains("/story_interactions/stories_viewed") -> "story_view"
            lower.contains("/story_interactions/story_likes") -> "story_like"
            lower.contains("/story_interactions/polls") -> "story_poll"
            lower.contains("/story_interactions/questions") -> "story_question"
            lower.contains("/story_interactions/quizzes") -> "story_quiz"
            lower.contains("/story_interactions/emoji_story_reactions") -> "story_emoji"
            lower.contains("/story_interactions/emoji_sliders") -> "story_slider"
            lower.contains("/story_interactions/story_reaction_sticker") -> "story_sticker"
            lower.contains("/story_interactions/") -> "story_other"
            // Searches & Links
            lower.contains("/recent_searches/profile_searches") -> "search_profile"
            lower.contains("/recent_searches/word_or_phrase_searches") -> "search_word"
            lower.contains("/recent_searches/") -> "search_recent"
            lower.contains("/link_history/") -> "link_history"
            // Security & Login
            lower.contains("/login_activity") -> "login"
            lower.contains("/logout_activity") -> "logout"
            lower.contains("/profile_activity") -> "profile_activity"
            lower.contains("/profile_privacy_changes") -> "privacy_change"
            lower.contains("/profile_status_changes") -> "status_change"
            lower.contains("/last_known_location") -> "location"
            lower.contains("/signup_details") -> "signup"
            lower.contains("/security_and_login_information/") -> "security"
            // Profile / Personal Info
            lower.contains("/profile_changes") -> "profile_change"
            lower.contains("/notes.html") -> "note"
            lower.contains("/note_and_repost_interactions") -> "note_interaction"
            lower.contains("/instagram_friend_map") -> "friend_map"
            lower.contains("/personal_information/") -> "personal_info"
            // Media HTML indexes
            lower.contains("/your_instagram_activity/media/reposts") -> "repost"
            lower.contains("/your_instagram_activity/media/stories") -> "story_meta"
            lower.contains("/your_instagram_activity/media/other_content") -> "media_other"
            lower.contains("/your_instagram_activity/media/recently_deleted") -> "media_deleted"
            // Ads
            lower.contains("/ads_clicked") -> "ad_clicked"
            lower.contains("/ads_viewed") -> "ad_viewed"
            lower.contains("/posts_viewed") -> "post_viewed"
            lower.contains("/videos_watched") -> "video_watched"
            lower.contains("/advertisers_using_your_activity") -> "advertiser"
            lower.contains("/ads_information/") -> "ad_preference"
            // Insights
            lower.contains("/past_instagram_insights/") -> "insight"
            // Preferences & Off-Meta
            lower.contains("/preferences/") -> "preference"
            lower.contains("/apps_and_websites_off_of_instagram/") -> "off_meta"
            // Misc Instagram activity
            lower.contains("/messages/ai_conversations") -> "ai_chat"
            lower.contains("/messages/chats.html") || lower.contains("_chats.html") -> "chat_index"
            lower.contains("/avatars_store/") -> "avatar_item"
            lower.contains("/gifts/") -> "gift"
            lower.contains("/instants/") -> "instant"
            lower.contains("/monetization/") -> "monetization"
            lower.contains("/reports/") -> "report"
            lower.contains("/shopping/") -> "shopping"
            lower.contains("/edits/") -> "edit"
            else -> "other"
        }
    }

    suspend fun parseStream(
        inputStream: InputStream,
        relativePath: String,
        category: String,
        isCancelled: () -> Boolean = { false },
        onActivityBatch: suspend (List<ActivityEntity>) -> Unit,
        onGenericBatch: suspend (List<GenericRowEntity>) -> Unit = {}
    ): Int {
        val activities = ArrayList<ActivityEntity>(200)
        val genericRows = ArrayList<GenericRowEntity>(100)
        var total = 0
        var pageHeading = relativePath.substringAfterLast('/')

        val result = HtmlBlockStreamer.streamBlocks(
            inputStream = inputStream,
            isCancelled = isCancelled,
            onHeader = { title, h1 ->
                val h = h1.ifBlank { title }
                if (h.isNotBlank()) pageHeading = h
            }
        ) { blockHtml, _ ->
            // If the structured parser cannot read this block, fall back to generic extraction
            // for THAT block, so nothing is lost even when other blocks were parsed fine.
            val entity = parseBlock(blockHtml, relativePath, category, pageHeading)
                ?: parseBlockFallback(blockHtml, relativePath, category, pageHeading)
            if (entity != null) {
                activities.add(entity)
                total++
                if (category == "other") {
                    genericRows.add(
                        GenericRowEntity(
                            sourceFile = relativePath,
                            heading = pageHeading,
                            rowText = listOf(entity.title, entity.subtitle, entity.url)
                                .filter { it.isNotBlank() }.joinToString(" • "),
                            timestamp = entity.timestamp
                        )
                    )
                }
                if (activities.size >= 200) {
                    onActivityBatch(activities.toList())
                    activities.clear()
                }
                if (genericRows.size >= 100) {
                    onGenericBatch(genericRows.toList())
                    genericRows.clear()
                }
            }
        }

        if (activities.isNotEmpty()) {
            onActivityBatch(activities.toList())
        }
        if (genericRows.isNotEmpty()) {
            onGenericBatch(genericRows.toList())
        }

        // Fallback if the HTML had no _a6-g blocks at all (handled separately by GenericHtmlParser in ExportScanner)
        return if (result.blockCount == 0 && total == 0) 0 else total
    }

    private const val INSTAGRAM_SEARCH_URL = "https://www.instagram.com/explore/search/keyword/?q="

    /**
     * Saved music rows carry only Title and Artist (no link in the export).
     * Build an Instagram search link for them so the same "re-save" queue works for music.
     */
    fun resaveUrl(category: String, title: String, subtitle: String, url: String): String {
        val trimmed = url.trim()
        if (trimmed.startsWith("http")) return trimmed
        if (category != "saved_music") return trimmed
        val query = listOf(title, subtitle)
            .map { it.replace(Regex("""^(Title|Artist)\s*[:\-•]\s*""", RegexOption.IGNORE_CASE), "").trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
        if (query.isBlank()) return ""
        return INSTAGRAM_SEARCH_URL + java.net.URLEncoder.encode(query, "UTF-8").replace("+", "%20")
    }

    fun parseBlock(
        blockHtml: String,
        sourceFile: String,
        category: String,
        pageHeading: String
    ): ActivityEntity? {
        val doc = Jsoup.parseBodyFragment(blockHtml)

        val h2Text = doc.selectFirst("h2")?.text()?.let { TextEncodingUtils.cleanText(it) }.orEmpty()
        val firstLink = doc.selectFirst("a[href]")
        val url = firstLink?.attr("href").orEmpty().trim()
        val linkText = firstLink?.text()?.let { TextEncodingUtils.cleanText(it) }.orEmpty()

        val timeText = doc.selectFirst("div._a6-o")?.text()
        var timestamp = ArabicDateParser.parseToEpochMillis(timeText)

        // Check table rows inside the block (very common in comments, ads, security, profile, insights)
        val tablePairs = mutableListOf<String>()
        doc.select("tr").forEach { tr ->
            val cells = tr.select("td, th").map { TextEncodingUtils.cleanText(it.text()) }
                .filter { it.isNotBlank() }
            if (cells.isNotEmpty()) {
                val joined = cells.joinToString(": ")
                tablePairs.add(joined)
                if (timestamp == 0L && cells.size >= 2) {
                    val ts = ArabicDateParser.parseToEpochMillis(cells.last())
                    if (ts > 0L) timestamp = ts
                }
            }
        }

        // Gather concise leaf texts from ._a6-p
        val leafTexts = mutableListOf<String>()
        if (tablePairs.isEmpty()) {
            doc.select("div._a6-p div").forEach { div ->
                val hasBlockChild = div.children().any { it.tagName() == "div" || it.tagName() == "table" }
                if (!hasBlockChild) {
                    val t = TextEncodingUtils.cleanText(div.text())
                    if (t.isNotBlank()) {
                        if (timestamp == 0L) {
                            val ts = ArabicDateParser.parseToEpochMillis(t)
                            if (ts > 0L && t.length < 45) {
                                timestamp = ts
                            }
                        }
                        if (t != url && t != h2Text) {
                            leafTexts.add(t)
                        }
                    }
                }
            }
        }

        val cleanLeaf = leafTexts.distinct().filter { it.isNotBlank() }
        val title = when {
            h2Text.isNotBlank() -> h2Text
            linkText.isNotBlank() && !linkText.startsWith("http") -> linkText
            tablePairs.isNotEmpty() -> tablePairs.first().take(180)
            cleanLeaf.isNotEmpty() -> cleanLeaf.first().take(180)
            url.isNotBlank() -> url.take(120)
            else -> ""
        }

        if (title.isBlank()) return null

        val subtitleParts = when {
            tablePairs.isNotEmpty() -> tablePairs.drop(if (h2Text.isBlank()) 1 else 0).take(10)
            else -> cleanLeaf.filter { it != title }.take(8)
        }
        val subtitle = subtitleParts.joinToString(" • ").take(800)

        val finalTitle = title.ifBlank { pageHeading }
        return ActivityEntity(
            category = category,
            title = finalTitle,
            subtitle = subtitle,
            url = resaveUrl(category, finalTitle, subtitle, url),
            sourceFile = sourceFile,
            timestamp = timestamp
        )
    }

    /**
     * Generic extraction from one `_a6-g` block: table rows, list items or plain text.
     * Used when [parseBlock] returned null, so partially understood pages keep all rows.
     */
    fun parseBlockFallback(
        blockHtml: String,
        sourceFile: String,
        category: String,
        pageHeading: String
    ): ActivityEntity? {
        val doc = Jsoup.parseBodyFragment(blockHtml)
        val url = doc.selectFirst("a[href]")?.attr("href").orEmpty().trim()
        val timeText = doc.selectFirst("div._a6-o")?.text()
        var timestamp = ArabicDateParser.parseToEpochMillis(timeText)

        val pieces = mutableListOf<String>()
        doc.select("tr").forEach { tr ->
            val cells = tr.select("td, th").map { TextEncodingUtils.cleanText(it.text()) }
                .filter { it.isNotBlank() }
            if (cells.isNotEmpty()) pieces.add(cells.joinToString(": "))
        }
        if (pieces.isEmpty()) {
            doc.select("li, p").forEach { el ->
                val t = TextEncodingUtils.cleanText(el.text())
                if (t.isNotBlank()) pieces.add(t)
            }
        }
        if (pieces.isEmpty()) {
            val t = TextEncodingUtils.cleanText(doc.text())
            if (t.isNotBlank()) pieces.add(t)
        }
        if (pieces.isEmpty()) return null
        if (timestamp == 0L) {
            timestamp = pieces.asReversed().firstNotNullOfOrNull { p ->
                ArabicDateParser.parseToEpochMillis(p).takeIf { it > 0L }
            } ?: 0L
        }
        val fallbackTitle = pieces.first().take(180)
        val fallbackSubtitle = pieces.drop(1).joinToString(" • ").take(800).ifBlank { pageHeading }
        return ActivityEntity(
            category = category,
            title = fallbackTitle,
            subtitle = fallbackSubtitle,
            url = resaveUrl(category, fallbackTitle, fallbackSubtitle, url),
            sourceFile = sourceFile,
            timestamp = timestamp
        )
    }
}
