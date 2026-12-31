package com.example.ui.screens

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalInstagramProfile
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowersScreen(
    allItems: List<FollowerEntity>,
    initialFilter: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val context = LocalContext.current
    var selectedFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var searchQuery by remember { mutableStateOf("") }

    val followerSet by remember(allItems) {
        derivedStateOf { allItems.filter { it.kind == "follower" }.map { it.username.lowercase() }.toSet() }
    }
    val followingSet by remember(allItems) {
        derivedStateOf { allItems.filter { it.kind == "following" }.map { it.username.lowercase() }.toSet() }
    }

    val filteredList by remember(allItems, selectedFilter, searchQuery, followerSet, followingSet) {
        derivedStateOf {
            val base = when (selectedFilter) {
                "all" -> allItems
                "fans" -> allItems.filter { it.kind == "follower" && it.username.lowercase() !in followingSet }
                "not_following_back" -> allItems.filter { it.kind == "following" && it.username.lowercase() !in followerSet }
                else -> allItems.filter { it.kind == selectedFilter }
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
        topBar = {
            TopAppBar(
                title = {
                    Text("${strings.sectionFollowers} (${filteredList.size})")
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
                    .testTag("followers_search_input")
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("followers_filter_$key")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filteredList.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Group,
                    title = strings.noResults,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList, key = { "${it.id}_${it.kind}_${it.username}" }) { person ->
                        val isFan = person.kind == "follower" && person.username.lowercase() !in followingSet
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = person.username.take(2).uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                            tint = MaterialTheme.colorScheme.primary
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
