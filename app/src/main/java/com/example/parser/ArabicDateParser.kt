package com.example.parser

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Parses Instagram HTML export dates in Arabic (with Hindi digits & bidi marks) and English.
 * Example: "ديسمبر ٢٩, ٢٠٢٦ ٤:١٦ ص" or "ديسمبر ٣٠, ٢٠٢٦ ١:٥٠ م" or "Dec 29, 2026 4:16 am"
 */
object ArabicDateParser {

    private val ARABIC_MONTHS = mapOf(
        "يناير" to 0, "كانون الثاني" to 0, "جانفي" to 0,
        "فبراير" to 1, "شباط" to 1, "فيفري" to 1,
        "مارس" to 2, "آذار" to 2,
        "أبريل" to 3, "ابريل" to 3, "نيسان" to 3, "أفريل" to 3, "افريل" to 3,
        "مايو" to 4, "أيار" to 4, "ماي" to 4,
        "يونيو" to 5, "يونيه" to 5, "حزيران" to 5, "جوان" to 5,
        "يوليو" to 6, "يوليه" to 6, "تموز" to 6, "جويلية" to 6,
        "أغسطس" to 7, "اغسطس" to 7, "آب" to 7, "أوت" to 7, "اوت" to 7,
        "سبتمبر" to 8, "أيلول" to 8,
        "أكتوبر" to 9, "اكتوبر" to 9, "تشرين الأول" to 9,
        "نوفمبر" to 10, "تشرين الثاني" to 10,
        "ديسمبر" to 11, "كانون الأول" to 11,
        // English fallback
        "jan" to 0, "january" to 0,
        "feb" to 1, "february" to 1,
        "mar" to 2, "march" to 2,
        "apr" to 3, "april" to 3,
        "may" to 4,
        "jun" to 5, "june" to 5,
        "jul" to 6, "july" to 6,
        "aug" to 7, "august" to 7,
        "sep" to 8, "sept" to 8, "september" to 8,
        "oct" to 9, "october" to 9,
        "nov" to 10, "november" to 10,
        "dec" to 11, "december" to 11
    )

    // Matches: <Month> <day>, <year> [<hour>:<minute>[:<second>] [ص|م|am|pm]]
    private val MONTH_DAY_YEAR_REGEX = Regex(
        """([\p{L}]+(?:\s+[\p{L}]+)?)\s+(\d{1,2})\s*[,،]?\s*(\d{4})(?:\s+(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(ص|م|صباحا|مساء|صباحًا|مساءً|am|pm|a\.m\.|p\.m\.)?)?""",
        RegexOption.IGNORE_CASE
    )

    // Matches: <day> <Month> <year> [<hour>:<minute>[:<second>] [ص|م|am|pm]]
    private val DAY_MONTH_YEAR_REGEX = Regex(
        """(\d{1,2})\s+([\p{L}]+(?:\s+[\p{L}]+)?)\s*[,،]?\s*(\d{4})(?:\s+(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(ص|م|صباحا|مساء|صباحًا|مساءً|am|pm|a\.m\.|p\.m\.)?)?""",
        RegexOption.IGNORE_CASE
    )

    // Matches ISO-like: 2026-12-29 16:16:00
    private val ISO_REGEX = Regex(
        """(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?:[T\s]+(\d{1,2}):(\d{2})(?::(\d{2}))?)?"""
    )

    fun parseToEpochMillis(raw: String?, timeZone: TimeZone = TimeZone.getDefault()): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = TextEncodingUtils.convertIndicDigitsToLatin(
            TextEncodingUtils.stripBidi(raw)
        )
            .replace("،", ",")
            .replace("في ", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isEmpty()) return 0L

        // 1) Try ISO date
        ISO_REGEX.find(cleaned)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return@let
            val month = (m.groupValues[2].toIntOrNull() ?: return@let) - 1
            val day = m.groupValues[3].toIntOrNull() ?: return@let
            val hour = m.groupValues.getOrNull(4)?.toIntOrNull() ?: 0
            val minute = m.groupValues.getOrNull(5)?.toIntOrNull() ?: 0
            val second = m.groupValues.getOrNull(6)?.toIntOrNull() ?: 0
            if (month in 0..11 && day in 1..31 && year in 1990..2100) {
                return buildMillis(year, month, day, hour, minute, second, timeZone)
            }
        }

        // 2) Try Month Day, Year Time AM/PM (Instagram's primary Arabic & English format)
        MONTH_DAY_YEAR_REGEX.findAll(cleaned).forEach { m ->
            val monthToken = m.groupValues[1].trim().lowercase(Locale.ROOT)
            val monthIndex = resolveMonth(monthToken)
            if (monthIndex != null) {
                val day = m.groupValues[2].toIntOrNull() ?: return@forEach
                val year = m.groupValues[3].toIntOrNull() ?: return@forEach
                var hour = m.groupValues.getOrNull(4)?.toIntOrNull() ?: 0
                val minute = m.groupValues.getOrNull(5)?.toIntOrNull() ?: 0
                val second = m.groupValues.getOrNull(6)?.toIntOrNull() ?: 0
                val amPm = m.groupValues.getOrNull(7).orEmpty().lowercase(Locale.ROOT)
                hour = applyAmPm(hour, amPm)
                if (day in 1..31 && year in 1990..2100) {
                    return buildMillis(year, monthIndex, day, hour, minute, second, timeZone)
                }
            }
        }

        // 3) Try Day Month Year Time AM/PM
        DAY_MONTH_YEAR_REGEX.findAll(cleaned).forEach { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@forEach
            val monthToken = m.groupValues[2].trim().lowercase(Locale.ROOT)
            val monthIndex = resolveMonth(monthToken)
            if (monthIndex != null) {
                val year = m.groupValues[3].toIntOrNull() ?: return@forEach
                var hour = m.groupValues.getOrNull(4)?.toIntOrNull() ?: 0
                val minute = m.groupValues.getOrNull(5)?.toIntOrNull() ?: 0
                val second = m.groupValues.getOrNull(6)?.toIntOrNull() ?: 0
                val amPm = m.groupValues.getOrNull(7).orEmpty().lowercase(Locale.ROOT)
                hour = applyAmPm(hour, amPm)
                if (day in 1..31 && year in 1990..2100) {
                    return buildMillis(year, monthIndex, day, hour, minute, second, timeZone)
                }
            }
        }

        return 0L
    }

    private fun resolveMonth(raw: String): Int? {
        ARABIC_MONTHS[raw]?.let { return it }
        // If two-word match failed, try the last word (e.g., "بتاريخ ديسمبر")
        val parts = raw.split(' ')
        if (parts.size > 1) {
            ARABIC_MONTHS[parts.last()]?.let { return it }
            ARABIC_MONTHS[parts.first()]?.let { return it }
        }
        return null
    }

    private fun applyAmPm(hour: Int, amPm: String): Int {
        if (amPm.isEmpty()) return hour
        val isPm = amPm.startsWith("م") || amPm.startsWith("p")
        val isAm = amPm.startsWith("ص") || amPm.startsWith("a")
        return when {
            isPm && hour in 1..11 -> hour + 12
            isAm && hour == 12 -> 0
            else -> hour
        }
    }

    private fun buildMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int,
        timeZone: TimeZone
    ): Long {
        val cal = Calendar.getInstance(timeZone, Locale.US)
        cal.clear()
        cal.set(year, month, day, hour, minute, second)
        return cal.timeInMillis
    }
}
