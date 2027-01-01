package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isSelf = 1 LIMIT 1")
    fun observeSelfAccount(): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE isSelf = 1 LIMIT 1")
    suspend fun getSelfAccount(): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)

    @Query("DELETE FROM accounts")
    suspend fun clearAll()
}

@Dao
interface FollowerDao {
    @Query("SELECT * FROM followers ORDER BY username COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FollowerEntity>>

    @Query("SELECT * FROM followers WHERE kind = :kind ORDER BY username COLLATE NOCASE ASC")
    fun observeByKind(kind: String): Flow<List<FollowerEntity>>

    @Query("SELECT kind, COUNT(*) as count FROM followers GROUP BY kind")
    fun observeCountsByKind(): Flow<List<FollowerKindCount>>

    @Query("SELECT kind, COUNT(*) as count FROM followers GROUP BY kind")
    suspend fun getCountsByKind(): List<FollowerKindCount>

    @Query("SELECT * FROM followers WHERE username LIKE '%' || :query || '%' OR displayName LIKE '%' || :query || '%' LIMIT 100")
    suspend fun search(query: String): List<FollowerEntity>

    @Query("SELECT COUNT(*) FROM followers WHERE kind = :kind")
    suspend fun countByKind(kind: String): Int

    @Query("SELECT * FROM followers")
    suspend fun getAllOnce(): List<FollowerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FollowerEntity>)

    @Query("DELETE FROM followers WHERE kind = :kind")
    suspend fun deleteByKind(kind: String)

    @Query("DELETE FROM followers")
    suspend fun clearAll()
}

