package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val username: String,
    val displayName: String = "",
    val bio: String = "",
    val email: String = "",
    val phone: String = "",
    val avatarUri: String? = null,
    val createdAt: Long = 0L,
    val gender: String = "",
    val isPrivate: Boolean = false,
    val isSelf: Boolean = false
)

@Entity(
    tableName = "followers",
    indices = [
        Index(value = ["kind"]),
        Index(value = ["username"]),
        Index(value = ["username", "kind"], unique = true)
    ]
)
data class FollowerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val displayName: String = "",
    val profileUrl: String = "",
    val timestamp: Long = 0L,
    val kind: String // follower, following, close, pending, recent_request, blocked, restricted, unfollowed
)

@Entity(
    tableName = "threads",
    indices = [
        Index(value = ["category"]),
        Index(value = ["lastMessageAt"])
    ]
)
data class ThreadEntity(
    @PrimaryKey val threadId: String,
    val title: String,
    val category: String = "inbox", // inbox, broadcast, message_requests, ai_conversations, chats_index
    val isGroup: Boolean = false,
    val lastMessageAt: Long = 0L,
    val messageCount: Int = 0,
    val hasAudio: Boolean = false,
    val hasMedia: Boolean = false,
    val lastMessagePreview: String = "",
    val folderPath: String = ""
)

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["threadId"]),
        Index(value = ["threadId", "timestamp"]),
        Index(value = ["timestamp"]),
        Index(value = ["kind"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: String,
    val sender: String,
    val isMine: Boolean,
    val text: String,
    val timestamp: Long,
    val kind: String, // text, media, share, system
    val shareAuthor: String = "",
    val shareUrl: String = "",
    val shareCaption: String = "",
    val fileOrder: Int = 0,
    val messageIndex: Int = 0
)

@Entity(
    tableName = "media",
    indices = [
        Index(value = ["type"]),
        Index(value = ["source"]),
        Index(value = ["messageId"]),
        Index(value = ["threadId"]),
        Index(value = ["monthBucket"]),
        Index(value = ["relativePath"], unique = true)
    ]
)
data class MediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val relativePath: String,
    val displayName: String,
    val mimeType: String,
    val type: String, // photo, video, audio, sticker
    val messageId: Long? = null,
    val threadId: String? = null,
    val source: String, // message, story, post, repost, other
    val monthBucket: String = "",
    val takenAt: Long = 0L,
    val sizeBytes: Long = 0L,
    val hasExtension: Boolean = true
)

@Entity(
    tableName = "reactions",
    indices = [Index(value = ["messageId"])]
)
data class ReactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: Long,
    val reactor: String,
    val emoji: String
)

@Entity(
    tableName = "activities",
    indices = [
        Index(value = ["category"]),
        Index(value = ["timestamp"]),
        Index(value = ["sourceFile"])
    ]
)
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val subtitle: String = "",
    val url: String = "",
    val sourceFile: String = "",
    val timestamp: Long = 0L
)

@Entity(
    tableName = "parse_log",
    indices = [
        Index(value = ["path"], unique = true),
        Index(value = ["status"]),
        Index(value = ["category"])
    ]
)
data class ParseLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val category: String,
    val isHtml: Boolean,
    val sizeBytes: Long,
    val itemCount: Int,
    val status: String, // ok, empty, error, skipped_non_html
    val errorMessage: String = "",
    val parsedAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L
)

@Entity(
    tableName = "generic_rows",
    indices = [Index(value = ["sourceFile"])]
)
data class GenericRowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceFile: String,
    val heading: String,
    val rowText: String,
    val timestamp: Long = 0L
)

data class CategoryCount(
    val category: String,
    val count: Int
)

data class FollowerKindCount(
    val kind: String,
    val count: Int
)

data class MediaTypeCount(
    val type: String,
    val count: Int
)

data class MediaSourceCount(
    val source: String,
    val count: Int
)

data class MediaPathId(
    val id: Long,
    val relativePath: String
)

data class MediaMessageLink(
    val mediaId: Long,
    val messageId: Long
)

data class MessageWithMeta(
    val message: MessageEntity,
    val media: List<MediaEntity>,
    val reactions: List<ReactionEntity>
)

data class GlobalSearchResults(
    val followers: List<FollowerEntity> = emptyList(),
    val threads: List<ThreadEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList(),
    val activities: List<ActivityEntity> = emptyList(),
    val media: List<MediaEntity> = emptyList()
)
