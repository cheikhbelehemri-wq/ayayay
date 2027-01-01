package com.example.parser

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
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

        ensureNotificationChannel()
        runCatching {
            setForeground(createForegroundInfo(ScanProgress("scanning", "", 0, 0, 0, 0, 0)))
        }

        var lastUpdate = 0L
        var lastNotifUpdate = 0L
        val reportProgress: suspend (ScanProgress) -> Unit = { progress ->
            val now = System.currentTimeMillis()
            val terminal = progress.phase == "done" || progress.phase == "cancelled" || progress.phase == "error"
            if (now - lastUpdate > 180L || terminal) {
                lastUpdate = now
                setProgress(progress.toWorkData())
            }
            if (now - lastNotifUpdate > 900L || terminal) {
                lastNotifUpdate = now
                runCatching { setForeground(createForegroundInfo(progress)) }
            }
        }

        val finalProgress = try {
            if (mode == MODE_ZIP) {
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
        } catch (e: Exception) {
            val errProgress = ScanProgress(
                phase = "error",
                currentFile = (e.message ?: e.javaClass.simpleName).take(200),
                totalDiscovered = 0,
                htmlTotal = 0,
                htmlProcessed = 0,
                mediaCount = 0,
                errorCount = 1
            )
            runCatching { setProgress(errProgress.toWorkData()) }
            return@withContext Result.failure(errProgress.toWorkData())
        }

        when {
            isStopped || finalProgress.phase == "cancelled" -> Result.failure(finalProgress.toWorkData())
            finalProgress.phase == "error" -> Result.failure(finalProgress.toWorkData())
            else -> Result.success(finalProgress.toWorkData())
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "InstaVault Indexing",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows progress while indexing your local Instagram export"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun createForegroundInfo(progress: ScanProgress): ForegroundInfo {
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            applicationContext,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPending = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)

        val percent = when {
            progress.phase == "zip_reading" && progress.bytesTotal > 0L ->
                ((progress.bytesRead * 100L) / progress.bytesTotal).toInt().coerceIn(0, 100)
            progress.htmlTotal > 0 && (progress.phase == "html" || progress.phase == "messages") ->
                ((progress.htmlProcessed * 100L) / progress.htmlTotal).toInt().coerceIn(0, 100)
            else -> -1
        }

        val title = when (progress.phase) {
            "zip_reading" -> "InstaVault \u2022 ZIP"
            "messages" -> "InstaVault \u2022 Chats"
            "media" -> "InstaVault \u2022 Media"
            else -> "InstaVault"
        }
        val text = buildString {
            if (percent >= 0) append("$percent% \u2022 ")
            append("${progress.totalDiscovered} files")
            if (progress.htmlTotal > 0) append(" \u2022 HTML ${progress.htmlProcessed}/${progress.htmlTotal}")
            if (progress.mediaCount > 0) append(" \u2022 ${progress.mediaCount} media")
        }

        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(contentPending)
            .addAction(0, "Stop", cancelPending)
            .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notif)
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
        private const val CHANNEL_ID = "instavault_indexing"
        private const val NOTIFICATION_ID = 4071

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
