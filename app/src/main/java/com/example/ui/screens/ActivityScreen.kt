package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.ActivityEntity
import com.example.data.db.CategoryCount
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalUrl
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun ActivityScreen(
    countsByCategory: List<CategoryCount>,
    initialCategory: String,
    loadPage: suspend (category: String, query: String, limit: Int, offset: Int) -> List<ActivityEntity>,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<ActivityEntity>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }

    val pageSize = 80

    LaunchedEffect(selectedCategory, searchQuery) {
        val page = loadPage(selectedCategory, searchQuery.trim(), pageSize, 0)
        items = page
        hasMore = page.size == pageSize
    }

    val countsMap = remember(countsByCategory) {
        countsByCategory.associate { it.category to it.count }
    }

    val orderedCategories = listOf(
        "all" to strings.actAll,
        "saved_post" to strings.actSavedPosts,
        "saved_music" to strings.actSavedMusic,
        "like" to strings.actLikes,
        "like_comment" to strings.actLikes,
        "comment" to strings.actComments,
        "story_view" to strings.actStoryViews,
        "story_like" to strings.actStoryLikes,
        "story_poll" to strings.actStoryPolls,
        "story_question" to strings.actStoryQuestions,
        "story_quiz" to strings.actStoryQuizzes,
        "story_emoji" to strings.actStoryReactions,
        "story_slider" to strings.actStoryReactions,
        "story_sticker" to strings.actStoryReactions,
        "search_profile" to strings.actSearches,
        "search_word" to strings.actSearches,
        "link_history" to strings.actLinks,
        "profile_change" to strings.actProfileChanges,
        "login" to strings.actLogins,
        "logout" to strings.actLogins,
        "profile_activity" to strings.actProfileChanges,
        "note" to strings.actNotes,
        "note_interaction" to strings.actNotes,
        "repost" to strings.actReposts,
        "insight" to strings.actInsights,
        "ad_clicked" to strings.actAds,
        "ad_viewed" to strings.actAds,
        "advertiser" to strings.actAdvertisers,
        "post_viewed" to strings.actAds,
        "video_watched" to strings.actAds,
        "other" to strings.actOther
    ).filter { (key, _) -> key == "all" || (countsMap[key] ?: 0) > 0 || key in listOf("saved_post", "comment", "story_view", "search_profile", "link_history", "login", "other") }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = strings.sectionActivity,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings.searchHint) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("activity_search_input")
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            orderedCategories.forEach { (key, label) ->
                val count = if (key == "all") countsByCategory.sumOf { it.count } else (countsMap[key] ?: 0)
                val chipText = if (count > 0) "$label ($count)" else label
                FilterChip(
                    selected = selectedCategory == key,
                    onClick = { selectedCategory = key },
                    label = { Text(chipText) },
                    modifier = Modifier.testTag("activity_chip_$key")
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (items.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.History,
                title = strings.noResults,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { act ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = act.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (act.subtitle.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = act.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = act.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (act.timestamp > 0L) {
                                        Text(
                                            text = formatTimestamp(act.timestamp, strings.isArabic, includeTime = true),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (act.url.startsWith("http")) {
                                Spacer(Modifier.width(4.dp))
                                IconButton(
                                    onClick = { openExternalUrl(context, act.url) },
                                    modifier = Modifier.testTag("activity_open_url_${act.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = strings.openPostLink,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasMore) {
                    item {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val next = loadPage(selectedCategory, searchQuery.trim(), pageSize, items.size)
                                    items = items + next
                                    hasMore = next.size == pageSize
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .testTag("activity_load_more")
                        ) {
                            Text(strings.loadMore)
                        }
                    }
                }
            }
        }
    }
}
