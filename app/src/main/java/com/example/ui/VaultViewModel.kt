package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.InstaVaultApp
import com.example.data.db.AccountEntity
import com.example.data.db.ActivityEntity
import com.example.data.db.CategoryCount
import com.example.data.db.FollowerEntity
import com.example.data.db.FollowerKindCount
import com.example.data.db.GlobalSearchResults
import com.example.data.db.MediaEntity
import com.example.data.db.MediaSourceCount
import com.example.data.db.MediaTypeCount
import com.example.data.db.MessageEntity
import com.example.data.db.ParseLogEntity
import com.example.data.db.ReactionEntity
import com.example.data.db.ThreadEntity
import com.example.data.prefs.VaultSettings
import com.example.parser.ExportIndexWorker
import com.example.parser.ScanProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardStats(
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val threadsCount: Int = 0,
    val messagesCount: Int = 0,
    val mediaCount: Int = 0,
    val activitiesCount: Int = 0,
    val htmlProcessed: Int = 0,
    val htmlErrors: Int = 0,
    val totalLogged: Int = 0
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as InstaVaultApp
    val repo = app.repository

    val settings: StateFlow<VaultSettings> = repo.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        VaultSettings()
    )

    val selfAccount: StateFlow<AccountEntity?> = repo.selfAccountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val followers: StateFlow<List<FollowerEntity>> = repo.followersFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val followerCounts: StateFlow<List<FollowerKindCount>> = repo.followerCountsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val threads: StateFlow<List<ThreadEntity>> = repo.threadsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val threadCount: StateFlow<Int> = repo.threadCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val messageCount: StateFlow<Int> = repo.messageCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val mediaCount: StateFlow<Int> = repo.mediaCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val mediaCountsByType: StateFlow<List<MediaTypeCount>> = repo.mediaCountsByTypeFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val mediaCountsBySource: StateFlow<List<MediaSourceCount>> = repo.mediaCountsBySourceFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val extensionlessAudioCount: StateFlow<Int> = repo.extensionlessAudioCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val extensionlessPhotoCount: StateFlow<Int> = repo.extensionlessPhotoCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val activityCount: StateFlow<Int> = repo.activityCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val activityCountsByCategory: StateFlow<List<CategoryCount>> = repo.activityCountsByCategoryFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val activityLinkCountsByCategory: StateFlow<List<CategoryCount>> = repo.activityLinkCountsByCategoryFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val parseLogs: StateFlow<List<ParseLogEntity>> = repo.parseLogFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val htmlProcessedCount: StateFlow<Int> = repo.htmlProcessedCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val htmlErrorCount: StateFlow<Int> = repo.htmlErrorCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val totalErrorCount: StateFlow<Int> = repo.totalErrorCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val totalLoggedCount: StateFlow<Int> = repo.totalLoggedCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    // Real-time WorkManager indexing progress
    private val _activeProgress = MutableStateFlow<ScanProgress?>(null)
    val activeProgress: StateFlow<ScanProgress?> = _activeProgress.asStateFlow()

    private val _lastWorkState = MutableStateFlow<WorkInfo.State?>(null)
    val lastWorkState: StateFlow<WorkInfo.State?> = _lastWorkState.asStateFlow()

    // Global search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow(GlobalSearchResults())
    val searchResults: StateFlow<GlobalSearchResults> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    // Distinct senders helper for Settings \"My Names\"
    private val _knownSenders = MutableStateFlow<List<String>>(emptyList())
    val knownSenders: StateFlow<List<String>> = _knownSenders.asStateFlow()

    // Navigation filter state (single source of truth, synced cleanly on navigate)
    val pendingFollowerFilter = MutableStateFlow("all")
    val pendingActivityCategory = MutableStateFlow("all")

    // Persistent guided Instagram queue progress per category key
    val queueProgress: StateFlow<Map<String, Int>> = repo.queueProgressFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyMap()
    )

    init {
        WorkManager.getInstance(application)
            .getWorkInfosForUniqueWorkFlow(ExportIndexWorker.UNIQUE_WORK_NAME)
            .map { infos ->
                val info = infos.firstOrNull() ?: return@map Pair<WorkInfo.State?, ScanProgress?>(null, null)
                val progress = when (info.state) {
                    WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> {
                        val d = info.progress
                        ScanProgress(
                            phase = d.getString(ExportIndexWorker.KEY_PHASE) ?: "scanning",
                            currentFile = d.getString(ExportIndexWorker.KEY_CURRENT_FILE).orEmpty(),
                            totalDiscovered = d.getInt(ExportIndexWorker.KEY_TOTAL_DISCOVERED, 0),
                            htmlTotal = d.getInt(ExportIndexWorker.KEY_HTML_TOTAL, 0),
                            htmlProcessed = d.getInt(ExportIndexWorker.KEY_HTML_PROCESSED, 0),
                            mediaCount = d.getInt(ExportIndexWorker.KEY_MEDIA_COUNT, 0),
                            errorCount = d.getInt(ExportIndexWorker.KEY_ERROR_COUNT, 0),
                            bytesRead = d.getLong(ExportIndexWorker.KEY_BYTES_READ, 0L),
                            bytesTotal = d.getLong(ExportIndexWorker.KEY_BYTES_TOTAL, 0L)
                        )
                    }
                    WorkInfo.State.FAILED -> {
                        val d = info.outputData
                        ScanProgress(
                            phase = "error",
                            currentFile = d.getString(ExportIndexWorker.KEY_CURRENT_FILE).orEmpty(),
                            totalDiscovered = d.getInt(ExportIndexWorker.KEY_TOTAL_DISCOVERED, 0),
                            htmlTotal = d.getInt(ExportIndexWorker.KEY_HTML_TOTAL, 0),
                            htmlProcessed = d.getInt(ExportIndexWorker.KEY_HTML_PROCESSED, 0),
                            mediaCount = d.getInt(ExportIndexWorker.KEY_MEDIA_COUNT, 0),
                            errorCount = d.getInt(ExportIndexWorker.KEY_ERROR_COUNT, 1)
                        )
                    }
                    else -> null
                }
                info.state to progress
            }
            .let { flow ->
                viewModelScope.launch {
                    flow.collect { (state, progress) ->
                        _lastWorkState.value = state
                        _activeProgress.value = progress
                    }
                }
            }
    }

    fun setFollowerFilter(filter: String) {
        pendingFollowerFilter.value = filter
    }

    fun setQueueIndex(category: String, index: Int) {
        viewModelScope.launch { repo.prefs.setQueueIndex(category, index) }
    }

    fun clearQueueIndex(category: String) {
        viewModelScope.launch { repo.prefs.clearQueueIndex(category) }
    }

    fun setActivityCategory(category: String) {
        pendingActivityCategory.value = category
    }

    fun onExportFolderPicked(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            // Same folder picked again -> resume (keep finished files), new folder -> full reindex.
            val current = settings.value
            val sameSource = current.sourceType == "folder" && current.treeUri == uri.toString()
            repo.prefs.setTreeUri(uri.toString())
            ExportIndexWorker.enqueue(getApplication(), uri.toString(), fullReindex = !sameSource)
        }
    }

    fun onZipFilesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolver = getApplication<Application>().contentResolver
            uris.forEach { uri ->
                runCatching {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val uriStrings = uris.map { it.toString() }
            // Same ZIP set picked again -> resume real (finished entries are skipped,
            // media already extracted is NOT copied again). Different ZIP set -> full reindex.
            val current = settings.value
            val sameSource = current.sourceType == "zip" && current.zipUris == uriStrings
            repo.prefs.setZipUris(uriStrings)
            ExportIndexWorker.enqueueZips(getApplication(), uriStrings, fullReindex = !sameSource)
        }
    }

    fun reindex(fullReindex: Boolean) {
        val current = settings.value
        if (current.sourceType == "zip" && current.zipUris.isNotEmpty()) {
            ExportIndexWorker.enqueueZips(getApplication(), current.zipUris, fullReindex = fullReindex)
        } else if (current.treeUri.isNotBlank()) {
            ExportIndexWorker.enqueue(getApplication(), current.treeUri, fullReindex = fullReindex)
        }
    }

    fun cancelIndexing() {
        ExportIndexWorker.cancel(getApplication())
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch { repo.prefs.setLanguage(lang) }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { repo.prefs.setThemeMode(mode) }
    }

    fun loadKnownSenders() {
        viewModelScope.launch { _knownSenders.value = repo.getDistinctSenders() }
    }

    fun saveMyNames(names: Set<String>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.updateMyNamesAndReapply(names)
            onDone()
        }
    }

    fun deleteLocalIndex() {
        viewModelScope.launch {
            ExportIndexWorker.cancel(getApplication())
            repo.clearDatabaseOnly()
        }
    }

    fun updateGlobalSearch(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            if (query.trim().isEmpty()) {
                _searchResults.value = GlobalSearchResults()
                _isSearching.value = false
            } else {
                _isSearching.value = true
                _searchResults.value = repo.globalSearch(query)
                _isSearching.value = false
            }
        }
    }

    fun observeThread(threadId: String): Flow<ThreadEntity?> = repo.observeThread(threadId)
    fun observeMessages(threadId: String): Flow<List<MessageEntity>> = repo.observeMessages(threadId)
    fun observeThreadMedia(threadId: String): Flow<List<MediaEntity>> = repo.observeThreadMedia(threadId)
    fun observeThreadReactions(threadId: String): Flow<List<ReactionEntity>> = repo.observeThreadReactions(threadId)

    suspend fun loadMediaPage(
        type: String,
        source: String,
        limit: Int,
        offset: Int,
        sortOrder: String = "newest"
    ): List<MediaEntity> = repo.getMediaPaged(type, source, limit, offset, sortOrder)

    fun observeMediaCount(type: String, source: String): Flow<Int> =
        repo.observeMediaFilteredCount(type, source)

    suspend fun loadActivitiesPage(category: String, query: String, limit: Int, offset: Int): List<ActivityEntity> =
        repo.getActivitiesPaged(category, query, limit, offset)

    suspend fun loadActionableActivities(category: String): List<ActivityEntity> =
        repo.getActionableActivities(category)

    suspend fun exportDiagnosticsJson(targetUri: Uri): Boolean =
        repo.exportDiagnosticsJsonToUri(targetUri)

    suspend fun exportFullIndexJson(targetUri: Uri): Boolean =
        repo.exportFullIndexJsonToUri(targetUri)

    suspend fun exportMedia(sourceUri: Uri, targetUri: Uri): Boolean =
        repo.copyMediaToUri(sourceUri, targetUri)
}
