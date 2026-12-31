package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.ActivityEntity
import com.example.data.db.CategoryCount
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalUrl
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    countsByCategory: List<CategoryCount>,
    selectedCategoryKey: String,
    onSelectCategory: (String) -> Unit,
    loadPage: suspend (category: String, query: String, limit: Int, offset: Int) -> List<ActivityEntity>,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<ActivityEntity>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val pageSize = 80

    fun loadMore() {
        if (isLoading || !hasMore) return
        scope.launch {
            isLoading = true
            val next = loadPage(selectedCategoryKey, searchQuery.trim(), pageSize, items.size)
            items = items + next
            hasMore = next.size == pageSize
            isLoading = false
        }
    }

    LaunchedEffect(selectedCategoryKey, searchQuery) {
        isLoading = true
        val page = loadPage(selectedCategoryKey, searchQuery.trim(), pageSize, 0)
        items = page
        hasMore = page.size == pageSize
        isLoading = false
    }

    val countsMap = remember(countsByCategory) {
        countsByCategory.associate { it.category to it.count }
    }
    val totalActivities = remember(countsByCategory) { countsByCategory.sumOf { it.count } }

    // Build deduplicated ordered list of categories with unique readable labels
    val orderedCategories = remember(countsByCategory, strings) {
        val coreKeys = listOf("all", "saved_post", "saved_music", "like", "comment", "story_view", "story_like", "search_profile", "link_history", "login")
        val allPresentKeys = (coreKeys + countsByCategory.map { it.category }).distinct()
        allPresentKeys.filter { key ->
            key == "all" || (countsMap[key] ?: 0) > 0 || key in listOf("saved_post", "comment", "story_view", "login")
        }
    }

    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 8
        }
    }
    LaunchedEffect(nearEnd) {
        if (nearEnd && !isLoading && hasMore && items.isNotEmpty()) loadMore()
    }

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                title = {
                    Column {
                        Text(strings.sectionActivity, fontWeight = FontWeight.Bold)
                        val activeTotal = if (selectedCategoryKey == "all") totalActivities else (countsMap[selectedCategoryKey] ?: 0)
                        Text(
                            text = "${formatCount(activeTotal)} ${strings.itemsLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Surface(color = cs.surface) {
                Column {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchHint) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cs.outlineVariant,
                            focusedBorderColor = cs.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("activity_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        orderedCategories.forEach { key ->
                            val count = if (key == "all") totalActivities else (countsMap[key] ?: 0)
                            val label = strings.activityCategoryLabel(key)
                            FilterChip(
                                selected = selectedCategoryKey == key,
                                onClick = { onSelectCategory(key) },
                                label = { Text(if (count > 0) "$label (${formatCount(count)})" else label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cs.primaryContainer,
                                    selectedLabelColor = cs.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("activity_chip_$key")
                            )
                        }
                    }
                }
            }

            if (items.isEmpty() && !isLoading) {
                EmptyStateView(
                    icon = Icons.Filled.History,
                    title = strings.noResults,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.id }) { act ->
                        val catIcon = when {
                            act.category.startsWith("saved") -> Icons.Filled.Bookmark
                            act.category.startsWith("like") || act.category == "story_like" -> Icons.Filled.Favorite
                            act.category == "comment" -> Icons.AutoMirrored.Filled.Comment
                            act.category.startsWith("story_view") || act.category.endsWith("_viewed") || act.category == "video_watched" -> Icons.Filled.Visibility
                            act.category == "link_history" -> Icons.Filled.Link
                            act.category == "login" || act.category == "logout" -> Icons.Filled.Login
                            act.category.startsWith("search") -> Icons.Filled.Search
                            else -> Icons.Filled.History
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surface,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cs.primaryContainer.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = act.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (act.subtitle.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = act.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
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
                                            shape = RoundedCornerShape(7.dp),
                                            color = cs.surfaceVariant.copy(alpha = 0.8f)
                                        ) {
                                            Text(
                                                text = strings.activityCategoryLabel(act.category),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurface,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (act.timestamp > 0L) {
                                            Text(
                                                text = formatTimestamp(act.timestamp, strings.isArabic, includeTime = true),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (act.url.startsWith("http")) {
                                    IconButton(
                                        onClick = { openExternalUrl(context, act.url) },
                                        modifier = Modifier.testTag("activity_open_url_${act.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = strings.openPostLink,
                                            tint = cs.primary,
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
                                onClick = { loadMore() },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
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
}
