package com.example.parser

import com.example.data.db.FollowerEntity
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * Parses followers_1.html, following.html, close_friends.html, pending_follow_requests.html,
 * recent_follow_requests.html, recently_unfollowed_profiles.html, blocked_profiles.html,
 * restricted_profiles.html using streaming block parsing, with a whole-page fallback for
 * pages that use a different card markup (tables, links, plain names).
 */
object FollowersParser {

    private const val MAX_FALLBACK_CAPTURE_BYTES = 8 * 1024 * 1024
    private val USERNAME_REGEX = Regex("^@?[A-Za-z0-9_][A-Za-z0-9._]{0,29}$")
    private val RESERVED_USERNAMES = setOf(
        "instagram", "about", "explore", "accounts", "direct", "reel", "reels", "p", "stories", "tv", "legal", "help", "login"
    )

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
        val capture = CaptureStream(inputStream, MAX_FALLBACK_CAPTURE_BYTES)

        HtmlBlockStreamer.streamBlocks(
            inputStream = capture,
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

        // Different card markup (tables or links without _a6-g blocks): parse the whole page once.
        if (total == 0 && !isCancelled() && !capture.isTruncated()) {
            val bytes = capture.capturedBytes()
            if (bytes.isNotEmpty()) {
                val entities = parseWholePage(bytes, kind)
                if (entities.isNotEmpty()) {
                    entities.chunked(200).forEach { chunk ->
                        onBatch(chunk)
                    }
                    total += entities.size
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
        val pairs = parseTablePairs(doc)
        return buildEntity(
            scope = doc,
            tablePairs = pairs,
            dateText = extractDate(doc),
            kind = kind
        )
    }

    /**
     * Whole-page fallback. Handles profile-card tables (label/value rows like close_friends.html,
     * including rows with several pairs), cards without tables, and plain profile links.
     */
    fun parseWholePage(bytes: ByteArray, kind: String): List<FollowerEntity> {
        if (bytes.isEmpty()) return emptyList()
        val doc = Jsoup.parse(String(bytes, Charsets.UTF_8))
        val byUsername = LinkedHashMap<String, FollowerEntity>()

        fun add(entity: FollowerEntity?) {
            if (entity == null) return
            val key = entity.username.trim().lowercase()
            if (key.isBlank()) return
            val prev = byUsername[key]
            byUsername[key] = if (prev == null) entity else {
                prev.copy(
                    displayName = prev.displayName.ifBlank { entity.displayName },
                    timestamp = if (prev.timestamp > 0L) prev.timestamp else entity.timestamp,
                    profileUrl = prev.profileUrl.ifBlank { entity.profileUrl }
                )
            }
        }

        // 1) One profile per table card
        for (table in doc.select("table")) {
            val pairs = parseTablePairs(table)
            if (pairs.isEmpty()) continue
            val card = findCardAncestor(table)
            val dateText = card?.let { extractDateForTable(it, table) }.orEmpty()
            add(
                buildEntity(
                    scope = table,
                    tablePairs = pairs,
                    dateText = dateText,
                    kind = kind,
                    hrefScope = card ?: table
                )
            )
        }

        // 2) Cards with name/username but no table
        if (byUsername.isEmpty()) {
            for (card in doc.select("div._a6-g")) {
                val pairs = parseTablePairs(card)
                add(
                    buildEntity(
                        scope = card,
                        tablePairs = pairs,
                        dateText = extractDate(card),
                        kind = kind
                    )
                )
            }
        }

        // 3) Plain profile links on the page
        if (byUsername.isEmpty()) {
            for (a in doc.select("a[href]")) {
                val href = a.attr("href")
                if (!href.lowercase().contains("instagram.com")) continue
                val raw = a.text().ifBlank { TextEncodingUtils.extractUsernameFromUrl(href) }
                val username = normalizeUsername(raw, href)
                if (!isLikelyUsername(username)) continue
                add(
                    FollowerEntity(
                        username = username,
                        displayName = "",
                        profileUrl = "https://www.instagram.com/$username/",
                        timestamp = 0L,
                        kind = kind
                    )
                )
            }
        }

        return byUsername.values.toList()
    }

    private fun buildEntity(
        scope: Element,
        tablePairs: List<Pair<String, String>>,
        dateText: String?,
        kind: String,
        hrefScope: Element = scope
    ): FollowerEntity? {
        val link = hrefScope.selectFirst("a[href]")
        val href = link?.attr("href").orEmpty().trim()
        val linkText = link?.text()?.let { clean(it) }.orEmpty()
        val h2Text = scope.selectFirst("h2")?.text()?.let { clean(it) }.orEmpty()

        // close_friends.html and the other profile pages use a label/value table instead of a link or h2:
        // <tr><td class="_a6_q">الاسم</td><td class="_2piu _a6_r">Name</td></tr>
        // <tr><td class="_a6_q">اسم المستخدم</td><td class="_2piu _a6_r">username</td></tr>
        val tableUsername = tablePairs.firstOrNull { isUsernameLabel(it.first) }?.second.orEmpty()
        val tableDisplayName = tablePairs.firstOrNull { isDisplayNameLabel(it.first) }?.second.orEmpty()

        var username = ""
        if (tableUsername.isNotBlank()) {
            username = normalizeUsername(tableUsername, href)
        }
        if (username.isBlank() && h2Text.isNotBlank() && !h2Text.startsWith("http") && !h2Text.contains("instagram.com")) {
            username = normalizeUsername(h2Text, href)
        }
        if (username.isBlank() && href.isNotBlank()) {
            username = normalizeUsername(TextEncodingUtils.extractUsernameFromUrl(href), href)
        }
        if (username.isBlank() && linkText.isNotBlank()) {
            username = normalizeUsername(linkText, href)
        }
        if (username.isBlank()) {
            // No labeled username: take any cell value that looks like an Instagram handle.
            val candidate = (tablePairs.map { it.second } + listOf(tableDisplayName, h2Text, linkText))
                .map { clean(it) }
                .firstOrNull { looksLikeUsername(it) }
            if (candidate != null) {
                username = normalizeUsername(candidate, href)
            }
        }
        if (username.isBlank() && tableDisplayName.isNotBlank()) {
            // Last resort: keep the person visible even if only a display name was exported.
            username = tableDisplayName
        }

        if (username.isBlank()) return null

        val profileUrl = if (href.isNotBlank() && tableUsername.isBlank() && isLikelyUsername(username)) {
            href.replace("/_u/", "/")
        } else {
            "https://www.instagram.com/$username/"
        }

        val rawDisplayName = tableDisplayName.ifBlank { h2Text }
        val displayName = if (rawDisplayName.isNotBlank() && rawDisplayName != username) rawDisplayName else ""

        // Date is usually in div._a6-o (outside the inner table block)
        val candidateDate = dateText?.takeIf { it.isNotBlank() }
            ?: scope.selectFirst("div._a6-o")?.text()?.takeIf { it.isNotBlank() }
            ?: scope.select("div._a6-p div, div._a6-o")
                .asReversed()
                .firstOrNull { el ->
                    el.children().isEmpty() && el.text().isNotBlank() && !el.text().contains("instagram.com")
                }
                ?.text()
            ?: scope.select("div").lastOrNull { it.children().isEmpty() }?.text()

        val timestamp = ArabicDateParser.parseToEpochMillis(candidateDate)

        return FollowerEntity(
            username = username,
            displayName = displayName,
            profileUrl = profileUrl,
            timestamp = timestamp,
            kind = kind
        )
    }

    private fun findCardAncestor(table: Element): Element? {
        var node: Element? = table.parent()
        var depth = 0
        var withDate: Element? = null
        while (node != null && depth < 8) {
            val tag = node.tagName().lowercase()
            if (tag == "body" || tag == "html" || tag == "main") break
            if (node.classNames().any { it == "_a6-g" || it == "uiBoxWhite" }) {
                return node
            }
            if (withDate == null && node.selectFirst("div._a6-o") != null) {
                withDate = node
            }
            node = node.parent()
            depth++
        }
        return withDate ?: table.parent()
    }

    private fun extractDateForTable(card: Element, table: Element): String {
        // The date usually sits next to the table inside the same card, not inside the table.
        val direct = card.selectFirst("div._a6-o")?.text()
        if (!direct.isNullOrBlank()) return direct
        val parsed = extractDate(table)
        if (parsed.isNotBlank()) return parsed
        return extractDate(card)
    }

    private fun extractDate(scope: Element): String {
        val o = scope.selectFirst("div._a6-o")?.text()?.let { clean(it) }
        if (!o.isNullOrBlank()) return o
        val leaf = scope.select("div").asReversed().firstOrNull { el ->
            el.children().isEmpty() && el.text().isNotBlank() && ArabicDateParser.parseToEpochMillis(el.text()) > 0L
        }
        if (leaf != null) return leaf.text()
        return scope.select("div._a6-p div, div._a6-o")
            .asReversed()
            .firstOrNull { el ->
                el.children().isEmpty() && el.text().isNotBlank() && !el.text().contains("instagram.com")
            }
            ?.text()
            .orEmpty()
    }

    private fun parseTablePairs(scope: Element): List<Pair<String, String>> {
        val pairs = ArrayList<Pair<String, String>>()
        for (tr in scope.select("tr")) {
            val cells = tr.select("td, th")
            if (cells.size < 2) continue
            // Some exports put two label/value pairs in one row (4 cells).
            var i = 0
            while (i + 1 < cells.size) {
                val label = clean(cells[i].text())
                val value = clean(cells[i + 1].text())
                if (label.isNotBlank() && value.isNotBlank()) pairs.add(label to value)
                i += 2
            }
        }
        return pairs
    }

    private fun clean(value: String): String = TextEncodingUtils.cleanText(value)

    private fun normalizeUsername(raw: String, href: String): String {
        var value = clean(raw)
        if (value.startsWith("http", ignoreCase = true) || value.contains("instagram.com/", ignoreCase = true)) {
            value = TextEncodingUtils.extractUsernameFromUrl(value)
        }
        value = value.removePrefix("@").trim().trim('/')
        if (value.isBlank() && href.isNotBlank()) {
            value = TextEncodingUtils.extractUsernameFromUrl(href).removePrefix("@").trim().trim('/')
        }
        if (value.contains(' ')) {
            val first = value.substringBefore(' ').trim()
            if (looksLikeUsername(first)) value = first
        }
        return value
    }

    private fun looksLikeUsername(value: String): Boolean {
        val v = clean(value)
        if (v.startsWith("http", ignoreCase = true)) {
            val extracted = TextEncodingUtils.extractUsernameFromUrl(v)
            return isLikelyUsername(extracted)
        }
        return isLikelyUsername(v.removePrefix("@").trim())
    }

    private fun isLikelyUsername(value: String): Boolean {
        val v = value.removePrefix("@").trim()
        if (v.isBlank()) return false
        return USERNAME_REGEX.matches(v) && !RESERVED_USERNAMES.contains(v.lowercase())
    }

    private fun isUsernameLabel(label: String): Boolean {
        val l = TextEncodingUtils.normalizeForCompare(label)
        return l.contains("اسم المستخدم") ||
            l.contains("إسم المستخدم") ||
            l.contains("اسم الحساب") ||
            l.contains("اسم المستعمل") ||
            l == "username" ||
            l == "user name" ||
            l == "user" ||
            l == "handle" ||
            l == "user id" ||
            l.contains("username") ||
            l.contains("user name") ||
            l.contains("handle")
    }

    private fun isDisplayNameLabel(label: String): Boolean {
        val l = TextEncodingUtils.normalizeForCompare(label)
        if (isUsernameLabel(label)) return false
        return l == "الاسم" ||
            l == "الإسم" ||
            l == "name" ||
            l == "full name" ||
            l == "display name" ||
            (l.contains("الاسم") && !l.contains("المستخدم"))
    }

    private class CaptureStream(input: InputStream, private val maxBytes: Int) : FilterInputStream(input) {
        private val capture = ByteArrayOutputStream()
        private var overflowed = false

        override fun read(): Int = super.read().also { b ->
            if (b >= 0 && !overflowed) {
                if (capture.size() < maxBytes) capture.write(b) else overflowed = true
            }
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { count ->
                if (count > 0 && !overflowed) {
                    if (capture.size() + count <= maxBytes) {
                        capture.write(b, off, count)
                    } else {
                        overflowed = true
                    }
                }
            }

        fun capturedBytes(): ByteArray = capture.toByteArray()

        fun isTruncated(): Boolean = overflowed
    }
}
