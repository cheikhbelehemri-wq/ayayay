package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountEntity
import com.example.data.prefs.VaultSettings
import com.example.parser.ScanProgress
import com.example.ui.components.IndexingProgressCard
import com.example.ui.components.formatTimestamp
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.StatusWarnAmber

data class HomeSectionItem(
    val id: String,
    val title: String,
    val desc: String,
    val count: String,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String
)

@Composable
fun HomeScreen(
    settings: VaultSettings,
    selfAccount: AccountEntity?,
    followersCount: Int,
    threadsCount: Int,
    messagesCount: Int,
    mediaCount: Int,
    activityCount: Int,
    savedCount: Int,
    htmlProcessed: Int,
    htmlErrors: Int,
    activeProgress: ScanProgress?,
    onCancelIndexing: () -> Unit,
    onReindex: () -> Unit,
    onNavigateSection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme

    val sections = listOf(
        HomeSectionItem(
            id = "profile",
            title = strings.sectionProfile,
            desc = selfAccount?.username?.let { "@$it" } ?: strings.sectionProfileDesc,
            count = if (selfAccount != null) "1" else "—",
            icon = Icons.Filled.Person,
            tint = cs.primary,
            testTag = "home_card_profile"
        ),
        HomeSectionItem(
            id = "followers",
            title = strings.sectionFollowers,
            desc = strings.sectionFollowersDesc,
            count = followersCount.toString(),
            icon = Icons.Filled.Group,
            tint = cs.secondary,
            testTag = "home_card_followers"
        ),
        HomeSectionItem(
            id = "messages",
            title = strings.sectionMessages,
            desc = strings.sectionMessagesDesc,
            count = if (threadsCount > 0) "$threadsCount" else "0",
            icon = Icons.Filled.ChatBubble,
            tint = cs.primary,
            testTag = "home_card_messages"
        ),
        HomeSectionItem(
            id = "gallery",
            title = strings.sectionGallery,
            desc = strings.sectionGalleryDesc,
            count = mediaCount.toString(),
            icon = Icons.Filled.PhotoLibrary,
            tint = cs.tertiary,
            testTag = "home_card_gallery"
        ),
        HomeSectionItem(
            id = "activity",
            title = strings.sectionActivity,
            desc = strings.sectionActivityDesc,
            count = activityCount.toString(),
            icon = Icons.Filled.History,
            tint = cs.secondary,
            testTag = "home_card_activity"
        ),
        HomeSectionItem(
            id = "saved",
            title = strings.sectionSaved,
            desc = strings.sectionSavedDesc,
            count = savedCount.toString(),
            icon = Icons.Filled.Bookmark,
            tint = cs.tertiary,
            testTag = "home_card_saved"
        ),
        HomeSectionItem(
            id = "search",
            title = strings.sectionSearch,
            desc = strings.sectionSearchDesc,
            count = "⌕",
            icon = Icons.Filled.Search,
            tint = cs.primary,
            testTag = "home_card_search"
        ),
        HomeSectionItem(
            id = "diagnostics",
            title = strings.sectionDiagnostics,
            desc = if (htmlErrors > 0) "$htmlProcessed HTML • $htmlErrors !" else "$htmlProcessed HTML",
            count = if (settings.totalHtmlFiles > 0) "$htmlProcessed/${settings.totalHtmlFiles}" else "$htmlProcessed",
            icon = Icons.Filled.MonitorHeart,
            tint = if (htmlErrors > 0) StatusWarnAmber else StatusOkGreen,
            testTag = "home_card_diagnostics"
        )
    )

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero vault status banner
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    cs.primary,
                                    cs.primary.copy(alpha = 0.78f)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = cs.onPrimary.copy(alpha = 0.9f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.appName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = cs.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = onReindex,
                                    enabled = activeProgress == null && (settings.treeUri.isNotBlank() || settings.zipUris.isNotEmpty()),
                                    modifier = Modifier.testTag("home_reindex_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = strings.reindexButton,
                                        tint = cs.onPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { onNavigateSection("settings") },
                                    modifier = Modifier.testTag("home_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = strings.sectionSettings,
                                        tint = cs.onPrimary
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        val handle = selfAccount?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: strings.offlineBadge
                        Text(
                            text = handle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = cs.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        if (settings.lastIndexedAt > 0L) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${strings.lastIndexedLabel}: ${formatTimestamp(settings.lastIndexedAt, strings.isArabic)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onPrimary.copy(alpha = 0.85f)
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroStatChip(
                                label = strings.sectionMessages,
                                value = messagesCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatChip(
                                label = strings.sectionGallery,
                                value = mediaCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatChip(
                                label = strings.sectionFollowers,
                                value = followersCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Active indexing progress bar
        if (activeProgress != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                IndexingProgressCard(
                    progress = activeProgress,
                    onCancel = onCancelIndexing
                )
            }
        }

        // Quick search pill
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onNavigateSection("search") }
                    .testTag("home_quick_search_bar"),
                color = cs.surface,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = strings.sectionSearch,
                        tint = cs.primary
                    )
                    Text(
                        text = strings.globalSearchHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Section cards grid
        items(sections, key = { it.id }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onNavigateSection(item.id) }
                    .testTag(item.testTag),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(item.tint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = item.tint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = item.count,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                    }
                    Column {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Bottom coverage hint chip
        if (settings.totalHtmlFiles > 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val complete = htmlProcessed >= settings.totalHtmlFiles && htmlErrors == 0
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigateSection("diagnostics") },
                    color = if (complete) StatusOkGreen.copy(alpha = 0.12f) else StatusWarnAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (complete) Icons.Filled.CheckCircle else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = if (complete) StatusOkGreen else StatusWarnAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (complete) {
                                "${strings.coverageMatched} ($htmlProcessed / ${settings.totalHtmlFiles} HTML)"
                            } else {
                                "HTML: $htmlProcessed / ${settings.totalHtmlFiles} • ${strings.sectionDiagnostics}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
