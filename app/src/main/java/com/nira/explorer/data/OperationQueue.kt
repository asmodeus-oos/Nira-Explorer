package com.nira.explorer.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nira.explorer.data.model.FileItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

enum class OperationType { COPY, MOVE, DELETE, COMPRESS, EXTRACT }

data class OperationUi(
    val id: Long,
    val type: OperationType,
    val title: String,
    val detail: String = "",
    val progress: Float = 0f,
    val finished: Boolean = false,
    val failed: Boolean = false,
    val cancelled: Boolean = false,
    val startedAt: Long = System.currentTimeMillis(),
    val indeterminate: Boolean = false
) {
    val running: Boolean get() = !finished
}

@Singleton
class OperationQueue @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: FileRepository,
    private val preferences: AppPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ids = AtomicLong(0)
    private val jobs = java.util.concurrent.ConcurrentHashMap<Long, Job>()
    private val moveReceipts = java.util.concurrent.ConcurrentHashMap<Long, List<Pair<String, String>>>()
    private val outcomes = java.util.concurrent.ConcurrentHashMap<Long, Boolean>()
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val _operations = MutableStateFlow<List<OperationUi>>(emptyList())
    val operations: StateFlow<List<OperationUi>> = _operations.asStateFlow()

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "File operations",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Progress for copy, move, delete and archive operations" }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun copy(
        items: List<FileItem>,
        destination: File,
        policy: ConflictPolicy = ConflictPolicy.KEEP_BOTH,
        beforeFinish: suspend () -> Unit = {}
    ): Long {
        val title = if (items.size == 1) items.first().name else "${items.size} items"
        return start(OperationType.COPY, "Copying $title") { _, progress ->
            repository.copyInto(items.map { File(it.path) }, destination, policy, progress)
            progress(0.99f, "Updating folder view…")
            beforeFinish()
            "Copied to ${destination.name.ifEmpty { destination.absolutePath }}"
        }
    }

    fun move(
        items: List<FileItem>,
        destination: File,
        policy: ConflictPolicy = ConflictPolicy.KEEP_BOTH,
        beforeFinish: suspend () -> Unit = {}
    ): Long {
        val title = if (items.size == 1) items.first().name else "${items.size} items"
        return start(OperationType.MOVE, "Moving $title") { id, progress ->
            moveReceipts[id] = repository.moveInto(items.map { File(it.path) }, destination, policy, progress)
            progress(0.99f, "Updating folder view…")
            beforeFinish()
            "Moved to ${destination.name.ifEmpty { destination.absolutePath }}"
        }
    }

    fun delete(items: List<FileItem>): Long {
        val title = if (items.size == 1) items.first().name else "${items.size} items"
        return start(OperationType.DELETE, "Deleting $title") { _, progress ->
            repository.deleteAll(items.map { File(it.path) }, progress)
            "Deleted $title"
        }
    }

    fun compress(items: List<FileItem>, destination: File, password: String? = null): Long {
        return start(OperationType.COMPRESS, "Creating ${destination.name}") { _, progress ->
            repository.compress(items.map { File(it.path) }, destination, progress, password)
            "Saved ${destination.name}"
        }
    }

    fun extract(archive: FileItem, destinationDir: File): Long {
        return start(OperationType.EXTRACT, "Extracting ${archive.name}") { _, progress ->
            repository.extract(File(archive.path), destinationDir, progress)
            "Extracted to ${destinationDir.name}"
        }
    }

    fun cancel(id: Long) {
        jobs[id]?.cancel()
    }

    fun consumeMoveReceipt(id: Long): List<Pair<String, String>> = moveReceipts.remove(id).orEmpty()

    fun completedSuccessfully(id: Long): Boolean = outcomes[id] == true

    fun dismissFinished() {
        _operations.update { ops -> ops.filter { it.running } }
    }

    fun clearAllFinished() = dismissFinished()

    private fun start(
        type: OperationType,
        title: String,
        block: suspend (Long, ProgressCallback) -> String
    ): Long {
        val id = ids.incrementAndGet()
        _operations.update { it + OperationUi(id = id, type = type, title = title) }

        postNotification(id, title, "", 0f, false, false, false)
        val job = scope.launch {
            try {
                var lastNotifyAt = 0L
                var lastProgress = -1f
                var lastProgressDetail = ""
                val result = block(id) { fraction, detail ->
                    lastProgressDetail = detail
                    val indeterminate = !fraction.isFinite()
                    val p = if (indeterminate) 0f else fraction.coerceIn(0f, 1f)
                    val now = System.currentTimeMillis()
                    // Keep every transfer callback in app state. Byte streams emit once per MiB;
                    // Android notifications remain separately throttled below.
                    _operations.update { ops ->
                        ops.map {
                            if (it.id == id) it.copy(progress = p, detail = detail, indeterminate = indeterminate) else it
                        }
                    }
                    // Throttle notification churn: at most every 250 ms, on a 1% jump,
                    // and always for the very first/last update.
                    if (now - lastNotifyAt >= 250L || p - lastProgress >= 0.01f || p <= 0f || p >= 1f) {
                        postNotification(id, title, detail, p, false, false, false, indeterminate)
                        lastNotifyAt = now
                        lastProgress = p
                    }
                }
                val completedBytes = lastProgressDetail.substringBefore(" · ").takeIf { it.contains(" / ") }
                val completedDetail = if (completedBytes != null) "$result · $completedBytes" else result
                outcomes[id] = true
                _operations.update { ops ->
                    ops.map {
                        if (it.id == id) it.copy(progress = 1f, detail = completedDetail, finished = true, indeterminate = false) else it
                    }
                }
                postNotification(id, title, completedDetail, 1f, true, false, false)
            } catch (cancel: CancellationException) {
                outcomes[id] = false
                moveReceipts.remove(id)
                _operations.update { ops ->
                    ops.map {
                        if (it.id == id) it.copy(finished = true, cancelled = true, detail = "Cancelled") else it
                    }
                }
                postNotification(id, title, "Cancelled", 0f, true, false, true)
                throw cancel
            } catch (error: Throwable) {
                outcomes[id] = false
                moveReceipts.remove(id)
                _operations.update { ops ->
                    ops.map {
                        if (it.id == id) {
                            it.copy(
                                finished = true,
                                failed = true,
                                detail = error.message ?: "Operation failed"
                            )
                        } else {
                            it
                        }
                    }
                }
                postNotification(id, title, error.message ?: "Operation failed", 0f, true, true, false)
            }
        }
        jobs[id] = job
        job.invokeOnCompletion {
            jobs.remove(id)
            if (outcomes.containsKey(id)) {
                scope.launch {
                    kotlinx.coroutines.delay(10 * 60 * 1000L)
                    moveReceipts.remove(id)
                    outcomes.remove(id)
                }
            }
        }
        return id
    }

    private fun postNotification(
        id: Long,
        title: String,
        detail: String,
        progress: Float,
        finished: Boolean,
        failed: Boolean,
        cancelled: Boolean,
        indeterminate: Boolean = false
    ) {
        // Never post when the user disabled notifications or Android 13+ permission was
        // denied, and drop any stale notification from an operation that just completed.
        if (!notificationsAllowed()) {
            if (finished) notificationManager.cancel(id.toInt())
            return
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(detail.ifBlank { if (finished) "Done" else "In progress" })
            .setOngoing(!finished)
            .setOnlyAlertOnce(true)
        if (!finished) {
            builder.setProgress(100, (progress * 100).toInt().coerceIn(0, 100), indeterminate || progress <= 0f)
        } else {
            builder.setProgress(0, 0, false)
            if (failed) builder.setSmallIcon(android.R.drawable.stat_notify_error)
            else if (cancelled) builder.setSmallIcon(android.R.drawable.ic_delete)
            else builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
        }
        notificationManager.notify(id.toInt(), builder.build())
        if (finished) {
            // Auto-dismiss completed notification after a short delay.
            scope.launch {
                kotlinx.coroutines.delay(1200)
                notificationManager.cancel(id.toInt())
            }
        }
    }

    private fun notificationsAllowed(): Boolean {
        if (!preferences.notificationsEnabled) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    companion object {
        const val CHANNEL_ID = "nira_operations"
    }
}
