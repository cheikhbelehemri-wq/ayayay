package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import com.example.data.db.AccountEntity
import com.example.data.db.MediaTypeCount
import com.example.data.prefs.VaultSettings
import com.example.parser.ScanProgress
import com.example.ui.components.IndexingProgressCard
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.HeroGradientEndDark
import com.example.ui.theme.HeroGradientEndLight
import com.example.ui.theme.HeroGradientMidDark
import com.example.ui.theme.HeroGradientMidLight
import com.example.ui.theme.HeroGradientStartDark
import com.example.ui.theme.HeroGradientStartLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StatusErrorRed
import com.example.ui.theme.StatusErrorRedDark
import com.example.ui.theme.StatusIndigo
import com.example.ui.theme.StatusIndigoDark
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.StatusOkGreenDark
import com.example.ui.theme.StatusPlum
import com.example.ui.theme.StatusPlumDark
import com.example.ui.theme.StatusWarnAmber
import com.example.ui.theme.StatusWarnAmberDark

private data class HomeSectionItem(
    val id: String,
    val title: String,
    val desc: String,
    val count: String,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    settings: VaultSettings,
    selfAccount: AccountEntity?,
    followersCount: Int,
    threadsCount: Int,
    messagesCount: Int,
    mediaCount: Int,
    mediaCountsByType: List<MediaTypeCount>,
    activityCount: Int,
    savedCount: Int,
    htmlProcessed: Int,
    htmlErrors: Int,
    totalErrors: Int,
    totalLogged: Int,
    activeProgress: ScanProgress?,
    lastWorkState: WorkInfo.State?,
    onCancelIndexing: () -> Unit,
    onReindex: () -> Unit,
    onNavigateSection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current

    val okColor = if (isDark) StatusOkGreenDark else StatusOkGreen
    val warnColor = if (isDark) StatusWarnAmberDark else StatusWarnAmber
    val errColor = if (isDark) StatusErrorRedDark else StatusErrorRed
    val indigoColor = if (isDark) StatusIndigoDark else StatusIndigo
    val plumColor = if (isDark) StatusPlumDark else StatusPlum

    val photoCount = mediaCountsByType.firstOrNull { it.type == "photo" }?.count ?: 0
    val videoCount = mediaCountsByType.firstOrNull { it.type == "video" }?.count ?: 0
    val audioCount = mediaCountsByType.firstOrNull { it.type == "audio" }?.count ?: 0
    val stickerCount = mediaCountsByType.firstOrNull { it.type == "sticker" }?.count ?: 0

    val secondarySections = listOf(
        HomeSectionItem(
            id = "profile",
            title = strings.sectionProfile,
            desc = selfAccount?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: strings.sectionProfileDesc,
            count = if (selfAccount != null) "1" else "—",
            icon = Icons.Filled.Person,
            tint = cs.primary,
            testTag = "home_card_profile"
        ),
        HomeSectionItem(
            id = "followers",
            title = strings.sectionFollowers,
            desc = strings.sectionFollowersDesc,
            count = formatCount(followersCount),
            icon = Icons.Filled.Group,
            tint = cs.secondary,
            testTag = "home_card_followers"
        ),
        HomeSectionItem(
            id = "activity",
            title = strings.sectionActivity,
            desc = strings.sectionActivityDesc,
            count = formatCount(activityCount),
            icon = Icons.Filled.History,
            tint = indigoColor,
            testTag = "home_card_activity"
        ),
        HomeSectionItem(
            id = "saved",
            title = strings.sectionSaved,
            desc = strings.sectionSavedDesc,
            count = formatCount(savedCount),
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
            tint = plumColor,
            testTag = "home_card_search"
        ),
        HomeSectionItem(
            id = "diagnostics",
            title = strings.sectionDiagnostics,
            desc = if (totalErrors > 0) "$htmlProcessed HTML • $totalErrors !" else "$htmlProcessed HTML",
            count = if (settings.totalHtmlFiles > 0) "$htmlProcessed/${settings.totalHtmlFiles}" else "$htmlProcessed",
            icon = Icons.Filled.MonitorHeart,
            tint = if (totalErrors > 0) warnColor else okColor,
            testTag = "home_card_diagnostics"
        )
    )

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 158.dp),
        modifier = modifier
            .fillMaxSize()
            .background(cs.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Atmospheric Hero Vault Card
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = if (isDark) {
                                    listOf(HeroGradientStartDark, HeroGradientMidDark, HeroGradientEndDark)
                                } else {
                                    listOf(HeroGradientStartLight, HeroGradientMidLight, HeroGradientEndLight)
                                }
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
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = strings.appName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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
                                        tint = Color.White.copy(alpha = if (activeProgress == null) 1f else 0.45f)
                                    )
                                }
                                IconButton(
                                    onClick = { onNavigateSection("settings") },
                                    modifier = Modifier.testTag("home_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = strings.sectionSettings,
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        val handle = selfAccount?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: strings.offlineBadge
                        Text(
                            text = handle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        val subMeta = buildList {
                            if (totalLogged > 0) add("${formatCount(totalLogged)} ${strings.totalArchiveLabel}")
                            if (settings.lastIndexedAt > 0L) add(formatTimestamp(settings.lastIndexedAt, strings.isArabic))
                        }.joinToString(" • ")
                        if (subMeta.isNotBlank()) {
                            Text(
                                text = subMeta,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroStatTile(
                                label = strings.sectionMessages,
                                value = formatCount(messagesCount),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatTile(
                                label = strings.sectionGallery,
                                value = formatCount(mediaCount),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatTile(
                                label = strings.sectionFollowers,
                                value = formatCount(followersCount),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Active / Failed Indexing Progress Card
        if (activeProgress != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                IndexingProgressCard(
                    progress = activeProgress,
                    onCancel = onCancelIndexing
                )
            }
        } else if (lastWorkState == WorkInfo.State.FAILED) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigateSection("diagnostics") },
                    color = errColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, errColor.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = strings.phaseError,
                            tint = errColor
                        )
                        Text(
                            text = strings.indexingFailedBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Search Bar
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
                border = BorderStroke(1.dp, cs.outlineVariant)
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

        // Featured Wide Card 1: Messages
        item(span = { GridItemSpan(maxLineSpan) }) {
            FeaturedBentoCard(
                icon = Icons.Filled.ChatBubble,
                tint = cs.primary,
                title = strings.sectionMessages,
                subtitle = strings.sectionMessagesDesc,
                primaryStat = formatCount(threadsCount),
                primaryStatLabel = strings.groupThreads,
                chips = listOf(
                    Icons.Filled.ChatBubble to "${formatCount(messagesCount)} ${strings.messageCountSuffix}",
                    Icons.Filled.GraphicEq to "${formatCount(audioCount)} ${strings.tabAudio}"
                ),
                onClick = { onNavigateSection("messages") },
                testTag = "home_card_messages"
            )
        }

        // Featured Wide Card 2: Gallery with live type breakdown pills
        item(span = { GridItemSpan(maxLineSpan) }) {
            FeaturedBentoCard(
                icon = Icons.Filled.PhotoLibrary,
                tint = cs.tertiary,
                title = strings.sectionGallery,
                subtitle = strings.sectionGalleryDesc,
                primaryStat = formatCount(mediaCount),
                primaryStatLabel = strings.mediaCountLabel,
                chips = buildList {
                    if (photoCount > 0) add(Icons.Filled.Image to "${formatCount(photoCount)} ${strings.tabPhotos}")
                    if (videoCount > 0) add(Icons.Filled.Videocam to "${formatCount(videoCount)} ${strings.tabVideos}")
                    if (audioCount > 0) add(Icons.Filled.GraphicEq to "${formatCount(audioCount)} ${strings.tabAudio}")
                    if (stickerCount > 0) add(Icons.Filled.AutoAwesome to "${formatCount(stickerCount)} ${strings.tabStickers}")
                },
                onClick = { onNavigateSection("gallery") },
                testTag = "home_card_gallery"
            )
        }

        // Section Label
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = strings.quickExploreTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        }

        // Secondary Bento Grid Cards
        items(secondarySections, key = { it.id }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onNavigateSection(item.id) }
                    .testTag(item.testTag),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.75f))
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
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(item.tint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = item.tint,
                                modifier = Modifier.size(20.dp)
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

        // Bottom Coverage Footer
        if (settings.totalHtmlFiles > 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val complete = htmlProcessed >= settings.totalHtmlFiles && htmlErrors == 0
                val ratio = (htmlProcessed.toFloat() / settings.totalHtmlFiles.toFloat()).coerceIn(0f, 1f)
                val statusColor = if (complete) okColor else warnColor
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigateSection("diagnostics") },
                    color = statusColor.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (complete) Icons.Filled.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (complete) {
                                    "${strings.coverageMatched} ($htmlProcessed / ${settings.totalHtmlFiles} HTML)"
                                } else {
                                    "HTML: $htmlProcessed / ${settings.totalHtmlFiles} • ${strings.sectionDiagnostics}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = statusColor,
                            trackColor = statusColor.copy(alpha = 0.18f),
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedBentoCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    primaryStat: String,
    primaryStatLabel: String,
    chips: List<Pair<ImageVector, String>>,
    onClick: () -> Unit,
    testTag: String
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.85f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = tint,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = primaryStat,
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = tint
                    )
                    Text(
                        text = primaryStatLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            if (chips.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    chips.forEach { (chipIcon, label) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cs.surfaceVariant.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = cs.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = Color.White.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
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
