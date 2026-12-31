package com.example.parser

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import org.jsoup.Jsoup

/**
 * Streams massive Instagram HTML exports (15MB+ saved_posts.html, 9MB+ stories_viewed.html)
 * block-by-block using BufferedReader so peak RAM stays tiny (<2MB) instead of building a huge DOM.
 */
object HtmlBlockStreamer {
    private val BLOCK_START_PATTERN = Regex("""<div\s+class="[^"]*\b_a6-g\b[^"]*"[^>]*>""")
    private val H1_PATTERN = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TITLE_PATTERN = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private const val CHUNK_CHARS = 64 * 1024
    private const val MAX_HEADER_CHARS = 256 * 1024
    private const val MAX_BLOCK_CHARS = 2 * 1024 * 1024

    data class StreamResult(
        val title: String,
        val headerText: String,
        val blockCount: Int
    )

    /**
     * Streams every `<div class="... _a6-g ...">` block to [onBlock].
     * Automatically tracks header `<h1>` / `<title>` before the first block.
     */
    suspend fun streamBlocks(
        inputStream: InputStream,
        isCancelled: () -> Boolean = { false },
        onHeader: (title: String, h1: String) -> Unit = { _, _ -> },
        onBlock: suspend (blockHtml: String, blockIndex: Int) -> Unit
    ): StreamResult {
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), CHUNK_CHARS)
        val buffer = StringBuilder(CHUNK_CHARS * 2)
        val readBuf = CharArray(CHUNK_CHARS)

        var headerCaptured = false
        var pageTitle = ""
        var h1Title = ""
        var blockIndex = 0
        var eof = false

        while (!eof) {
            if (isCancelled()) break
            val read = reader.read(readBuf)
            if (read == -1) {
                eof = true
            } else {
                buffer.append(readBuf, 0, read)
            }

            while (true) {
                if (isCancelled()) break
                val firstMatch = BLOCK_START_PATTERN.find(buffer)
                if (firstMatch == null) {
                    if (!headerCaptured && buffer.length > MAX_HEADER_CHARS) {
                        val headerSlice = buffer.substring(0, MAX_HEADER_CHARS)
                        val extracted = extractHeader(headerSlice)
                        if (h1Title.isEmpty()) h1Title = extracted.first
                        if (pageTitle.isEmpty()) pageTitle = extracted.second
                        if (h1Title.isNotEmpty() || pageTitle.isNotEmpty()) {
                            headerCaptured = true
                            onHeader(pageTitle, h1Title)
                        }
                        buffer.delete(0, buffer.length - 512)
                    } else if (eof && buffer.isNotEmpty() && !headerCaptured) {
                        val extracted = extractHeader(buffer.toString())
                        h1Title = extracted.first
                        pageTitle = extracted.second
                        headerCaptured = true
                        onHeader(pageTitle, h1Title)
                    }
                    break
                }

                if (!headerCaptured) {
                    val headerSlice = buffer.substring(0, firstMatch.range.first)
                    val extracted = extractHeader(headerSlice)
                    h1Title = extracted.first
                    pageTitle = extracted.second
                    headerCaptured = true
                    onHeader(pageTitle, h1Title)
                }

                // Look for the next block start to cleanly slice the current block
                val nextMatch = BLOCK_START_PATTERN.find(buffer, firstMatch.range.last + 1)
                if (nextMatch != null) {
                    val blockHtml = buffer.substring(firstMatch.range.first, nextMatch.range.first)
                    onBlock(blockHtml, blockIndex++)
                    buffer.delete(0, nextMatch.range.first)
                } else if (eof) {
                    // Last block until EOF (trim trailing </body></html> safely)
                    val tail = buffer.substring(firstMatch.range.first)
                    val endIdx = tail.indexOf("</main>", ignoreCase = true)
                        .takeIf { it > 0 }
                        ?: tail.indexOf("</body>", ignoreCase = true).takeIf { it > 0 }
                        ?: tail.length
                    onBlock(tail.substring(0, endIdx), blockIndex++)
                    buffer.setLength(0)
                    break
                } else {
                    // Wait for more bytes, discarding everything before firstMatch
                    if (firstMatch.range.first > 0) {
                        buffer.delete(0, firstMatch.range.first)
                    }
                    // Safety cap against malformed unclosed mega-block
                    if (buffer.length > MAX_BLOCK_CHARS) {
                        val cut = buffer.substring(0, MAX_BLOCK_CHARS)
                        onBlock(cut, blockIndex++)
                        buffer.delete(0, MAX_BLOCK_CHARS)
                    }
                    break
                }
            }
        }

        return StreamResult(
            title = h1Title.ifBlank { pageTitle },
            headerText = pageTitle,
            blockCount = blockIndex
        )
    }

    private fun extractHeader(htmlSlice: String): Pair<String, String> {
        val h1 = H1_PATTERN.find(htmlSlice)?.groupValues?.getOrNull(1)
            ?.let { TextEncodingUtils.cleanText(Jsoup.parseBodyFragment(it).text()) }
            .orEmpty()
        val title = TITLE_PATTERN.find(htmlSlice)?.groupValues?.getOrNull(1)
            ?.let { TextEncodingUtils.cleanText(Jsoup.parseBodyFragment(it).text()) }
            .orEmpty()
        return h1 to title
    }
}
