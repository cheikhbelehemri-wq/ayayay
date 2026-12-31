package com.example.parser

import com.example.data.db.FollowerEntity
import java.io.InputStream
import org.jsoup.Jsoup

/**
 * Parses followers_1.html, following.html, close_friends.html, pending_follow_requests.html,
 * recent_follow_requests.html, recently_unfollowed_profiles.html, blocked_profiles.html,
 * restricted_profiles.html using streaming block parsing.
 */
object FollowersParser {

    fun kindForPath(relativePath: String): String? {
        val lower = relativePath.lowercase()
        return when {
            lower.contains("followers_and_following/followers_") || lower.endsWith("/followers.html") -> "follower"
            lower.contains("followers_and_following/following") -> "following"
            lower.contains("close_friends") -> "close"
            lower.contains("pending_follow_requests") -> "pending"
            lower.contains("recent_follow_requests") -> "recent_request"
            lower.contains("recently_unfollowed_profiles") -> "unfollowed"
            lower.contains("blocked_profiles") -> "blocked"
            lower.contains("restricted_profiles") -> "restricted"
            else -> null
        }
    }

    suspend fun parseStream(
        inputStream: InputStream,
        kind: String,
        isCancelled: () -> Boolean = { false },
        onBatch: suspend (List<FollowerEntity>) -> Unit
    ): Int {
        val batch = ArrayList<FollowerEntity>(200)
        var total = 0

        HtmlBlockStreamer.streamBlocks(
            inputStream = inputStream,
            isCancelled = isCancelled
        ) { blockHtml, _ ->
            val entity = parseBlock(blockHtml, kind)
            if (entity != null) {
                batch.add(entity)
                total++
                if (batch.size >= 200) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
        }
        return total
    }

    fun parseBlock(blockHtml: String, kind: String): FollowerEntity? {
        val doc = Jsoup.parseBodyFragment(blockHtml)
        val link = doc.selectFirst("a[href]")
        val href = link?.attr("href").orEmpty().trim()
        val linkText = link?.text()?.let { TextEncodingUtils.cleanText(it) }.orEmpty()
        val h2Text = doc.selectFirst("h2")?.text()?.let { TextEncodingUtils.cleanText(it) }.orEmpty()

        val username = when {
            h2Text.isNotBlank() && !h2Text.startsWith("http") -> h2Text
            href.isNotBlank() -> TextEncodingUtils.extractUsernameFromUrl(href)
            linkText.isNotBlank() -> linkText
            else -> ""
        }.removePrefix("@").trim()

        if (username.isBlank()) return null

        val profileUrl = if (href.isNotBlank()) {
            href.replace("/_u/", "/")
        } else {
            "https://www.instagram.com/$username/"
        }

        // Date is usually in the last leaf div inside ._a6-p
        val candidateDate = doc.select("div._a6-p div, div._a6-o")
            .asReversed()
            .firstOrNull { el ->
                el.children().isEmpty() && el.text().isNotBlank() && !el.text().contains("instagram.com")
            }
            ?.text()
            ?: doc.select("div").lastOrNull { it.children().isEmpty() }?.text()

        val timestamp = ArabicDateParser.parseToEpochMillis(candidateDate)

        return FollowerEntity(
            username = username,
            displayName = if (h2Text.isNotBlank() && h2Text != username) h2Text else "",
            profileUrl = profileUrl,
            timestamp = timestamp,
            kind = kind
        )
    }
}
