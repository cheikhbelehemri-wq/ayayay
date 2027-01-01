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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.db.FollowerEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalInstagramProfile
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
import java.util.Locale

private data class FollowerCategorySpec(
    val key: String,
    val title: String,
    val description: String,
    val actionLabel: String,
    val icon: ImageVector,
    val actionIcon: ImageVector,
    val accent: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowersScreen(
    allItems: List<FollowerEntity>,
    initialFilter: String,
    queueProgress: Map<String, Int>,
    onSetQueueIndex: (category: String, index: Int) -> Unit,
    onClearQueueIndex: (category: String) -> Unit,
    onFilterSelected: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    // Entered from Home ("all") shows Category Hub first; entered from Profile with a specific filter opens List Mode directly.
    val enteredFromHub = remember { initialFilter == "all" }
    var showHub by rememberSaveable { mutableStateOf(initialFilter == "all") }
    var activeQueueCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val listsByCategory by remember(allItems) {
        derivedStateOf {
            fun dedupSorted(items: List<FollowerEntity>): List<FollowerEntity> =
                items
                    .groupBy { it.username.trim().lowercase(Locale.ROOT) }
                    .values
                    .map { group -> group.maxByOrNull { it.timestamp } ?: group.first() }
                    .sortedBy { it.username.trim().lowercase(Locale.ROOT) }

            val followers = dedupSorted(allItems.filter { it.kind == "follower" })
            val following = dedupSorted(allItems.filter { it.kind == "following" })
            val followerSet = followers.map { it.username.trim().lowercase(Locale.ROOT) }.toSet()
            val followingSet = following.map { it.username.trim().lowercase(Locale.ROOT) }.toSet()

            mapOf(
                "mutual" to following.filter { it.username.trim().lowercase(Locale.ROOT) in followerSet },
                "following" to following,
                "fans" to followers.filter { it.username.trim().lowercase(Locale.ROOT) !in followingSet },
                "not_following_back" to following.filter { it.username.trim().lowercase(Locale.ROOT) !in followerSet },
                "follower" to followers,
                "close" to dedupSorted(allItems.filter { it.kind == "close" }),
                "restricted" to dedupSorted(allItems.filter { it.kind == "restricted" }),
                "blocked" to dedupSorted(allItems.filter { it.kind == "blocked" }),
                "pending" to dedupSorted(allItems.filter { it.kind == "pending" }),
                "recent_request" to dedupSorted(allItems.filter { it.kind == "recent_request" }),
                "unfollowed" to dedupSorted(allItems.filter { it.kind == "unfollowed" })
            )
        }
    }

    val okAccent = if (isDark) StatusOkGreenDark else StatusOkGreen
    val errAccent = if (isDark) StatusErrorRedDark else StatusErrorRed
    val warnAccent = if (isDark) StatusWarnAmberDark else StatusWarnAmber
    val indigoAccent = if (isDark) StatusIndigoDark else StatusIndigo
    val plumAccent = if (isDark) StatusPlumDark else StatusPlum

    val categories = remember(strings, cs.primary, okAccent, errAccent, warnAccent, indigoAccent, plumAccent) {
        listOf(
            FollowerCategorySpec(
                key = "mutual",
                title = strings.filterMutual,
                description = strings.descMutual,
                actionLabel = strings.actionRefollow,
                icon = Icons.Filled.Handshake,
                actionIcon = Icons.Filled.PersonAdd,
                accent = okAccent
            ),
            FollowerCategorySpec(
                key = "following",
                title = strings.filterFollowing,
                description = strings.descFollowing,
                actionLabel = strings.actionRefollowAll,
                icon = Icons.Filled.Group,
                actionIcon = Icons.Filled.PersonAdd,
                accent = cs.primary
            ),
            FollowerCategorySpec(
                key = "fans",
                title = strings.filterFans,
                description = strings.descFans,
                actionLabel = strings.actionFollowBack,
                icon = Icons.Filled.Favorite,
                actionIcon = Icons.Filled.PersonAdd,
                accent = indigoAccent
            ),
            FollowerCategorySpec(
                key = "not_following_back",
                title = strings.filterNotFollowingBack,
                description = strings.descNotFollowingBack,
                actionLabel = strings.actionReviewUnfollow,
                icon = Icons.Filled.PeopleOutline,
                actionIcon = Icons.Filled.PlaylistPlay,
                accent = warnAccent
            ),
            FollowerCategorySpec(
                key = "follower",
                title = strings.filterFollowers,
                description = strings.descFollowers,
                actionLabel = strings.actionReviewList,
                icon = Icons.Filled.Group,
                actionIcon = Icons.Filled.PlaylistPlay,
                accent = cs.primary
            ),
            FollowerCategorySpec(
                key = "close",
                title = strings.filterCloseFriends,
                description = strings.descCloseFriends,
                actionLabel = strings.actionReaddClose,
                icon = Icons.Filled.Star,
                actionIcon = Icons.Filled.Star,
                accent = okAccent
            ),
            FollowerCategorySpec(
                key = "restricted",
                title = strings.filterRestricted,
                description = strings.descRestricted,
                actionLabel = strings.actionRerestrict,
                icon = Icons.Filled.Shield,
                actionIcon = Icons.Filled.Shield,
                accent = warnAccent
            ),
            FollowerCategorySpec(
                key = "blocked",
                title = strings.filterBlocked,
                description = strings.descBlocked,
                actionLabel = strings.actionReblock,
                icon = Icons.Filled.Block,
                actionIcon = Icons.Filled.Block,
                accent = errAccent
            ),
            FollowerCategorySpec(
                key = "pending",
                title = strings.filterPending,
                description = strings.descPending,
                actionLabel = strings.actionRerequest,
                icon = Icons.Filled.HourglassTop,
                actionIcon = Icons.Filled.PersonAdd,
                accent = plumAccent
            ),
            FollowerCategorySpec(
                key = "recent_request",
                title = strings.filterRecentRequests,
                description = strings.descRecentRequests,
                actionLabel = strings.actionReviewList,
                icon = Icons.Filled.Schedule,
                actionIcon = Icons.Filled.PlaylistPlay,
                accent = indigoAccent
            ),
            FollowerCategorySpec(
                key = "unfollowed",
                title = strings.filterUnfollowed,
                description = strings.descUnfollowed,
                actionLabel = strings.actionRefollow,
                icon = Icons.Filled.PersonRemove,
                actionIcon = Icons.Filled.PersonAdd,
                accent = plumAccent
            )
        )
    }

    val categoryByKey = remember(categories) { categories.associateBy { it.key } }

    fun startOrResumeQueue(categoryKey: String, customStartIndex: Int? = null) {
        val list = listsByCategory[categoryKey].orEmpty()
        if (list.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val saved = queueProgress[categoryKey] ?: 0
        val rawIndex = customStartIndex ?: if (saved >= list.size) 0 else saved
        val targetIndex = rawIndex.coerceIn(0, list.lastIndex)
        activeQueueCategory = categoryKey
        onSetQueueIndex(categoryKey, targetIndex)
        val person = list[targetIndex]
        openExternalInstagramProfile(context, person.username, person.profileUrl)
    }

    fun advanceQueue(categoryKey: String) {
        val list = listsByCategory[categoryKey].orEmpty()
        if (list.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val currentIdx = (queueProgress[categoryKey] ?: 0).coerceAtLeast(0)
        val nextIdx = currentIdx + 1
        onSetQueueIndex(categoryKey, nextIdx)
        if (nextIdx < list.size) {
            val person = list[nextIdx]
            openExternalInstagramProfile(context, person.username, person.profileUrl)
        }
    }

    fun stepBackQueue(categoryKey: String) {
        val list = listsByCategory[categoryKey].orEmpty()
        if (list.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val currentIdx = (queueProgress[categoryKey] ?: 0).coerceAtLeast(0)
        val prevIdx = (currentIdx - 1).coerceAtLeast(0)
        onSetQueueIndex(categoryKey, prevIdx)
        val person = list[prevIdx]
        openExternalInstagramProfile(context, person.username, person.profileUrl)
    }

    fun handleBack() {
        if (!showHub && enteredFromHub) {
            searchQuery = ""
            showHub = true
            onFilterSelected("all")
        } else {
            onBack()
        }
    }

    BackHandler(enabled = !showHub && enteredFromHub) {
        handleBack()
    }

    val activeSpec = activeQueueCategory?.let { categoryByKey[it] }
    val activeList = activeQueueCategory?.let { listsByCategory[it].orEmpty() }.orEmpty()
    val activeSavedIndex = activeQueueCategory?.let { queueProgress[it] ?: 0 } ?: 0

    val currentFilterSpec = categoryByKey[initialFilter]
    val listForMode by remember(listsByCategory, initialFilter, searchQuery, allItems) {
        derivedStateOf {
            val base = if (initialFilter == "all") allItems else listsByCategory[initialFilter].orEmpty()
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            if (q.isEmpty()) base else base.filter {
                it.username.lowercase(Locale.ROOT).contains(q) ||
                    it.displayName.lowercase(Locale.ROOT).contains(q)
            }
        }
    }

    val topBarTitle = if (showHub) {
        strings.sectionFollowers
    } else {
        currentFilterSpec?.title ?: strings.sectionFollowers
    }
    val topBarSubtitle = if (showHub) {
        "${formatCount(listsByCategory["follower"].orEmpty().size)} ${strings.followersCount} • ${formatCount(listsByCategory["following"].orEmpty().size)} ${strings.followingCount}"
    } else {
        "${formatCount(listForMode.size)} ${strings.itemsLabel}"
    }

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                title = {
                    Column {
                        Text(topBarTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = topBarSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }, modifier = Modifier.testTag("followers_back_button")) {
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
                visible = activeSpec != null && activeList.isNotEmpty(),
                enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
            ) {
                if (activeSpec != null && activeList.isNotEmpty()) {
                    GuidedQueueCard(
                        spec = activeSpec,
                        list = activeList,
                        currentIndex = activeSavedIndex,
                        onNext = { advanceQueue(activeSpec.key) },
                        onPrev = { stepBackQueue(activeSpec.key) },
                        onOpenAgain = {
                            val idx = activeSavedIndex.coerceIn(0, activeList.lastIndex)
                            val person = activeList[idx]
                            openExternalInstagramProfile(context, person.username, person.profileUrl)
                        },
                        onReset = {
                            onClearQueueIndex(activeSpec.key)
                            onSetQueueIndex(activeSpec.key, 0)
                            val person = activeList.first()
                            openExternalInstagramProfile(context, person.username, person.profileUrl)
                        },
                        onClose = { activeQueueCategory = null },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            AnimatedContent(
                targetState = showHub,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "followers_mode"
            ) { isHubMode ->
                if (isHubMode) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("followers_hub_list"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "hub_banner") {
                            FollowersHubHeroBanner(
                                mutualCount = listsByCategory["mutual"].orEmpty().size,
                                followingCount = listsByCategory["following"].orEmpty().size,
                                followersCount = listsByCategory["follower"].orEmpty().size,
                                blockedCount = listsByCategory["blocked"].orEmpty().size,
                                subtitle = strings.followersHubSubtitle
                            )
                        }

                        itemsIndexed(
                            items = categories.sortedByDescending { listsByCategory[it.key].orEmpty().isNotEmpty() },
                            key = { _, spec -> "cat_${spec.key}" }
                        ) { _, spec ->
                            val list = listsByCategory[spec.key].orEmpty()
                            val savedIdx = (queueProgress[spec.key] ?: 0).coerceIn(0, list.size)
                            val isActive = activeQueueCategory == spec.key
                            FollowerCategoryCard(
                                spec = spec,
                                count = list.size,
                                savedIndex = savedIdx,
                                isActiveQueue = isActive,
                                onPrimaryAction = { startOrResumeQueue(spec.key) },
                                onBrowseList = {
                                    searchQuery = ""
                                    onFilterSelected(spec.key)
                                    showHub = false
                                }
                            )
                        }

                        item(key = "hub_spacer") {
                            Spacer(Modifier.height(12.dp))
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
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedBorderColor = cs.outlineVariant,
                                        focusedBorderColor = cs.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .testTag("followers_search_input")
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    categories.forEach { spec ->
                                        val c = listsByCategory[spec.key].orEmpty().size
                                        FilterChip(
                                            selected = initialFilter == spec.key,
                                            onClick = { onFilterSelected(spec.key) },
                                            label = { Text(if (c > 0) "${spec.title} ($c)" else spec.title) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = cs.primaryContainer,
                                                selectedLabelColor = cs.onPrimaryContainer
                                            ),
                                            modifier = Modifier.testTag("followers_filter_${spec.key}")
                                        )
                                    }
                                }

                                // Show a compact start/resume CTA inside List Mode if the queue card for this filter isn't pinned yet.
                                val currentList = listsByCategory[initialFilter].orEmpty()
                                if (currentFilterSpec != null && currentList.isNotEmpty() && activeQueueCategory != currentFilterSpec.key) {
                                    val savedIdx = (queueProgress[currentFilterSpec.key] ?: 0).coerceIn(0, currentList.size)
                                    val ctaText = if (savedIdx in 1 until currentList.size) {
                                        "${currentFilterSpec.actionLabel} • ${String.format(Locale.US, strings.queueResumeFormat, savedIdx + 1, currentList.size)}"
                                    } else {
                                        "${currentFilterSpec.actionLabel} (${formatCount(currentList.size)})"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Button(
                                            onClick = { startOrResumeQueue(currentFilterSpec.key) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = currentFilterSpec.accent,
                                                contentColor = if (isDark) cs.background else Color.White
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("list_start_queue_${currentFilterSpec.key}")
                                        ) {
                                            Icon(
                                                imageVector = currentFilterSpec.actionIcon,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(ctaText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        if (listForMode.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Filled.Group,
                                title = strings.noResults,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val activeSavedForFilter = currentFilterSpec?.let { queueProgress[it.key] ?: 0 } ?: 0
                            val isFilterQueueActive = currentFilterSpec != null && activeQueueCategory == currentFilterSpec.key
                            val orderedBase = currentFilterSpec?.let { listsByCategory[it.key].orEmpty() }.orEmpty()
                            val indexByUsername = remember(orderedBase) {
                                orderedBase.withIndex().associate { it.value.username.trim().lowercase(Locale.ROOT) to it.index }
                            }

                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    items = listForMode,
                                    key = { idx, item -> "${item.id}_${item.kind}_${item.username}_$idx" }
                                ) { _, person ->
                                    val uname = person.username.trim().lowercase(Locale.ROOT)
                                    val queuePos = indexByUsername[uname]
                                    val isCurrentInQueue = isFilterQueueActive && queuePos == activeSavedForFilter
                                    val isVisited = queuePos != null && activeSavedForFilter > 0 && queuePos < activeSavedForFilter

                                    FollowerAccountRow(
                                        person = person,
                                        categoryLabel = currentFilterSpec?.title ?: categoryByKey[person.kind]?.title ?: person.kind,
                                        accent = currentFilterSpec?.accent ?: cs.primary,
                                        isCurrentInQueue = isCurrentInQueue,
                                        isVisited = isVisited,
                                        actionLabel = currentFilterSpec?.actionLabel,
                                        onOpenProfile = {
                                            if (currentFilterSpec != null && queuePos != null) {
                                                activeQueueCategory = currentFilterSpec.key
                                                onSetQueueIndex(currentFilterSpec.key, queuePos)
                                            }
                                            openExternalInstagramProfile(context, person.username, person.profileUrl)
                                        }
                                    )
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
private fun FollowersHubHeroBanner(
    mutualCount: Int,
    followingCount: Int,
    followersCount: Int,
    blockedCount: Int,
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
                color = Color.White.copy(alpha = 0.92f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HubStatPill(count = mutualCount, label = strings.filterMutual, modifier = Modifier.weight(1f))
                HubStatPill(count = followingCount, label = strings.filterFollowing, modifier = Modifier.weight(1f))
                HubStatPill(count = followersCount, label = strings.filterFollowers, modifier = Modifier.weight(1f))
                HubStatPill(count = blockedCount, label = strings.filterBlocked, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HubStatPill(
    count: Int,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = formatCount(count),
                style = MaterialTheme.typography.titleMedium,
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
private fun FollowerCategoryCard(
    spec: FollowerCategorySpec,
    count: Int,
    savedIndex: Int,
    isActiveQueue: Boolean,
    onPrimaryAction: () -> Unit,
    onBrowseList: () -> Unit
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val enabled = count > 0
    val hasProgress = count > 0 && savedIndex in 1 until count
    val isDone = count > 0 && savedIndex >= count

    val buttonLabel = when {
        hasProgress -> "${spec.actionLabel} • ${String.format(Locale.US, strings.queueResumeFormat, savedIndex + 1, count)}"
        isDone -> "${spec.actionLabel} (${strings.queueReset})"
        else -> spec.actionLabel
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("follower_category_card_${spec.key}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        border = BorderStroke(
            width = if (isActiveQueue) 1.5.dp else 1.dp,
            color = if (isActiveQueue) spec.accent else cs.outlineVariant.copy(alpha = 0.72f)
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
                    color = spec.accent.copy(alpha = if (enabled) 0.14f else 0.06f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = spec.title,
                            tint = if (enabled) spec.accent else cs.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = spec.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (enabled) cs.onSurface else cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = strings.queueDoneTitle,
                                tint = spec.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = spec.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (enabled) spec.accent.copy(alpha = 0.12f) else cs.surfaceVariant
                ) {
                    Text(
                        text = formatCount(count),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = if (enabled) spec.accent else cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (hasProgress || isDone) {
                val targetFrac = if (count > 0) (savedIndex.toFloat() / count.toFloat()).coerceIn(0f, 1f) else 0f
                val animFrac by animateFloatAsState(targetValue = targetFrac, label = "catProgress_${spec.key}")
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
                        text = "${formatCount(savedIndex)} / ${formatCount(count)}",
                        style = MaterialTheme.typography.labelSmall,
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
                    enabled = enabled,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = spec.accent,
                        contentColor = if (isDark) cs.background else Color.White,
                        disabledContainerColor = cs.surfaceVariant,
                        disabledContentColor = cs.onSurfaceVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("category_action_${spec.key}")
                ) {
                    Icon(
                        imageVector = spec.actionIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buttonLabel,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onBrowseList,
                    enabled = enabled,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (enabled) cs.outlineVariant else cs.outlineVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("category_browse_${spec.key}")
                ) {
                    Text(
                        text = strings.queueBrowseAll,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidedQueueCard(
    spec: FollowerCategorySpec,
    list: List<FollowerEntity>,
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
    val currentPerson = list.getOrNull(safeIndex)
    val progressFrac = if (list.isNotEmpty()) {
        val shown = if (isDone) list.size else (safeIndex + 1)
        (shown.toFloat() / list.size.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animProgress by animateFloatAsState(targetValue = progressFrac, label = "queueCardProgress")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("guided_queue_card"),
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
                    color = spec.accent.copy(alpha = 0.14f)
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
                        text = String.format(Locale.US, strings.queueProgressFormat, safeIndex + 1, list.size),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = cs.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("queue_close_button")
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
                                contentDescription = strings.queueDoneTitle,
                                tint = spec.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.queueDoneTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.queueDoneSubtitle,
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
                        .testTag("queue_restart_done_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.queueReset, fontWeight = FontWeight.Bold)
                }
            } else if (currentPerson != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(50.dp),
                        shape = CircleShape,
                        color = spec.accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.5.dp, spec.accent.copy(alpha = 0.6f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = currentPerson.username.take(2).uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = spec.accent
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "@${currentPerson.username}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.queueInstruction,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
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
                        .testTag("queue_next_button")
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
                            .testTag("queue_prev_button")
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
                            .testTag("queue_open_again_button")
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
                            .testTag("queue_reset_button")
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
private fun FollowerAccountRow(
    person: FollowerEntity,
    categoryLabel: String,
    accent: Color,
    isCurrentInQueue: Boolean,
    isVisited: Boolean,
    actionLabel: String?,
    onOpenProfile: () -> Unit
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentInQueue) accent.copy(alpha = 0.08f) else cs.surface,
        border = BorderStroke(
            width = if (isCurrentInQueue) 1.5.dp else 1.dp,
            color = if (isCurrentInQueue) accent else cs.outlineVariant.copy(alpha = 0.7f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = if (isVisited) accent.copy(alpha = 0.14f) else cs.primaryContainer,
                border = BorderStroke(
                    1.5.dp,
                    if (isCurrentInQueue || isVisited) accent.copy(alpha = 0.65f) else cs.primary.copy(alpha = 0.35f)
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isVisited && !isCurrentInQueue) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = person.username.take(2).uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrentInQueue) accent else cs.onPrimaryContainer
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "@${person.username}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = JetBrainsMonoFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    add(categoryLabel)
                    if (person.timestamp > 0L) {
                        add(formatTimestamp(person.timestamp, strings.isArabic, includeTime = false))
                    }
                }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (actionLabel != null && !isVisited) {
                TextButton(
                    onClick = onOpenProfile,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_ig_btn_${person.username}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = actionLabel,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(actionLabel, color = accent, maxLines = 1)
                }
            } else {
                IconButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.testTag("open_ig_btn_${person.username}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = strings.openInInstagram,
                        tint = accent
                    )
                }
            }
        }
    }
}
