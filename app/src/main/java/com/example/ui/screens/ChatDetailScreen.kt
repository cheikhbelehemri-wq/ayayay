package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.db.MediaEntity
import com.example.data.db.MessageEntity
import com.example.data.db.ReactionEntity
import com.example.data.db.ThreadEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InlineAudioPlayer
import com.example.ui.components.MediaViewerDialog
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimeOnly
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalUrl
import com.example.ui.i18n.LocalVaultStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    thread: ThreadEntity?,
    messages: List<MessageEntity>,
    media: List<MediaEntity>,
    reactions: List<ReactionEntity>,
    onBack: () -> Unit,
    onExportMedia: suspend (Uri, Uri) -> Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var searchVisible by remember { mutableStateOf(false) }
    var mediaOnly by remember { mutableStateOf(false) }
    var viewerMedia by remember { mutableStateOf<MediaEntity?>(null) }

    val mediaByMsgId by remember(media) {
        derivedStateOf { media.filter { it.messageId != null }.groupBy { it.messageId!! } }
    }
    val reactionsByMsgId by remember(reactions) {
        derivedStateOf { reactions.groupBy { it.messageId } }
    }

    val filteredMessages by remember(messages, searchQuery, mediaOnly, mediaByMsgId) {
        derivedStateOf {
            messages.filter { msg ->
                val matchesMedia = !mediaOnly || (mediaByMsgId[msg.id]?.isNotEmpty() == true) || msg.kind == "media"
                val q = searchQuery.trim().lowercase()
                val matchesQuery = q.isEmpty() ||
                    msg.text.lowercase().contains(q) ||
                    msg.sender.lowercase().contains(q) ||
                    msg.shareCaption.lowercase().contains(q)
                matchesMedia && matchesQuery
            }
        }
    }

    val listState = rememberLazyListState()
    val showJumpToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 12 && lastVisible < total - 3
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        floatingActionButton = {
            AnimatedVisibility(
                visible = showJumpToBottom && filteredMessages.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        scope.launch {
                            listState.animateScrollToItem((filteredMessages.size - 1).coerceAtLeast(0))
                        }
                    },
                    containerColor = cs.surface,
                    contentColor = cs.primary,
                    elevation = FloatingActionButtonDefaults.elevation(3.dp),
                    modifier = Modifier.testTag("chat_jump_bottom")
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = strings.jumpToBottom
                    )
                }
            }
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.surface),
                title = {
                    Column {
                        Text(
                            text = thread?.title.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (thread != null) {
                            Text(
                                text = "${formatCount(filteredMessages.size)} ${strings.messageCountSuffix}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { searchVisible = !searchVisible },
                        modifier = Modifier.testTag("chat_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = strings.searchInChat
                        )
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
                    AnimatedVisibility(visible = searchVisible) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchInChat) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = cs.outlineVariant,
                                focusedBorderColor = cs.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("chat_search_input")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = mediaOnly,
                            onClick = { mediaOnly = !mediaOnly },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.PermMedia,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(strings.mediaOnlyFilter) },
                            modifier = Modifier.testTag("chat_media_only_chip")
                        )
                    }
                }
            }

            if (filteredMessages.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.PermMedia,
                    title = strings.noResults,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredMessages.size, key = { idx -> filteredMessages[idx].id }) { idx ->
                        val msg = filteredMessages[idx]
                        val prevDate = if (idx > 0) formatTimestamp(filteredMessages[idx - 1].timestamp, strings.isArabic, false) else ""
                        val curDate = formatTimestamp(msg.timestamp, strings.isArabic, false)

                        if (curDate.isNotBlank() && curDate != prevDate) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = cs.surfaceVariant.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = curDate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (msg.kind == "system") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                            }
                        } else {
                            MessageBubble(
                                msg = msg,
                                attachments = mediaByMsgId[msg.id].orEmpty(),
                                msgReactions = reactionsByMsgId[msg.id].orEmpty(),
                                onMediaClick = { viewerMedia = it },
                                onOpenLink = { openExternalUrl(context, it) }
                            )
                        }
                    }
                }
            }
        }
    }

    viewerMedia?.let { mediaItem ->
        MediaViewerDialog(
            media = mediaItem,
            onDismiss = { viewerMedia = null },
            onExportMedia = onExportMedia
        )
    }
}

@Composable
private fun MessageBubble(
    msg: MessageEntity,
    attachments: List<MediaEntity>,
    msgReactions: List<ReactionEntity>,
    onMediaClick: (MediaEntity) -> Unit,
    onOpenLink: (String) -> Unit
) {
    val strings = LocalVaultStrings.current
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isMine = msg.isMine

    val bubbleColor = if (isMine) cs.primary else cs.surface
    val textColor = if (isMine) cs.onPrimary else cs.onSurface
    val subColor = if (isMine) cs.onPrimary.copy(alpha = 0.78f) else cs.onSurfaceVariant

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier.widthIn(max = 310.dp),
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = if (isMine) 20.dp else 5.dp,
                    bottomEnd = if (isMine) 5.dp else 20.dp
                ),
                color = bubbleColor,
                border = if (isMine) null else BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = msg.sender,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = subColor
                    )

                    attachments.forEach { att ->
                        Spacer(Modifier.height(6.dp))
                        when (att.type) {
                            "audio" -> {
                                InlineAudioPlayer(
                                    uriString = att.uri,
                                    label = att.displayName,
                                    isExtensionless = !att.hasExtension,
                                    isMine = isMine
                                )
                            }
                            "sticker" -> {
                                Box(
                                    modifier = Modifier
                                        .size(148.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isMine) cs.onPrimary.copy(alpha = 0.1f)
                                            else cs.surfaceVariant.copy(alpha = 0.55f)
                                        )
                                        .clickable { onMediaClick(att) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(Uri.parse(att.uri))
                                            .size(384)
                                            .build(),
                                        contentDescription = strings.stickerAttachment,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp)
                                    )
                                }
                            }
                            "video" -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(175.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = 0.2f))
                                        .clickable { onMediaClick(att) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(Uri.parse(att.uri))
                                            .size(480)
                                            .build(),
                                        contentDescription = att.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = strings.videoAttachment,
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(Uri.parse(att.uri))
                                        .size(640)
                                        .build(),
                                    contentDescription = att.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onMediaClick(att) }
                                )
                            }
                        }
                    }

                    if (msg.shareUrl.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMine) cs.onPrimary.copy(alpha = 0.14f) else cs.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = strings.sharedPostLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor
                                )
                                if (msg.shareAuthor.isNotBlank()) {
                                    Text(
                                        text = msg.shareAuthor,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subColor
                                    )
                                }
                                if (msg.shareCaption.isNotBlank()) {
                                    Text(
                                        text = msg.shareCaption,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textColor,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(onClick = { onOpenLink(msg.shareUrl) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = textColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.openPostLink, color = textColor)
                                }
                            }
                        }
                    } else if (msg.text.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor
                        )
                    }

                    if (msg.timestamp > 0L) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = formatTimeOnly(msg.timestamp, strings.isArabic),
                            style = MaterialTheme.typography.labelSmall,
                            color = subColor,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }

            if (msgReactions.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    msgReactions.take(6).forEach { r ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = cs.surfaceVariant,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${r.emoji} ${r.reactor}".trim(),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
