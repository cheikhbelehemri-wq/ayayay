package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.parser.ScanProgress
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TabularNumsFeature
import java.text.DateFormatSymbols
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

fun formatTimestamp(epochMillis: Long, isArabic: Boolean, includeTime: Boolean = true): String {
    if (epochMillis <= 0L) return ""
    val locale = if (isArabic) Locale.forLanguageTag("ar") else Locale.US
    val pattern = if (includeTime) "d MMM yyyy • h:mm a" else "d MMM yyyy"
    return SimpleDateFormat(pattern, locale).format(Date(epochMillis))
}

fun formatTimeOnly(epochMillis: Long, isArabic: Boolean): String {
    if (epochMillis <= 0L) return ""
    val locale = if (isArabic) Locale.forLanguageTag("ar") else Locale.US
    return SimpleDateFormat("h:mm a", locale).format(Date(epochMillis))
}

fun formatMonthBucket(bucket: String, isArabic: Boolean): String {
    if (bucket.length != 6) return bucket.ifBlank { if (isArabic) "أخرى" else "Other" }
    val year = bucket.substring(0, 4)
    val monthIdx = bucket.substring(4, 6).toIntOrNull()?.minus(1) ?: return bucket
    if (monthIdx !in 0..11) return bucket
    val locale = if (isArabic) Locale.forLanguageTag("ar") else Locale.US
    val monthName = DateFormatSymbols(locale).months.getOrNull(monthIdx).orEmpty()
    return if (monthName.isNotBlank()) "$monthName $year" else "$year-$monthIdx"
}

