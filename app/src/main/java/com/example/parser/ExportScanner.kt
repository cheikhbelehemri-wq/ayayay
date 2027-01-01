package com.example.parser

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.withTransaction
import com.example.data.db.InstaVaultDatabase
import com.example.data.db.MediaEntity
import com.example.data.db.MediaMessageLink
import com.example.data.db.ParseLogEntity
import com.example.data.db.ReactionEntity
import com.example.data.db.ThreadEntity
import com.example.data.prefs.VaultPreferences
import java.util.ArrayDeque
import java.util.Locale

data class DiscoveredFile(
    val uri: Uri,
    val relativePath: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long
)

data class ScanProgress(
    val phase: String, // scanning, zip_reading, media, html, messages, done, cancelled
    val currentFile: String,
    val totalDiscovered: Int,
    val htmlTotal: Int,
    val htmlProcessed: Int,
    val mediaCount: Int,
    val errorCount: Int,
    val bytesRead: Long = 0L,
    val bytesTotal: Long = 0L
)

/**
 * Walks an entire Instagram Data Export SAF tree using DocumentsContract (fast bulk cursor queries),
 * discovers EVERY file (no hardcoded list!), indexes all media (including extensionless audio files),
 * parses every HTML page with streaming parsers, and records every single file in parse_log.
 */
