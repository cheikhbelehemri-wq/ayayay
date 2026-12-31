package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryCount
import com.example.data.db.FollowerKindCount
import com.example.data.db.MediaTypeCount
import com.example.data.db.ParseLogEntity
import com.example.data.prefs.VaultSettings
import com.example.ui.components.formatFileSize
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusErrorRed
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.StatusWarnAmber
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    settings: VaultSettings,
    logs: List<ParseLogEntity>,
    followerCounts: List<FollowerKindCount>,
    mediaCounts: List<MediaTypeCount>,
    extensionlessAudioCount: Int,
    activityCounts: List<CategoryCount>,
    threadsCount: Int,
    messagesCount: Int,
    onExportDiagnostics: suspend (Uri) -> Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalVaultStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusFilter by remember { mutableStateOf("html") } // html, all, ok, empty, error, non_html
    var searchQuery by remember { mutableStateOf("") }
    var expandedPath by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri ->
        if (targetUri != null) {
            scope.launch {
                val ok = onExportDiagnostics(targetUri)
                Toast.makeText(
                    context,
                    if (ok) strings.diagnosticsExported else strings.exportFailed,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val htmlProcessed by remember(logs) { derivedStateOf { logs.count { it.isHtml } } }
    val htmlErrors by remember(logs) { derivedStateOf { logs.count { it.isHtml && it.status == "error" } } }
    val htmlFound = settings.totalHtmlFiles
    val htmlDelta = (htmlFound - htmlProcessed).coerceAtLeast(0)
    val isCoveragePerfect = htmlFound > 0 && htmlFound == htmlProcessed && htmlErrors == 0

    val filteredLogs by remember(logs, statusFilter, searchQuery) {
        derivedStateOf {
            val base = when (statusFilter) {
                "html" -> logs.filter { it.isHtml }
                "ok" -> logs.filter { it.status == "ok" }
                "empty" -> logs.filter { it.status == "empty" }
                "error" -> logs.filter { it.status == "error" }
                "non_html" -> logs.filter { !it.isHtml }
                else -> logs
            }
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) base else base.filter { it.path.lowercase().contains(q) || it.category.lowercase().contains(q) }
        }
    }

    val sectionMetrics = remember(followerCounts, mediaCounts, extensionlessAudioCount, activityCounts, threadsCount, messagesCount) {
        buildList {
            followerCounts.forEach { add("followers:${it.kind}" to it.count) }
            add("threads" to threadsCount)
            add("messages" to messagesCount)
            mediaCounts.forEach { add("media:${it.type}" to it.count) }
            add(strings.extensionlessAudioLabel to extensionlessAudioCount)
            activityCounts.forEach { add(it.category to it.count) }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(strings.diagnosticsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("diagnostics_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Coverage card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.htmlCoverageTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isCoveragePerfect) StatusOkGreen.copy(alpha = 0.14f) else StatusWarnAmber.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCoveragePerfect) Icons.Filled.CheckCircle else if (htmlErrors > 0) Icons.Filled.ErrorOutline else Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = if (isCoveragePerfect) StatusOkGreen else if (htmlErrors > 0) StatusErrorRed else StatusWarnAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isCoveragePerfect) strings.coverageMatched else "${strings.coverageGapPrefix} $htmlDelta",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isCoveragePerfect) StatusOkGreen else StatusWarnAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DiagMetricBox(strings.htmlFoundLabel, "$htmlFound", Modifier.weight(1f))
                            DiagMetricBox(strings.htmlProcessedLabel, "$htmlProcessed", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DiagMetricBox(strings.totalDiscoveredLabel, "${settings.totalDiscoveredFiles}", Modifier.weight(1f))
                            DiagMetricBox(strings.totalLoggedLabel, "${logs.size}", Modifier.weight(1f))
                        }

                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { exportLauncher.launch("diagnostics.json") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_diagnostics_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.exportDiagnosticsJson)
                        }
                    }
                }
            }

            // Section counts breakdown
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        sectionMetrics.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (label, count) ->
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "$count",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // File log filter controls
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diagnostics_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "html" to "HTML ($htmlProcessed)",
                        "ok" to strings.statusOk,
                        "empty" to strings.statusEmpty,
                        "error" to "${strings.statusError} ($htmlErrors)",
                        "non_html" to strings.statusOther,
                        "all" to strings.filterAll
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("diag_filter_$key")
                        )
                    }
                }
            }

            // Cap visible rows for snappy rendering while keeping full count in JSON export
            items(filteredLogs.take(400), key = { it.path }) { entry ->
                val isExpanded = expandedPath == entry.path
                val statusColor = when (entry.status) {
                    "ok" -> StatusOkGreen
                    "empty" -> StatusWarnAmber
                    "error" -> StatusErrorRed
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val statusLabel = when (entry.status) {
                    "ok" -> strings.statusOk
                    "empty" -> strings.statusEmpty
                    "error" -> strings.statusError
                    else -> strings.statusOther
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedPath = if (isExpanded) null else entry.path },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.path,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                maxLines = if (isExpanded) 5 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${formatFileSize(entry.sizeBytes)} • ${entry.itemCount} ${strings.itemsLabel} • ${entry.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isExpanded && entry.errorMessage.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = entry.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusErrorRed,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
