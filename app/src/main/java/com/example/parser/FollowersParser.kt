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

        // close_friends.html (and similar pages) use a label/value table instead of a link or h2:
        // <tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">Name</td></tr>
        // <tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">username</td></tr>
        val tablePairs = parseTablePairs(doc)
        val tableUsername = tablePairs.firstOrNull { isUsernameLabel(it.first) }?.second.orEmpty()
        val tableDisplayName = tablePairs.firstOrNull { isDisplayNameLabel(it.first) }?.second.orEmpty()

        val username = when {
            tableUsername.isNotBlank() -> tableUsername
            h2Text.isNotBlank() && !h2Text.startsWith("http") -> h2Text
            href.isNotBlank() -> TextEncodingUtils.extractUsernameFromUrl(href)
            linkText.isNotBlank() -> linkText
            else -> ""
        }.removePrefix("@").trim()

        if (username.isBlank()) return null

        val profileUrl = if (href.isNotBlank() && tableUsername.isBlank()) {
            href.replace("/_u/", "/")
        } else {
            "https://www.instagram.com/$username/"
        }

        val rawDisplayName = tableDisplayName.ifBlank { h2Text }
        val displayName = if (rawDisplayName.isNotBlank() && rawDisplayName != username) rawDisplayName else ""

        // Date is usually in div._a6-o (outside the inner table block)
        val candidateDate = doc.selectFirst("div._a6-o")?.text()?.takeIf { it.isNotBlank() }
            ?: doc.select("div._a6-p div, div._a6-o")
                .asReversed()
                .firstOrNull { el ->
                    el.children().isEmpty() && el.text().isNotBlank() && !el.text().contains("instagram.com")
                }
                ?.text()
            ?: doc.select("div").lastOrNull { it.children().isEmpty() }?.text()

        val timestamp = ArabicDateParser.parseToEpochMillis(candidateDate)

        return FollowerEntity(
            username = username,
            displayName = displayName,
            profileUrl = profileUrl,
            timestamp = timestamp,
            kind = kind
        )
    }

    private fun parseTablePairs(doc: org.jsoup.nodes.Document): List<Pair<String, String>> {
        val pairs = ArrayList<Pair<String, String>>()
        for (tr in doc.select("tr")) {
            val cells = tr.select("td, th")
            if (cells.size < 2) continue
            val label = TextEncodingUtils.cleanText(cells[0].text())
            val value = TextEncodingUtils.cleanText(cells[1].text())
            if (label.isNotBlank() && value.isNotBlank()) pairs.add(label to value)
        }
        return pairs
    }

    private fun isUsernameLabel(label: String): Boolean {
        val l = TextEncodingUtils.normalizeForCompare(label)
        return l.contains("اسم المستخدم") || l.contains("اسم الحساب") || l == "username" || l == "user name" || l.contains("username")
    }

    private fun isDisplayNameLabel(label: String): Boolean {
        val l = TextEncodingUtils.normalizeForCompare(label)
        if (isUsernameLabel(label)) return false
        return l == "الاسم" || l == "name" || l == "full name" || l.contains("الاسم") && !l.contains("المستخدم")
    }
}
