package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.db.MediaEntity
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TabularNumsFeature
import kotlinx.coroutines.launch

@Composable
fun MediaViewerDialog(
    media: MediaEntity,
    onDismiss: () -> Unit,
    onExportMedia: suspend (sourceUri: Uri, targetUri: Uri) -> Boolean
) {
    val context = LocalContext.current
    val strings = LocalVaultStrings.current
    val scope = rememberCoroutineScope()
    var chromeVisible by remember(media.id) { mutableStateOf(true) }

    val suggestedName = com.example.parser.MediaClassifier.suggestedExportName(
        displayName = media.displayName,
        hasExtension = media.hasExtension,
        mimeType = media.mimeType,
        type = media.type
    )

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(media.mimeType.ifBlank { "*/*" })
    ) { targetUri ->
        if (targetUri != null) {
            scope.launch {
                val ok = onExportMedia(Uri.parse(media.uri), targetUri)
                Toast.makeText(
                    context,
                    if (ok) strings.mediaSavedSuccess else strings.mediaSaveFailed,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0C0B0A))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            when (media.type) {
                "video" -> {
                    val exoPlayer = remember(media.uri) {
                        ExoPlayer.Builder(context).build().apply {
                            setMediaItem(MediaItem.fromUri(Uri.parse(media.uri)))
                            prepare()
                            playWhenReady = true
                        }
                    }
                    DisposableEffect(exoPlayer) {
                        onDispose { exoPlayer.release() }
                    }
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 56.dp)
                    )
                }
                "audio" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GraphicEq,
                                contentDescription = strings.audioAttachment,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = media.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFF2ECE2),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!media.hasExtension) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = strings.extensionlessAudioBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        InlineAudioPlayer(
                            uriString = media.uri,
                            label = media.displayName,
                            isExtensionless = !media.hasExtension,
                            isMine = false
                        )
                    }
                }
                else -> {
                    // Single tap toggles pure immersive viewing without chrome
                    AsyncImage(
                        model = Uri.parse(media.uri),
                        contentDescription = media.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { chromeVisible = !chromeVisible }
                    )
                }
            }

            // Top bar (fades smoothly on single tap for images)
            AnimatedVisibility(
                visible = chromeVisible || media.type != "photo",
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_media_viewer")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.closeLabel,
                            tint = Color.White
                        )
                    }
                    Text(
                        text = media.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    FilledTonalButton(
                        onClick = { saveLauncher.launch(suggestedName) },
                        modifier = Modifier.testTag("export_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = strings.saveExportMedia,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(strings.saveExportMedia)
                    }
                }
            }

            // Bottom metadata bar (fades smoothly on single tap for images)
            AnimatedVisibility(
                visible = chromeVisible || media.type != "photo",
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.62f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = media.relativePath,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = listOfNotNull(
                                media.source.uppercase(),
                                media.monthBucket.takeIf { it.isNotBlank() },
                                formatFileSize(media.sizeBytes),
                                formatTimestamp(media.takenAt, strings.isArabic, includeTime = false).takeIf { it.isNotBlank() }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}
