package com.example.parser

import java.util.Locale

object TextEncodingUtils {
    private val BIDI_AND_ZERO_WIDTH = Regex("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF\\u00AD]")
    private val MOJIBAKE_HINT = Regex("[ØÙÃÂÐÑ]|ðŸ")

    fun stripBidi(input: String): String {
        if (input.isEmpty()) return input
        return input.replace(BIDI_AND_ZERO_WIDTH, "")
            .replace('\u00A0', ' ')
    }

    fun normalizeSpaces(input: String): String {
        return stripBidi(input)
            .replace(Regex("[ \\t]+"), " ")
            .trim()
    }

    fun normalizeForCompare(input: String): String {
        return normalizeSpaces(input).lowercase(Locale.ROOT)
    }

    /**
     * Repairs classic Instagram UTF-8-decoded-as-Latin-1 mojibake ONLY when clearly detected
     * and the repaired result is cleaner valid UTF-8. Leaves clean Arabic & emoji (e.g. ✖️) untouched.
     */
    fun fixMojibakeIfNeeded(input: String): String {
        if (input.isEmpty()) return input
        if (!MOJIBAKE_HINT.containsMatchIn(input)) return input
        // Guard: if string already contains real Arabic letters, don't corrupt it
        if (input.any { it in '\u0600'..'\u06FF' }) return input
        // Only try if all chars fit in ISO-8859-1 byte range
        if (input.any { it.code > 0xFF }) return input
        return runCatching {
            val bytes = input.toByteArray(Charsets.ISO_8859_1)
            val repaired = String(bytes, Charsets.UTF_8)
            if (repaired.contains('\uFFFD')) input else repaired
        }.getOrDefault(input)
    }

    fun cleanText(input: String): String {
        return normalizeSpaces(fixMojibakeIfNeeded(input))
    }

    fun convertIndicDigitsToLatin(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
                in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun extractUsernameFromUrl(url: String): String {
        if (url.isBlank()) return ""
        val clean = url.trim().trimEnd('/')
        val idx = clean.indexOf("instagram.com/")
        if (idx >= 0) {
            val path = clean.substring(idx + "instagram.com/".length)
                .removePrefix("_u/")
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore('/')
            if (path.isNotBlank()) return path
        }
        return clean.substringAfterLast('/')
            .substringBefore('?')
            .substringBefore('#')
    }

    fun isAudioFileWithoutExtension(relativePath: String, fileName: String): Boolean {
        val lowerPath = relativePath.lowercase(Locale.ROOT)
        val hasDot = fileName.contains('.') && fileName.substringAfterLast('.').length in 1..5
        if (hasDot) return false
        return lowerPath.contains("/audio/") || lowerPath.startsWith("audio/")
    }

    fun fileExtension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        if (dot <= 0 || dot == fileName.length - 1) return ""
        return fileName.substring(dot + 1).lowercase(Locale.ROOT)
    }
}
