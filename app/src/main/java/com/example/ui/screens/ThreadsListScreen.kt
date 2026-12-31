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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlin.math.abs

private val AvatarGradients = listOf(
    listOf(Color(0xFF0A6E6D), Color(0xFF149E9A)),
    listOf(Color(0xFF3E51B5), Color(0xFF6B7DF0)),
    listOf(Color(0xFFD64F4B), Color(0xFFF08060)),
    listOf(Color(0xFF7B4397), Color(0xFFDC2430)),
    listOf(Color(0xFFC6831E), Color(0xFFE6AD43)),
    listOf(Color(0xFF1B8A56), Color(0xFF42BA82))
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                title = {
                    Column {
                        Text(strings.sectionMessages, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${formatCount(filtered.size)} ${strings.groupThreads}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Surface(color = cs.surface) {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.searchHint) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cs.outlineVariant,
                            focusedBorderColor = cs.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("threads_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categoryTabs.forEach { (key, label, count) ->
                            FilterChip(
                                selected = selectedTab == key,
                                onClick = { selectedTab = key },
                                label = { Text(if (count > 0) "$label ($count)" else label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cs.primaryContainer,
                                    selectedLabelColor = cs.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("messages_tab_$key")
                            )
                        }
                        FilterChip(
                            selected = mediaOnly,
                            onClick = { mediaOnly = !mediaOnly },
                            label = { Text(strings.mediaOnlyFilter) },
                            leadingIcon = {
                                Icon(Icons.Filled.Photo, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("messages_media_only_chip")
                        )
                    }
                }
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.threadId }) { thread ->
                        val isAi = thread.category == "ai_conversations"
                        val grad = AvatarGradients[abs(thread.title.hashCode()) % AvatarGradients.size]
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenThread(thread.threadId) }
                                .testTag("thread_item_${thread.threadId}"),
                            color = cs.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(grad)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isAi) {
                                        Icon(
                                            imageVector = Icons.Filled.SmartToy,
                                            contentDescription = strings.messagesTabAi,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Text(
                                            text = thread.title.trim().take(1).uppercase().ifBlank { "?" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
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
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (thread.lastMessageAt > 0L) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = formatTimestamp(thread.lastMessageAt, strings.isArabic, includeTime = false),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = thread.lastMessagePreview.ifBlank { "${thread.messageCount} ${strings.messageCountSuffix}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = cs.surfaceVariant.copy(alpha = 0.8f)
                                        ) {
                                            Text(
                                                text = "${formatCount(thread.messageCount)} ${strings.messageCountSuffix}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = cs.onSurface,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (thread.category != "inbox") {
                                            val badge = when (thread.category) {
                                                "ai_conversations" -> strings.messagesTabAi
                                                "broadcast" -> strings.messagesTabBroadcast
                                                "message_requests" -> strings.messagesTabRequests
                                                else -> thread.category
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = cs.primaryContainer.copy(alpha = 0.8f)
                                            ) {
                                                Text(
                                                    text = badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (thread.hasAudio) {
                                            Icon(
                                                imageVector = Icons.Filled.GraphicEq,
                                                contentDescription = strings.audioAttachment,
                                                tint = cs.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        if (thread.hasMedia) {
                                            Icon(
                                                imageVector = Icons.Filled.Photo,
                                                contentDescription = strings.photoAttachment,
                                                tint = cs.tertiary,
                                                modifier = Modifier.size(15.dp)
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
}
