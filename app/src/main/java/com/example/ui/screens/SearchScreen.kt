package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.GlobalSearchResults
import com.example.data.db.MediaEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaViewerDialog
import com.example.ui.components.formatCount
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalInstagramProfile
import com.example.ui.components.openExternalUrl
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    query: String,
    results: GlobalSearchResults,
    onQueryChange: (String) -> Unit,
    onOpenThread: (String) -> Unit,
    onExportMedia: suspend (Uri, Uri) -> Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    var viewerMedia by remember { mutableStateOf<MediaEntity?>(null) }

    val hasAnyResult = results.followers.isNotEmpty() ||
        results.threads.isNotEmpty() ||
        results.messages.isNotEmpty() ||
        results.activities.isNotEmpty() ||
        results.media.isNotEmpty()

    Scaffold(
        modifier = modifier,
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                title = { Text(strings.globalSearchTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_button")) {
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
            Surface(color = cs.background) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(strings.globalSearchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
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
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("global_search_input")
                )
            }

            if (query.isBlank()) {
                EmptyStateView(
                    icon = Icons.Filled.Search,
                    title = strings.globalSearchTitle,
                    subtitle = strings.globalSearchHint,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!hasAnyResult) {
                EmptyStateView(
                    icon = Icons.Filled.Search,
                    title = strings.noResults,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (results.followers.isNotEmpty()) {
                        item { SectionHeader("${strings.groupFollowers} (${results.followers.size})") }
                        items(results.followers, key = { "f_${it.id}" }) { person ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cs.surface,
                                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { openExternalInstagramProfile(context, person.username, person.profileUrl) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "@${person.username}",
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = cs.primaryContainer.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = person.kind,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (results.threads.isNotEmpty()) {
                        item { SectionHeader("${strings.groupThreads} (${results.threads.size})") }
                        items(results.threads, key = { "t_${it.threadId}" }) { t ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cs.surface,
                                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenThread(t.threadId) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(t.title, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${formatCount(t.messageCount)} ${strings.messageCountSuffix}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (results.messages.isNotEmpty()) {
                        item { SectionHeader("${strings.groupMessages} (${results.messages.size})") }
                        items(results.messages, key = { "m_${it.id}" }) { m ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cs.surface,
                                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenThread(m.threadId) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = m.sender,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.primary
                                        )
                                        if (m.timestamp > 0L) {
                                            Text(
                                                text = formatTimestamp(m.timestamp, strings.isArabic, false),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = m.text.ifBlank { m.shareCaption },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (results.activities.isNotEmpty()) {
                        item { SectionHeader("${strings.groupActivities} (${results.activities.size})") }
                        items(results.activities, key = { "a_${it.id}" }) { act ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cs.surface,
                                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (act.url.startsWith("http")) openExternalUrl(context, act.url)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = act.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (act.subtitle.isNotBlank()) {
                                        Text(
                                            text = act.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = strings.activityCategoryLabel(act.category),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.primary
                                    )
                                }
                            }
                        }
                    }

                    if (results.media.isNotEmpty()) {
                        item { SectionHeader("${strings.groupMedia} (${results.media.size})") }
                        items(results.media, key = { "med_${it.id}" }) { media ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cs.surface,
                                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { viewerMedia = media }
                                    .testTag("search_media_${media.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(cs.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (media.type == "audio") {
                                            Icon(
                                                imageVector = Icons.Filled.GraphicEq,
                                                contentDescription = strings.audioAttachment,
                                                tint = cs.primary
                                            )
                                        } else {
                                            AsyncImage(
                                                model = Uri.parse(media.uri),
                                                contentDescription = media.displayName,
                                                contentScale = if (media.type == "sticker") ContentScale.Fit else ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = media.displayName,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = media.relativePath,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

    viewerMedia?.let { media ->
        MediaViewerDialog(
            media = media,
            onDismiss = { viewerMedia = null },
            onExportMedia = onExportMedia
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
    )
}
