package com.example.parser

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.example.data.db.InstaVaultDatabase
import com.example.data.db.MediaEntity
import com.example.data.db.MediaMessageLink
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

        val freeBytes = runCatching {
            android.os.StatFs(context.filesDir.absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)
        val totalZipBytes = zipUris.sumOf { queryFileSize(it) }

        // IMPORTANT: check free space BEFORE deleting anything, so an existing index is never lost.
        // ZIP media is extracted 1:1 into app storage, so we need roughly 1.3x the ZIP size
        // (extracted media + temporary message HTML + safety margin).
        if (totalZipBytes > 0L) {
            val requiredBytes = (totalZipBytes * 1.3).toLong() + (64L * 1024L * 1024L)
            if (freeBytes < requiredBytes) {
                val needMb = requiredBytes / (1024L * 1024L)
                val freeMb = freeBytes / (1024L * 1024L)
                val errResult = ScanProgress(
                    phase = "error",
                    currentFile = "Not enough storage: need about $needMb MB free, only $freeMb MB available. Nothing was deleted.",
                    totalDiscovered = 0,
                    htmlTotal = 0,
                    htmlProcessed = 0,
                    mediaCount = 0,
                    errorCount = 1,
                    bytesRead = 0L,
                    bytesTotal = totalZipBytes
                )
                onProgress(errResult)
                return errResult
            }
        }

        if (fullReindex) {
            clearVaultData()
        }

        mediaRootDir.mkdirs()
        tempMsgDir.deleteRecursively()
        tempMsgDir.mkdirs()

        val completedPaths = if (!fullReindex) {
            db.parseLogDao().getCompletedPaths().toHashSet()
        } else {
            emptySet()
        }

        var totalDiscovered = 0
        var htmlTotal = 0
        var htmlProcessed = 0
        var mediaCount = 0
        var errorCount = 0
        var processedZipBytes = 0L

        val threadEntries = LinkedHashMap<String, MutableList<TempMessageFile>>()
        val mediaBatch = ArrayList<MediaEntity>(200)
        val logBatch = ArrayList<ParseLogEntity>(200)

        suspend fun flushLogsIfNeeded(force: Boolean = false) {
            if (logBatch.size >= 200 || (force && logBatch.isNotEmpty())) {
                db.parseLogDao().upsertAll(logBatch)
                logBatch.clear()
            }
        }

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
                val rawStream = context.contentResolver.openInputStream(zipUri) ?: run {
                    errorCount++
                    logBatch.add(
                        ParseLogEntity(
                            path = zipUri.toString(),
                            category = "zip_archive",
                            isHtml = false,
                            sizeBytes = 0L,
                            itemCount = 0,
                            status = "error",
                            errorMessage = "Could not open ZIP input stream"
                        )
                    )
                    continue
                }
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
                            logBatch.add(
                                ParseLogEntity(
                                    path = "zip_entry_error_$errorCount",
                                    category = "zip_archive",
                                    isHtml = false,
                                    sizeBytes = 0L,
                                    itemCount = 0,
                                    status = "error",
                                    errorMessage = (e.message ?: e.javaClass.simpleName).take(300)
                                )
                            )
                            break
                        } ?: break

                        if (entry.isDirectory) {
                            runCatching { zip.closeEntry() }
                            continue
                        }

                        val sanitized = sanitizeEntryPath(entry.name)
                        if (sanitized == null) {
                            errorCount++
                            logBatch.add(
                                ParseLogEntity(
                                    path = entry.name.take(240),
                                    category = "zip_unsafe_path",
                                    isHtml = false,
                                    sizeBytes = entry.size.coerceAtLeast(0L),
                                    itemCount = 0,
                                    status = "error",
                                    errorMessage = "Rejected unsafe path traversal entry"
                                )
                            )
                            runCatching { zip.closeEntry() }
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

                        // True resume support: skip already-processed non-thread entries cleanly
                        if (!fullReindex && relPath in completedPaths) {
                            if (isHtml) htmlProcessed++
                            runCatching { zip.closeEntry() }
                            continue
                        }

                        val nonClosing = NonClosingInputStream(zip)

                        if (isHtml) {
                            val stdMatch = MediaClassifier.THREAD_FILE_REGEX.find(relPath)
                            val aiMatch = if (stdMatch == null) MediaClassifier.AI_CONVERSATION_REGEX.find(relPath) else null

                            if (stdMatch != null || aiMatch != null) {
                                val category = if (stdMatch != null) stdMatch.groupValues[1].lowercase(Locale.ROOT) else "ai_conversations"
                                val folderId = if (stdMatch != null) stdMatch.groupValues[2] else aiMatch!!.groupValues[1]
                                val fileOrder = if (stdMatch != null) {
                                    stdMatch.groupValues[4].toIntOrNull() ?: MessagesParser.extractFileOrder(fileName)
                                } else {
                                    1
                                }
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
                                        logBatch.add(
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
                                            db.followerDao().deleteByKind(followerKind)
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
                                            val bytes = nonClosing.readBytesCapped(2 * 1024 * 1024)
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

                                            val teeStream = TeeCappedInputStream(nonClosing, 16 * 1024 * 1024)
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
                                logBatch.add(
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
                            // Extract candidate media files (including extensionless photos & audio)
                            val preMeta = MediaClassifier.classify(relPath, fileName, entryModified, sizeBytes = declaredSize)
                            if (preMeta != null) {
                                val outFile = safeChildFile(mediaRootDir, relPath)
                                if (outFile != null) {
                                    outFile.parentFile?.mkdirs()
                                    val copiedBytes = try {
                                        // Do not copy twice: when the exact file is already extracted (resume / re-index),
                                        // drain the ZIP entry without rewriting the file to disk.
                                        if (!fullReindex && outFile.isFile && declaredSize > 0L && outFile.length() == declaredSize) {
                                            val drain = ByteArray(32 * 1024)
                                            while (nonClosing.read(drain) >= 0) {
                                                // Drain this ZIP entry without rewriting the already extracted file.
                                            }
                                            outFile.length()
                                        } else {
                                            FileOutputStream(outFile).use { out ->
                                                nonClosing.copyTo(out, 32 * 1024)
                                            }
                                        }
                                    } catch (e: Exception) {
                                        errorCount++
                                        logBatch.add(
                                            ParseLogEntity(
                                                path = relPath,
                                                category = "media_${preMeta.source}_${preMeta.type}",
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
                                        // Detect true format from magic bytes for extensionless OR webp/sticker precision
                                        val detected = if (!preMeta.hasExtension || preMeta.type == "photo" || preMeta.type == "sticker") {
                                            MediaClassifier.detectFormatFromFile(outFile)
                                        } else null
                                        val finalMeta = MediaClassifier.classify(
                                            relPath = relPath,
                                            fileName = fileName,
                                            modified = entryModified,
                                            detectedFormat = detected,
                                            sizeBytes = copiedBytes
                                        ) ?: preMeta

                                        mediaBatch.add(
                                            MediaEntity(
                                                uri = Uri.fromFile(outFile).toString(),
                                                relativePath = relPath,
                                                displayName = fileName,
                                                mimeType = finalMeta.mimeType,
                                                type = finalMeta.type,
                                                source = finalMeta.source,
                                                monthBucket = finalMeta.monthBucket,
                                                takenAt = entryModified,
                                                sizeBytes = copiedBytes,
                                                hasExtension = finalMeta.hasExtension
                                            )
                                        )
                                        mediaCount++
                                        logBatch.add(
                                            ParseLogEntity(
                                                path = relPath,
                                                category = "media_${finalMeta.source}_${finalMeta.type}",
                                                isHtml = false,
                                                sizeBytes = copiedBytes,
                                                itemCount = 1,
                                                status = "ok"
                                            )
                                        )
                                    }
                                } else {
                                    errorCount++
                                    logBatch.add(
                                        ParseLogEntity(
                                            path = relPath,
                                            category = "media_unsafe",
                                            isHtml = false,
                                            sizeBytes = declaredSize,
                                            itemCount = 0,
                                            status = "error",
                                            errorMessage = "Could not safely resolve destination path"
                                        )
                                    )
                                }
                            } else {
                                val isEmptyMarker = fileName.equals("no-data.txt", true) || declaredSize == 0L
                                val isAppAsset = MediaClassifier.isTemplateAsset(relPath.lowercase(Locale.ROOT))
                                logBatch.add(
                                    ParseLogEntity(
                                        path = relPath,
                                        category = when {
                                            isEmptyMarker -> "empty_marker"
                                            isAppAsset -> "app_asset"
                                            else -> "asset"
                                        },
                                        isHtml = false,
                                        sizeBytes = declaredSize,
                                        itemCount = 0,
                                        status = if (isEmptyMarker) "empty" else "skipped_non_html"
                                    )
                                )
                            }

                            if (mediaBatch.size >= 200) {
                                db.mediaDao().insertAll(mediaBatch)
                                mediaBatch.clear()
                            }
                        }

                        flushLogsIfNeeded()
                        runCatching { zip.closeEntry() }

                        if (totalDiscovered % 30 == 0 || isHtml) {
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

            if (mediaBatch.isNotEmpty()) {
                db.mediaDao().insertAll(mediaBatch)
                mediaBatch.clear()
            }
            flushLogsIfNeeded(force = true)

            // Build O(1) in-memory media path lookup ONCE before parsing messages (huge speedup + zero collisions!)
            val mediaResolver = MediaLinkResolver(db.mediaDao().getAllPathIds())

            // Own names = custom names + account username/display name parsed from the profile files.
            val selfAccount = db.accountDao().getSelfAccount()
            val effectiveMyNames: Set<String> = buildSet {
                addAll(myNames)
                selfAccount?.username?.takeIf { it.isNotBlank() && !it.equals("account", ignoreCase = true) }?.let { add(it) }
                selfAccount?.displayName?.takeIf { it.isNotBlank() }?.let { add(it) }
            }

            // Phase 2: Parse all buffered message threads (including ai_conversations) chronologically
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
                                myNames = effectiveMyNames,
                                isCancelled = isCancelled
                            )
                        }
                        if (parsedFile.threadTitle.isNotBlank()) threadTitle = parsedFile.threadTitle
                        if (parsedFile.hasAudio) threadHasAudio = true
                        if (parsedFile.hasMedia) threadHasMedia = true

                        val msgList = parsedFile.messagesOldestFirst
                        count = msgList.size
                        for (chunk in msgList.chunked(250)) {
                            // One transaction per chunk: message rows + reactions + media links together.
                            db.withTransaction {
                                val ids = db.messageDao().insertAll(chunk.map { it.entity })
                                val reactionBatch = mutableListOf<ReactionEntity>()
                                val linkBatch = ArrayList<MediaMessageLink>()
                                chunk.forEachIndexed { idx, parsed ->
                                    val msgId = ids[idx]
                                    distinctSenders.add(parsed.entity.sender)
                                    if (parsed.entity.timestamp >= lastTimestamp) {
                                        lastTimestamp = parsed.entity.timestamp
                                        lastPreview = when {
                                            parsed.entity.text.isNotBlank() -> parsed.entity.text.take(120)
                                            parsed.mediaRefs.isNotEmpty() -> "\uD83D\uDCCE ${parsed.mediaRefs.size}"
                                            parsed.entity.shareUrl.isNotBlank() -> "\uD83D\uDD17 ${parsed.entity.shareCaption.ifBlank { parsed.entity.shareUrl }.take(80)}"
                                            else -> ""
                                        }
                                    }
                                    parsed.reactions.forEach { reactionBatch.add(it.copy(messageId = msgId)) }
                                    parsed.mediaRefs.forEach { ref ->
                                        mediaResolver.resolve(ref, firstMeta.folderPath)?.let { mediaId ->
                                            linkBatch.add(MediaMessageLink(mediaId, msgId))
                                        }
                                    }
                                }
                                if (reactionBatch.isNotEmpty()) db.reactionDao().insertAll(reactionBatch)
                                if (linkBatch.isNotEmpty()) db.mediaDao().linkAll(linkBatch, threadId)
                            }
                        }
                        totalMessages += count
                        status = if (count > 0) "ok" else "empty"
                    } catch (e: Exception) {
                        status = "error"
                        errorMsg = (e.message ?: e.javaClass.simpleName).take(300)
                        errorCount++
                    }

                    htmlProcessed++
                    logBatch.add(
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
                    flushLogsIfNeeded()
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
            flushLogsIfNeeded(force = true)
        } finally {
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
                    }
                }
            }

        fun capturedBytes(): ByteArray = capture.toByteArray()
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
