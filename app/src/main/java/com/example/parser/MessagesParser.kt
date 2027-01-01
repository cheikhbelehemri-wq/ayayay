package com.example.parser

import com.example.data.db.MessageEntity
import com.example.data.db.ReactionEntity
import java.io.InputStream
import org.jsoup.Jsoup

/**
 * Parses Instagram message_*.html / replies_*.html files with streaming block parsing.
 * Handles:
 * - Verbatim sender names from <h2> (e.g. ✖️, Alaa •_ Boudjamaa)
 * - Ownership rule: known own names -> mine; thread title -> counterpart; unknown sender -> NOT me
 * - Arabic dates with Hindi digits & bidi marks
 * - Reactions inside <ul class="_a6-q"><li><span>❤Name</span></li></ul>
 * - System lines ("Liked a message", "Reacted 😂 to your message", "لقد أرسلتَ مرفقًا.", etc.)
 * - Shared posts/reels (caption + author + instagram.com/p/ or /reel/)
 * - Media refs (<img src>, <video src>, <audio src>, <a href> including extensionless audio)
 * - File order reversal (HTML is newest->oldest; output returns oldest->newest)
 */
object MessagesParser {

    data class ParsedMessage(
        val entity: MessageEntity,
        val reactions: List<ReactionEntity>, // messageId filled after insert
        val mediaRefs: List<String> // relative paths or filenames
    )

    data class ParsedMessageFile(
        val threadTitle: String,
        val messagesOldestFirst: List<ParsedMessage>,
        val hasAudio: Boolean,
        val hasMedia: Boolean
    )

    private val SYSTEM_PATTERNS = listOf(
        Regex("^liked a message$", RegexOption.IGNORE_CASE),
        Regex("^reacted .+ to your message$", RegexOption.IGNORE_CASE),
        Regex("^you sent an attachment\\.?$", RegexOption.IGNORE_CASE),
        Regex("^sent an attachment\\.?$", RegexOption.IGNORE_CASE),
        Regex("^.+ sent an attachment\\.?$", RegexOption.IGNORE_CASE),
        Regex("^started a video chat", RegexOption.IGNORE_CASE),
        Regex("^video chat ended", RegexOption.IGNORE_CASE),
        Regex("^audio call", RegexOption.IGNORE_CASE),
        Regex("^missed (video|audio) call", RegexOption.IGNORE_CASE),
        Regex("^لقد أرسلتَ? مرفق[اًًا]*\\.?$"),
        Regex("^تم إرسال مرفق بواسطة .+$"),
        Regex("^أعجب[ت]? برسالة\\.?$"),
        Regex("^تفاعل .+ مع رسالتك\\.?$"),
        Regex("^بدأتَ? مكالمة فيديو"),
        Regex("^انتهت مكالمة الفيديو"),
        Regex("^مكالمة صوتية فائتة")
    )

    fun extractFileOrder(fileName: String): Int {
        val m = Regex("(\\d+)").find(fileName)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
    }

    suspend fun parseMessageFile(
        inputStream: InputStream,
        threadId: String,
        fileOrder: Int,
        fallbackTitle: String,
        myNames: Set<String>,
        isCancelled: () -> Boolean = { false }
    ): ParsedMessageFile {
        var h1Title = fallbackTitle
        val parsedNewestFirst = ArrayList<ParsedMessage>(128)
        var anyAudio = false
        var anyMedia = false

        val normalizedMyNames = myNames.map { TextEncodingUtils.normalizeForCompare(it) }.toSet()

        HtmlBlockStreamer.streamBlocks(
            inputStream = inputStream,
            isCancelled = isCancelled,
            onHeader = { _, h1 ->
                if (h1.isNotBlank()) h1Title = h1
            }
        ) { blockHtml, blockIdx ->
            val parsed = parseBlock(
                blockHtml = blockHtml,
                threadId = threadId,
                threadTitle = h1Title,
                normalizedMyNames = normalizedMyNames,
                fileOrder = fileOrder,
                blockIndex = blockIdx
            )
            if (parsed != null) {
                if (parsed.mediaRefs.any { ref ->
                        val lower = ref.lowercase()
                        lower.contains("/audio/") || lower.endsWith(".ogg") ||
                            lower.endsWith(".mp3") || lower.endsWith(".m4a") ||
                            lower.endsWith(".aac") || lower.endsWith(".wav")
                    }
                ) {
                    anyAudio = true
                }
                if (parsed.mediaRefs.isNotEmpty()) {
                    anyMedia = true
                }
                parsedNewestFirst.add(parsed)
            }
        }

        // Reverse: HTML stores newest-first; we store oldest-first for natural chat chronology
        val oldestFirst = parsedNewestFirst.asReversed().mapIndexed { idx, msg ->
            msg.copy(entity = msg.entity.copy(messageIndex = idx))
        }

        return ParsedMessageFile(
            threadTitle = h1Title.ifBlank { fallbackTitle },
            messagesOldestFirst = oldestFirst,
            hasAudio = anyAudio,
            hasMedia = anyMedia
        )
    }

