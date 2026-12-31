package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.db.MediaEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaViewerDialog
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun GalleryScreen(
    totalCountProvider: (type: String, source: String) -> Int,
    loadPage: suspend (type: String, source: String, limit: Int, offset: Int) -> List<MediaEntity>,
    onExportMedia: suspend (Uri, Uri) -> Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf("all") } // all, photo, video, audio, story, post, sticker
    var selectedSource by remember { mutableStateOf("all") } // all, message, story, post, repost, other
    var items by remember { mutableStateOf<List<MediaEntity>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }
    var viewerItem by remember { mutableStateOf<MediaEntity?>(null) }

    val pageSize = 60

    val resolvedType = when (selectedTab) {
        "photo", "video", "audio", "sticker" -> selectedTab
        else -> "all"
    }
    val resolvedSource = when (selectedTab) {
        "story" -> "story"
        "post" -> "post"
        else -> selectedSource
    }

    LaunchedEffect(resolvedType, resolvedSource) {
        val page = loadPage(resolvedType, resolvedSource, pageSize, 0)
        items = page
        hasMore = page.size == pageSize
    }

    val tabs = listOf(
        "all" to strings.tabAll,
        "photo" to strings.tabPhotos,
        "video" to strings.tabVideos,
        "audio" to strings.tabAudio,
        "story" to strings.tabStories,
        "post" to strings.tabPosts,
        "sticker" to strings.tabStickers
    )
    val sources = listOf(
        "all" to strings.sourceAll,
        "message" to strings.sourceMessages,
        "story" to strings.sourceStories,
        "post" to strings.sourcePosts,
        "repost" to strings.sourceReposts,
        "other" to strings.sourceOther
    )

    // Group loaded items by monthBucket (e.g. 202612, 202511)
    val grouped = remember(items) {
        items.groupBy { it.monthBucket.ifBlank { "—" } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.sectionGallery,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${totalCountProvider(resolvedType, resolvedSource)}",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Primary media tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { (key, label) ->
                FilterChip(
                    selected = selectedTab == key,
                    onClick = { selectedTab = key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("gallery_tab_$key")
                )
            }
        }

        // Secondary source filter row (when not pinned to story/post tab)
        if (selectedTab != "story" && selectedTab != "post") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sources.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedSource == key,
                        onClick = { selectedSource = key },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("gallery_source_$key")
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        if (items.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.PhotoLibrary,
                title = strings.noResults,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 108.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                grouped.forEach { (month, mediaList) ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_$month") {
                        Text(
                            text = month,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                    items(mediaList, key = { it.id }) { media ->
                        GalleryTile(
                            media = media,
                            onClick = { viewerItem = media }
                        )
                    }
                }

                if (hasMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val next = loadPage(resolvedType, resolvedSource, pageSize, items.size)
                                    items = items + next
                                    hasMore = next.size == pageSize
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                                .testTag("gallery_load_more")
                        ) {
                            Text(strings.loadMore)
                        }
                    }
                }
            }
        }
    }

    viewerItem?.let { item ->
        MediaViewerDialog(
            media = item,
            onDismiss = { viewerItem = null },
            onExportMedia = onExportMedia
        )
    }
}

@Composable
private fun GalleryTile(
    media: MediaEntity,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalVaultStrings.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("gallery_tile_${media.id}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        if (media.type == "audio") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = strings.audioAttachment,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = media.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!media.hasExtension) {
                    Text(
                        text = strings.extensionlessAudioBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(Uri.parse(media.uri))
                        .size(280)
                        .build(),
                    contentDescription = media.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (media.type == "video") {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = strings.videoAttachment,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (media.source == "story" || media.source == "post") {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = if (media.source == "story") strings.tabStories else strings.tabPosts,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}
