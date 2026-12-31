package com.example.parser

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.db.InstaVaultDatabase
import com.example.data.prefs.VaultPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ExportIndexWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val mode = inputData.getString(KEY_MODE) ?: MODE_FOLDER
        val fullReindex = inputData.getBoolean(KEY_FULL_REINDEX, false)

        val db = InstaVaultDatabase.getInstance(applicationContext)
        val prefs = VaultPreferences(applicationContext)

        var lastUpdate = 0L
        val reportProgress: suspend (ScanProgress) -> Unit = { progress ->
            val now = System.currentTimeMillis()
            if (now - lastUpdate > 160L || progress.phase == "done" || progress.phase == "cancelled") {
                lastUpdate = now
                setProgress(progress.toWorkData())
            }
        }

        val finalProgress = if (mode == MODE_ZIP) {
            val zipUris = inputData.getStringArray(KEY_ZIP_URIS)
                ?.mapNotNull { it.takeIf(String::isNotBlank)?.let(Uri::parse) }
                .orEmpty()
            if (zipUris.isEmpty()) return@withContext Result.failure()

            ZipExportScanner(applicationContext, db, prefs).scanZips(
                zipUris = zipUris,
                fullReindex = fullReindex,
                isCancelled = { isStopped },
                onProgress = reportProgress
            )
        } else {
            val treeUriStr = inputData.getString(KEY_TREE_URI).orEmpty()
            if (treeUriStr.isBlank()) return@withContext Result.failure()

            ExportScanner(applicationContext, db, prefs).scanAndIndex(
                treeUri = Uri.parse(treeUriStr),
                fullReindex = fullReindex,
                isCancelled = { isStopped },
                onProgress = reportProgress
            )
        }

        if (isStopped || finalProgress.phase == "cancelled") {
            Result.failure(finalProgress.toWorkData())
        } else {
            Result.success(finalProgress.toWorkData())
        }
    }

    private fun ScanProgress.toWorkData(): Data = Data.Builder()
        .putString(KEY_PHASE, phase)
        .putString(KEY_CURRENT_FILE, currentFile)
        .putInt(KEY_TOTAL_DISCOVERED, totalDiscovered)
        .putInt(KEY_HTML_TOTAL, htmlTotal)
        .putInt(KEY_HTML_PROCESSED, htmlProcessed)
        .putInt(KEY_MEDIA_COUNT, mediaCount)
        .putInt(KEY_ERROR_COUNT, errorCount)
        .putLong(KEY_BYTES_READ, bytesRead)
        .putLong(KEY_BYTES_TOTAL, bytesTotal)
        .build()

    companion object {
        const val UNIQUE_WORK_NAME = "instavault_index_export"
        const val MODE_FOLDER = "folder"
        const val MODE_ZIP = "zip"
        const val KEY_MODE = "mode"
        const val KEY_TREE_URI = "tree_uri"
        const val KEY_ZIP_URIS = "zip_uris"
        const val KEY_FULL_REINDEX = "full_reindex"
        const val KEY_PHASE = "phase"
        const val KEY_CURRENT_FILE = "current_file"
        const val KEY_TOTAL_DISCOVERED = "total_discovered"
        const val KEY_HTML_TOTAL = "html_total"
        const val KEY_HTML_PROCESSED = "html_processed"
        const val KEY_MEDIA_COUNT = "media_count"
        const val KEY_ERROR_COUNT = "error_count"
        const val KEY_BYTES_READ = "bytes_read"
        const val KEY_BYTES_TOTAL = "bytes_total"

        fun enqueue(context: Context, treeUri: String, fullReindex: Boolean) {
            val request = OneTimeWorkRequestBuilder<ExportIndexWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_MODE, MODE_FOLDER)
                        .putString(KEY_TREE_URI, treeUri)
                        .putBoolean(KEY_FULL_REINDEX, fullReindex)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun enqueueZips(context: Context, zipUris: List<String>, fullReindex: Boolean) {
            val request = OneTimeWorkRequestBuilder<ExportIndexWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_MODE, MODE_ZIP)
                        .putStringArray(KEY_ZIP_URIS, zipUris.toTypedArray())
                        .putBoolean(KEY_FULL_REINDEX, fullReindex)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