    fun parseBlock(
        blockHtml: String,
        threadId: String,
        threadTitle: String,
        normalizedMyNames: Set<String>,
        fileOrder: Int = 1,
        blockIndex: Int = 0
    ): ParsedMessage? {
        val doc = Jsoup.parseBodyFragment(blockHtml)
        val sender = doc.selectFirst("h2")?.text()?.let { TextEncodingUtils.cleanText(it) }.orEmpty()
        val timeRaw = doc.selectFirst("div._a6-o")?.text()
        val timestamp = ArabicDateParser.parseToEpochMillis(timeRaw)

        // Extract reactions before reading body text so reactions aren't duplicated in text
        val reactions = mutableListOf<ReactionEntity>()
        val reactionList = doc.select("ul._a6-q li")
        for (li in reactionList) {
            val raw = TextEncodingUtils.cleanText(li.text())
            if (raw.isNotEmpty()) {
                val (emoji, reactor) = splitEmojiAndReactor(raw)
                reactions.add(ReactionEntity(messageId = 0L, reactor = reactor, emoji = emoji))
            }
        }
        doc.select("ul._a6-q").remove()

        // Extract media references (photos, videos, audio including extensionless audio files)
        val mediaRefs = LinkedHashSet<String>()
        doc.select("img[src]").forEach { el ->
            val src = el.attr("src").trim()
            if (src.isNotBlank() && !src.startsWith("http") && !src.startsWith("data:")) {
                mediaRefs.add(src)
            }
        }
        doc.select("video[src], video source[src]").forEach { el ->
            val src = el.attr("src").trim()
            if (src.isNotBlank() && !src.startsWith("http")) {
                mediaRefs.add(src)
            }
        }
        doc.select("audio[src], audio source[src]").forEach { el ->
            val src = el.attr("src").trim()
            if (src.isNotBlank() && !src.startsWith("http")) {
                mediaRefs.add(src)
            }
        }
        // Check links to local media files or shared instagram URLs
        var shareUrl = ""
        doc.select("a[href]").forEach { a ->
            val href = a.attr("href").trim()
            when {
                href.contains("instagram.com/p/") ||
                    href.contains("instagram.com/reel/") ||
                    href.contains("instagram.com/stories/") ||
                    href.contains("instagram.com/tv/") -> {
                    if (shareUrl.isBlank()) shareUrl = href
                }
                !href.startsWith("http") && (
                    href.contains("/photos/") ||
                        href.contains("/videos/") ||
                        href.contains("/audio/") ||
                        href.endsWith(".jpg", true) ||
                        href.endsWith(".png", true) ||
                        href.endsWith(".webp", true) ||
                        href.endsWith(".mp4", true) ||
                        href.endsWith(".ogg", true)
                    ) -> {
                    mediaRefs.add(href)
                }
            }
        }

        // Gather body text lines from ._a6-p
        val bodyContainer = doc.selectFirst("div._a6-p")
        val textLines = mutableListOf<String>()
        if (bodyContainer != null) {
            bodyContainer.select("div").forEach { div ->
                // Only take leaf text containers or divs containing direct text + inline span
                val hasBlockChild = div.children().any { it.tagName() == "div" || it.tagName() == "ul" }
                if (!hasBlockChild) {
                    val t = TextEncodingUtils.cleanText(div.text())
                    if (t.isNotBlank() && t != shareUrl) {
                        textLines.add(t)
                    }
                }
            }
        }
        // Deduplicate consecutive identical lines
        val uniqueLines = textLines.distinct()
        val combinedText = uniqueLines.joinToString("\n")

        if (sender.isBlank() && combinedText.isBlank() && mediaRefs.isEmpty() && shareUrl.isBlank()) {
            return null
        }

        val isMine = resolveIsMine(
            sender = sender,
            threadTitle = threadTitle,
            normalizedMyNames = normalizedMyNames
        )

        val isSystem = mediaRefs.isEmpty() && shareUrl.isBlank() &&
            combinedText.isNotBlank() && SYSTEM_PATTERNS.any { it.matches(combinedText.trim()) }

        var shareAuthor = ""
        var shareCaption = ""
        val kind = when {
            isSystem -> "system"
            shareUrl.isNotBlank() -> {
                if (uniqueLines.size >= 2) {
                    shareCaption = uniqueLines.first()
                    shareAuthor = uniqueLines.lastOrNull { it != shareUrl && it.length < 60 }.orEmpty()
                } else {
                    shareCaption = combinedText
                }
                "share"
            }
            mediaRefs.isNotEmpty() -> "media"
            else -> "text"
        }

        return ParsedMessage(
            entity = MessageEntity(
                threadId = threadId,
                sender = sender.ifBlank { if (isMine) "Me" else threadTitle },
                isMine = isMine,
                text = combinedText,
                timestamp = timestamp,
                kind = kind,
                shareAuthor = shareAuthor,
                shareUrl = shareUrl,
                shareCaption = shareCaption,
                fileOrder = fileOrder,
                messageIndex = blockIndex
            ),
            reactions = reactions,
            mediaRefs = mediaRefs.toList()
        )
    }

