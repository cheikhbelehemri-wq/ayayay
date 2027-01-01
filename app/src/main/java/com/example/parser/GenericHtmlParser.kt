package com.example.parser

import com.example.data.db.ActivityEntity
import com.example.data.db.GenericRowEntity
import java.io.InputStream
import org.jsoup.Jsoup

/**
 * Fallback parser for any HTML page that does not use standard `div._a6-g` blocks.
 * Ensures zero HTML files are silently dropped. Reads up to 16MB safely.
 */
object GenericHtmlParser {
    private const val MAX_FALLBACK_BYTES = 16 * 1024 * 1024
    private const val MAX_TABLE_ROWS = 20_000
    private const val MAX_TEXT_ITEMS = 20_000

    fun parseFallback(
        inputStream: InputStream,
        relativePath: String,
        category: String
    ): Pair<List<ActivityEntity>, List<GenericRowEntity>> {
        val bytes = inputStream.readAtMost(MAX_FALLBACK_BYTES)
        if (bytes.isEmpty()) return emptyList<ActivityEntity>() to emptyList()
        val html = String(bytes, Charsets.UTF_8)
        val doc = Jsoup.parse(html)

        val heading = TextEncodingUtils.cleanText(
            doc.selectFirst("h1")?.text()
                ?: doc.selectFirst("title")?.text()
                ?: relativePath.substringAfterLast('/')
        )

        val activities = mutableListOf<ActivityEntity>()
        val genericRows = mutableListOf<GenericRowEntity>()

        // Prefer table rows
        val rows = doc.select("tr")
        if (rows.isNotEmpty()) {
            for (tr in rows.take(MAX_TABLE_ROWS)) {
                val cells = tr.select("td, th").map { TextEncodingUtils.cleanText(it.text()) }
                    .filter { it.isNotBlank() }
                if (cells.isEmpty()) continue
                val text = cells.joinToString(" • ")
                val ts = cells.asReversed().firstNotNullOfOrNull { c ->
                    ArabicDateParser.parseToEpochMillis(c).takeIf { it > 0L }
                } ?: 0L
                val url = tr.selectFirst("a[href]")?.attr("href").orEmpty()
                activities.add(
                    ActivityEntity(
                        category = category,
                        title = cells.first().take(180),
                        subtitle = cells.drop(1).joinToString(" • ").take(350),
                        url = url,
                        sourceFile = relativePath,
                        timestamp = ts
                    )
                )
                genericRows.add(
                    GenericRowEntity(
                        sourceFile = relativePath,
                        heading = heading,
                        rowText = text.take(500),
                        timestamp = ts
                    )
                )
            }
            return activities to genericRows
        }

        // Otherwise list items / links / paragraphs
        val items = doc.select("li, p")
        for (el in items.take(MAX_TEXT_ITEMS)) {
            val text = TextEncodingUtils.cleanText(el.text())
            if (text.length < 2) continue
            val url = el.selectFirst("a[href]")?.attr("href").orEmpty()
            val ts = ArabicDateParser.parseToEpochMillis(text)
            activities.add(
                ActivityEntity(
                    category = category,
                    title = text.take(180),
                    subtitle = if (text.length > 180) text.substring(180).take(300) else heading,
                    url = url,
                    sourceFile = relativePath,
                    timestamp = ts
                )
            )
            genericRows.add(
                GenericRowEntity(
                    sourceFile = relativePath,
                    heading = heading,
                    rowText = text.take(500),
                    timestamp = ts
                )
            )
        }

        return activities to genericRows
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (total < limit) {
            val read = read(buf, 0, minOf(buf.size, limit - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }
}