@Dao
interface ThreadDao {
    @Query("SELECT * FROM threads ORDER BY lastMessageAt DESC, title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ThreadEntity>>

    @Query("SELECT * FROM threads WHERE threadId = :threadId LIMIT 1")
    fun observeById(threadId: String): Flow<ThreadEntity?>

    @Query("SELECT * FROM threads WHERE title LIKE '%' || :query || '%' OR lastMessagePreview LIKE '%' || :query || '%' LIMIT 50")
    suspend fun search(query: String): List<ThreadEntity>

    @Query("SELECT COUNT(*) FROM threads")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM threads")
    suspend fun count(): Int

    @Query("SELECT * FROM threads")
    suspend fun getAllOnce(): List<ThreadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(thread: ThreadEntity)

    @Query("DELETE FROM threads WHERE threadId = :threadId")
    suspend fun deleteById(threadId: String)

    @Query("DELETE FROM threads")
    suspend fun clearAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY timestamp ASC, fileOrder ASC, messageIndex ASC, id ASC")
    fun observeByThread(threadId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE threadId = :threadId ORDER BY timestamp ASC, fileOrder ASC, messageIndex ASC, id ASC")
    suspend fun getByThreadOnce(threadId: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE text LIKE '%' || :query || '%' OR shareCaption LIKE '%' || :query || '%' OR sender LIKE '%' || :query || '%' ORDER BY timestamp DESC LIMIT 120")
    suspend fun search(query: String): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages")
    suspend fun count(): Int

    @Query("SELECT * FROM messages LIMIT 5000")
    suspend fun getSampleOnce(): List<MessageEntity>

    @Query("SELECT DISTINCT sender FROM messages WHERE sender != '' ORDER BY sender ASC")
    suspend fun getDistinctSenders(): List<String>

    @Query("UPDATE messages SET isMine = 1 WHERE LOWER(TRIM(sender)) IN (:myNames)")
    suspend fun markSendersAsMine(myNames: List<String>)

    @Query("""
        UPDATE messages SET isMine = 
            CASE 
                WHEN LOWER(TRIM(sender)) IN (:myNames) THEN 1
                ELSE 0
            END
    """)
    suspend fun reapplyMineWithCustomNames(myNames: List<String>)

    // Unknown sender is never treated as me (fixes group chats).
    @Query("UPDATE messages SET isMine = 0")
    suspend fun reapplyMineDefault()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<MessageEntity>): List<Long>

    @Query("DELETE FROM messages WHERE threadId = :threadId")
    suspend fun deleteByThread(threadId: String)

    @Query("DELETE FROM messages")
    suspend fun clearAll()
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media ORDER BY monthBucket DESC, takenAt DESC, displayName ASC LIMIT :limit OFFSET :offset")
    suspend fun getPaged(limit: Int, offset: Int): List<MediaEntity>

    @Query("""
        SELECT * FROM media
        WHERE (:type = 'all' OR type = :type)
          AND (:source = 'all' OR source = :source)
        ORDER BY
          CASE WHEN :sortOrder = 'oldest' THEN monthBucket END ASC,
          CASE WHEN :sortOrder = 'oldest' THEN takenAt END ASC,
          CASE WHEN :sortOrder = 'largest' THEN sizeBytes END DESC,
          CASE WHEN :sortOrder = 'newest' THEN monthBucket END DESC,
          CASE WHEN :sortOrder = 'newest' THEN takenAt END DESC,
          displayName ASC
        LIMIT :limit OFFSET :offset
    """)
    suspend fun getFilteredPaged(
        type: String,
        source: String,
        limit: Int,
        offset: Int,
        sortOrder: String = "newest"
    ): List<MediaEntity>

    @Query("SELECT COUNT(*) FROM media WHERE (:type = 'all' OR type = :type) AND (:source = 'all' OR source = :source)")
    fun observeFilteredCount(type: String, source: String): Flow<Int>

    @Query("SELECT id, relativePath FROM media")
    suspend fun getAllPathIds(): List<MediaPathId>

    @Query("SELECT * FROM media WHERE threadId = :threadId")
    fun observeByThread(threadId: String): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE relativePath = :relativePath LIMIT 1")
    suspend fun findByRelativePath(relativePath: String): MediaEntity?

    @Query("UPDATE media SET messageId = :messageId, threadId = :threadId WHERE id = :mediaId")
    suspend fun linkToMessage(mediaId: Long, messageId: Long, threadId: String)

    // Batches many media->message links in ONE transaction (avoids one write transaction per link).
    @Transaction
    suspend fun linkAll(links: List<MediaMessageLink>, threadId: String) {
        for (link in links) {
            linkToMessage(link.mediaId, link.messageId, threadId)
        }
    }

    @Query("UPDATE media SET messageId = :messageId, threadId = :threadId WHERE relativePath LIKE '%' || :suffix")
    suspend fun linkByPathSuffix(suffix: String, messageId: Long, threadId: String): Int

    @Query("SELECT type, COUNT(*) as count FROM media GROUP BY type")
    fun observeCountsByType(): Flow<List<MediaTypeCount>>

    @Query("SELECT type, COUNT(*) as count FROM media GROUP BY type")
    suspend fun getCountsByType(): List<MediaTypeCount>

    @Query("SELECT source, COUNT(*) as count FROM media GROUP BY source")
    fun observeCountsBySource(): Flow<List<MediaSourceCount>>

    @Query("SELECT COUNT(*) FROM media WHERE type = 'audio' AND hasExtension = 0")
    fun observeExtensionlessAudioCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media WHERE type = 'audio' AND hasExtension = 0")
    suspend fun getExtensionlessAudioCount(): Int

    @Query("SELECT COUNT(*) FROM media WHERE (type = 'photo' OR type = 'sticker') AND hasExtension = 0")
    fun observeExtensionlessPhotoCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media WHERE (type = 'photo' OR type = 'sticker') AND hasExtension = 0")
    suspend fun getExtensionlessPhotoCount(): Int

    @Query("SELECT COUNT(*) FROM media")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media")
    suspend fun count(): Int

    @Query("SELECT * FROM media WHERE displayName LIKE '%' || :query || '%' OR relativePath LIKE '%' || :query || '%' LIMIT 60")
    suspend fun search(query: String): List<MediaEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<MediaEntity>)

    @Query("UPDATE media SET messageId = NULL, threadId = NULL WHERE threadId = :threadId")
    suspend fun unlinkThread(threadId: String)

    @Query("DELETE FROM media")
    suspend fun clearAll()
}

@Dao
interface ReactionDao {
    @Query("SELECT * FROM reactions WHERE messageId IN (:messageIds)")
    suspend fun getByMessageIds(messageIds: List<Long>): List<ReactionEntity>

    @Query("SELECT r.* FROM reactions r INNER JOIN messages m ON r.messageId = m.id WHERE m.threadId = :threadId")
    fun observeByThread(threadId: String): Flow<List<ReactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reactions: List<ReactionEntity>)

    @Query("DELETE FROM reactions WHERE messageId IN (SELECT id FROM messages WHERE threadId = :threadId)")
    suspend fun deleteByThread(threadId: String)

    @Query("DELETE FROM reactions")
    suspend fun clearAll()
}

