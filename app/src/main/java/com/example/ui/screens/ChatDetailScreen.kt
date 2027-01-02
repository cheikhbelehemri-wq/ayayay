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
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TabularNumsFeature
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
    val haptics = LocalHapticFeedback.current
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
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty() && !mediaOnly) {
                messages
            } else {
                messages.filter { msg ->
                    val matchesMedia = !mediaOnly || (mediaByMsgId[msg.id]?.isNotEmpty() == true) || msg.kind == "media"
                    val matchesQuery = q.isEmpty() ||
                        msg.text.lowercase().contains(q) ||
                        msg.sender.lowercase().contains(q) ||
                        msg.shareCaption.lowercase().contains(q)
                    matchesMedia && matchesQuery
                }
            }
        }
    }

    // Precompute date header strings once per filtered list change to eliminate per-frame formatting lag
    val dateLabels = remember(filteredMessages, strings.isArabic) {
        Array(filteredMessages.size) { i ->
            val ts = filteredMessages[i].timestamp
            if (ts > 0L) formatTimestamp(ts, strings.isArabic, false) else ""
        }
    }

    val listState = rememberLazyListState()
    val showJumpToBottom by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 2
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
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            listState.animateScrollToItem(0)
                        }
                    },
                    containerColor = cs.surface,
                    contentColor = cs.primary,
                    elevation = FloatingActionButtonDefaults.elevation(2.dp),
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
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
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                                fontFamily = JetBrainsMonoFontFamily,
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
                    Spacer(Modifier.width(58.dp))
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.background(cs.background)) {
                AnimatedVisibility(visible = searchVisible) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchInChat) },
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
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            mediaOnly = !mediaOnly
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PermMedia,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(strings.mediaOnlyFilter) },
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
                        modifier = Modifier.testTag("chat_media_only_chip")
                    )
                }
                HorizontalDivider(thickness = 0.75.dp, color = cs.outlineVariant)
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
                    reverseLayout = true,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Top)
                ) {
                    items(
                        count = filteredMessages.size,
                        key = { revIdx ->
                            val idx = filteredMessages.lastIndex - revIdx
                            filteredMessages[idx].id
                        },
                        contentType = { revIdx ->
                            val idx = filteredMessages.lastIndex - revIdx
                            if (filteredMessages[idx].kind == "system") "sys" else "msg"
                        }
                    ) { revIdx ->
                        val idx = filteredMessages.lastIndex - revIdx
                        val msg = filteredMessages[idx]
                        val curDate = dateLabels[idx]
                        val prevDate = if (idx > 0) dateLabels[idx - 1] else ""
                        val dateChanged = curDate.isNotBlank() && curDate != prevDate

                        val prevMsg = if (idx > 0) filteredMessages[idx - 1] else null
                        val nextMsg = if (idx < filteredMessages.lastIndex) filteredMessages[idx + 1] else null
                        val sameSenderAsPrev = !dateChanged &&
                            prevMsg != null &&
                            prevMsg.kind != "system" &&
                            msg.kind != "system" &&
                            prevMsg.isMine == msg.isMine &&
                            prevMsg.sender == msg.sender
                        val sameSenderAsNext = nextMsg != null &&
                            nextMsg.kind != "system" &&
                            msg.kind != "system" &&
                            (idx + 1 < dateLabels.size && dateLabels[idx + 1] == curDate) &&
                            nextMsg.isMine == msg.isMine &&
                            nextMsg.sender == msg.sender

                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (dateChanged) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp, bottom = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = cs.surfaceVariant.copy(alpha = 0.85f),
                                        border = BorderStroke(0.75.dp, cs.outlineVariant)
                                    ) {
                                        Text(
                                            text = curDate,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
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
                                        .padding(vertical = 6.dp),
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
                                    showSenderName = !sameSenderAsPrev,
                                    isFirstInGroup = !sameSenderAsPrev,
                                    isLastInGroup = !sameSenderAsNext,
                                    onMediaClick = { viewerMedia = it },
                                    onOpenLink = { openExternalUrl(context, it) },
                                    modifier = Modifier.padding(top = if (sameSenderAsPrev) 1.dp else 7.dp)
                                )
                            }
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
    showSenderName: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    onMediaClick: (MediaEntity) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isMine = msg.isMine

    val bubbleColor = if (isMine) cs.onSurface else cs.surface
    val textColor = if (isMine) cs.surface else cs.onSurface
    val subColor = if (isMine) cs.surface.copy(alpha = 0.68f) else cs.onSurfaceVariant

    val bubbleShape = RoundedCornerShape(
        topStart = if (!isMine && !isFirstInGroup) 6.dp else 18.dp,
        topEnd = if (isMine && !isFirstInGroup) 6.dp else 18.dp,
        bottomStart = if (!isMine) {
            if (isLastInGroup) 4.dp else 6.dp
        } else 18.dp,
        bottomEnd = if (isMine) {
            if (isLastInGroup) 4.dp else 6.dp
        } else 18.dp
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier.widthIn(max = 310.dp),
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
        ) {
            Surface(
                shape = bubbleShape,
                color = bubbleColor,
                border = if (isMine) null else BorderStroke(0.75.dp, cs.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (showSenderName) {
                        Text(
                            text = msg.sender,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isMine) subColor else cs.primary
                        )
                    }

                    attachments.forEach { att ->
                        Spacer(Modifier.height(5.dp))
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
                                        .size(144.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isMine) cs.surface.copy(alpha = 0.08f)
                                            else cs.surfaceVariant.copy(alpha = 0.5f)
                                        )
                                        .clickable { onMediaClick(att) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(Uri.parse(att.uri))
                                            .size(320)
                                            .crossfade(false)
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
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.25f))
                                        .clickable { onMediaClick(att) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(Uri.parse(att.uri))
                                            .size(440)
                                            .crossfade(false)
                                            .build(),
                                        contentDescription = att.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.58f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = strings.videoAttachment,
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(Uri.parse(att.uri))
                                        .size(560)
                                        .crossfade(false)
                                        .build(),
                                    contentDescription = att.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onMediaClick(att) }
                                )
                            }
                        }
                    }

                    if (msg.shareUrl.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isMine) cs.surface.copy(alpha = 0.12f) else cs.surfaceVariant.copy(alpha = 0.7f)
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
                        if (showSenderName) Spacer(Modifier.height(2.dp))
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor
                        )
                    }

                    if (msg.timestamp > 0L && (isLastInGroup || msgReactions.isNotEmpty())) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = formatTimeOnly(msg.timestamp, strings.isArabic),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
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
                            border = BorderStroke(0.75.dp, cs.outlineVariant)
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
