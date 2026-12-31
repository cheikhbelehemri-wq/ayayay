package com.example.parser

import com.example.data.db.MediaPathId
import java.util.Locale

/**
 * Fast O(1) in-memory resolver linking HTML message media references (img/video/audio/a)
 * to exact MediaEntity IDs without slow SQLite LIKE '%...' full-table scans or cross-thread collisions.
 */
class MediaLinkResolver(entries: List<MediaPathId>) {
    private val byFullLower = HashMap<String, Long>(entries.size * 2)
    private val byActivityRelLower = HashMap<String, Long>(entries.size * 2)
    private val byFileNameUnique = HashMap<String, Long?>(entries.size)

    init {
        for (item in entries) {
            val clean = item.relativePath.replace('\\', '/').trimStart('/').lowercase(Locale.ROOT)
            byFullLower[clean] = item.id

            val afterActivity = clean.substringAfter("your_instagram_activity/", "")
            if (afterActivity.isNotEmpty()) {
                byActivityRelLower[afterActivity] = item.id
            }

            val fileName = clean.substringAfterLast('/')
            if (fileName.isNotEmpty()) {
                // Only store if globally unique — null marks ambiguous duplicate names
                if (byFileNameUnique.containsKey(fileName)) {
                    byFileNameUnique[fileName] = null
                } else {
                    byFileNameUnique[fileName] = item.id
                }
            }
        }
    }

    fun resolve(rawRef: String, threadFolderPath: String): Long? {
        if (rawRef.isBlank()) return null
        val normalized = rawRef.replace('\\', '/')
            .substringBefore('?')
            .substringBefore('#')
            .removePrefix("./")
            .trimStart('/')
            .lowercase(Locale.ROOT)

        // 1. Exact full path match
        byFullLower[normalized]?.let { return it }

        // 2. Relative to your_instagram_activity/
        val afterActivity = normalized.substringAfter("your_instagram_activity/", "")
        if (afterActivity.isNotEmpty()) {
            byActivityRelLower[afterActivity]?.let { return it }
            byFullLower["your_instagram_activity/$afterActivity"]?.let { return it }
        }

        // 3. Relative to current thread folder (photos/videos/audio or direct child)
        val fileName = normalized.substringAfterLast('/')
        val folder = threadFolderPath.replace('\\', '/').trim('/').lowercase(Locale.ROOT)
        if (folder.isNotEmpty()) {
            byFullLower["$folder/$normalized"]?.let { return it }
            if (fileName.isNotEmpty()) {
                byFullLower["$folder/$fileName"]?.let { return it }
                byFullLower["$folder/photos/$fileName"]?.let { return it }
                byFullLower["$folder/videos/$fileName"]?.let { return it }
                byFullLower["$folder/audio/$fileName"]?.let { return it }
            }
        }

        // 4. Shared messages/photos/ (312 shared stickers/photos in real exports!)
        if (fileName.isNotEmpty()) {
            byFullLower["your_instagram_activity/messages/photos/$fileName"]?.let { return it }
        }

        // 5. Fallback ONLY when filename is globally unique across the entire export
        if (fileName.isNotEmpty()) {
            byFileNameUnique[fileName]?.let { return it }
        }

        return null
    }
}
