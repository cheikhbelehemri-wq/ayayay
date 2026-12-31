package com.example.parser

import com.example.data.db.AccountEntity
import java.io.InputStream
import org.jsoup.Jsoup

/**
 * Extracts self profile details from personal_information.html, instagram_profile_information.html,
 * confirmed_emails.html, confirmed_mobile_numbers.html, and signup_details.html.
 */
object ProfileParser {

    fun isProfileFile(relativePath: String): Boolean {
        val lower = relativePath.lowercase()
        return lower.endsWith("personal_information/personal_information.html") ||
            lower.endsWith("personal_information/instagram_profile_information.html") ||
            lower.endsWith("personal_information/confirmed_emails.html") ||
            lower.endsWith("personal_information/confirmed_mobile_numbers.html") ||
            lower.endsWith("personal_information/meta_account.html") ||
            lower.endsWith("login_and_profile_creation/signup_details.html")
    }

    suspend fun parseIntoAccount(
        inputStream: InputStream,
        existing: AccountEntity?,
        isCancelled: () -> Boolean = { false }
    ): AccountEntity? {
        var username = existing?.username.orEmpty()
        var displayName = existing?.displayName.orEmpty()
        var bio = existing?.bio.orEmpty()
        var email = existing?.email.orEmpty()
        var phone = existing?.phone.orEmpty()
        var gender = existing?.gender.orEmpty()
        var createdAt = existing?.createdAt ?: 0L
        var isPrivate = existing?.isPrivate ?: false
        var matchedAny = false

        HtmlBlockStreamer.streamBlocks(
            inputStream = inputStream,
            isCancelled = isCancelled
        ) { blockHtml, _ ->
            val doc = Jsoup.parseBodyFragment(blockHtml)
            val rows = doc.select("tr")
            if (rows.isNotEmpty()) {
                for (tr in rows) {
                    val cells = tr.select("td, th")
                    if (cells.size >= 2) {
                        val key = TextEncodingUtils.cleanText(cells[0].text()).lowercase()
                        val value = TextEncodingUtils.cleanText(cells[1].text())
                        if (value.isBlank()) continue
                        matchedAny = true
                        applyKeyValue(
                            key = key,
                            value = value,
                            onUsername = { if (username.isBlank()) username = it.removePrefix("@") },
                            onName = { if (displayName.isBlank()) displayName = it },
                            onBio = { if (bio.isBlank()) bio = it },
                            onEmail = { if (email.isBlank()) email = it },
                            onPhone = { if (phone.isBlank()) phone = it },
                            onGender = { if (gender.isBlank()) gender = it },
                            onCreatedAt = { if (createdAt == 0L) createdAt = it },
                            onPrivate = { isPrivate = it }
                        )
                    }
                }
            } else {
                // Also handle label/value pairs in nested divs or text lines
                val text = TextEncodingUtils.cleanText(doc.text())
                if (text.contains("@") && email.isBlank()) {
                    Regex("[\\w.+\\-]+@[\\w\\-]+\\.[\\w.\\-]+").find(text)?.value?.let {
                        email = it
                        matchedAny = true
                    }
                }
                if (phone.isBlank()) {
                    Regex("\\+?\\d[\\d\\s\\-]{6,16}\\d").find(text)?.value?.let {
                        val digits = it.filter(Char::isDigit)
                        if (digits.length in 8..15 && !text.contains("202")) {
                            phone = it.trim()
                            matchedAny = true
                        }
                    }
                }
                if (createdAt == 0L) {
                    val ts = ArabicDateParser.parseToEpochMillis(text)
                    if (ts > 0L) {
                        createdAt = ts
                        matchedAny = true
                    }
                }
            }
        }

        if (!matchedAny && username.isBlank()) return existing
        val finalUser = username.ifBlank { existing?.username ?: "account" }
        return AccountEntity(
            username = finalUser,
            displayName = displayName,
            bio = bio,
            email = email,
            phone = phone,
            avatarUri = existing?.avatarUri,
            createdAt = createdAt,
            gender = gender,
            isPrivate = isPrivate,
            isSelf = true
        )
    }

    private fun applyKeyValue(
        key: String,
        value: String,
        onUsername: (String) -> Unit,
        onName: (String) -> Unit,
        onBio: (String) -> Unit,
        onEmail: (String) -> Unit,
        onPhone: (String) -> Unit,
        onGender: (String) -> Unit,
        onCreatedAt: (Long) -> Unit,
        onPrivate: (Boolean) -> Unit
    ) {
        when {
            key.contains("username") || key.contains("اسم المستخدم") -> onUsername(value)
            key == "name" || key == "الاسم" || key.contains("full name") -> onName(value)
            key.contains("bio") || key.contains("السيرة الذاتية") -> onBio(value)
            key.contains("email") || key.contains("البريد الإلكتروني") || key.contains("البريد") -> onEmail(value)
            key.contains("phone") || key.contains("رقم الهاتف") || key.contains("الهاتف") -> onPhone(value)
            key.contains("gender") || key.contains("الجنس") -> onGender(value)
            key.contains("time") || key.contains("date") || key.contains("تاريخ") || key.contains("الوقت") -> {
                val ts = ArabicDateParser.parseToEpochMillis(value)
                if (ts > 0L) onCreatedAt(ts)
            }
            key.contains("private") || key.contains("خاص") -> {
                val lower = value.lowercase()
                onPrivate(lower == "true" || lower == "yes" || lower == "نعم")
            }
        }
    }
}
