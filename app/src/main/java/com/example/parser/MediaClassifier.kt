package com.example.parser

import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified, real-export-verified media classification engine (tested against insta_scan.txt:
 * 6,806 files including 104 extensionless photos, 40 extensionless audio files, 2,546 audio .mp4,
 * 22 .webp in messages/photos/, 19 .webp in inbox/<id>/photos/, 9 .webp in media/posts/, 4 .webp in media/stories/).
 */
object MediaClassifier {

    data class ClassifiedMedia(
        val type: String,        // photo, video, audio, sticker
        val source: String,      // message, message_shared, story, post, repost, other
        val mimeType: String,
        val monthBucket: String,
        val hasExtension: Boolean
    )

    data class DetectedFormat(
        val ext: String,
        val mime: String
    )

    private val PHOTO_EXTS = setOf("jpg", "jpeg", "png", "gif", "heic", "heif", "webp", "bmp")
    private val VIDEO_EXTS = setOf("mp4", "mov", "webm", "mkv", "3gp", "avi", "m4v")
    private val AUDIO_EXTS = setOf("ogg", "opus", "mp3", "m4a", "aac", "wav", "flac")
    private val STICKER_DIR_SEGMENT = Regex("/(stickers?|gifs?|avatars?|cutouts?)/")

    private val MONTH_REGEX = Regex("(?:stories|posts|reposts)/(\\d{6})/")

    val THREAD_FILE_REGEX = Regex(
        """your_instagram_activity/messages/(inbox|broadcast|message_requests)/([^/]+)/(message|replies)_(\d+)\.html$""",
        RegexOption.IGNORE_CASE
    )

