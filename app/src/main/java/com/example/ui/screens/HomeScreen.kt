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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.IndexingProgressCard
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.DarkInvertedOnSurface
import com.example.ui.theme.DarkInvertedSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LightInvertedOnSurface
import com.example.ui.theme.LightInvertedSurface
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StatusErrorRed
import com.example.ui.theme.StatusErrorRedDark
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.StatusOkGreenDark
import com.example.ui.theme.StatusWarnAmber
import com.example.ui.theme.StatusWarnAmberDark
import com.example.ui.theme.TabularNumsFeature

private data class HomeSectionItem(
    val id: String,
    val title: String,
    val desc: String,
    val count: String,
    val icon: ImageVector,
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

    val invertedBg = if (isDark) DarkInvertedSurface else LightInvertedSurface
    val invertedFg = if (isDark) DarkInvertedOnSurface else LightInvertedOnSurface

    val photoCount = remember(mediaCountsByType) { mediaCountsByType.firstOrNull { it.type == "photo" }?.count ?: 0 }
    val videoCount = remember(mediaCountsByType) { mediaCountsByType.firstOrNull { it.type == "video" }?.count ?: 0 }
    val audioCount = remember(mediaCountsByType) { mediaCountsByType.firstOrNull { it.type == "audio" }?.count ?: 0 }
    val stickerCount = remember(mediaCountsByType) { mediaCountsByType.firstOrNull { it.type == "sticker" }?.count ?: 0 }

    val secondarySections = remember(
        strings, selfAccount, followersCount, activityCount, savedCount, htmlProcessed, totalErrors, settings.totalHtmlFiles
    ) {
        listOf(
            HomeSectionItem(
                id = "profile",
                title = strings.sectionProfile,
                desc = selfAccount?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: strings.sectionProfileDesc,
                count = if (selfAccount != null) "01" else "—",
                icon = Icons.Filled.Person,
                testTag = "home_card_profile"
            ),
            HomeSectionItem(
                id = "followers",
                title = strings.sectionFollowers,
                desc = strings.sectionFollowersDesc,
                count = formatCount(followersCount),
                icon = Icons.Filled.Group,
                testTag = "home_card_followers"
            ),
            HomeSectionItem(
                id = "activity",
                title = strings.sectionActivity,
                desc = strings.sectionActivityDesc,
                count = formatCount(activityCount),
                icon = Icons.Filled.History,
                testTag = "home_card_activity"
            ),
            HomeSectionItem(
                id = "saved",
                title = strings.sectionSaved,
                desc = strings.sectionSavedDesc,
                count = formatCount(savedCount),
                icon = Icons.Filled.Bookmark,
                testTag = "home_card_saved"
            ),
            HomeSectionItem(
                id = "search",
                title = strings.sectionSearch,
                desc = strings.sectionSearchDesc,
                count = "⌕",
                icon = Icons.Filled.Search,
                testTag = "home_card_search"
            ),
            HomeSectionItem(
                id = "diagnostics",
                title = strings.sectionDiagnostics,
                desc = if (totalErrors > 0) "$htmlProcessed HTML • $totalErrors !" else "$htmlProcessed HTML",
                count = if (settings.totalHtmlFiles > 0) "$htmlProcessed/${settings.totalHtmlFiles}" else "$htmlProcessed",
                icon = Icons.Filled.MonitorHeart,
                testTag = "home_card_diagnostics"
            )
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 158.dp),
        modifier = modifier
            .fillMaxSize()
            .background(cs.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Editorial Masthead (reserves end slot for floating corner menu button)
        item(span = { GridItemSpan(maxLineSpan) }, key = "masthead") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(end = 58.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = cs.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "100%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onReindex,
                    enabled = activeProgress == null && (settings.treeUri.isNotBlank() || settings.zipUris.isNotEmpty()),
                    modifier = Modifier.testTag("home_reindex_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = strings.reindexButton,
                        tint = if (activeProgress == null) cs.onSurfaceVariant else cs.outline.copy(alpha = 0.45f)
                    )
                }
            }
        }

        // Inverted Focus Hero Archive Card (deep ink on light paper / parchment on dark charcoal)
        item(span = { GridItemSpan(maxLineSpan) }, key = "hero") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = invertedBg,
                border = BorderStroke(1.dp, if (isDark) cs.outlineVariant else invertedBg)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    val handle = selfAccount?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: strings.offlineBadge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = handle,
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = TabularNumsFeature),
                                fontFamily = if (selfAccount?.username?.isNotBlank() == true) JetBrainsMonoFontFamily else MaterialTheme.typography.headlineSmall.fontFamily,
                                fontWeight = FontWeight.Bold,
                                color = invertedFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subMeta = buildList {
                                if (totalLogged > 0) add("${formatCount(totalLogged)} ${strings.totalArchiveLabel}")
                                if (settings.lastIndexedAt > 0L) add(formatTimestamp(settings.lastIndexedAt, strings.isArabic, includeTime = false))
                            }.joinToString(" · ")
                            if (subMeta.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = subMeta,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = invertedFg.copy(alpha = 0.72f)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(cs.primary)
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroStatTile(
                            label = strings.sectionMessages,
                            value = formatCount(messagesCount),
                            fg = invertedFg,
                            modifier = Modifier.weight(1f)
                        )
                        HeroStatTile(
                            label = strings.sectionGallery,
                            value = formatCount(mediaCount),
                            fg = invertedFg,
                            modifier = Modifier.weight(1f)
                        )
                        HeroStatTile(
                            label = strings.sectionFollowers,
                            value = formatCount(followersCount),
                            fg = invertedFg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Active / Failed Indexing Progress Card
        if (activeProgress != null) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "progress") {
                IndexingProgressCard(
                    progress = activeProgress,
                    onCancel = onCancelIndexing
                )
            }
        } else if (lastWorkState == WorkInfo.State.FAILED) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "failed_banner") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigateSection("diagnostics") },
                    color = errColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, errColor.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(16.dp)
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
        item(span = { GridItemSpan(maxLineSpan) }, key = "quick_search") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onNavigateSection("search") }
                    .testTag("home_quick_search_bar"),
                color = cs.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = strings.sectionSearch,
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp)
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

        // Editorial divider 01
        item(span = { GridItemSpan(maxLineSpan) }, key = "div_01") {
            EditorialSectionHeader(index = "01", title = strings.sectionMessages + " · " + strings.sectionGallery)
        }

        // Featured Bento Card 1: Messages
        item(span = { GridItemSpan(maxLineSpan) }, key = "feat_messages") {
            FeaturedBentoCard(
                icon = Icons.Filled.ChatBubble,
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

        // Featured Bento Card 2: Gallery
        item(span = { GridItemSpan(maxLineSpan) }, key = "feat_gallery") {
            FeaturedBentoCard(
                icon = Icons.Filled.PhotoLibrary,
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

        // Editorial divider 02
        item(span = { GridItemSpan(maxLineSpan) }, key = "div_02") {
            EditorialSectionHeader(index = "02", title = strings.quickExploreTitle)
        }

        // Secondary Bento Grid Cards (calm unified ink + terracotta accent dot)
        items(secondarySections, key = { it.id }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onNavigateSection(item.id) }
                    .testTag(item.testTag),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(1.dp, cs.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = if (item.id == "diagnostics" && totalErrors > 0) warnColor else cs.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = item.count,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TabularNumsFeature),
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
            item(span = { GridItemSpan(maxLineSpan) }, key = "coverage_footer") {
                val complete = htmlProcessed >= settings.totalHtmlFiles && htmlErrors == 0
                val ratio = (htmlProcessed.toFloat() / settings.totalHtmlFiles.toFloat()).coerceIn(0f, 1f)
                val statusColor = if (complete) okColor else warnColor
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigateSection("diagnostics") },
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    shape = RoundedCornerShape(16.dp)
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
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = if (complete) {
                                    "${strings.coverageMatched} ($htmlProcessed / ${settings.totalHtmlFiles} HTML)"
                                } else {
                                    "HTML: $htmlProcessed / ${settings.totalHtmlFiles} · ${strings.sectionDiagnostics}"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularNumsFeature),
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
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = statusColor,
                            trackColor = cs.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedBentoCard(
    icon: ImageVector,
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
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        border = BorderStroke(1.dp, cs.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = cs.primary,
                            modifier = Modifier.size(22.dp)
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
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = TabularNumsFeature),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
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
                            shape = RoundedCornerShape(8.dp),
                            color = cs.surfaceVariant.copy(alpha = 0.72f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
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
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = fg.copy(alpha = 0.08f),
        border = BorderStroke(0.75.dp, fg.copy(alpha = 0.14f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TabularNumsFeature),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.74f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
