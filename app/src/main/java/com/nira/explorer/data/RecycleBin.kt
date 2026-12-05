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

    suspend fun recycle(files: List<File>): List<BinEntry> = withContext(Dispatchers.IO) {
        binDir.mkdirs()
        val created = mutableListOf<BinEntry>()
        files.forEachIndexed { index, file ->
            coroutineContext.ensureActive()
            if (!file.exists()) return@forEachIndexed
            val id = "${System.currentTimeMillis()}_${index}_${file.name.hashCode().toUInt()}"
            val dir = File(binDir, id)
            if (!dir.mkdirs()) return@forEachIndexed
            val blob = File(dir, file.name)
            val expectedSize = if (file.isFile) file.length() else -1L
            val moved = runCatching { file.renameTo(blob) }.getOrDefault(false)
            var usedCopy = false
            if (!moved) {
                val copied = copyRecursive(file, blob)
                val sizeOk = expectedSize < 0 || blob.length() == expectedSize
                if (!copied || !sizeOk) {
                    // The copy is incomplete: keep the original untouched.
                    blob.deleteRecursively()
                    dir.deleteRecursively()
                    return@forEachIndexed
                }
                usedCopy = true
                // If this fails, some source children may already be gone. Keep the full
                // blob and record the entry so the user can still restore everything.
                file.deleteRecursively()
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
                size = sizeOf(blob),
                isDirectory = blob.isDirectory,
                blobPath = blob.absolutePath
            )
            runCatching { writeMeta(dir, entry) }
            created += entry
        }
        _entries.value = scan()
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

    private fun copyRecursive(source: File, target: File, depth: Int = 0): Boolean {
        if (depth > MAX_COPY_DEPTH) return false
        return try {
            if (source.isDirectory) {
                if (!target.exists() && !target.mkdirs()) return false
                if (!target.isDirectory) return false
                val children = source.listFiles() ?: return false
                children.all { copyRecursive(it, File(target, it.name), depth + 1) }
            } else {
                target.parentFile?.mkdirs()
                FileInputStream(source).use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun sizeOf(file: File): Long =
        if (file.isFile) file.length() else file.walkTopDown().filter { it.isFile }.sumOf { it.length() }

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
