package com.example.parser

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.db.InstaVaultDatabase
import com.example.data.db.MediaEntity
import com.example.data.db.ParseLogEntity
import com.example.data.db.ReactionEntity
import com.example.data.db.ThreadEntity
import com.example.data.prefs.VaultPreferences
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Single-pass streaming ZIP scanner for real Instagram Data Export `.zip` files (955MB+, 6800+ entries).
 * - Parses HTML pages straight from the ZipInputStream (zero HTML disk bloat for huge files like 15MB saved_posts.html).
 * - Extracts media files (including extensionless audio files) to app-private `filesDir/vault_media/`
 *   so Coil and Media3 ExoPlayer have fast seekable `file://` URIs.
 * - Buffers message thread HTML temporarily so grouped threads (`message_1`, `message_2`, ...) are ordered
 *   chronologically and linked to already-extracted media reliably.
 * - Protected against Zip-Slip path traversal attacks.
 * - Supports single OR multiple split `.zip` archives merged into one organized database.
 */
class ZipExportScanner(
    private val context: Context,
    private val db: InstaVaultDatabase,
    private val prefs: VaultPreferences
) {
    private val mediaRootDir: File get() = File(context.filesDir, MEDIA_DIR_NAME)
    private val tempMsgDir: File get() = File(context.filesDir, TEMP_MSG_DIR_NAME)

    suspend fun scanZips(
        zipUris: List<Uri>,
        fullReindex: Boolean,
        isCancelled: () -> Boolean,
        onProgress: suspend (ScanProgress) -> Unit
    ): ScanProgress {
        val settings = prefs.getSettings()
        val myNames = settings.myNames

        if (fullReindex) {
            clearVaultData()
        }

        mediaRootDir.mkdirs()
        tempMsgDir.deleteRecursively()
        tempMsgDir.mkdirs()

        var totalDiscovered = 0
        var htmlTotal = 0
        var htmlProcessed = 0
        var mediaCount = 0
        var errorCount = 0
        val totalZipBytes = zipUris.sumOf { queryFileSize(it) }
        var processedZipBytes = 0L

        val threadFileRegex = Regex(
            """your_instagram_activity/messages/(inbox|broadcast|message_requests)/([^/]+)/(message|replies)_(\d+)\.html$""",
            RegexOption.IGNORE_CASE
        )

        val threadEntries = LinkedHashMap<String, MutableList<TempMessageFile>>()
        val mediaBatch = ArrayList<MediaEntity>(150)
        val nonHtmlLogs = ArrayList<ParseLogEntity>(150)

        onProgress(
            ScanProgress(
                phase = "zip_reading",
                currentFile = "",
                totalDiscovered = 0,
                htmlTotal = 0,
                htmlProcessed = 0,
                mediaCount = 0,
                errorCount = 0,
                bytesRead = 0L,
                bytesTotal = totalZipBytes
            )
        )

        try {
            for (zipUri in zipUris) {
                if (isCancelled()) break
                val rawStream = context.contentResolver.openInputStream(zipUri) ?: continue
                val countingStream = CountingInputStream(BufferedInputStream(rawStream, 64 * 1024))
                val baseOffset = processedZipBytes

                // Use UTF-8 so Arabic filenames inside the ZIP stay intact
                val zis = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                    ZipInputStream(countingStream, Charset.forName("UTF-8"))
                } else {
                    ZipInputStream(countingStream)
                }

                zis.use { zip ->
                    while (!isCancelled()) {
                        val entry = try {
                            zip.nextEntry
                        } catch (e: Exception) {
                            errorCount++
                            break
                        } ?: break

                        if (entry.isDirectory) {
                            zip.closeEntry()
                            continue
                        }

                        val sanitized = sanitizeEntryPath(entry.name)
                        if (sanitized == null) {
                            // Reject unsafe path traversal entry
                            zip.closeEntry()
                            continue
                        }

                        val relPath = stripTopWrapperFolder(sanitized)
                        val fileName = relPath.substringAfterLast('/')
                        val lowerName = fileName.lowercase(Locale.ROOT)
                        val isHtml = lowerName.endsWith(".html") || lowerName.endsWith(".htm")
                        val declaredSize = entry.size.coerceAtLeast(0L)
                        val entryModified = entry.time.coerceAtLeast(0L)

                        totalDiscovered++
                        if (isHtml) htmlTotal++

                        val nonClosing = NonClosingInputStream(zip)

                        if (isHtml) {
                            val match = threadFileRegex.find(relPath)
                            if (match != null) {
                                // Save compact thread HTML temporarily for chronological grouping & media linking after extraction
                                val category = match.groupValues[1].lowercase(Locale.ROOT)
                                val folderId = match.groupValues[2]
                                val fileOrder = match.groupValues[4].toIntOrNull()
                                    ?: MessagesParser.extractFileOrder(fileName)
                                val threadKey = "$category/$folderId"
                                val tempFile = safeChildFile(tempMsgDir, relPath)
                                if (tempFile != null) {
                                    tempFile.parentFile?.mkdirs()
                                    val writtenSize = try {
                                        FileOutputStream(tempFile).use { out ->
                                            nonClosing.copyTo(out, 32 * 1024)
                                        }
                                    } catch (e: Exception) {
                                        errorCount++
                                        db.parseLogDao().upsert(
                                            ParseLogEntity(
                                                path = relPath,
                                                category = "messages_$category",
                                                isHtml = true,
                                                sizeBytes = declaredSize,
                                                itemCount = 0,
                                                status = "error",
                                                errorMessage = (e.message ?: e.javaClass.simpleName).take(300)
                                            )
                                        )
                                        -1L
                                    }
                                    if (writtenSize >= 0L) {
                                        threadEntries.getOrPut(threadKey) { mutableListOf() }.add(
                                            TempMessageFile(
                                                relativePath = relPath,
                                                folderPath = relPath.substringBeforeLast('/'),
                                                category = category,
                                                folderId = folderId,
                                                fileOrder = fileOrder,
                                                tempFile = tempFile,
                                                sizeBytes = writtenSize
                                            )
                                        )
                                    }
                                }
                            } else {
                                // Parse non-thread HTML directly from stream (O(1) RAM even on 15MB saved_posts.html!)
                                val start = System.currentTimeMillis()
                                var extractedCount = 0
                                var status = "ok"
                                var errorMsg = ""
                                var category = "other"

                                try {
                                    val followerKind = FollowersParser.kindForPath(relPath)
                                    when {
                                        followerKind != null -> {
                                            category = "followers_$followerKind"
                                            extractedCount = FollowersParser.parseStream(
                                                inputStream = nonClosing,
                                                kind = followerKind,
                                                isCancelled = isCancelled
                                            ) { batch ->
                                                db.followerDao().insertAll(batch)
                                            }
                                        }
                                        ProfileParser.isProfileFile(relPath) -> {
                                            category = "profile"
                                            // Buffer small profile HTML (<512KB) to run both ProfileParser and ActivityParser cleanly
                                            val bytes = nonClosing.readBytesCapped(512 * 1024)
                                            val existing = db.accountDao().getSelfAccount()
                                            val updated = ProfileParser.parseIntoAccount(
                                                bytes.inputStream(),
                                                existing,
                                                isCancelled
                                            )
                                            if (updated != null) {
                                                db.accountDao().upsert(updated)
                                                extractedCount = 1
                                            }
                                            extractedCount += ActivityParser.parseStream(
                                                inputStream = bytes.inputStream(),
                                                relativePath = relPath,
                                                category = ActivityParser.categoryForPath(relPath),
                                                isCancelled = isCancelled,
                                                onActivityBatch = { db.activityDao().insertAll(it) },
                                                onGenericBatch = { db.genericRowDao().insertAll(it) }
                                            )
                                        }
                                        else -> {
                                            category = ActivityParser.categoryForPath(relPath)
                                            db.activityDao().deleteBySourceFile(relPath)
                                            db.genericRowDao().deleteBySourceFile(relPath)

                                            // Keep at most 512KB in memory for GenericHtmlParser fallback if no _a6-g blocks exist
                                            val teeStream = TeeCappedInputStream(nonClosing, 512 * 1024)
                                            var parsedCount = ActivityParser.parseStream(
                                                inputStream = teeStream,
                                                relativePath = relPath,
                                                category = category,
                                                isCancelled = isCancelled,
                                                onActivityBatch = { db.activityDao().insertAll(it) },
                                                onGenericBatch = { db.genericRowDao().insertAll(it) }
                                            )
                                            if (parsedCount == 0 && !isCancelled() && teeStream.capturedBytes().isNotEmpty()) {
                                                val (acts, gens) = GenericHtmlParser.parseFallback(
                                                    inputStream = teeStream.capturedBytes().inputStream(),
                                                    relativePath = relPath,
                                                    category = category
                                                )
                                                if (acts.isNotEmpty()) db.activityDao().insertAll(acts)
                                                if (gens.isNotEmpty()) db.genericRowDao().insertAll(gens)
                                                parsedCount = acts.size
                                            }
                                            extractedCount = parsedCount
                                        }
                                    }
                                    status = if (extractedCount > 0) "ok" else "empty"
                                } catch (e: Exception) {
                                    status = "error"
                                    errorMsg = (e.message ?: e.javaClass.simpleName).take(300)
                                    errorCount++
                                }

                                htmlProcessed++
                                db.parseLogDao().upsert(
                                    ParseLogEntity(
                                        path = relPath,
                                        category = category,
                                        isHtml = true,
                                        sizeBytes = declaredSize,
                                        itemCount = extractedCount,
                                        status = status,
                                        errorMessage = errorMsg,
                                        durationMs = System.currentTimeMillis() - start
                                    )
                                )
                            }
                        } else {
                            // Media or non-HTML asset
                            val mediaMeta = classifyMediaMeta(relPath, fileName, entryModified)
                            if (mediaMeta != null) {
                                val outFile = safeChildFile(mediaRootDir, relPath)
                                if (outFile != null) {
                                    outFile.parentFile?.mkdirs()
                                    val copiedBytes = try {
                                        FileOutputStream(outFile).use { out ->
                                            nonClosing.copyTo(out, 32 * 1024)
                                        }
                                    } catch (e: Exception) {
                                        errorCount++
                                        nonHtmlLogs.add(
                                            ParseLogEntity(
                                                path = relPath,
                                                category = "media_${mediaMeta.source}_${mediaMeta.type}",
                                                isHtml = false,
                                                sizeBytes = declaredSize,
                                                itemCount = 0,
                                                status = "error",
                                                errorMessage = (e.message ?: e.javaClass.simpleName).take(300)
                                            )
                                        )
                                        -1L
                                    }
                                    if (copiedBytes >= 0L) {
                                        mediaBatch.add(
                                            MediaEntity(
                                                uri = Uri.fromFile(outFile).toString(),
                                                relativePath = relPath,
                                                displayName = fileName,
                                                mimeType = mediaMeta.mimeType,
                                                type = mediaMeta.type,
                                                source = mediaMeta.source,
                                                monthBucket = mediaMeta.monthBucket,
                                                takenAt = entryModified,
                                                sizeBytes = copiedBytes,
                                                hasExtension = mediaMeta.hasExtension
                                            )
                                        )
                                        mediaCount++
                                        nonHtmlLogs.add(
                                            ParseLogEntity(
                                                path = relPath,
                                                category = "media_${mediaMeta.source}_${mediaMeta.type}",
                                                isHtml = false,
                                                sizeBytes = copiedBytes,
                                                itemCount = 1,
                                                status = "ok"
                                            )
                                        )
                                    }
                                }
                            } else {
                                nonHtmlLogs.add(
                                    ParseLogEntity(
                                        path = relPath,
                                        category = if (fileName.equals("no-data.txt", true)) "empty_marker" else "asset",
                                        isHtml = false,
                                        sizeBytes = declaredSize,
                                        itemCount = 0,
                                        status = if (declaredSize == 0L || fileName.equals("no-data.txt", true)) "empty" else "skipped_non_html"
                                    )
                                )
                            }

                            if (mediaBatch.size >= 150) {
                                db.mediaDao().insertAll(mediaBatch)
                                mediaBatch.clear()
                            }
                            if (nonHtmlLogs.size >= 150) {
                                db.parseLogDao().upsertAll(nonHtmlLogs)
                                nonHtmlLogs.clear()
                            }
                        }

                        zip.closeEntry()

                        if (totalDiscovered % 25 == 0 || isHtml) {
                            onProgress(
                                ScanProgress(
                                    phase = "zip_reading",
                                    currentFile = fileName,
                                    totalDiscovered = totalDiscovered,
                                    htmlTotal = htmlTotal,
                                    htmlProcessed = htmlProcessed,
                                    mediaCount = mediaCount,
                                    errorCount = errorCount,
                                    bytesRead = baseOffset + countingStream.bytesRead,
                                    bytesTotal = totalZipBytes
                                )
                            )
                        }
                    }
                }
                processedZipBytes += countingStream.bytesRead
            }

            if (mediaBatch.isNotEmpty()) db.mediaDao().insertAll(mediaBatch)
            if (nonHtmlLogs.isNotEmpty()) db.parseLogDao().upsertAll(nonHtmlLogs)

            // Phase 2: Parse all buffered message threads in exact chronological order and link extracted media
            for ((threadId, fileList) in threadEntries) {
                if (isCancelled()) break
                val firstMeta = fileList.first()
                val ordered = fileList.sortedByDescending { it.fileOrder }

                db.reactionDao().deleteByThread(threadId)
                db.messageDao().deleteByThread(threadId)
                db.mediaDao().unlinkThread(threadId)

                var threadTitle = firstMeta.folderId.substringBefore('_').ifBlank { firstMeta.folderId }
                var totalMessages = 0
                var lastTimestamp = 0L
                var lastPreview = ""
                var threadHasAudio = false
                var threadHasMedia = false
                val distinctSenders = HashSet<String>()

                for (mf in ordered) {
                    if (isCancelled()) break
                    val start = System.currentTimeMillis()
                    var count = 0
                    var status = "ok"
                    var errorMsg = ""

                    try {
                        val parsedFile = FileInputStream(mf.tempFile).use { stream ->
                            MessagesParser.parseMessageFile(
                                inputStream = stream,
                                threadId = threadId,
                                fileOrder = mf.fileOrder,
                                fallbackTitle = threadTitle,
                                myNames = myNames,
                                isCancelled = isCancelled
                            )
                        }
                        if (parsedFile.threadTitle.isNotBlank()) threadTitle = parsedFile.threadTitle
                        if (parsedFile.hasAudio) threadHasAudio = true
                        if (parsedFile.hasMedia) threadHasMedia = true

                        val msgList = parsedFile.messagesOldestFirst
                        count = msgList.size
                        for (chunk in msgList.chunked(200)) {
                            val ids = db.messageDao().insertAll(chunk.map { it.entity })
                            val reactionBatch = mutableListOf<ReactionEntity>()
                            chunk.forEachIndexed { idx, parsed ->
                                val msgId = ids[idx]
                                distinctSenders.add(parsed.entity.sender)
                                if (parsed.entity.timestamp >= lastTimestamp) {
                                    lastTimestamp = parsed.entity.timestamp
                                    lastPreview = when {
                                        parsed.entity.text.isNotBlank() -> parsed.entity.text.take(120)
                                        parsed.mediaRefs.isNotEmpty() -> "📎 ${parsed.mediaRefs.size}"
                                        parsed.entity.shareUrl.isNotBlank() -> "🔗 ${parsed.entity.shareCaption.ifBlank { parsed.entity.shareUrl }.take(80)}"
                                        else -> ""
                                    }
                                }
                                parsed.reactions.forEach { reactionBatch.add(it.copy(messageId = msgId)) }
                                parsed.mediaRefs.forEach { ref ->
                                    val cleanSuffix = ref.replace('\\', '/')
                                        .substringAfter("your_instagram_activity/")
                                        .trimStart('/')
                                    val linked = db.mediaDao().linkByPathSuffix(cleanSuffix, msgId, threadId)
                                    if (linked == 0) {
                                        db.mediaDao().linkByPathSuffix(ref.substringAfterLast('/'), msgId, threadId)
                                    }
                                }
                            }
                            if (reactionBatch.isNotEmpty()) db.reactionDao().insertAll(reactionBatch)
                        }
                        totalMessages += count
                        status = if (count > 0) "ok" else "empty"
                    } catch (e: Exception) {
                        status = "error"
                        errorMsg = (e.message ?: e.javaClass.simpleName).take(300)
                        errorCount++
                    }

                    htmlProcessed++
                    db.parseLogDao().upsert(
                        ParseLogEntity(
                            path = mf.relativePath,
                            category = "messages_${firstMeta.category}",
                            isHtml = true,
                            sizeBytes = mf.sizeBytes,
                            itemCount = count,
                            status = status,
                            errorMessage = errorMsg,
                            durationMs = System.currentTimeMillis() - start
                        )
                    )
                    onProgress(
                        ScanProgress(
                            phase = "messages",
                            currentFile = threadTitle,
                            totalDiscovered = totalDiscovered,
                            htmlTotal = htmlTotal,
                            htmlProcessed = htmlProcessed,
                            mediaCount = mediaCount,
                            errorCount = errorCount,
                            bytesRead = totalZipBytes,
                            bytesTotal = totalZipBytes
                        )
                    )
                }

                if (totalMessages > 0 || !isCancelled()) {
                    db.threadDao().upsert(
                        ThreadEntity(
                            threadId = threadId,
                            title = threadTitle,
                            category = firstMeta.category,
                            isGroup = distinctSenders.size > 2,
                            lastMessageAt = lastTimestamp,
                            messageCount = totalMessages,
                            hasAudio = threadHasAudio,
                            hasMedia = threadHasMedia,
                            lastMessagePreview = lastPreview,
                            folderPath = firstMeta.folderPath
                        )
                    )
                }
            }
        } finally {
            // Always clean up temporary message HTML directory
            tempMsgDir.deleteRecursively()
        }

        val finalPhase = if (isCancelled()) "cancelled" else "done"
        prefs.updateIndexStats(
            discoveredFiles = totalDiscovered,
            htmlFiles = htmlTotal,
            lastIndexedAt = System.currentTimeMillis(),
            complete = !isCancelled()
        )
        val result = ScanProgress(
            phase = finalPhase,
            currentFile = "",
            totalDiscovered = totalDiscovered,
            htmlTotal = htmlTotal,
            htmlProcessed = htmlProcessed,
            mediaCount = mediaCount,
            errorCount = errorCount,
            bytesRead = totalZipBytes,
            bytesTotal = totalZipBytes
        )
        onProgress(result)
        return result
    }

    private suspend fun clearVaultData() {
        db.accountDao().clearAll()
        db.followerDao().clearAll()
        db.threadDao().clearAll()
        db.messageDao().clearAll()
        db.mediaDao().clearAll()
        db.reactionDao().clearAll()
        db.activityDao().clearAll()
        db.parseLogDao().clearAll()
        db.genericRowDao().clearAll()
        prefs.clearIndexStats()
        mediaRootDir.deleteRecursively()
        tempMsgDir.deleteRecursively()
    }

    private fun queryFileSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0).coerceAtLeast(0L) else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private data class TempMessageFile(
        val relativePath: String,
        val folderPath: String,
        val category: String,
        val folderId: String,
        val fileOrder: Int,
        val tempFile: File,
        val sizeBytes: Long
    )

    private data class MediaMeta(
        val type: String,
        val source: String,
        val mimeType: String,
        val monthBucket: String,
        val hasExtension: Boolean
    )

    private fun classifyMediaMeta(relPath: String, fileName: String, modified: Long): MediaMeta? {
        val lowerPath = relPath.lowercase(Locale.ROOT)
        val ext = TextEncodingUtils.fileExtension(fileName)
        val isExtlessAudio = TextEncodingUtils.isAudioFileWithoutExtension(lowerPath, fileName)

        val isPhoto = ext in setOf("jpg", "jpeg", "png", "gif", "heic") || (ext == "webp" && !lowerPath.contains("sticker"))
        val isSticker = lowerPath.contains("sticker") && ext in setOf("webp", "png", "gif")
        val isVideo = ext in setOf("mp4", "mov", "webm", "mkv", "3gp", "avi") && !lowerPath.contains("/audio/")
        val isAudio = isExtlessAudio || ext in setOf("ogg", "opus", "mp3", "m4a", "aac", "wav") || (lowerPath.contains("/audio/") && ext == "mp4")

        if (!isPhoto && !isSticker && !isVideo && !isAudio) return null

        val type = when {
            isSticker -> "sticker"
            isAudio -> "audio"
            isVideo -> "video"
            else -> "photo"
        }
        val source = when {
            lowerPath.contains("media/stories/") -> "story"
            lowerPath.contains("media/posts/") -> "post"
            lowerPath.contains("media/reposts/") -> "repost"
            lowerPath.contains("/messages/") -> "message"
            else -> "other"
        }
        val monthBucket = Regex("(?:stories|posts|reposts)/(\\d{6})/").find(lowerPath)?.groupValues?.getOrNull(1)
            ?: if (modified > 0L) SimpleDateFormat("yyyyMM", Locale.US).format(Date(modified)) else ""

        val mime = when {
            type == "audio" && (ext == "ogg" || isExtlessAudio) -> "audio/ogg"
            type == "audio" && ext == "mp4" -> "audio/mp4"
            type == "audio" -> "audio/*"
            type == "video" -> "video/mp4"
            ext == "webp" -> "image/webp"
            ext == "png" -> "image/png"
            else -> "image/jpeg"
        }
        return MediaMeta(type, source, mime, monthBucket, ext.isNotEmpty())
    }

    private fun InputStream.readBytesCapped(maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (total < maxBytes) {
            val r = read(buf, 0, minOf(buf.size, maxBytes - total))
            if (r <= 0) break
            out.write(buf, 0, r)
            total += r
        }
        return out.toByteArray()
    }

    private class NonClosingInputStream(input: InputStream) : FilterInputStream(input) {
        override fun close() {
            // Do not close the parent ZipInputStream when an entry parser calls close()
        }
    }

    private class TeeCappedInputStream(input: InputStream, private val maxCapture: Int) : FilterInputStream(input) {
        private val capture = java.io.ByteArrayOutputStream()
        private var overflowed = false

        override fun read(): Int = super.read().also { b ->
            if (b >= 0 && !overflowed) {
                if (capture.size() < maxCapture) capture.write(b) else overflowed = true
            }
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { count ->
                if (count > 0 && !overflowed) {
                    if (capture.size() + count <= maxCapture) {
                        capture.write(b, off, count)
                    } else {
                        overflowed = true
                        capture.reset()
                    }
                }
            }

        fun capturedBytes(): ByteArray = if (overflowed) ByteArray(0) else capture.toByteArray()
    }

    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        var bytesRead: Long = 0L
        override fun read(): Int = super.read().also { if (it >= 0) bytesRead++ }
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it > 0) bytesRead += it }
    }

    companion object {
        const val MEDIA_DIR_NAME = "vault_media"
        const val TEMP_MSG_DIR_NAME = "vault_msg_tmp"

        private val KNOWN_ROOT_DIRS = setOf(
            "ads_information",
            "apps_and_websites_off_of_instagram",
            "connections",
            "files",
            "logged_information",
            "media",
            "personal_information",
            "preferences",
            "security_and_login_information",
            "your_instagram_activity"
        )

        /**
         * Normalizes ZIP entry path and blocks Zip-Slip traversal attempts (`..`).
         */
        fun sanitizeEntryPath(rawName: String): String? {
            val normalized = rawName.replace('\\', '/').trimStart('/')
            if (normalized.isEmpty()) return null
            val parts = normalized.split('/').filter { it.isNotEmpty() }
            if (parts.any { it == ".." || it == "." }) return null
            return parts.joinToString("/")
        }

        /**
         * Strips top-level Instagram export wrapper folder (e.g. `instagram-xei5h-2026-12-31-abc/...`)
         * so downstream parsers match canonical paths regardless of zip root structure.
         */
        fun stripTopWrapperFolder(sanitizedPath: String): String {
            val parts = sanitizedPath.split('/')
            if (parts.size >= 2 && parts[0].lowercase(Locale.ROOT) !in KNOWN_ROOT_DIRS) {
                val secondLower = parts[1].lowercase(Locale.ROOT)
                if (secondLower in KNOWN_ROOT_DIRS || secondLower == "start_here.html") {
                    return parts.drop(1).joinToString("/")
                }
            }
            return sanitizedPath
        }

        fun safeChildFile(baseDir: File, relativePath: String): File? {
            val target = File(baseDir, relativePath)
            val baseCanonical = baseDir.canonicalPath + File.separator
            val targetCanonical = target.canonicalPath
            return if (targetCanonical.startsWith(baseCanonical)) target else null
        }

        fun deleteExtractedVaultFiles(context: Context) {
            File(context.filesDir, MEDIA_DIR_NAME).deleteRecursively()
            File(context.filesDir, TEMP_MSG_DIR_NAME).deleteRecursively()
        }
    }
}
