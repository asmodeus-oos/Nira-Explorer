package com.nira.explorer.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

data class BinEntry(
    val id: String,
    val name: String,
    val originalPath: String,
    val deletedAt: Long,
    val size: Long,
    val isDirectory: Boolean,
    val blobPath: String
) {
    val originalParent: String
        get() = File(originalPath).parent ?: "/"
}

/**
 * App-private recycle bin. Deleted items are moved into filesDir/recycle and
 * restored to their original path; entries older than 30 days are purged.
 */
@Singleton
class RecycleBin @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferences
) {
    private val binDir = File(context.filesDir, "recycle")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _entries = MutableStateFlow<List<BinEntry>>(emptyList())
    val entries: StateFlow<List<BinEntry>> = _entries.asStateFlow()

    init {
        scope.launch {
            purgeExpired()
            refresh()
        }
    }

    suspend fun refresh() {
        _entries.value = withContext(Dispatchers.IO) { scan() }
    }

    suspend fun recycle(files: List<File>, onProgress: ProgressCallback? = null): List<BinEntry> = withContext(Dispatchers.IO) {
        binDir.mkdirs()
        val created = mutableListOf<BinEntry>()
        var scannedBytes = 0L
        var scannedFiles = 0L
        var lastScanReport = 0L
        var lastScanBytes = 0L
        val fileSizes = mutableListOf<Long>()
        for (file in files) {
            fileSizes += measureSize(file) { bytes, count ->
                scannedBytes += bytes
                scannedFiles += count
                val now = android.os.SystemClock.elapsedRealtime()
                if (onProgress != null && (scannedBytes - lastScanBytes >= 1024L * 1024 || now - lastScanReport >= 250L)) {
                    onProgress(Float.NaN, "Sizing · ${formatTransferSize(scannedBytes)} in $scannedFiles files · ${file.name}")
                    lastScanReport = now
                    lastScanBytes = scannedBytes
                }
            }
        }
        val totalBytes = fileSizes.sum().coerceAtLeast(1L)
        var completedBytes = 0L
        var lastReportedAt = 0L
        var lastReportedBytes = -1L
        val report: suspend (Long, String) -> Unit = { bytes, detail ->
            val now = android.os.SystemClock.elapsedRealtime()
            val byteStepReached = lastReportedBytes < 0L || bytes - lastReportedBytes >= 1024L * 1024
            if (onProgress != null && (byteStepReached || now - lastReportedAt >= 250L || bytes >= totalBytes)) {
                val fraction = (bytes.toFloat() / totalBytes).coerceIn(0f, 0.99f)
                onProgress(fraction, "${formatTransferSize(bytes)} / ${formatTransferSize(totalBytes)} · $detail")
                lastReportedAt = now
                lastReportedBytes = bytes
            }
        }
        files.forEachIndexed { index, file ->
            coroutineContext.ensureActive()
            if (!file.exists()) return@forEachIndexed
            report(completedBytes, "Moving ${file.name}")
            val id = "${System.currentTimeMillis()}_${index}_${file.name.hashCode().toUInt()}"
            val dir = File(binDir, id)
            if (!dir.mkdirs()) return@forEachIndexed
            val blob = File(dir, file.name)
            val expectedSize = fileSizes[index]
            val moved = runCatching { file.renameTo(blob) }.getOrDefault(false)
            var usedCopy = false
            if (!moved) {
                var fileCopied = 0L
                val copied = copyRecursive(file, blob) { delta, detail ->
                    fileCopied += delta
                    report(completedBytes + fileCopied, detail)
                }
                val sizeOk = fileCopied == expectedSize
                if (!copied || !sizeOk) {
                    // The copy is incomplete: keep the original untouched.
                    blob.deleteRecursively()
                    dir.deleteRecursively()
                    return@forEachIndexed
                }
                usedCopy = true
                // If this fails, some source children may already be gone. Keep the full
                // blob and record the entry so the user can still restore everything.
                deleteSourceWithProgress(file) { detail -> report(completedBytes + fileSizes[index], detail) }
            }
            if (!blob.exists()) {
                dir.deleteRecursively()
                return@forEachIndexed
            }
            // A successful rename must have removed the source. If it is somehow still
            // present, do not create a dangling entry.
            if (!usedCopy && file.exists()) {
                blob.deleteRecursively()
                dir.deleteRecursively()
                return@forEachIndexed
            }
            val entry = BinEntry(
                id = id,
                name = file.name,
                originalPath = file.absolutePath,
                deletedAt = System.currentTimeMillis(),
                size = fileSizes[index],
                isDirectory = blob.isDirectory,
                blobPath = blob.absolutePath
            )
            try {
                writeMeta(dir, entry)
            } catch (error: Exception) {
                // Never report a recycle operation that cannot be indexed/restored.
                // Keep the blob available if restoring the original path also fails.
                val restored = runCatching {
                    blob.renameTo(file) || (copyRecursive(blob, file) && file.exists())
                }.getOrDefault(false)
                if (restored) dir.deleteRecursively()
                throw IOException(
                    if (restored) "Could not save Recycle Bin metadata; item restored" else
                        "Could not save Recycle Bin metadata; item remains at ${blob.absolutePath}",
                    error
                )
            }
            created += entry
            completedBytes = (completedBytes + fileSizes[index]).coerceAtMost(totalBytes)
            report(completedBytes, "Moved ${file.name}")
        }
        _entries.value = scan()
        onProgress?.invoke(1f, "${formatTransferSize(totalBytes)} / ${formatTransferSize(totalBytes)} · Recycle Bin move complete")
        created
    }

    suspend fun restore(ids: List<String>): Int = withContext(Dispatchers.IO) {
        var restored = 0
        val entriesById = scan().associateBy { it.id }
        ids.forEach { id ->
            coroutineContext.ensureActive()
            val entry = entriesById[id] ?: return@forEach
            val blob = File(entry.blobPath)
            if (!blob.exists()) {
                File(binDir, id).deleteRecursively()
                return@forEach
            }
            val original = File(entry.originalPath)
            original.parentFile?.mkdirs()
            val target = if (original.exists()) uniqueTarget(original.parentFile ?: binDir, original.name) else original
            val expectedSize = if (blob.isFile) blob.length() else -1L
            val moved = runCatching { blob.renameTo(target) }.getOrDefault(false)
            if (!moved) {
                val targetExisted = target.exists()
                val copied = copyRecursive(blob, target)
                val sizeOk = expectedSize < 0 || target.length() == expectedSize
                if (!copied || !sizeOk) {
                    // Keep the blob so the user can retry; drop only a partial restore.
                    if (!targetExisted) target.deleteRecursively()
                    return@forEach
                }
            }
            if (target.exists()) {
                if (moved) {
                    File(binDir, id).deleteRecursively()
                } else {
                    blob.deleteRecursively()
                    File(binDir, id).deleteRecursively()
                }
                restored++
            }
        }
        _entries.value = scan()
        restored
    }

    suspend fun deletePermanently(ids: List<String>) = withContext(Dispatchers.IO) {
        ids.forEach { id ->
            coroutineContext.ensureActive()
            File(binDir, id).deleteRecursively()
        }
        _entries.value = scan()
    }

    suspend fun empty(): Int = withContext(Dispatchers.IO) {
        val count = scan().size
        binDir.listFiles()?.forEach { it.deleteRecursively() }
        _entries.value = emptyList()
        count
    }

    private suspend fun purgeExpired() {
        withContext(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - (prefs.recyclePurgeDays.toLong() * 24 * 60 * 60 * 1000)
            scan().filter { it.deletedAt < cutoff }.forEach { entry ->
                File(binDir, entry.id).deleteRecursively()
            }
        }
    }

    private fun scan(): List<BinEntry> =
        binDir.listFiles()
            ?.mapNotNull { dir -> readMeta(dir) }
            ?.sortedByDescending { it.deletedAt }
            ?: emptyList()

    private fun writeMeta(dir: File, entry: BinEntry) {
        val props = Properties()
        props["name"] = entry.name
        props["originalPath"] = entry.originalPath
        props["deletedAt"] = entry.deletedAt.toString()
        props["size"] = entry.size.toString()
        props["isDirectory"] = entry.isDirectory.toString()
        props["blobPath"] = entry.blobPath
        File(dir, META).outputStream().use { props.store(it, null) }
    }

    private fun readMeta(dir: File): BinEntry? = runCatching {
        val meta = File(dir, META)
        if (!meta.isFile) return@runCatching null
        val props = Properties()
        FileInputStream(meta).use { props.load(it) }
        BinEntry(
            id = dir.name,
            name = props.getProperty("name") ?: return@runCatching null,
            originalPath = props.getProperty("originalPath") ?: return@runCatching null,
            deletedAt = props.getProperty("deletedAt")?.toLongOrNull() ?: 0L,
            size = props.getProperty("size")?.toLongOrNull() ?: 0L,
            isDirectory = props.getProperty("isDirectory")?.toBooleanStrictOrNull() ?: false,
            blobPath = props.getProperty("blobPath") ?: return@runCatching null
        )
    }.getOrNull()

    private suspend fun copyRecursive(
        source: File,
        target: File,
        depth: Int = 0,
        onProgress: (suspend (Long, String) -> Unit)? = null
    ): Boolean {
        if (depth > MAX_COPY_DEPTH) return false
        return try {
            if (source.isDirectory) {
                if (!target.exists() && !target.mkdirs()) return false
                if (!target.isDirectory) return false
                val children = source.listFiles() ?: return false
                for (child in children) {
                    coroutineContext.ensureActive()
                    if (!copyRecursive(child, File(target, child.name), depth + 1, onProgress)) return false
                }
                true
            } else {
                target.parentFile?.mkdirs()
                FileInputStream(source).use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        var sinceReport = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            sinceReport += read
                            if (sinceReport >= 1024L * 1024) {
                                onProgress?.invoke(sinceReport, "Copying ${source.name}")
                                sinceReport = 0L
                            }
                        }
                        if (sinceReport > 0L) onProgress?.invoke(sinceReport, "Copying ${source.name}")
                    }
                }
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun deleteSourceWithProgress(file: File, report: suspend (String) -> Unit) {
        coroutineContext.ensureActive()
        if (file.isDirectory) {
            report("Removing source ${file.name}")
            file.listFiles()?.forEach { deleteSourceWithProgress(it, report) }
        } else {
            report("Removing source ${file.name}")
        }
        file.delete()
    }

    private suspend fun measureSize(file: File, onFile: suspend (Long, Long) -> Unit): Long {
        if (file.isFile) {
            onFile(file.length(), 1L)
            return file.length()
        }
        var size = 0L
        if (file.isDirectory) {
            for (entry in file.walkTopDown()) {
                coroutineContext.ensureActive()
                if (entry.isFile) {
                    val bytes = entry.length()
                    size += bytes
                    onFile(bytes, 1L)
                }
            }
        }
        return size
    }

    private fun formatTransferSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return "%.1f %s".format(java.util.Locale.getDefault(), value, units[unit])
    }

    private fun uniqueTarget(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val suffix = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($counter)$suffix")
            counter++
        }
        return candidate
    }

    private companion object {
        const val META = ".nira-bin.properties"
        const val MAX_COPY_DEPTH = 64
    }
}
