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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowersScreen(
    allItems: List<FollowerEntity>,
    initialFilter: String,
    onFilterSelected: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }

    val followerSet by remember(allItems) {
        derivedStateOf { allItems.filter { it.kind == "follower" }.map { it.username.lowercase() }.toSet() }
    }
    val followingSet by remember(allItems) {
        derivedStateOf { allItems.filter { it.kind == "following" }.map { it.username.lowercase() }.toSet() }
    }

    val filterCounts by remember(allItems, followerSet, followingSet) {
        derivedStateOf {
            mapOf(
                "all" to allItems.size,
                "follower" to allItems.count { it.kind == "follower" },
                "fans" to allItems.count { it.kind == "follower" && it.username.lowercase() !in followingSet },
                "not_following_back" to allItems.count { it.kind == "following" && it.username.lowercase() !in followerSet },
                "following" to allItems.count { it.kind == "following" },
                "close" to allItems.count { it.kind == "close" },
                "pending" to allItems.count { it.kind == "pending" },
                "recent_request" to allItems.count { it.kind == "recent_request" },
                "unfollowed" to allItems.count { it.kind == "unfollowed" },
                "restricted" to allItems.count { it.kind == "restricted" },
                "blocked" to allItems.count { it.kind == "blocked" }
            )
        }
    }

    val filteredList by remember(allItems, initialFilter, searchQuery, followerSet, followingSet) {
        derivedStateOf {
            val base = when (initialFilter) {
                "all" -> allItems
                "fans" -> allItems.filter { it.kind == "follower" && it.username.lowercase() !in followingSet }
                "not_following_back" -> allItems.filter { it.kind == "following" && it.username.lowercase() !in followerSet }
                else -> allItems.filter { it.kind == initialFilter }
            }
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) base else base.filter {
                it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)
            }
        }
    }

    val filters = listOf(
        "all" to strings.filterAll,
        "follower" to strings.filterFollowers,
        "fans" to strings.filterFans,
        "not_following_back" to strings.filterNotFollowingBack,
        "following" to strings.filterFollowing,
        "close" to strings.filterCloseFriends,
        "pending" to strings.filterPending,
        "recent_request" to strings.filterRecentRequests,
        "unfollowed" to strings.filterUnfollowed,
        "restricted" to strings.filterRestricted,
        "blocked" to strings.filterBlocked
    )

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                title = {
                    Column {
                        Text(strings.sectionFollowers, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${formatCount(filteredList.size)} ${strings.itemsLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("followers_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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
                            .testTag("followers_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filters.forEach { (key, label) ->
                            val c = filterCounts[key] ?: 0
                            FilterChip(
                                selected = initialFilter == key,
                                onClick = { onFilterSelected(key) },
                                label = { Text(if (c > 0) "$label ($c)" else label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cs.primaryContainer,
                                    selectedLabelColor = cs.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("followers_filter_$key")
                            )
                        }
                    }
                }
            }

            if (filteredList.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Group,
                    title = strings.noResults,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList, key = { "${it.id}_${it.kind}_${it.username}" }) { person ->
                        val isFan = person.kind == "follower" && person.username.lowercase() !in followingSet
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surface,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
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
                                    color = cs.primaryContainer,
                                    border = BorderStroke(1.5.dp, cs.primary.copy(alpha = 0.35f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = person.username.take(2).uppercase(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onPrimaryContainer
                                        )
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
                                        add(
                                            when (person.kind) {
                                                "follower" -> strings.filterFollowers
                                                "following" -> strings.filterFollowing
                                                "close" -> strings.filterCloseFriends
                                                "pending" -> strings.filterPending
                                                "recent_request" -> strings.filterRecentRequests
                                                "unfollowed" -> strings.filterUnfollowed
                                                "restricted" -> strings.filterRestricted
                                                "blocked" -> strings.filterBlocked
                                                else -> person.kind
                                            }
                                        )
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
                                if (isFan) {
                                    TextButton(
                                        onClick = { openExternalInstagramProfile(context, person.username, person.profileUrl) },
                                        modifier = Modifier.testTag("follow_back_btn_${person.username}")
                                    ) {
                                        Icon(Icons.Filled.PersonAdd, contentDescription = strings.followBack, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.followBack, maxLines = 1)
                                    }
                                } else {
                                    IconButton(
                                        onClick = { openExternalInstagramProfile(context, person.username, person.profileUrl) },
                                        modifier = Modifier.testTag("open_ig_btn_${person.username}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = strings.openInInstagram,
                                            tint = cs.primary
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
}