@Dao
interface ActivityDao {
    // Saved music rows indexed before links existed get an Instagram search link for the re-save queue.
    @Query("SELECT id, category, title, subtitle, CASE WHEN url LIKE 'http%' THEN url WHEN category = 'saved_music' THEN 'https://www.instagram.com/explore/search/keyword/?q=' || title || ' ' || subtitle ELSE url END AS url, sourceFile, timestamp FROM activities WHERE (:category = 'all' OR category = :category) AND (:query = '' OR title LIKE '%' || :query || '%' OR subtitle LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' OR category = 'saved_music') ORDER BY timestamp DESC, id ASC LIMIT :limit OFFSET :offset")
    suspend fun getPaged(category: String, query: String, limit: Int, offset: Int): List<ActivityEntity>

    @Query("SELECT COUNT(*) FROM activities WHERE (:category = 'all' OR category = :category)")
    fun observeCategoryCount(category: String): Flow<Int>

    @Query("SELECT category, COUNT(*) as count FROM activities GROUP BY category ORDER BY count DESC")
    fun observeCountsByCategory(): Flow<List<CategoryCount>>

    @Query("SELECT category, COUNT(*) as count FROM activities GROUP BY category ORDER BY count DESC")
    suspend fun getCountsByCategory(): List<CategoryCount>

    @Query("SELECT category, COUNT(*) as count FROM activities WHERE (url LIKE 'http%' OR category = 'saved_music') GROUP BY category ORDER BY count DESC")
    fun observeLinkCountsByCategory(): Flow<List<CategoryCount>>

    @Query("SELECT id, category, title, subtitle, CASE WHEN url LIKE 'http%' THEN url WHEN category = 'saved_music' THEN 'https://www.instagram.com/explore/search/keyword/?q=' || title || ' ' || subtitle ELSE url END AS url, sourceFile, timestamp FROM activities WHERE category = :category AND (url LIKE 'http%' OR category = 'saved_music') ORDER BY timestamp DESC, id ASC")
    suspend fun getActionableByCategory(category: String): List<ActivityEntity>

    @Query("SELECT id, category, title, subtitle, CASE WHEN url LIKE 'http%' THEN url WHEN category = 'saved_music' THEN 'https://www.instagram.com/explore/search/keyword/?q=' || title || ' ' || subtitle ELSE url END AS url, sourceFile, timestamp FROM activities WHERE title LIKE '%' || :query || '%' OR subtitle LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY timestamp DESC LIMIT 100")
    suspend fun search(query: String): List<ActivityEntity>

    @Query("SELECT COUNT(*) FROM activities")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM activities")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ActivityEntity>)

    @Query("DELETE FROM activities WHERE sourceFile = :sourceFile")
    suspend fun deleteBySourceFile(sourceFile: String)

    @Query("DELETE FROM activities")
    suspend fun clearAll()
}

@Dao
interface ParseLogDao {
    @Query("SELECT * FROM parse_log ORDER BY isHtml DESC, CASE WHEN status = 'error' THEN 0 WHEN status = 'empty' THEN 1 ELSE 2 END, sizeBytes DESC")
    fun observeAll(): Flow<List<ParseLogEntity>>

    @Query("SELECT * FROM parse_log ORDER BY isHtml DESC, CASE WHEN status = 'error' THEN 0 WHEN status = 'empty' THEN 1 ELSE 2 END, sizeBytes DESC")
    suspend fun getAllOnce(): List<ParseLogEntity>

    @Query("SELECT path FROM parse_log WHERE status IN ('ok', 'empty', 'skipped_non_html')")
    suspend fun getCompletedPaths(): List<String>

    @Query("SELECT status FROM parse_log WHERE path = :path LIMIT 1")
    suspend fun getStatus(path: String): String?

    @Query("SELECT COUNT(*) FROM parse_log WHERE isHtml = 1")
    fun observeHtmlProcessedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM parse_log WHERE isHtml = 1 AND status = 'error'")
    fun observeHtmlErrorCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM parse_log WHERE status = 'error'")
    fun observeTotalErrorCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM parse_log")
    fun observeTotalLoggedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ParseLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<ParseLogEntity>)

    @Query("DELETE FROM parse_log")
    suspend fun clearAll()
}

@Dao
interface GenericRowDao {
    @Query("SELECT * FROM generic_rows WHERE sourceFile = :sourceFile ORDER BY id ASC LIMIT :limit OFFSET :offset")
    suspend fun getBySourceFile(sourceFile: String, limit: Int, offset: Int): List<GenericRowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<GenericRowEntity>)

    @Query("DELETE FROM generic_rows WHERE sourceFile = :sourceFile")
    suspend fun deleteBySourceFile(sourceFile: String)

    @Query("DELETE FROM generic_rows")
    suspend fun clearAll()
}