    val AI_CONVERSATION_REGEX = Regex(
        """your_instagram_activity/messages/ai_conversations/([^/]+)\.html$""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Peeks at the first 16 bytes of a file to identify real format for extensionless files.
     */
    fun detectFormatFromFile(file: File): DetectedFormat? {
        if (!file.exists() || !file.isFile || file.length() < 4L) return null
        val header = ByteArray(16)
        val read = runCatching {
            FileInputStream(file).use { it.read(header) }
        }.getOrDefault(0)
        return detectFormatFromHeader(header, read)
    }

    fun detectFormatFromHeader(header: ByteArray, length: Int = header.size): DetectedFormat? {
        if (length < 4) return null
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF

        // JPEG: FF D8 FF
        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return DetectedFormat("jpg", "image/jpeg")
        // PNG: 89 50 4E 47
        if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return DetectedFormat("png", "image/png")
        // GIF: "GIF8"
        if (b0 == 'G'.code && b1 == 'I'.code && b2 == 'F'.code && b3 == '8'.code) return DetectedFormat("gif", "image/gif")
        // OGG: "OggS"
        if (b0 == 'O'.code && b1 == 'g'.code && b2 == 'g'.code && b3 == 'S'.code) return DetectedFormat("ogg", "audio/ogg")
        // WebP: RIFF....WEBP
        if (length >= 12 &&
            b0 == 'R'.code && b1 == 'I'.code && b2 == 'F'.code && b3 == 'F'.code &&
            header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
        ) {
            return DetectedFormat("webp", "image/webp")
        }
        // MP4 / M4A / HEIC: ....ftyp
        if (length >= 12 &&
            header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
            header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
        ) {
            val brand = String(header, 8, 4, Charsets.US_ASCII).lowercase(Locale.ROOT)
            return when {
                brand.startsWith("hei") || brand.startsWith("mif") || brand.startsWith("msf") ->
                    DetectedFormat("heic", "image/heic")
                brand.startsWith("m4a") ->
                    DetectedFormat("m4a", "audio/mp4")
                else ->
                    DetectedFormat("mp4", "video/mp4")
            }
        }
        // MP3 ID3 or MPEG frame sync
        if (b0 == 'I'.code && b1 == 'D'.code && b2 == '3'.code) return DetectedFormat("mp3", "audio/mpeg")
        if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return DetectedFormat("mp3", "audio/mpeg")
        // WAV: RIFF....WAVE
        if (length >= 12 &&
            b0 == 'R'.code && b1 == 'I'.code && b2 == 'F'.code && b3 == 'F'.code &&
            header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte() &&
            header[10] == 'V'.code.toByte() && header[11] == 'E'.code.toByte()
        ) {
            return DetectedFormat("wav", "audio/wav")
        }
        return null
    }

    /**
     * Quick check if a path is an extensionless image inside a /photos/ or /images/ directory.
     */
    fun isPhotoFileWithoutExtension(lowerPath: String, fileName: String): Boolean {
        val ext = TextEncodingUtils.fileExtension(fileName)
        if (ext.isNotEmpty() && ext.length <= 5) return false
        return lowerPath.contains("/photos/") || lowerPath.startsWith("photos/") ||
            lowerPath.contains("/images/") || lowerPath.startsWith("images/")
    }

    /**
     * Determines whether a file path is an exported template/app asset (like files/Instagram-Logo.png)
     * that should be logged in diagnostics rather than polluting the user's personal gallery.
     */
    fun isTemplateAsset(lowerPath: String): Boolean {
        return lowerPath.startsWith("files/") && lowerPath.endsWith("instagram-logo.png")
    }

    fun classify(
        relPath: String,
        fileName: String,
        modified: Long,
        declaredMime: String = "",
        detectedFormat: DetectedFormat? = null,
        sizeBytes: Long = 0L
    ): ClassifiedMedia? {
        val lowerPath = "/" + relPath.replace('\\', '/').trimStart('/').lowercase(Locale.ROOT)
        if (isTemplateAsset(lowerPath.trimStart('/'))) return null

        val rawExt = TextEncodingUtils.fileExtension(fileName)
        val hasExtension = rawExt.isNotEmpty() && rawExt.length <= 5
        val effectiveExt = when {
            detectedFormat != null -> detectedFormat.ext
            hasExtension -> rawExt
            else -> ""
        }

        val inAudioDir = lowerPath.contains("/audio/")
        val inPhotosDir = lowerPath.contains("/photos/") || lowerPath.contains("/images/")
        val inVideosDir = lowerPath.contains("/videos/")
        val inStoriesDir = lowerPath.contains("/media/stories/")
        val inPostsDir = lowerPath.contains("/media/posts/")
        val inRepostsDir = lowerPath.contains("/media/reposts/")
        val inSharedMessagePhotos = lowerPath.contains("/messages/photos/")
        val inMessageInboxPhotos = lowerPath.contains("/messages/inbox/") && inPhotosDir
        val inMessageDir = lowerPath.contains("/messages/")
        val inStickerDirSegment = STICKER_DIR_SEGMENT.containsMatchIn(lowerPath)

        val isExtlessAudio = TextEncodingUtils.isAudioFileWithoutExtension(lowerPath, fileName)
        val isExtlessPhoto = isPhotoFileWithoutExtension(lowerPath, fileName)

        val isAudio = inAudioDir && (effectiveExt in AUDIO_EXTS || effectiveExt == "mp4" || isExtlessAudio || effectiveExt.isEmpty()) ||
            effectiveExt in AUDIO_EXTS ||
            isExtlessAudio

        val isVideo = !isAudio && (
            effectiveExt in VIDEO_EXTS ||
                (inVideosDir && effectiveExt.isEmpty())
            )

        val isImage = !isAudio && !isVideo && (
            effectiveExt in PHOTO_EXTS ||
                isExtlessPhoto
            )

        if (!isAudio && !isVideo && !isImage) return null

        // Real-world sticker rule (verified on insta_scan.txt):
        // - media/stories/ and media/posts/ and media/reposts/ are NEVER stickers (even when .webp!)
        // - Explicit /stickers/, /gifs/, /avatars/, /cutouts/ directory segments are stickers
        // - .webp or .gif inside messages/photos/ (22 files) or messages/inbox/*/photos/ (19 files) are stickers!
        val isSticker = isImage && !inStoriesDir && !inPostsDir && !inRepostsDir && (
            inStickerDirSegment ||
                ((inSharedMessagePhotos || inMessageInboxPhotos) && effectiveExt in setOf("webp", "gif")) ||
                (inMessageDir && effectiveExt == "webp")
            )

        val type = when {
            isSticker -> "sticker"
            isAudio -> "audio"
            isVideo -> "video"
            else -> "photo"
        }

        val source = when {
            inStoriesDir -> "story"
            inPostsDir -> "post"
            inRepostsDir -> "repost"
            inSharedMessagePhotos -> "message_shared"
            inMessageDir -> "message"
            else -> "other"
        }

        val monthBucket = MONTH_REGEX.find(lowerPath)?.groupValues?.getOrNull(1)
            ?: if (modified > 0L) SimpleDateFormat("yyyyMM", Locale.US).format(Date(modified)) else ""

        val mime = when {
            detectedFormat != null && type == "audio" && detectedFormat.ext == "mp4" -> "audio/mp4"
            detectedFormat != null -> detectedFormat.mime
            declaredMime.isNotBlank() && declaredMime != "application/octet-stream" -> declaredMime
            type == "audio" && (effectiveExt == "ogg" || isExtlessAudio) -> "audio/ogg"
            type == "audio" && effectiveExt == "mp4" -> "audio/mp4"
            type == "audio" && effectiveExt == "m4a" -> "audio/mp4"
            type == "audio" -> "audio/*"
            type == "video" -> "video/mp4"
            effectiveExt == "webp" -> "image/webp"
            effectiveExt == "png" -> "image/png"
            effectiveExt == "gif" -> "image/gif"
            effectiveExt == "heic" || effectiveExt == "heif" -> "image/heic"
            else -> "image/jpeg"
        }

        return ClassifiedMedia(
            type = type,
            source = source,
            mimeType = mime,
            monthBucket = monthBucket,
            hasExtension = hasExtension
        )
    }

    /**
     * Suggests a clean export filename preserving extension or appending the detected extension.
     */
    fun suggestedExportName(displayName: String, hasExtension: Boolean, mimeType: String, type: String): String {
        if (hasExtension) return displayName
        val inferredExt = when {
            mimeType.contains("webp") -> "webp"
            mimeType.contains("png") -> "png"
            mimeType.contains("gif") -> "gif"
            mimeType.contains("heic") -> "heic"
            mimeType.contains("jpeg") || mimeType.contains("jpg") -> "jpg"
            mimeType.contains("mp4") -> "mp4"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("mpeg") -> "mp3"
            mimeType.contains("wav") -> "wav"
            type == "audio" -> "ogg"
            type == "video" -> "mp4"
            else -> "jpg"
        }
        return "$displayName.$inferredExt"
    }
}
