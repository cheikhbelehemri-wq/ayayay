package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.ActivityEntity
import com.example.data.db.CategoryCount
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalUrl
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.i18n.VaultStrings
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
import com.example.ui.theme.TabularNumsFeature
import java.util.Locale
import kotlinx.coroutines.launch

private const val ACTIVITY_QUEUE_PREFIX = "act:"

private fun activityQueueKey(category: String): String = "$ACTIVITY_QUEUE_PREFIX$category"

private data class ActivityCategorySpec(
    val key: String,
    val title: String,
    val actionLabel: String,
    val icon: ImageVector,
    val actionIcon: ImageVector,
    val accent: Color,
    val totalCount: Int,
    val linkCount: Int
)

private val PRIORITY_ACTIONABLE_KEYS = listOf(
    "saved_post",
    "saved_music",
    "like",
    "comment",
    "like_comment",
    "story_like",
    "repost",
    "link_history"
)

private fun iconForActivityCategory(category: String): ImageVector = when {
    category == "saved_music" -> Icons.Filled.MusicNote
    category.startsWith("saved") -> Icons.Filled.Bookmark
    category.startsWith("like") || category == "story_like" -> Icons.Filled.Favorite
    category == "comment" -> Icons.AutoMirrored.Filled.Comment
    category == "repost" -> Icons.Filled.Repeat
    category.startsWith("story_view") || category.endsWith("_viewed") || category == "video_watched" -> Icons.Filled.Visibility
    category == "link_history" -> Icons.Filled.Link
    category == "login" || category == "logout" -> Icons.Filled.Login
    category.startsWith("search") -> Icons.Filled.Search
    else -> Icons.Filled.History
}

private fun actionLabelForActivityCategory(category: String, strings: VaultStrings): String = when (category) {
    "saved_post" -> strings.actionResavePosts
    "saved_music" -> strings.actionResaveMusic
    "like", "like_comment", "story_like" -> strings.actionRelike
    "comment" -> strings.actionReviewComments
    "repost" -> strings.actionRerepost
    "link_history" -> strings.actionOpenLinks
    else -> strings.actionOpenSequential
}