fun formatCount(value: Int): String {
    return NumberFormat.getIntegerInstance(Locale.US).format(value)
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun openExternalInstagramProfile(context: Context, username: String, rawUrl: String = "") {
    val cleanUser = username.removePrefix("@").trim()
    val url = if (rawUrl.startsWith("http")) rawUrl.replace("/_u/", "/") else "https://www.instagram.com/$cleanUser/"
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

fun openExternalUrl(context: Context, url: String) {
    if (!url.startsWith("http")) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

/**
 * Editorial numbered section divider (e.g. "01 · استكشف الأرشيف ─────────").
 */
@Composable
fun EditorialSectionHeader(
    index: String,
    title: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = index,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = cs.primary
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = cs.outlineVariant
        )
    }
}

@Composable
fun IndexingProgressCard(
    progress: ScanProgress,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    val isError = progress.phase == "error"

    val phaseLabel = when (progress.phase) {
        "scanning" -> strings.phaseScanning
        "zip_reading" -> strings.phaseZipReading
        "media" -> strings.phaseMedia
        "html" -> strings.phaseHtml
        "messages" -> strings.phaseMessages
        "done" -> strings.phaseDone
        "cancelled" -> strings.phaseCancelled
        "error" -> strings.phaseError
        else -> strings.indexingInProgress
    }
    val rawFraction = when {
        progress.phase == "zip_reading" && progress.bytesTotal > 0L ->
            (progress.bytesRead.toFloat() / progress.bytesTotal.toFloat()).coerceIn(0f, 1f)
        progress.htmlTotal > 0 && (progress.phase == "html" || progress.phase == "messages") ->
            (progress.htmlProcessed.toFloat() / progress.htmlTotal.toFloat()).coerceIn(0f, 1f)
        else -> null
    }
    val animatedFraction by animateFloatAsState(targetValue = rawFraction ?: 0f, label = "indexProgress")
    val percentText = rawFraction?.let { "${(it * 100).toInt()}%" }

    val containerColor = if (isError) cs.errorContainer else cs.surface
    val contentColor = if (isError) cs.onErrorContainer else cs.onSurface
    val borderColor = if (isError) cs.error.copy(alpha = 0.4f) else cs.outlineVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isError) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = strings.phaseError,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = phaseLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                            if (percentText != null && !isError) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = cs.primaryContainer
                                ) {
                                    Text(
                                        text = percentText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (progress.currentFile.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = progress.currentFile,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = contentColor.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (!isError) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("cancel_indexing_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.cancelButton,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(strings.cancelButton, color = contentColor)
                    }
                }
            }

            if (!isError) {
                Spacer(Modifier.height(12.dp))
                if (rawFraction != null) {
                    LinearProgressIndicator(
                        progress = { animatedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = cs.primary,
                        trackColor = cs.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = cs.primary,
                        trackColor = cs.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val leftText = if (progress.phase == "zip_reading" && progress.bytesTotal > 0L) {
                    "${formatFileSize(progress.bytesRead)} / ${formatFileSize(progress.bytesTotal)}"
                } else {
                    "${formatCount(progress.totalDiscovered)} ${strings.totalDiscoveredLabel}"
                }
                ProgressPill(text = leftText, color = contentColor)
                if (progress.mediaCount > 0) {
                    ProgressPill(
                        text = "${formatCount(progress.mediaCount)} ${strings.mediaCountLabel}",
                        color = contentColor
                    )
                }
                if (progress.htmlTotal > 0) {
                    ProgressPill(
                        text = "HTML ${progress.htmlProcessed}/${progress.htmlTotal}",
                        color = contentColor
                    )
                }
                if (progress.errorCount > 0) {
                    ProgressPill(
                        text = "${progress.errorCount} ${strings.errorsCountLabel}",
                        color = cs.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressPill(
    text: String,
    color: Color
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
        fontFamily = JetBrainsMonoFontFamily,
        color = color.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(68.dp),
            shape = RoundedCornerShape(20.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            textAlign = TextAlign.Center
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Minimal deterministic waveform bar visualization — zero decoder overhead and zero draw-time allocations.
 */
@Composable
private fun StaticWaveformBars(
    seed: Int,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    val heights = remember(seed) {
        val base = abs(seed)
        FloatArray(28) { i ->
            val v = ((base * 31 + i * 17 + (i % 5) * 23) % 100) / 100f
            0.22f + v * 0.78f
        }
    }
    Canvas(modifier = modifier) {
        val count = heights.size
        val step = size.width / count
        val barWidth = (step * 0.54f).coerceAtLeast(2f)
        val centerY = size.height / 2f
        val activeLimit = (progress.coerceIn(0f, 1f) * count)
        for (i in 0 until count) {
            val barHeight = (heights[i] * size.height).coerceAtLeast(4f)
            val x = i * step + (step - barWidth) / 2f
            val y = centerY - barHeight / 2f
            drawRoundRect(
                color = if (i < activeLimit) activeColor else inactiveColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun InlineAudioPlayer(
    uriString: String,
    label: String,
    isExtensionless: Boolean,
    isMine: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalVaultStrings.current
    val cs = MaterialTheme.colorScheme
    var isPlaying by remember(uriString) { mutableStateOf(false) }
    var positionMs by remember(uriString) { mutableLongStateOf(0L) }
    var durationMs by remember(uriString) { mutableLongStateOf(0L) }
    var playerInitialized by remember(uriString) { mutableStateOf(false) }

    val exoPlayer = remember(uriString) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(uriString)))
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        durationMs = duration.coerceAtLeast(0L)
                    } else if (playbackState == Player.STATE_ENDED) {
                        seekTo(0)
                        pause()
                        positionMs = 0L
                    }
                }
            })
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            delay(180L)
        }
    }

    val containerColor = if (isMine) cs.onPrimary.copy(alpha = 0.14f) else cs.surfaceVariant.copy(alpha = 0.7f)
    val contentColor = if (isMine) cs.onPrimary else cs.onSurface
    val accentColor = if (isMine) cs.onPrimary else cs.primary
    val inactiveBarColor = if (isMine) cs.onPrimary.copy(alpha = 0.34f) else cs.outline.copy(alpha = 0.45f)
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (!playerInitialized) {
                        exoPlayer.prepare()
                        playerInitialized = true
                    }
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
                modifier = Modifier.testTag("audio_play_toggle")
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = if (isMine) 0.22f else 0.14f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            ) {
                StaticWaveformBars(
                    seed = uriString.hashCode(),
                    progress = progress,
                    activeColor = accentColor,
                    inactiveColor = inactiveBarColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (durationMs > 0L) {
                            "${formatDurationMs(positionMs)} / ${formatDurationMs(durationMs)}"
                        } else {
                            label.ifBlank { strings.audioAttachment }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularNumsFeature),
                        fontFamily = JetBrainsMonoFontFamily,
                        color = contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isExtensionless) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.extensionlessAudioBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }
    }
}
