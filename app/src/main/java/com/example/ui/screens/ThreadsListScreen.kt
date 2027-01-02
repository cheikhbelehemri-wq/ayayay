package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.ThreadEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TabularNumsFeature
import kotlin.math.abs

// Muted warm archival avatar tones (no loud rainbow gradients)
private val ArchivalAvatarTones = listOf(
    Color(0xFFB45339), // terracotta
    Color(0xFF4E5D47), // olive
    Color(0xFF9C7133), // brass
    Color(0xFF4F5D75), // slate
    Color(0xFF7E556B), // muted fig
    Color(0xFF6B5B4E)  // warm umber
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadsListScreen(
    threads: List<ThreadEntity>,
    onOpenThread: (threadId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var selectedTab by rememberSaveable { mutableStateOf("all") }
    var mediaOnly by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val filtered = remember(threads, selectedTab, mediaOnly, query) {
        val q = query.trim().lowercase()
        threads.filter { t ->
            val tabOk = when (selectedTab) {
                "all" -> true
                else -> t.category == selectedTab
            }
            val mediaOk = !mediaOnly || t.hasMedia || t.hasAudio
            val queryOk = q.isEmpty() || t.title.lowercase().contains(q) || t.lastMessagePreview.lowercase().contains(q)
            tabOk && mediaOk && queryOk
        }
    }

    val categoryTabs = remember(threads, strings) {
        listOf(
            Triple("all", strings.messagesTabAll, threads.size),
            Triple("inbox", strings.messagesTabInbox, threads.count { it.category == "inbox" }),
            Triple("message_requests", strings.messagesTabRequests, threads.count { it.category == "message_requests" }),
            Triple("broadcast", strings.messagesTabBroadcast, threads.count { it.category == "broadcast" }),
            Triple("ai_conversations", strings.messagesTabAi, threads.count { it.category == "ai_conversations" })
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
                        Text(strings.sectionMessages, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${formatCount(filtered.size)} ${strings.groupThreads}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Spacer(Modifier.width(60.dp))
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
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.searchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary) },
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
                        .testTag("threads_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categoryTabs.forEach { (key, label, count) ->
                        FilterChip(
                            selected = selectedTab == key,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedTab = key
                            },
                            label = { Text(if (count > 0) "$label ($count)" else label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cs.primaryContainer,
                                selectedLabelColor = cs.onPrimaryContainer,
                                containerColor = cs.surface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedTab == key,
                                borderColor = cs.outlineVariant,
                                selectedBorderColor = cs.primary
                            ),
                            modifier = Modifier.testTag("messages_tab_$key")
                        )
                    }
                    FilterChip(
                        selected = mediaOnly,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            mediaOnly = !mediaOnly
                        },
                        label = { Text(strings.mediaOnlyFilter) },
                        leadingIcon = {
                            Icon(Icons.Filled.Photo, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cs.primaryContainer,
                            selectedLabelColor = cs.onPrimaryContainer,
                            containerColor = cs.surface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = mediaOnly,
                            borderColor = cs.outlineVariant,
                            selectedBorderColor = cs.primary
                        ),
                        modifier = Modifier.testTag("messages_media_only_chip")
                    )
                }
                HorizontalDivider(thickness = 0.75.dp, color = cs.outlineVariant)
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.ChatBubble,
                    title = strings.noResults,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp, horizontal = 0.dp)
                ) {
                    itemsIndexed(
                        items = filtered,
                        key = { _, item -> item.threadId },
                        contentType = { _, _ -> "thread_row" }
                    ) { idx, thread ->
                        val isAi = thread.category == "ai_conversations"
                        val tone = ArchivalAvatarTones[abs(thread.title.hashCode()) % ArchivalAvatarTones.size]
                        val dateText = remember(thread.lastMessageAt, strings.isArabic) {
                            if (thread.lastMessageAt > 0L) formatTimestamp(thread.lastMessageAt, strings.isArabic, includeTime = false) else ""
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenThread(thread.threadId) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("thread_item_${thread.threadId}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(tone.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isAi) {
                                    Icon(
                                        imageVector = Icons.Filled.SmartToy,
                                        contentDescription = strings.messagesTabAi,
                                        tint = tone,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else {
                                    Text(
                                        text = thread.title.trim().take(1).uppercase().ifBlank { "?" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tone,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (dateText.isNotEmpty()) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = dateText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = thread.lastMessagePreview.ifBlank { "${thread.messageCount} ${strings.messageCountSuffix}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(5.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${formatCount(thread.messageCount)} ${strings.messageCountSuffix}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = cs.onSurfaceVariant
                                    )
                                    if (thread.category != "inbox") {
                                        val badge = when (thread.category) {
                                            "ai_conversations" -> strings.messagesTabAi
                                            "broadcast" -> strings.messagesTabBroadcast
                                            "message_requests" -> strings.messagesTabRequests
                                            else -> thread.category
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = cs.primaryContainer
                                        ) {
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (thread.hasAudio) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = strings.audioAttachment,
                                            tint = cs.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    if (thread.hasMedia) {
                                        Icon(
                                            imageVector = Icons.Filled.Photo,
                                            contentDescription = strings.photoAttachment,
                                            tint = cs.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (idx < filtered.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                                thickness = 0.75.dp,
                                color = cs.outlineVariant.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }
    }
}