class ExportScanner(
    private val context: Context,
    private val db: InstaVaultDatabase,
    private val prefs: VaultPreferences
) {
    private val resolver: ContentResolver = context.contentResolver

    suspend fun scanAndIndex(
        treeUri: Uri,
        fullReindex: Boolean,
        isCancelled: () -> Boolean,
        onProgress: suspend (ScanProgress) -> Unit
    ): ScanProgress {
        val settings = prefs.getSettings()
        val myNames = settings.myNames

        if (fullReindex) {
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
        }

        // Phase 1: Discover ALL files recursively with an explicit stack (no recursion overflow)
        onProgress(ScanProgress("scanning", "", 0, 0, 0, 0, 0))
        val allFiles = discoverAllFiles(treeUri, isCancelled) { count, name ->
            onProgress(ScanProgress("scanning", name, count, 0, 0, 0, 0))
        }

        if (isCancelled()) {
            return ScanProgress("cancelled", "", allFiles.size, 0, 0, 0, 0)
        }

        val htmlFiles = allFiles.filter { it.displayName.lowercase(Locale.ROOT).endsWith(".html") || it.displayName.lowercase(Locale.ROOT).endsWith(".htm") }
        val nonHtmlFiles = allFiles.filterNot { it.displayName.lowercase(Locale.ROOT).endsWith(".html") || it.displayName.lowercase(Locale.ROOT).endsWith(".htm") }

        var errorCount = 0
        var mediaCount = 0
        var htmlProcessed = 0

        // Phase 2: Index all media files (including extensionless audio files in /audio/ folders!)
        val mediaBatch = ArrayList<MediaEntity>(200)
        val nonHtmlLogBatch = ArrayList<ParseLogEntity>(200)

        for (file in nonHtmlFiles) {
            if (isCancelled()) break
            val mediaEntity = classifyMedia(file)
            if (mediaEntity != null) {
                mediaBatch.add(mediaEntity)
                mediaCount++
                nonHtmlLogBatch.add(
                    ParseLogEntity(
                        path = file.relativePath,
                        category = "media_${mediaEntity.source}_${mediaEntity.type}",
                        isHtml = false,
                        sizeBytes = file.sizeBytes,
                        itemCount = 1,
                        status = "ok"
                    )
                )
            } else {
                nonHtmlLogBatch.add(
                    ParseLogEntity(
                        path = file.relativePath,
                        category = if (file.displayName.equals("no-data.txt", true)) "empty_marker" else "asset",
                        isHtml = false,
                        sizeBytes = file.sizeBytes,
                        itemCount = 0,
                        status = if (file.sizeBytes == 0L || file.displayName.equals("no-data.txt", true)) "empty" else "skipped_non_html"
                    )
                )
            }

            if (mediaBatch.size >= 200) {
                db.mediaDao().insertAll(mediaBatch)
                mediaBatch.clear()
                onProgress(ScanProgress("media", file.displayName, allFiles.size, htmlFiles.size, 0, mediaCount, 0))
            }
            if (nonHtmlLogBatch.size >= 200) {
                db.parseLogDao().upsertAll(nonHtmlLogBatch)
                nonHtmlLogBatch.clear()
            }
        }
        if (mediaBatch.isNotEmpty()) db.mediaDao().insertAll(mediaBatch)
        if (nonHtmlLogBatch.isNotEmpty()) db.parseLogDao().upsertAll(nonHtmlLogBatch)

        if (isCancelled()) {
            prefs.updateIndexStats(allFiles.size, htmlFiles.size, System.currentTimeMillis(), false)
            return ScanProgress("cancelled", "", allFiles.size, htmlFiles.size, 0, mediaCount, 0)
        }

        // Partition HTML files: message thread files (inbox/broadcast/message_requests/ai_conversations) vs all other HTML
        data class ThreadHtmlEntry(
            val file: DiscoveredFile,
            val category: String,
            val folderId: String,
            val fileOrder: Int
        )

        val threadGroups = LinkedHashMap<String, MutableList<ThreadHtmlEntry>>()
        val otherHtmlFiles = ArrayList<DiscoveredFile>()

        for (file in htmlFiles) {
            val normalizedPath = file.relativePath.replace('\\', '/')
            val stdMatch = MediaClassifier.THREAD_FILE_REGEX.find(normalizedPath)
            val aiMatch = if (stdMatch == null) MediaClassifier.AI_CONVERSATION_REGEX.find(normalizedPath) else null
            if (stdMatch != null) {
                val category = stdMatch.groupValues[1].lowercase(Locale.ROOT)
                val folderId = stdMatch.groupValues[2]
                val fileOrder = stdMatch.groupValues[4].toIntOrNull() ?: MessagesParser.extractFileOrder(file.displayName)
                val threadKey = "$category/$folderId"
                threadGroups.getOrPut(threadKey) { mutableListOf() }.add(
                    ThreadHtmlEntry(file, category, folderId, fileOrder)
                )
            } else if (aiMatch != null) {
                val folderId = aiMatch.groupValues[1]
                val threadKey = "ai_conversations/$folderId"
                threadGroups.getOrPut(threadKey) { mutableListOf() }.add(
                    ThreadHtmlEntry(file, "ai_conversations", folderId, 1)
                )
            } else {
                otherHtmlFiles.add(file)
            }
        }

        // Prioritize profile & followers first so Home/Profile populate early
        val sortedOtherHtml = otherHtmlFiles.sortedWith(
            compareBy<DiscoveredFile> {
                when {
                    ProfileParser.isProfileFile(it.relativePath) -> 0
                    FollowersParser.kindForPath(it.relativePath) != null -> 1
                    else -> 2
                }
            }.thenBy { it.sizeBytes }
        )

        // Phase 3: Parse non-thread HTML files (followers, profile, saved, comments, stories, ads, security, generic)
        for (file in sortedOtherHtml) {
            if (isCancelled()) break

            if (!fullReindex) {
                val prevStatus = db.parseLogDao().getStatus(file.relativePath)
                if (prevStatus == "ok" || prevStatus == "empty") {
                    htmlProcessed++
                    continue
                }
            }

            val start = System.currentTimeMillis()
            var extractedCount = 0
            var status = "ok"
            var errorMsg = ""
            var category = "other"

            try {
                val followerKind = FollowersParser.kindForPath(file.relativePath)
                when {
                    followerKind != null -> {
                        category = "followers_$followerKind"
                        db.followerDao().deleteByKind(followerKind)
                        openStream(file.uri)?.use { stream ->
                            extractedCount = FollowersParser.parseStream(
                                inputStream = stream,
                                kind = followerKind,
                                isCancelled = isCancelled
                            ) { batch ->
                                db.followerDao().insertAll(batch)
                            }
                        } ?: error("Cannot open stream")
                    }
                    ProfileParser.isProfileFile(file.relativePath) -> {
                        category = "profile"
                        val existing = db.accountDao().getSelfAccount()
                        openStream(file.uri)?.use { stream ->
                            val updated = ProfileParser.parseIntoAccount(stream, existing, isCancelled)
                            if (updated != null) {
                                db.accountDao().upsert(updated)
                                extractedCount = 1
                            }
                        } ?: error("Cannot open stream")
                        // Also capture full activity rows from profile pages so nothing is missed
                        db.activityDao().deleteBySourceFile(file.relativePath)
                        openStream(file.uri)?.use { stream ->
                            val actCount = ActivityParser.parseStream(
                                inputStream = stream,
                                relativePath = file.relativePath,
                                category = ActivityParser.categoryForPath(file.relativePath),
                                isCancelled = isCancelled,
                                onActivityBatch = { db.activityDao().insertAll(it) },
                                onGenericBatch = { db.genericRowDao().insertAll(it) }
                            )
                            extractedCount += actCount
                        }
                    }
                    else -> {
                        category = ActivityParser.categoryForPath(file.relativePath)
                        db.activityDao().deleteBySourceFile(file.relativePath)
                        db.genericRowDao().deleteBySourceFile(file.relativePath)
                        openStream(file.uri)?.use { stream ->
                            extractedCount = ActivityParser.parseStream(
                                inputStream = stream,
                                relativePath = file.relativePath,
                                category = category,
                                isCancelled = isCancelled,
                                onActivityBatch = { db.activityDao().insertAll(it) },
                                onGenericBatch = { db.genericRowDao().insertAll(it) }
                            )
                        } ?: error("Cannot open stream")

                        // Fallback to generic table/paragraph extraction if zero _a6-g blocks were found
                        if (extractedCount == 0 && !isCancelled() && file.sizeBytes > 0L) {
                            openStream(file.uri)?.use { stream ->
                                val (acts, gens) = GenericHtmlParser.parseFallback(
                                    inputStream = stream,
                                    relativePath = file.relativePath,
                                    category = category
                                )
                                if (acts.isNotEmpty()) db.activityDao().insertAll(acts)
                                if (gens.isNotEmpty()) db.genericRowDao().insertAll(gens)
                                extractedCount = acts.size
                            }
                        }
                    }
                }
                status = if (extractedCount > 0) "ok" else "empty"
            } catch (e: Exception) {
                status = "error"
                errorMsg = e.message ?: e.javaClass.simpleName
                errorCount++
            }

            htmlProcessed++
            db.parseLogDao().upsert(
                ParseLogEntity(
                    path = file.relativePath,
                    category = category,
                    isHtml = true,
                    sizeBytes = file.sizeBytes,
                    itemCount = extractedCount,
                    status = status,
                    errorMessage = errorMsg.take(300),
                    durationMs = System.currentTimeMillis() - start
                )
            )
            onProgress(ScanProgress("html", file.displayName, allFiles.size, htmlFiles.size, htmlProcessed, mediaCount, errorCount))
        }

        // Phase 4: Parse grouped message threads (message_1.html, ..., replies_1.html, ai_conversations/threadformailbox*.html)
        val linkResolver = MediaLinkResolver(db.mediaDao().getAllPathIds())
        val threadLogBatch = ArrayList<ParseLogEntity>(200)

        // Own names = custom names + account username/display name parsed from the profile files
        // (profile files are parsed in Phase 3, before this phase).
        val selfAccount = db.accountDao().getSelfAccount()
        val effectiveMyNames: Set<String> = buildSet {
            addAll(myNames)
            selfAccount?.username?.takeIf { it.isNotBlank() && !it.equals("account", ignoreCase = true) }?.let { add(it) }
            selfAccount?.displayName?.takeIf { it.isNotBlank() }?.let { add(it) }
        }

        for ((threadId, entries) in threadGroups) {
            if (isCancelled()) break

            val alreadyAllDone = !fullReindex && entries.all { entry ->
                val s = db.parseLogDao().getStatus(entry.file.relativePath)
                s == "ok" || s == "empty"
            }
            if (alreadyAllDone) {
                htmlProcessed += entries.size
                continue
            }

            val firstCategory = entries.first().category
            val folderId = entries.first().folderId
            val folderPath = entries.first().file.relativePath.replace('\\', '/').substringBeforeLast('/', "")

            // Sort message files descending by file number so message_3 (oldest) is inserted before message_1 (newest)
            val orderedFiles = entries.sortedByDescending { it.fileOrder }

            db.reactionDao().deleteByThread(threadId)
            db.messageDao().deleteByThread(threadId)
            db.mediaDao().unlinkThread(threadId)

            var threadTitle = if (firstCategory == "ai_conversations") {
                "AI • ${folderId.substringBefore('_').take(24)}"
            } else {
                folderId.substringBefore('_').ifBlank { folderId }
            }
            var totalMessages = 0
            var lastTimestamp = 0L
            var lastPreview = ""
            var threadHasAudio = false
            var threadHasMedia = false
            val distinctSenders = HashSet<String>()

            for (entry in orderedFiles) {
                if (isCancelled()) break
                val file = entry.file
                val start = System.currentTimeMillis()
                val fileOrder = entry.fileOrder
                var count = 0
                var status = "ok"
                var errorMsg = ""

                try {
                    val parsedFile = openStream(file.uri)?.use { stream ->
                        MessagesParser.parseMessageFile(
                            inputStream = stream,
                            threadId = threadId,
                            fileOrder = fileOrder,
                            fallbackTitle = threadTitle,
                            myNames = effectiveMyNames,
                            isCancelled = isCancelled
                        )
                    } ?: error("Cannot open stream")

                    if (parsedFile.threadTitle.isNotBlank()) threadTitle = parsedFile.threadTitle
                    if (parsedFile.hasAudio) threadHasAudio = true
                    if (parsedFile.hasMedia) threadHasMedia = true

                    val msgList = parsedFile.messagesOldestFirst
                    count = msgList.size
                    if (msgList.isNotEmpty()) {
                        // Insert in chunks and link reactions + media inside ONE transaction per chunk
                        for (chunk in msgList.chunked(200)) {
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
                                    parsed.reactions.forEach { r ->
                                        reactionBatch.add(r.copy(messageId = msgId))
                                    }
                                    parsed.mediaRefs.forEach { ref ->
                                        val resolvedId = linkResolver.resolve(ref, folderPath)
                                        if (resolvedId != null) {
                                            linkBatch.add(MediaMessageLink(resolvedId, msgId))
                                        }
                                    }
                                }
                                if (reactionBatch.isNotEmpty()) {
                                    db.reactionDao().insertAll(reactionBatch)
                                }
                                if (linkBatch.isNotEmpty()) {
                                    db.mediaDao().linkAll(linkBatch, threadId)
                                }
                            }
                        }
                        totalMessages += count
                    }
                    status = if (count > 0) "ok" else "empty"
                } catch (e: Exception) {
                    status = "error"
                    errorMsg = e.message ?: e.javaClass.simpleName
                    errorCount++
                }

                htmlProcessed++
                threadLogBatch.add(
                    ParseLogEntity(
                        path = file.relativePath,
                        category = "messages_$firstCategory",
                        isHtml = true,
                        sizeBytes = file.sizeBytes,
                        itemCount = count,
                        status = status,
                        errorMessage = errorMsg.take(300),
                        durationMs = System.currentTimeMillis() - start
                    )
                )
                if (threadLogBatch.size >= 100) {
                    db.parseLogDao().upsertAll(threadLogBatch)
                    threadLogBatch.clear()
                }
                onProgress(ScanProgress("messages", threadTitle, allFiles.size, htmlFiles.size, htmlProcessed, mediaCount, errorCount))
            }

            if (totalMessages > 0 || !isCancelled()) {
                db.threadDao().upsert(
                    ThreadEntity(
                        threadId = threadId,
                        title = threadTitle,
                        category = firstCategory,
                        isGroup = distinctSenders.size > 2,
                        lastMessageAt = lastTimestamp,
                        messageCount = totalMessages,
                        hasAudio = threadHasAudio,
                        hasMedia = threadHasMedia,
                        lastMessagePreview = lastPreview,
                        folderPath = folderPath
                    )
                )
            }
        }
        if (threadLogBatch.isNotEmpty()) {
            db.parseLogDao().upsertAll(threadLogBatch)
            threadLogBatch.clear()
        }

        val finalPhase = if (isCancelled()) "cancelled" else "done"
        prefs.updateIndexStats(
            discoveredFiles = allFiles.size,
            htmlFiles = htmlFiles.size,
            lastIndexedAt = System.currentTimeMillis(),
            complete = !isCancelled()
        )
        val finalProgress = ScanProgress(
            phase = finalPhase,
            currentFile = "",
            totalDiscovered = allFiles.size,
            htmlTotal = htmlFiles.size,
            htmlProcessed = htmlProcessed,
            mediaCount = mediaCount,
            errorCount = errorCount
        )
        onProgress(finalProgress)
        return finalProgress
    }

    private fun openStream(uri: Uri) = resolver.openInputStream(uri)

    private suspend fun discoverAllFiles(
        treeUri: Uri,
        isCancelled: () -> Boolean,
        onTick: suspend (count: Int, name: String) -> Unit
    ): List<DiscoveredFile> {
        val result = ArrayList<DiscoveredFile>(7000)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val stack = ArrayDeque<Pair<String, String>>()
        stack.push(rootDocId to "")

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        var lastReport = 0
        while (stack.isNotEmpty() && !isCancelled()) {
            val (parentDocId, parentPath) = stack.pop()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            try {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext() && !isCancelled()) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                        val relPath = if (parentPath.isEmpty()) name else "$parentPath/$name"

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            stack.push(docId to relPath)
                        } else {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            result.add(
                                DiscoveredFile(
                                    uri = docUri,
                                    relativePath = relPath,
                                    displayName = name,
                                    mimeType = mime,
                                    sizeBytes = size,
                                    lastModified = mod
                                )
                            )
                            if (result.size - lastReport >= 100) {
                                lastReport = result.size
                                onTick(result.size, name)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Skip unreadable directory without crashing discovery
            }
        }
        return result
    }

    private fun classifyMedia(file: DiscoveredFile): MediaEntity? {
        val pre = MediaClassifier.classify(
            relPath = file.relativePath,
            fileName = file.displayName,
            modified = file.lastModified,
            declaredMime = file.mimeType,
            sizeBytes = file.sizeBytes
        ) ?: return null

        val detected = if (!pre.hasExtension) {
            runCatching {
                openStream(file.uri)?.use { stream ->
                    val buf = ByteArray(16)
                    val n = stream.read(buf)
                    if (n > 0) MediaClassifier.detectFormatFromHeader(buf, n) else null
                }
            }.getOrNull()
        } else null

        val meta = if (detected != null) {
            MediaClassifier.classify(
                relPath = file.relativePath,
                fileName = file.displayName,
                modified = file.lastModified,
                declaredMime = file.mimeType,
                detectedFormat = detected,
                sizeBytes = file.sizeBytes
            ) ?: pre
        } else pre

        return MediaEntity(
            uri = file.uri.toString(),
            relativePath = file.relativePath,
            displayName = file.displayName,
            mimeType = meta.mimeType,
            type = meta.type,
            source = meta.source,
            monthBucket = meta.monthBucket,
            takenAt = file.lastModified,
            sizeBytes = file.sizeBytes,
            hasExtension = meta.hasExtension
        )
    }
}
