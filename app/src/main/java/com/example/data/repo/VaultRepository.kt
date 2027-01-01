package com.example.data.repo

import android.content.Context
import android.net.Uri
import com.example.data.db.AccountEntity
import com.example.data.db.ActivityEntity
import com.example.data.db.CategoryCount
import com.example.data.db.FollowerEntity
import com.example.data.db.FollowerKindCount
import com.example.data.db.GlobalSearchResults
import com.example.data.db.InstaVaultDatabase
import com.example.data.db.MediaEntity
import com.example.data.db.MediaTypeCount
import com.example.data.db.MessageEntity
import com.example.data.db.ParseLogEntity
import com.example.data.db.ReactionEntity
import com.example.data.db.ThreadEntity
import com.example.data.prefs.VaultPreferences
import com.example.data.prefs.VaultSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class VaultRepository(
    private val context: Context,
    val db: InstaVaultDatabase,
    val prefs: VaultPreferences
) {
    val settingsFlow: Flow<VaultSettings> = prefs.settingsFlow
    val selfAccountFlow: Flow<AccountEntity?> = db.accountDao().observeSelfAccount()
    val followersFlow: Flow<List<FollowerEntity>> = db.followerDao().observeAll()
    val followerCountsFlow: Flow<List<FollowerKindCount>> = db.followerDao().observeCountsByKind()
    val threadsFlow: Flow<List<ThreadEntity>> = db.threadDao().observeAll()
    val threadCountFlow: Flow<Int> = db.threadDao().observeCount()
    val messageCountFlow: Flow<Int> = db.messageDao().observeCount()
    val mediaCountFlow: Flow<Int> = db.mediaDao().observeCount()
    val mediaCountsByTypeFlow: Flow<List<MediaTypeCount>> = db.mediaDao().observeCountsByType()
    val mediaCountsBySourceFlow: Flow<List<com.example.data.db.MediaSourceCount>> = db.mediaDao().observeCountsBySource()
    val extensionlessAudioCountFlow: Flow<Int> = db.mediaDao().observeExtensionlessAudioCount()
    val extensionlessPhotoCountFlow: Flow<Int> = db.mediaDao().observeExtensionlessPhotoCount()
    val activityCountFlow: Flow<Int> = db.activityDao().observeCount()
    val activityCountsByCategoryFlow: Flow<List<CategoryCount>> = db.activityDao().observeCountsByCategory()
    val activityLinkCountsByCategoryFlow: Flow<List<CategoryCount>> = db.activityDao().observeLinkCountsByCategory()
    val parseLogFlow: Flow<List<ParseLogEntity>> = db.parseLogDao().observeAll()
    val htmlProcessedCountFlow: Flow<Int> = db.parseLogDao().observeHtmlProcessedCount()
    val htmlErrorCountFlow: Flow<Int> = db.parseLogDao().observeHtmlErrorCount()
    val totalErrorCountFlow: Flow<Int> = db.parseLogDao().observeTotalErrorCount()
    val totalLoggedCountFlow: Flow<Int> = db.parseLogDao().observeTotalLoggedCount()
    val queueProgressFlow: Flow<Map<String, Int>> = prefs.queueProgressFlow

    fun observeThread(threadId: String): Flow<ThreadEntity?> = db.threadDao().observeById(threadId)
    fun observeMessages(threadId: String): Flow<List<MessageEntity>> = db.messageDao().observeByThread(threadId)
    fun observeThreadMedia(threadId: String): Flow<List<MediaEntity>> = db.mediaDao().observeByThread(threadId)
    fun observeThreadReactions(threadId: String): Flow<List<ReactionEntity>> = db.reactionDao().observeByThread(threadId)

    suspend fun getMediaPaged(
        type: String,
        source: String,
        limit: Int,
        offset: Int,
        sortOrder: String = "newest"
    ): List<MediaEntity> = db.mediaDao().getFilteredPaged(type, source, limit, offset, sortOrder)

    fun observeMediaFilteredCount(type: String, source: String): Flow<Int> =
        db.mediaDao().observeFilteredCount(type, source)

    suspend fun getActivitiesPaged(category: String, query: String, limit: Int, offset: Int): List<ActivityEntity> =
        db.activityDao().getPaged(category, query, limit, offset)

    suspend fun getActionableActivities(category: String): List<ActivityEntity> = withContext(Dispatchers.IO) {
        db.activityDao().getActionableByCategory(category)
            .distinctBy { it.url.trim() }
    }

    suspend fun globalSearch(rawQuery: String): GlobalSearchResults = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return@withContext GlobalSearchResults()
        GlobalSearchResults(
            followers = db.followerDao().search(q),
            threads = db.threadDao().search(q),
            messages = db.messageDao().search(q),
            activities = db.activityDao().search(q),
            media = db.mediaDao().search(q)
        )
    }

    suspend fun getDistinctSenders(): List<String> = withContext(Dispatchers.IO) {
        db.messageDao().getDistinctSenders()
    }

    suspend fun updateMyNamesAndReapply(names: Set<String>) = withContext(Dispatchers.IO) {
        val clean = names.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        prefs.setMyNames(clean)
        // Always include the account username / display name from the parsed profile.
        val self = db.accountDao().getSelfAccount()
        val effective = buildSet {
            addAll(clean)
            self?.username?.takeIf { it.isNotBlank() && !it.equals("account", ignoreCase = true) }?.let { add(it) }
            self?.displayName?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        if (effective.isEmpty()) {
            db.messageDao().reapplyMineDefault()
        } else {
            db.messageDao().reapplyMineWithCustomNames(effective)
        }
    }

    suspend fun clearDatabaseOnly() = withContext(Dispatchers.IO) {
        db.accountDao().clearAll()
        db.followerDao().clearAll()
        db.threadDao().clearAll()
        db.messageDao().clearAll()
        db.mediaDao().clearAll()
        db.reactionDao().clearAll()
        db.activityDao().clearAll()
        db.parseLogDao().clearAll()
        db.genericRowDao().clearAll()
        com.example.parser.ZipExportScanner.deleteExtractedVaultFiles(context)
        prefs.clearIndexStats()
    }

    suspend fun exportDiagnosticsJsonToUri(targetUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val settings = prefs.getSettings()
            val logs = db.parseLogDao().getAllOnce()
            val followerCounts = db.followerDao().getCountsByKind()
            val mediaCounts = db.mediaDao().getCountsByType()
            val activityCounts = db.activityDao().getCountsByCategory()
            val extlessAudio = db.mediaDao().getExtensionlessAudioCount()
            val extlessPhotos = db.mediaDao().getExtensionlessPhotoCount()

            val root = JSONObject().apply {
                put("app", "InstaVault")
                put("generatedAt", System.currentTimeMillis())
                put("lastIndexedAt", settings.lastIndexedAt)
                put("isIndexComplete", settings.isIndexComplete)
                put("summary", JSONObject().apply {
                    put("totalDiscoveredFiles", settings.totalDiscoveredFiles)
                    put("totalLoggedFiles", logs.size)
                    put("totalHtmlDiscovered", settings.totalHtmlFiles)
                    put("totalHtmlProcessed", logs.count { it.isHtml })
                    put("htmlOk", logs.count { it.isHtml && it.status == "ok" })
                    put("htmlEmpty", logs.count { it.isHtml && it.status == "empty" })
                    put("htmlErrors", logs.count { it.isHtml && it.status == "error" })
                    put("threads", db.threadDao().count())
                    put("messages", db.messageDao().count())
                    put("mediaTotal", db.mediaDao().count())
                    put("extensionlessAudio", extlessAudio)
                    put("extensionlessPhotos", extlessPhotos)
                    put("activitiesTotal", db.activityDao().count())
                })
                put("followersByKind", JSONObject().apply {
                    followerCounts.forEach { put(it.kind, it.count) }
                })
                put("mediaByType", JSONObject().apply {
                    mediaCounts.forEach { put(it.type, it.count) }
                })
                put("activitiesByCategory", JSONObject().apply {
                    activityCounts.forEach { put(it.category, it.count) }
                })
                put("files", JSONArray().apply {
                    logs.forEach { log ->
                        put(JSONObject().apply {
                            put("path", log.path)
                            put("category", log.category)
                            put("isHtml", log.isHtml)
                            put("sizeBytes", log.sizeBytes)
                            put("itemCount", log.itemCount)
                            put("status", log.status)
                            if (log.errorMessage.isNotEmpty()) put("error", log.errorMessage)
                            put("durationMs", log.durationMs)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open output stream")
            true
        }.getOrDefault(false)
    }

    suspend fun exportFullIndexJsonToUri(targetUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val self = db.accountDao().getSelfAccount()
            val followers = db.followerDao().getAllOnce()
            val threads = db.threadDao().getAllOnce()
            val settings = prefs.getSettings()
            val activityCounts = db.activityDao().getCountsByCategory()
            val mediaCounts = db.mediaDao().getCountsByType()

            val root = JSONObject().apply {
                put("app", "InstaVault")
                put("exportedAt", System.currentTimeMillis())
                put("lastIndexedAt", settings.lastIndexedAt)
                if (self != null) {
                    put("profile", JSONObject().apply {
                        put("username", self.username)
                        put("displayName", self.displayName)
                        put("bio", self.bio)
                        put("email", self.email)
                        put("phone", self.phone)
                        put("createdAt", self.createdAt)
                    })
                }
                put("followers", JSONArray().apply {
                    followers.forEach { f ->
                        put(JSONObject().apply {
                            put("username", f.username)
                            put("kind", f.kind)
                            put("timestamp", f.timestamp)
                            put("url", f.profileUrl)
                        })
                    }
                })
                put("threads", JSONArray().apply {
                    threads.forEach { t ->
                        put(JSONObject().apply {
                            put("threadId", t.threadId)
                            put("title", t.title)
                            put("category", t.category)
                            put("messageCount", t.messageCount)
                            put("lastMessageAt", t.lastMessageAt)
                            put("hasAudio", t.hasAudio)
                            put("hasMedia", t.hasMedia)
                        })
                    }
                })
                put("counts", JSONObject().apply {
                    put("messages", db.messageDao().count())
                    put("media", JSONObject().apply { mediaCounts.forEach { put(it.type, it.count) } })
                    put("activities", JSONObject().apply { activityCounts.forEach { put(it.category, it.count) } })
                })
            }

            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open output stream")
            true
        }.getOrDefault(false)
    }

    suspend fun copyMediaToUri(sourceUri: Uri, targetUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(targetUri)?.use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    output.flush()
                } ?: error("Cannot open destination")
            } ?: error("Cannot open source")
            true
        }.getOrDefault(false)
    }
}