    fun resolveIsMine(
        sender: String,
        threadTitle: String,
        normalizedMyNames: Set<String>
    ): Boolean {
        val normSender = TextEncodingUtils.normalizeForCompare(sender)
        val normTitle = TextEncodingUtils.normalizeForCompare(threadTitle)
        if (normSender.isEmpty()) return false
        // 1) Explicit own names (account username, display name, custom "my names" list)
        if (normalizedMyNames.contains(normSender)) return true
        // 2) The thread title is the counterpart, never me
        if (normTitle.isNotEmpty() && normSender == normTitle) return false
        // 3) When we know our own names, any unknown sender is NOT me.
        //    This keeps group chats correct: other participants are not attributed to me.
        if (normalizedMyNames.isNotEmpty()) return false
        // 4) Legacy fallback ONLY when no own name is known at all (no profile, no custom names):
        //    in 1:1 chats the other side equals the thread title, so the rest is treated as me.
        return true
    }

    /**
     * Splits "❤Name", "❤✖️", "❤️Alaa", or "👨‍👩‍👧Name" into (emoji, reactor).
     * Stops after exactly ONE emoji grapheme cluster so symbol-only account names like ✖️
     * are preserved intact as the reactor name.
     */
    fun splitEmojiAndReactor(raw: String): Pair<String, String> {
        if (raw.isEmpty()) return "" to ""
        var idx = 0
        // Consume base code point of the reaction emoji
        val firstCp = raw.codePointAt(idx)
        idx += Character.charCount(firstCp)
        // Consume optional regional indicator / keycap / variation selector / skin tone / ZWJ sequence
        while (idx < raw.length) {
            val cp = raw.codePointAt(idx)
            when {
                cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 || cp in 0x1F3FB..0x1F3FF -> {
                    idx += Character.charCount(cp)
                }
                cp == 0x200D -> {
                    idx += Character.charCount(cp)
                    if (idx < raw.length) {
                        idx += Character.charCount(raw.codePointAt(idx))
                    }
                }
                else -> break
            }
        }
        val emoji = raw.substring(0, idx).trim()
        val reactor = raw.substring(idx).trim()
        return emoji to reactor
    }
}