private fun actionIconForActivityCategory(category: String): ImageVector = when (category) {
    "saved_post" -> Icons.Filled.Bookmark
    "saved_music" -> Icons.Filled.MusicNote
    "like", "like_comment", "story_like" -> Icons.Filled.Favorite
    "comment" -> Icons.AutoMirrored.Filled.Comment
    "repost" -> Icons.Filled.Repeat
    "link_history" -> Icons.Filled.Link
    else -> Icons.Filled.PlaylistPlay
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    countsByCategory: List<CategoryCount>,
    linkCountsByCategory: List<CategoryCount>,
    selectedCategoryKey: String,
    queueProgress: Map<String, Int>,
    onSetQueueIndex: (key: String, index: Int) -> Unit,
    onClearQueueIndex: (key: String) -> Unit,
    onSelectCategory: (String) -> Unit,
    loadPage: suspend (category: String, query: String, limit: Int, offset: Int) -> List<ActivityEntity>,
    loadActionableItems: suspend (category: String) -> List<ActivityEntity>,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // Entered from Home Activity ("all") or Saved ("saved_hub") opens Hub Mode with Followers-style cards.
    val initialHubKey = remember { if (selectedCategoryKey == "saved_hub") "saved_hub" else "all" }
    val isSavedHub = selectedCategoryKey == "saved_hub"
    val enteredFromHub = remember { selectedCategoryKey == "all" || selectedCategoryKey == "saved_hub" }
    var showHub by rememberSaveable { mutableStateOf(selectedCategoryKey == "all" || selectedCategoryKey == "saved_hub") }
    var activeQueueCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var activeQueueItems by remember { mutableStateOf<List<ActivityEntity>>(emptyList()) }
    var isQueueLoading by remember { mutableStateOf(false) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var items by remember { mutableStateOf<List<ActivityEntity>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val pageSize = 80

    val okAccent = if (isDark) StatusOkGreenDark else StatusOkGreen
    val errAccent = if (isDark) StatusErrorRedDark else StatusErrorRed
    val warnAccent = if (isDark) StatusWarnAmberDark else StatusWarnAmber
    val indigoAccent = if (isDark) StatusIndigoDark else StatusIndigo
    val plumAccent = if (isDark) StatusPlumDark else StatusPlum

    fun accentForCategory(category: String): Color = when (category) {
        "saved_post" -> cs.primary
        "saved_music" -> plumAccent
        "like", "story_like" -> errAccent
        "like_comment" -> warnAccent
        "comment" -> indigoAccent
        "repost" -> okAccent
        "link_history" -> cs.secondary
        else -> cs.primary
    }

    val countsMap = remember(countsByCategory) {
        countsByCategory.associate { it.category to it.count }
    }
    val linkCountsMap = remember(linkCountsByCategory) {
        linkCountsByCategory.associate { it.category to it.count }
    }
    val totalActivities = remember(countsByCategory) { countsByCategory.sumOf { it.count } }

    // Actionable categories (contain external http links) ordered with key categories first
    val actionableSpecs = remember(
        countsMap,
        linkCountsMap,
        linkCountsByCategory,
        strings,
        cs.primary,
        cs.secondary,
        okAccent,
        errAccent,
        warnAccent,
        indigoAccent,
        plumAccent
    ) {
        val orderedKeys = (PRIORITY_ACTIONABLE_KEYS + linkCountsByCategory.map { it.category }).distinct()
        orderedKeys.mapNotNull { key ->
            val links = linkCountsMap[key] ?: 0
            if (links <= 0) return@mapNotNull null
            ActivityCategorySpec(
                key = key,
                title = strings.activityCategoryLabel(key),
                actionLabel = actionLabelForActivityCategory(key, strings),
                icon = iconForActivityCategory(key),
                actionIcon = actionIconForActivityCategory(key),
                accent = accentForCategory(key),
                totalCount = countsMap[key] ?: links,
                linkCount = links
            )
        }
    }

    val otherCategorySpecs = remember(countsByCategory, linkCountsMap, strings, cs.onSurfaceVariant) {
        countsByCategory
            .filter { it.count > 0 && (linkCountsMap[it.category] ?: 0) == 0 }
            .sortedByDescending { it.count }
            .map { cat ->
                ActivityCategorySpec(
                    key = cat.category,
                    title = strings.activityCategoryLabel(cat.category),
                    actionLabel = strings.queueBrowseAll,
                    icon = iconForActivityCategory(cat.category),
                    actionIcon = Icons.Filled.PlaylistPlay,
                    accent = cs.onSurfaceVariant,
                    totalCount = cat.count,
                    linkCount = 0
                )
            }
    }

    val specByKey = remember(actionableSpecs, otherCategorySpecs) {
        (actionableSpecs + otherCategorySpecs).associateBy { it.key }
    }
    val savedSpecs = remember(actionableSpecs) {
        actionableSpecs.filter { it.key.startsWith("saved") }
    }
    val nonSavedActionSpecs = remember(actionableSpecs) {
        actionableSpecs.filterNot { it.key.startsWith("saved") }
    }

    // Filter chips in List Mode
    val orderedFilterKeys = remember(countsByCategory, actionableSpecs) {
        val base = listOf("all") + actionableSpecs.map { it.key } + countsByCategory.map { it.category }
        base.distinct().filter { it == "all" || (countsMap[it] ?: 0) > 0 }
    }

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

    LaunchedEffect(showHub, selectedCategoryKey, searchQuery) {
        if (showHub) return@LaunchedEffect
        isLoading = true
        val page = loadPage(selectedCategoryKey, searchQuery.trim(), pageSize, 0)
        items = page
        hasMore = page.size == pageSize
        isLoading = false
    }

    // Keep activeQueueItems loaded whenever activeQueueCategory is set/restored
    LaunchedEffect(activeQueueCategory) {
        val cat = activeQueueCategory
        if (cat == null) {
            activeQueueItems = emptyList()
            return@LaunchedEffect
        }
        isQueueLoading = true
        activeQueueItems = loadActionableItems(cat)
        isQueueLoading = false
    }

    fun startOrResumeQueue(categoryKey: String, customStartIndex: Int? = null, openUrlOverride: String? = null) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            isQueueLoading = true
            val list = loadActionableItems(categoryKey)
            isQueueLoading = false
            if (list.isEmpty()) return@launch
            activeQueueCategory = categoryKey
            activeQueueItems = list
            val qKey = activityQueueKey(categoryKey)
            val saved = queueProgress[qKey] ?: 0
            val rawIndex = customStartIndex ?: run {
                if (!openUrlOverride.isNullOrBlank()) {
                    val found = list.indexOfFirst { it.url.trim() == openUrlOverride.trim() }
                    if (found >= 0) found else saved
                } else if (saved >= list.size) {
                    0
                } else {
                    saved
                }
            }
            val targetIndex = rawIndex.coerceIn(0, list.lastIndex)
            onSetQueueIndex(qKey, targetIndex)
            openExternalUrl(context, list[targetIndex].url)
        }
    }

    fun advanceQueue(categoryKey: String) {
        val list = activeQueueItems
        if (list.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val qKey = activityQueueKey(categoryKey)
        val currentIdx = (queueProgress[qKey] ?: 0).coerceAtLeast(0)
        val nextIdx = currentIdx + 1
        onSetQueueIndex(qKey, nextIdx)
        if (nextIdx < list.size) {
            openExternalUrl(context, list[nextIdx].url)
        }
    }

    fun stepBackQueue(categoryKey: String) {
        val list = activeQueueItems
        if (list.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val qKey = activityQueueKey(categoryKey)
        val currentIdx = (queueProgress[qKey] ?: 0).coerceAtLeast(0)
        val prevIdx = (currentIdx - 1).coerceAtLeast(0)
        onSetQueueIndex(qKey, prevIdx)
        openExternalUrl(context, list[prevIdx].url)
    }

    fun handleBack() {
        if (!showHub && enteredFromHub) {
            searchQuery = ""
            showHub = true
            onSelectCategory(initialHubKey)
        } else {
            onBack()
        }
    }

    BackHandler(enabled = !showHub && enteredFromHub) {
        handleBack()
    }

    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 8
        }
    }
    LaunchedEffect(nearEnd, showHub) {
        if (!showHub && nearEnd && !isLoading && hasMore && items.isNotEmpty()) loadMore()
    }

    val activeSpec = activeQueueCategory?.let { specByKey[it] }
    val activeQueueKey = activeQueueCategory?.let { activityQueueKey(it) }
    val activeSavedIndex = activeQueueKey?.let { queueProgress[it] ?: 0 } ?: 0

    val topBarTitle = if (showHub) {
        if (isSavedHub) strings.sectionSaved else strings.sectionActivity
    } else {
        strings.activityCategoryLabel(selectedCategoryKey)
    }
    val topBarSubtitle = if (showHub) {
        if (isSavedHub) {
            val savedLinks = (linkCountsMap["saved_post"] ?: 0) + (linkCountsMap["saved_music"] ?: 0)
            "${formatCount(savedLinks)} ${strings.linksCountSuffix}"
        } else {
            val totalLinks = linkCountsByCategory.sumOf { it.count }
            "${formatCount(totalActivities)} ${strings.itemsLabel} • ${formatCount(totalLinks)} ${strings.linksCountSuffix}"
        }
    } else {
        val activeTotal = if (selectedCategoryKey == "all") totalActivities else (countsMap[selectedCategoryKey] ?: 0)
        "${formatCount(activeTotal)} ${strings.itemsLabel}"
    }

    val visitedUrlsForFilter by remember(activeQueueCategory, selectedCategoryKey, activeQueueItems, queueProgress) {
        derivedStateOf {
            if (activeQueueCategory != null && (selectedCategoryKey == "all" || selectedCategoryKey == activeQueueCategory)) {
                val saved = queueProgress[activityQueueKey(activeQueueCategory!!)] ?: 0
                if (saved > 0) {
                    activeQueueItems.take(saved.coerceAtMost(activeQueueItems.size)).map { it.url.trim() }.toSet()
                } else {
                    emptySet()
                }
            } else {
                emptySet()
            }
        }
    }
    val currentQueueUrl by remember(activeQueueCategory, selectedCategoryKey, activeQueueItems, activeSavedIndex) {
        derivedStateOf {
            if (activeQueueCategory != null &&
                (selectedCategoryKey == "all" || selectedCategoryKey == activeQueueCategory) &&
                activeSavedIndex in activeQueueItems.indices
            ) {
                activeQueueItems[activeSavedIndex].url.trim()
            } else {
                null
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                title = {
                    Column {
                        Text(
                            text = topBarTitle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = topBarSubtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { handleBack() },
                        modifier = Modifier.testTag("activity_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel)
                    }
                },
                actions = {
                    Spacer(Modifier.width(60.dp))
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(
                visible = activeSpec != null && (activeQueueItems.isNotEmpty() || isQueueLoading),
                enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
            ) {
                if (activeSpec != null) {
                    if (isQueueLoading && activeQueueItems.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surface,
                            border = BorderStroke(1.dp, activeSpec.accent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = activeSpec.accent
                                )
                                Text(
                                    text = activeSpec.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else if (activeQueueItems.isNotEmpty()) {
                        ActivityGuidedQueueCard(
                            spec = activeSpec,
                            list = activeQueueItems,
                            currentIndex = activeSavedIndex,
                            onNext = { advanceQueue(activeSpec.key) },
                            onPrev = { stepBackQueue(activeSpec.key) },
                            onOpenAgain = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val idx = activeSavedIndex.coerceIn(0, activeQueueItems.lastIndex)
                                openExternalUrl(context, activeQueueItems[idx].url)
                            },
                            onReset = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val qKey = activityQueueKey(activeSpec.key)
                                onClearQueueIndex(qKey)
                                onSetQueueIndex(qKey, 0)
                                openExternalUrl(context, activeQueueItems.first().url)
                            },
                            onClose = { activeQueueCategory = null },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = showHub,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "activity_mode"
            ) { isHubMode ->
                if (isHubMode) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("activity_hub_list"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "act_hub_banner", contentType = "banner") {
                            ActivityHubHeroBanner(
                                savedPostsCount = linkCountsMap["saved_post"] ?: (countsMap["saved_post"] ?: 0),
                                savedMusicCount = linkCountsMap["saved_music"] ?: (countsMap["saved_music"] ?: 0),
                                likesCount = linkCountsMap["like"] ?: (countsMap["like"] ?: 0),
                                commentsCount = linkCountsMap["comment"] ?: (countsMap["comment"] ?: 0),
                                subtitle = strings.activityHubSubtitle
                            )
                        }

                        if (isSavedHub && savedSpecs.isNotEmpty()) {
                            item(key = "act_header_saved", contentType = "header") {
                                EditorialSectionHeader("01", strings.sectionSaved)
                            }
                            items(
                                items = savedSpecs,
                                key = { "act_saved_${it.key}" },
                                contentType = { "action_card" }
                            ) { spec ->
                                val qKey = activityQueueKey(spec.key)
                                val savedIdx = (queueProgress[qKey] ?: 0).coerceIn(0, spec.linkCount)
                                val isActive = activeQueueCategory == spec.key
                                ActivityCategoryQueueCard(
                                    spec = spec,
                                    savedIndex = savedIdx,
                                    isActiveQueue = isActive,
                                    onPrimaryAction = { startOrResumeQueue(spec.key) },
                                    onBrowseList = {
                                        searchQuery = ""
                                        onSelectCategory(spec.key)
                                        showHub = false
                                    }
                                )
                            }
                            if (nonSavedActionSpecs.isNotEmpty()) {
                                item(key = "act_header_more_actions", contentType = "header") {
                                    EditorialSectionHeader("02", strings.activitySectionActionable)
                                }
                                items(
                                    items = nonSavedActionSpecs,
                                    key = { "act_card_${it.key}" },
                                    contentType = { "action_card" }
                                ) { spec ->
                                    val qKey = activityQueueKey(spec.key)
                                    val savedIdx = (queueProgress[qKey] ?: 0).coerceIn(0, spec.linkCount)
                                    val isActive = activeQueueCategory == spec.key
                                    ActivityCategoryQueueCard(
                                        spec = spec,
                                        savedIndex = savedIdx,
                                        isActiveQueue = isActive,
                                        onPrimaryAction = { startOrResumeQueue(spec.key) },
                                        onBrowseList = {
                                            searchQuery = ""
                                            onSelectCategory(spec.key)
                                            showHub = false
                                        }
                                    )
                                }
                            }
                        } else if (actionableSpecs.isNotEmpty()) {
                            item(key = "act_header_actionable", contentType = "header") {
                                EditorialSectionHeader("01", strings.activitySectionActionable)
                            }
                            items(
                                items = actionableSpecs,
                                key = { "act_card_${it.key}" },
                                contentType = { "action_card" }
                            ) { spec ->
                                val qKey = activityQueueKey(spec.key)
                                val savedIdx = (queueProgress[qKey] ?: 0).coerceIn(0, spec.linkCount)
                                val isActive = activeQueueCategory == spec.key
                                ActivityCategoryQueueCard(
                                    spec = spec,
                                    savedIndex = savedIdx,
                                    isActiveQueue = isActive,
                                    onPrimaryAction = { startOrResumeQueue(spec.key) },
                                    onBrowseList = {
                                        searchQuery = ""
                                        onSelectCategory(spec.key)
                                        showHub = false
                                    }
                                )
                            }
                        }

                        if (otherCategorySpecs.isNotEmpty()) {
                            item(key = "act_header_other", contentType = "header") {
                                val nextSectionNum = when {
                                    isSavedHub && savedSpecs.isNotEmpty() && nonSavedActionSpecs.isNotEmpty() -> "03"
                                    actionableSpecs.isNotEmpty() -> "02"
                                    else -> "01"
                                }
                                EditorialSectionHeader(
                                    index = nextSectionNum,
                                    title = strings.activitySectionOther
                                )
                            }
                            items(
                                items = otherCategorySpecs,
                                key = { "act_other_${it.key}" },
                                contentType = { "other_row" }
                            ) { spec ->
                                ActivityArchiveCategoryRow(
                                    spec = spec,
                                    onClick = {
                                        searchQuery = ""
                                        onSelectCategory(spec.key)
                                        showHub = false
                                    }
                                )
                            }
                        }

                        if (actionableSpecs.isEmpty() && otherCategorySpecs.isEmpty()) {
                            item(key = "act_hub_empty") {
                                EmptyStateView(
                                    icon = Icons.Filled.History,
                                    title = strings.noResults,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 48.dp)
                                )
                            }
                        }

                        item(key = "act_hub_spacer") {
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Surface(color = cs.background) {
                            Column {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text(strings.searchHint) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary)
                                    },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = cs.surface,
                                        unfocusedContainerColor = cs.surface,
                                        unfocusedBorderColor = cs.outlineVariant,
                                        focusedBorderColor = cs.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .testTag("activity_search_input")
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    orderedFilterKeys.forEach { key ->
                                        val count = if (key == "all") totalActivities else (countsMap[key] ?: 0)
                                        val label = strings.activityCategoryLabel(key)
                                        FilterChip(
                                            selected = selectedCategoryKey == key,
                                            onClick = { onSelectCategory(key) },
                                            label = { Text(if (count > 0) "$label (${formatCount(count)})" else label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = cs.primaryContainer,
                                                selectedLabelColor = cs.onPrimaryContainer,
                                                containerColor = cs.surface
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selectedCategoryKey == key,
                                                borderColor = cs.outlineVariant,
                                                selectedBorderColor = cs.primary
                                            ),
                                            modifier = Modifier.testTag("activity_chip_$key")
                                        )
                                    }
                                }

                                // Start / Resume Guided Queue button inside List Mode when viewing an actionable category
                                val filterSpec = specByKey[selectedCategoryKey]
                                if (filterSpec != null && filterSpec.linkCount > 0 && activeQueueCategory != filterSpec.key) {
                                    val savedIdx = (queueProgress[activityQueueKey(filterSpec.key)] ?: 0).coerceIn(0, filterSpec.linkCount)
                                    val ctaText = if (savedIdx in 1 until filterSpec.linkCount) {
                                        "${filterSpec.actionLabel} • ${String.format(Locale.US, strings.queueResumeFormat, savedIdx + 1, filterSpec.linkCount)}"
                                    } else {
                                        "${filterSpec.actionLabel} (${formatCount(filterSpec.linkCount)})"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    ) {
                                        Button(
                                            onClick = { startOrResumeQueue(filterSpec.key) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = filterSpec.accent,
                                                contentColor = if (isDark) cs.background else Color.White
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("activity_list_start_queue_${filterSpec.key}")
                                        ) {
                                            Icon(
                                                imageVector = filterSpec.actionIcon,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = ctaText,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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
                                items(
                                    items = items,
                                    key = { it.id },
                                    contentType = { "activity_row" }
                                ) { act ->
                                    val normalizedUrl = act.url.trim()
                                    val hasUrl = normalizedUrl.startsWith("http")
                                    val isCurrent = hasUrl && currentQueueUrl == normalizedUrl
                                    val isVisited = hasUrl && !isCurrent && normalizedUrl in visitedUrlsForFilter
                                    val accent = specByKey[act.category]?.accent ?: cs.primary

                                    ActivityListRow(
                                        act = act,
                                        accent = accent,
                                        isCurrentInQueue = isCurrent,
                                        isVisited = isVisited,
                                        onOpen = {
                                            if (hasUrl) {
                                                startOrResumeQueue(act.category, openUrlOverride = normalizedUrl)
                                            }
                                        }
                                    )
                                }

                                if (hasMore) {
                                    item(key = "act_load_more") {
                                        OutlinedButton(
                                            onClick = { loadMore() },
                                            enabled = !isLoading,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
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
        }
    }
}

@Composable
private fun ActivityHubHeroBanner(
    savedPostsCount: Int,
    savedMusicCount: Int,
    likesCount: Int,
    commentsCount: Int,
    subtitle: String
) {
    val strings = LocalVaultStrings.current
    val isDark = LocalIsDarkTheme.current
    val gradient = Brush.linearGradient(
        colors = if (isDark) {
            listOf(HeroGradientStartDark, HeroGradientMidDark, HeroGradientEndDark)
        } else {
            listOf(HeroGradientStartLight, HeroGradientMidLight, HeroGradientEndLight)
        }
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(gradient)
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.94f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActivityStatPill(count = savedPostsCount, label = strings.actSavedPosts, modifier = Modifier.weight(1f))
                ActivityStatPill(count = savedMusicCount, label = strings.actSavedMusic, modifier = Modifier.weight(1f))
                ActivityStatPill(count = likesCount, label = strings.actLikes, modifier = Modifier.weight(1f))
                ActivityStatPill(count = commentsCount, label = strings.actComments, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ActivityStatPill(
    count: Int,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.13f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatCount(count),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = TabularNumsFeature),
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily,
                color = Color.White,
                maxLines = 1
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

@Composable
private fun ActivityCategoryQueueCard(
    spec: ActivityCategorySpec,
    savedIndex: Int,
    isActiveQueue: Boolean,
    onPrimaryAction: () -> Unit,
    onBrowseList: () -> Unit
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val hasProgress = spec.linkCount > 0 && savedIndex in 1 until spec.linkCount
    val isDone = spec.linkCount > 0 && savedIndex >= spec.linkCount

    val buttonLabel = when {
        hasProgress -> "${spec.actionLabel} • ${String.format(Locale.US, strings.queueResumeFormat, savedIndex + 1, spec.linkCount)}"
        isDone -> "${spec.actionLabel} (${strings.queueReset})"
        else -> spec.actionLabel
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_category_card_${spec.key}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        border = BorderStroke(
            width = if (isActiveQueue) 1.5.dp else 1.dp,
            color = if (isActiveQueue) spec.accent else cs.outlineVariant.copy(alpha = 0.8f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = spec.accent.copy(alpha = 0.14f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = spec.title,
                            tint = spec.accent,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = spec.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = strings.activityQueueDoneTitle,
                                tint = spec.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${formatCount(spec.linkCount)} ${strings.linksCountSuffix}" +
                            if (spec.totalCount > spec.linkCount) " • ${formatCount(spec.totalCount)} ${strings.itemsLabel}" else "",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TabularNumsFeature),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = spec.accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = formatCount(spec.linkCount),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TabularNumsFeature),
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = spec.accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (hasProgress || isDone) {
                val targetFrac = (savedIndex.toFloat() / spec.linkCount.toFloat()).coerceIn(0f, 1f)
                val animFrac by animateFloatAsState(targetValue = targetFrac, label = "actCatProg_${spec.key}")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { animFrac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = spec.accent,
                        trackColor = spec.accent.copy(alpha = 0.16f),
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${formatCount(savedIndex)} / ${formatCount(spec.linkCount)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                        fontFamily = JetBrainsMonoFontFamily,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPrimaryAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = spec.accent,
                        contentColor = if (isDark) cs.background else Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("activity_action_${spec.key}")
                ) {
                    Icon(
                        imageVector = spec.actionIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buttonLabel,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onBrowseList,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("activity_browse_${spec.key}")
                ) {
                    Text(
                        text = strings.queueBrowseAll,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityArchiveCategoryRow(
    spec: ActivityCategorySpec,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("activity_other_${spec.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    imageVector = spec.icon,
                    contentDescription = spec.title,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = spec.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatCount(spec.totalCount),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TabularNumsFeature),
                fontFamily = JetBrainsMonoFontFamily,
                color = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ActivityGuidedQueueCard(
    spec: ActivityCategorySpec,
    list: List<ActivityEntity>,
    currentIndex: Int,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onOpenAgain: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val isDone = currentIndex >= list.size
    val safeIndex = currentIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val currentItem = list.getOrNull(safeIndex)
    val progressFrac = if (list.isNotEmpty()) {
        val shown = if (isDone) list.size else (safeIndex + 1)
        (shown.toFloat() / list.size.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animProgress by animateFloatAsState(targetValue = progressFrac, label = "actQueueProgress")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("activity_guided_queue_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        border = BorderStroke(1.5.dp, spec.accent),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = spec.accent.copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = spec.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${spec.title} • ${spec.actionLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = spec.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!isDone) {
                    Text(
                        text = String.format(Locale.US, strings.activityQueueItemFormat, safeIndex + 1, list.size),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                        fontFamily = JetBrainsMonoFontFamily,
                        color = cs.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("activity_queue_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.queueStop,
                        tint = cs.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = spec.accent,
                trackColor = spec.accent.copy(alpha = 0.16f),
                strokeCap = StrokeCap.Round
            )

            if (isDone) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = spec.accent.copy(alpha = 0.14f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = strings.activityQueueDoneTitle,
                                tint = spec.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.activityQueueDoneTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.activityQueueDoneSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onReset,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = spec.accent,
                        contentColor = if (isDark) cs.background else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("activity_queue_restart_done_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.queueReset, fontWeight = FontWeight.Bold)
                }
            } else if (currentItem != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = currentItem.title.ifBlank { spec.title },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (currentItem.subtitle.isNotBlank()) add(currentItem.subtitle)
                        if (currentItem.timestamp > 0L) {
                            add(formatTimestamp(currentItem.timestamp, strings.isArabic, includeTime = true))
                        }
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = strings.activityQueueInstruction,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant.copy(alpha = 0.9f)
                    )
                }

                // Prominent Next button
                Button(
                    onClick = onNext,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = spec.accent,
                        contentColor = if (isDark) cs.background else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("activity_queue_next_button")
                ) {
                    Text(
                        text = if (safeIndex + 1 < list.size) {
                            "${strings.queueNext} (${safeIndex + 2}/${list.size})"
                        } else {
                            strings.queueNext
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = strings.queueNext,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onPrev,
                        enabled = safeIndex > 0,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("activity_queue_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(strings.queuePrev, maxLines = 1)
                    }

                    TextButton(
                        onClick = onOpenAgain,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("activity_queue_open_again_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(strings.queueOpenProfile, maxLines = 1)
                    }

                    TextButton(
                        onClick = onReset,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("activity_queue_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(strings.queueReset, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityListRow(
    act: ActivityEntity,
    accent: Color,
    isCurrentInQueue: Boolean,
    isVisited: Boolean,
    onOpen: () -> Unit
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val hasUrl = act.url.startsWith("http")
    val catIcon = iconForActivityCategory(act.category)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentInQueue) accent.copy(alpha = 0.08f) else cs.surface,
        border = BorderStroke(
            width = if (isCurrentInQueue) 1.5.dp else 1.dp,
            color = if (isCurrentInQueue) accent else cs.outlineVariant.copy(alpha = 0.72f)
        ),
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
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isVisited) accent.copy(alpha = 0.16f) else cs.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVisited) Icons.Filled.CheckCircle else catIcon,
                    contentDescription = null,
                    tint = if (isVisited || isCurrentInQueue) accent else cs.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = act.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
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
                        color = cs.surfaceVariant.copy(alpha = 0.85f)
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
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
            if (hasUrl) {
                IconButton(
                    onClick = onOpen,
                    modifier = Modifier.testTag("activity_open_url_${act.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = strings.openPostLink,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
