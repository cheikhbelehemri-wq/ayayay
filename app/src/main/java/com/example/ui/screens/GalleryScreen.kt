package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.db.MediaEntity
import com.example.data.db.MediaSourceCount
import com.example.data.db.MediaTypeCount
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaViewerDialog
import com.example.ui.components.formatCount
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatMonthBucket
import com.example.ui.components.formatTimestamp
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TabularNumsFeature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    totalCount: Int,
    mediaCountsByType: List<MediaTypeCount>,
    mediaCountsBySource: List<MediaSourceCount>,
    observeFilteredCount: (type: String, source: String) -> Flow<Int>,
    loadPage: suspend (type: String, source: String, limit: Int, offset: Int, sortOrder: String) -> List<MediaEntity>,
    onExportMedia: suspend (sourceUri: Uri, targetUri: Uri) -> Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableStateOf("all") }
    var selectedSource by rememberSaveable { mutableStateOf("all") }
    var sortOrder by rememberSaveable { mutableStateOf("newest") }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    var itemsList by remember { mutableStateOf<List<MediaEntity>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var selectedMedia by remember { mutableStateOf<MediaEntity?>(null) }

    val pageSize = 60

    val queryType = when (selectedTab) {
        "photo", "video", "audio", "sticker" -> selectedTab
        else -> "all"
    }
    val querySource = when (selectedTab) {
        "story" -> "story"
        "post" -> "post"
        else -> selectedSource
    }

    val filteredCount by observeFilteredCount(queryType, querySource)
        .collectAsStateWithLifecycle(initialValue = totalCount)

    fun refresh() {
        scope.launch {
            isLoading = true
            val first = loadPage(queryType, querySource, pageSize, 0, sortOrder)
            itemsList = first
            hasMore = first.size >= pageSize
            isLoading = false
        }
    }

    fun loadMore() {
        if (isLoading || !hasMore) return
        scope.launch {
            isLoading = true
            val next = loadPage(queryType, querySource, pageSize, itemsList.size, sortOrder)
            itemsList = itemsList + next
            hasMore = next.size >= pageSize
            isLoading = false
        }
    }

    LaunchedEffect(queryType, querySource, sortOrder) {
        refresh()
    }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    val gridNearEnd by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 9
        }
    }
    val listNearEnd by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 6
        }
    }

    LaunchedEffect(gridNearEnd) {
        if (gridNearEnd && selectedTab != "audio" && !isLoading && hasMore && itemsList.isNotEmpty()) {
            loadMore()
        }
    }
    LaunchedEffect(listNearEnd) {
        if (listNearEnd && selectedTab == "audio" && !isLoading && hasMore && itemsList.isNotEmpty()) {
            loadMore()
        }
    }

    val groupedByMonth = remember(itemsList) {
        itemsList.groupBy { it.monthBucket.ifBlank { "other" } }
    }

    val currentStickyBucket by remember(gridState, itemsList) {
        derivedStateOf {
            val firstIdx = gridState.firstVisibleItemIndex
            var cursor = 0
            var activeBucket: String? = null
            for ((bucket, entries) in groupedByMonth) {
                if (firstIdx >= cursor) activeBucket = bucket
                cursor += 1 + entries.size
                if (cursor > firstIdx) break
            }
            activeBucket
        }
    }

    val typeTabs = remember(totalCount, mediaCountsByType, mediaCountsBySource, strings) {
        listOf(
            Triple("all", strings.tabAll, totalCount),
            Triple("photo", strings.tabPhotos, mediaCountsByType.firstOrNull { it.type == "photo" }?.count ?: 0),
            Triple("video", strings.tabVideos, mediaCountsByType.firstOrNull { it.type == "video" }?.count ?: 0),
            Triple("audio", strings.tabAudio, mediaCountsByType.firstOrNull { it.type == "audio" }?.count ?: 0),
            Triple("sticker", strings.tabStickers, mediaCountsByType.firstOrNull { it.type == "sticker" }?.count ?: 0),
            Triple("story", strings.tabStories, mediaCountsBySource.firstOrNull { it.source == "story" }?.count ?: 0),
            Triple("post", strings.tabPosts, mediaCountsBySource.firstOrNull { it.source == "post" }?.count ?: 0)
        )
    }

    val sourceChips = remember(strings) {
        listOf(
            "all" to strings.sourceAll,
            "message" to strings.sourceMessages,
            "message_shared" to strings.sourceMessageShared,
            "story" to strings.sourceStories,
            "post" to strings.sourcePosts,
            "repost" to strings.sourceReposts,
            "other" to strings.sourceOther
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                title = {
                    Column {
                        Text(strings.sectionGallery, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${formatCount(filteredCount)} ${strings.itemsLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("gallery_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = strings.sortNewest
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            listOf(
                                "newest" to strings.sortNewest,
                                "oldest" to strings.sortOldest,
                                "largest" to strings.sortLargest
                            ).forEach { (key, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (sortOrder == key) FontWeight.Bold else FontWeight.Medium,
                                            color = if (sortOrder == key) cs.primary else cs.onSurface
                                        )
                                    },
                                    onClick = {
                                        sortOrder = key
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(58.dp))
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.background(cs.background)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    typeTabs.forEach { (key, label, count) ->
                        val selected = selectedTab == key
                        FilterChip(
                            selected = selected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedTab = key
                                if (key == "story" || key == "post") {
                                    selectedSource = "all"
                                }
                            },
                            label = {
                                Text(
                                    text = if (count > 0) "$label (${formatCount(count)})" else label,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cs.primaryContainer,
                                selectedLabelColor = cs.onPrimaryContainer,
                                containerColor = cs.surface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = cs.outlineVariant,
                                selectedBorderColor = cs.primary
                            ),
                            modifier = Modifier.testTag("gallery_tab_$key")
                        )
                    }
                }

                if (selectedTab != "story" && selectedTab != "post") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sourceChips.forEach { (key, label) ->
                            FilterChip(
                                selected = selectedSource == key,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedSource = key
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cs.primaryContainer,
                                    selectedLabelColor = cs.onPrimaryContainer,
                                    containerColor = cs.surface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedSource == key,
                                    borderColor = cs.outlineVariant,
                                    selectedBorderColor = cs.primary
                                ),
                                modifier = Modifier.testTag("gallery_source_$key")
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = cs.outlineVariant)
            }

            if (isLoading && itemsList.isEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = cs.primary,
                    trackColor = cs.surfaceVariant
                )
            }

            if (itemsList.isEmpty() && !isLoading) {
                EmptyStateView(
                    icon = Icons.Filled.PhotoLibrary,
                    title = strings.noResults,
                    modifier = Modifier.weight(1f)
                )
            } else if (selectedTab == "audio") {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    groupedByMonth.forEach { (bucket, entries) ->
                        stickyHeader(key = "ahdr_$bucket") {
                            MonthHeaderBar(
                                bucket = bucket,
                                count = entries.size,
                                isArabic = strings.isArabic
                            )
                        }
                        itemsIndexed(
                            items = entries,
                            key = { _, it -> it.id },
                            contentType = { _, _ -> "audio_row" }
                        ) { idx, item ->
                            AudioMediaRow(
                                item = item,
                                onClick = { selectedMedia = item }
                            )
                            if (idx < entries.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                                    thickness = 0.75.dp,
                                    color = cs.outlineVariant.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                    if (hasMore) {
                        item {
                            LoadMoreFooter(
                                isLoading = isLoading,
                                loaded = itemsList.size,
                                total = filteredCount,
                                onLoadMore = { loadMore() }
                            )
                        }
                    }
                }
            } else {
                val isStickerTab = selectedTab == "sticker"
                Box(modifier = Modifier.weight(1f)) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = if (isStickerTab) 96.dp else 112.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        groupedByMonth.forEach { (bucket, entries) ->
                            item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_$bucket", contentType = "hdr") {
                                MonthHeaderBar(
                                    bucket = bucket,
                                    count = entries.size,
                                    isArabic = strings.isArabic
                                )
                            }
                            items(
                                items = entries,
                                key = { it.id },
                                contentType = { it.type }
                            ) { item ->
                                GalleryGridTile(
                                    item = item,
                                    onClick = { selectedMedia = item }
                                )
                            }
                        }

                        if (hasMore) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LoadMoreFooter(
                                    isLoading = isLoading,
                                    loaded = itemsList.size,
                                    total = filteredCount,
                                    onLoadMore = { loadMore() }
                                )
                            }
                        }
                    }

                    // Subtle pinned active month pill while scrolling deep into archive
                    val stickyBucket = currentStickyBucket
                    if (stickyBucket != null && gridState.firstVisibleItemIndex > 1) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = cs.onSurface.copy(alpha = 0.86f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                        ) {
                            Text(
                                text = formatMonthBucket(stickyBucket, strings.isArabic),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.surface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMedia?.let { media ->
        MediaViewerDialog(
            media = media,
            onDismiss = { selectedMedia = null },
            onExportMedia = onExportMedia
        )
    }
}

@Composable
private fun MonthHeaderBar(
    bucket: String,
    count: Int,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatMonthBucket(bucket, isArabic),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface
        )
        Text(
            text = formatCount(count),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
            fontFamily = JetBrainsMonoFontFamily,
            color = cs.primary
        )
    }
}

@Composable
private fun GalleryGridTile(
    item: MediaEntity,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isSticker = item.type == "sticker"

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(if (isSticker) 12.dp else 5.dp))
            .background(if (isSticker) cs.surface else cs.surfaceVariant)
            .clickable(onClick = onClick)
            .testTag("gallery_item_${item.id}")
    ) {
        when (item.type) {
            "audio" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = strings.audioAttachment,
                                tint = cs.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = cs.onSurface
                    )
                }
            }
            "sticker" -> {
                val request = remember(item.uri) {
                    ImageRequest.Builder(context)
                        .data(Uri.parse(item.uri))
                        .size(260)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                )
            }
            else -> {
                val request = remember(item.uri) {
                    ImageRequest.Builder(context)
                        .data(Uri.parse(item.uri))
                        .size(320)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.type == "video") {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = strings.videoAttachment,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        if (!item.hasExtension && item.type != "sticker") {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp),
                shape = RoundedCornerShape(4.dp),
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Text(
                    text = if (item.type == "audio") "OGG" else "IMG",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontFamily = JetBrainsMonoFontFamily,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun AudioMediaRow(
    item: MediaEntity,
    onClick: () -> Unit
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("gallery_audio_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = strings.audioAttachment,
                tint = cs.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOfNotNull(
                formatFileSize(item.sizeBytes),
                formatTimestamp(item.takenAt, strings.isArabic, includeTime = false).takeIf { it.isNotBlank() },
                if (!item.hasExtension) strings.extensionlessAudioBadge else null
            ).joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = cs.surfaceVariant,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = strings.audioAttachment,
                    tint = cs.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LoadMoreFooter(
    isLoading: Boolean,
    loaded: Int,
    total: Int,
    onLoadMore: () -> Unit
) {
    val strings = LocalVaultStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = String.format(strings.showingOfFormat, loaded, total),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onLoadMore,
            enabled = !isLoading,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("gallery_load_more")
        ) {
            Text(strings.loadMore)
        }
    }
}
