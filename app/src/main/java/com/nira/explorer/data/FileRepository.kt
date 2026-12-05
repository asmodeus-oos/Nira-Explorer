package com.nira.explorer.data

import androidx.compose.ui.graphics.asImageBitmap

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import com.nira.explorer.data.model.FileItem
import com.nira.explorer.data.model.SearchOptions
import com.github.junrar.Archive
import com.github.junrar.rarfile.FileHeader
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import com.nira.explorer.data.model.SizeFilter
import com.nira.explorer.data.model.StorageStat
import com.nira.explorer.data.model.TimeFilter
import com.nira.explorer.data.model.Volume
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

typealias ProgressCallback = suspend (fraction: Float, detail: String) -> Unit

enum class ConflictPolicy { ASK, KEEP_BOTH, SKIP, OVERWRITE, MERGE }

data class FileConflict(
    val source: File,
    val target: File,
    val isDirectory: Boolean
)

@Singleton
class FileRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferences
) {
    private val listCache = android.util.LruCache<String, List<FileItem>>(128)
    private val diskCacheDir = File(context.cacheDir, "dircache").apply { mkdirs() }
    private val diskCacheTtlMs = 300_000L

    private fun diskCacheFile(path: String): File {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(path.toByteArray(Charsets.UTF_8))
        val name = digest.joinToString("") { "%02x".format(it) } + ".cache"
        return File(diskCacheDir, name)
    }

    private fun enc(value: String): String =
        android.util.Base64.encodeToString(value.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)

    private fun dec(value: String): String =
        String(android.util.Base64.decode(value, android.util.Base64.NO_WRAP), Charsets.UTF_8)

    private fun readDiskCache(path: String): List<FileItem>? {
        val f = diskCacheFile(path)
        if (!f.exists()) return null
        if (System.currentTimeMillis() - f.lastModified() > diskCacheTtlMs) return null
        return runCatching {
            val lines = f.readLines()
            if (lines.firstOrNull() != "v2") return null
            val out = mutableListOf<FileItem>()
            for (line in lines.drop(1)) {
                val p = line.split('\t')
                if (p.size < 6) continue
                out += FileItem(
                    name = dec(p[0]),
                    path = dec(p[1]),
                    isDirectory = p[2] == "1",
                    size = p[3].toLongOrNull() ?: 0L,
                    lastModified = p[4].toLongOrNull() ?: 0L,
                    childCount = p[5].toIntOrNull()
                )
            }
            out
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun writeDiskCache(path: String, items: List<FileItem>) {
        runCatching {
            val f = diskCacheFile(path)
            f.writeText(
                "v2\n" + items.joinToString("\n") {
                    enc(it.name) + "\t" + enc(it.path) + "\t" + (if (it.isDirectory) 1 else 0) +
                        "\t" + it.size + "\t" + it.lastModified + "\t" + (it.childCount ?: "")
                } + "\n"
            )
        }
    }

    private fun rootAvailable(): Boolean = prefs.rootEnabled && RootShell.isAvailable()

    suspend fun volumes(): List<Volume> = withContext(Dispatchers.IO) {
        val volumes = mutableListOf<Volume>()
        val primary = Environment.getExternalStorageDirectory()

        if (Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
            volumes += Volume("Internal storage", primary.absolutePath, isRemovable = false)
        }

        // StorageManager reports every mounted volume, including SD cards and USB-OTG
        // drives (micro-USB or USB-C) with the drive's own label, e.g. "SanDisk Ultra".
        val manager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        manager?.storageVolumes?.forEach { volume ->
            if (volume.isPrimary || volume.state != Environment.MEDIA_MOUNTED) return@forEach
            val path = volumePath(volume) ?: return@forEach
            if (path == primary.absolutePath || volumes.any { it.path == path }) return@forEach
            val label = runCatching { volume.getDescription(context) }
                .getOrNull()
                ?.trim()
                .orEmpty()
            volumes += Volume(
                label = label.ifEmpty { if (volume.isRemovable) "Removable drive" else "External drive" },
                path = path,
                isRemovable = volume.isRemovable
            )
        }

        // Fallback for vendor mounts that StorageManager does not expose but /storage does.
        File("/storage").listFiles()
            ?.sortedBy { it.name }
            ?.forEach { candidate ->
                if (candidate.isDirectory &&
                    candidate.canRead() &&
                    candidate.name != "emulated" &&
                    candidate.name != "self" &&
                    volumes.none { it.path == candidate.absolutePath }
                ) {
                    volumes += Volume("External drive", candidate.absolutePath, isRemovable = true)
                }
            }

        volumes += Volume("Device root", "/", isRemovable = false)
        prefs.safTreeUris.forEach { uriStr ->
            volumes += Volume("SAF folder", uriStr, isRemovable = false)
        }
        volumes
    }

    private fun volumePath(volume: StorageVolume): String? {
        val direct = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            volume.directory?.absolutePath
        } else {
            null
        }
        if (direct != null && File(direct).isDirectory) return direct

        val reflected = runCatching {
            StorageVolume::class.java.getMethod("getPath").invoke(volume) as? String
        }.getOrNull()
        if (reflected != null && File(reflected).isDirectory) return reflected

        val uuid = volume.uuid ?: return null
        val candidate = File("/storage", uuid)
        return if (candidate.isDirectory) candidate.absolutePath else null
    }

    fun defaultStartPath(): String = Environment.getExternalStorageDirectory().absolutePath

    suspend fun list(path: String, force: Boolean = false): List<FileItem> = withContext(Dispatchers.IO) {
        if (!force) {
            listCache.get(path)?.let { return@withContext it.map { it.copy() } }
            if (!path.startsWith("content://")) {
                readDiskCache(path)?.let { cached ->
                    listCache.put(path, cached)
                    return@withContext cached.map { it.copy() }
                }
            }
        }
        if (path.startsWith("content://")) {
            val uri = Uri.parse(path)
            val treeUri = if (DocumentsContract.isTreeUri(uri)) uri else {
                val treeDocId = DocumentsContract.getTreeDocumentId(uri)
                DocumentsContract.buildTreeDocumentUri(uri.authority, treeDocId)
            }
            val parentDocId = DocumentsContract.getDocumentId(uri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val items = mutableListOf<FileItem>()
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ),
                null, null, null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val dateIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx)
                    val name = cursor.getString(nameIdx) ?: ""
                    val mime = cursor.getString(mimeIdx) ?: ""
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    items += FileItem(
                        name = name,
                        path = childUri.toString(),
                        isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                        size = if (mime == DocumentsContract.Document.MIME_TYPE_DIR) 0L else size,
                        lastModified = date,
                        childCount = null
                    )
                }
            }
            listCache.put(path, items)
            if (!path.startsWith("content://")) writeDiskCache(path, items)
            return@withContext items
        }
        val dir = File(path)
        if (!dir.exists() && !rootAvailable()) throw IOException("Folder not found")
        val children = dir.listFiles()
        if (children != null) {
            val baseItems = children.map { file ->
                val isDir = file.isDirectory
                FileItem(
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = isDir,
                    size = if (isDir) 0L else file.length(),
                    lastModified = file.lastModified(),
                    childCount = null
                )
            }
            val result = baseItems.map { item ->
                if (item.isDirectory) item.copy(childCount = null) else item
            }
            listCache.put(path, result)
            if (!path.startsWith("content://")) writeDiskCache(path, result)
            return@withContext result
        }
        // Fallback for protected folders (android/data, obb, ...) when root is available.
        if (rootAvailable()) {
            val detailed = RootShell.listDetailed(path) ?: throw IOException("Permission denied")
            val baseItems = detailed.map { (name, isDir, size) ->
                val childPath = if (path.endsWith("/")) "$path$name" else "$path/$name"
                FileItem(
                    name = name,
                    path = childPath,
                    isDirectory = isDir,
                    size = if (isDir) 0L else size,
                    lastModified = 0L,
                    childCount = null
                )
            }
            val result = baseItems
            listCache.put(path, result)
            if (!path.startsWith("content://")) writeDiskCache(path, result)
            return@withContext result
        }
        throw IOException("Permission denied")
    }

    suspend fun indexStorage(rootPath: String) = withContext(Dispatchers.IO) {
        val queue = ArrayDeque<String>()
        val visited = mutableSetOf<String>()
        queue.add(rootPath)
        var scanned = 0
        while (queue.isNotEmpty() && scanned < 200000) {
            val path = queue.removeFirst()
            if (!visited.add(path)) continue
            scanned++
            val items = runCatching { list(path) }.getOrNull() ?: continue
            items.filter { it.isDirectory }.forEach { child ->
                if (child.path !in visited) queue.add(child.path)
            }
        }
    }

    fun cacheChildCounts(path: String, counts: Map<String, Int>) {
        val base = listCache.get(path) ?: readDiskCache(path) ?: return
        val updated = base.map { item -> item.copy(childCount = counts[item.path] ?: item.childCount) }
        listCache.put(path, updated)
        if (!path.startsWith("content://")) writeDiskCache(path, updated)
    }

    fun invalidateListCache(path: String? = null) {
        if (path == null) {
            listCache.evictAll()
            diskCacheDir.listFiles()?.forEach { it.delete() }
        } else {
            listCache.remove(path)
            diskCacheFile(path).delete()
        }
    }

    suspend fun childCounts(paths: List<String>): Map<String, Int> = withContext(Dispatchers.IO) {
        val result = java.util.concurrent.ConcurrentHashMap<String, Int>()
        val bounded = Dispatchers.IO.limitedParallelism(8)
        kotlinx.coroutines.coroutineScope {
            paths.map { path ->
                async(bounded) {
                    coroutineContext.ensureActive()
                    result[path] = runCatching { File(path).list()?.size ?: 0 }.getOrDefault(0)
                }
            }.awaitAll()
        }
        result.toMap()
    }

    suspend fun storageStat(path: String): StorageStat? = withContext(Dispatchers.IO) {
        runCatching {
            val stat = StatFs(volumeRoot(path))
            StorageStat(
                totalBytes = stat.blockCountLong * stat.blockSizeLong,
                freeBytes = stat.availableBlocksLong * stat.blockSizeLong
            )
        }.getOrNull()
    }

    fun volumeRoot(path: String): String {
        if (path.startsWith("content://")) return path
        val primary = Environment.getExternalStorageDirectory().absolutePath
        if (path == primary || path.startsWith("$primary/")) return primary
        if (path.startsWith("/storage/")) {
            val segments = path.split('/').filter { it.isNotEmpty() }
            if (segments.size >= 2) {
                return if (segments[1] == "emulated" && segments.size >= 3) {
                    "/storage/emulated/${segments[2]}"
                } else {
                    "/storage/${segments[1]}"
                }
            }
        }
        return path
    }


    private fun validateName(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) throw IOException("Name cannot be empty")
        if (cleaned == "." || cleaned == "..") throw IOException("Invalid name")
        if (cleaned.contains('/') || cleaned.contains('\\') || cleaned.contains('\u0000')) {
            throw IOException("Name contains invalid characters")
        }
    }

    suspend fun createFolder(parent: File, name: String): File = withContext(Dispatchers.IO) {
        validateName(name)
        try {
        val cleaned = name.trim()
        if (parent.path.startsWith("content://")) {
            val created = DocumentsContract.createDocument(
                context.contentResolver,
                Uri.parse(parent.path),
                DocumentsContract.Document.MIME_TYPE_DIR,
                cleaned
            ) ?: throw IOException("Could not create folder")
            return@withContext File(created.toString())
        }
        val target = File(parent, cleaned)
        if (target.exists()) throw IOException("\"$cleaned\" already exists")
        if (!target.mkdirs()) {
            if (!(rootAvailable() && RootShell.mkdir(target.absolutePath))) {
                throw IOException("Could not create folder")
            }
        }
        target
        } finally { invalidateListCache(parent.absolutePath) }
    }

    suspend fun createFile(parent: File, name: String): File = withContext(Dispatchers.IO) {
        validateName(name)
        try {
        val cleaned = name.trim()
        if (parent.path.startsWith("content://")) {
            val created = DocumentsContract.createDocument(
                context.contentResolver,
                Uri.parse(parent.path),
                "application/octet-stream",
                cleaned
            ) ?: throw IOException("Could not create file")
            return@withContext File(created.toString())
        }
        val target = File(parent, cleaned)
        if (target.exists()) throw IOException("\"$cleaned\" already exists")
        if (!target.createNewFile()) {
            if (!(rootAvailable() && RootShell.createFile(target.absolutePath))) {
                throw IOException("Could not create file")
            }
        }
        target
        } finally { invalidateListCache(parent.absolutePath) }
    }

    suspend fun createNoMedia(folder: File): File = withContext(Dispatchers.IO) {
        if (folder.path.startsWith("content://")) {
            val parentUri = Uri.parse(folder.path)
            val treeUri = if (DocumentsContract.isTreeUri(parentUri)) parentUri else {
                val treeDocId = DocumentsContract.getTreeDocumentId(parentUri)
                DocumentsContract.buildTreeDocumentUri(parentUri.authority, treeDocId)
            }
            val parentDocId = DocumentsContract.getDocumentId(parentUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            var nomediaUri: Uri? = null
            context.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIdx) == ".nomedia") {
                        nomediaUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idIdx))
                    }
                }
            }
            if (nomediaUri == null) {
                nomediaUri = DocumentsContract.createDocument(context.contentResolver, parentUri, "application/octet-stream", ".nomedia")
            }
            val targetUri = nomediaUri ?: throw IOException("Could not create .nomedia")
            context.contentResolver.openOutputStream(targetUri, "w")?.use { out ->
                out.write(folder.path.toByteArray(Charsets.UTF_8))
            } ?: throw IOException("Could not write .nomedia")
            invalidateListCache(folder.path)
            return@withContext File(targetUri.toString())
        }
        if (!folder.isDirectory && !rootAvailable()) throw IOException("Not a folder")
        val target = File(folder, ".nomedia")
        try {
            target.writeText(folder.absolutePath)
        } catch (e: IOException) {
            if (!(rootAvailable() && RootShell.writeText(target.absolutePath, folder.absolutePath))) {
                throw e
            }
        }
        invalidateListCache(folder.absolutePath)
        target
    }

    suspend fun rename(file: File, newName: String): File = withContext(Dispatchers.IO) {
        validateName(newName)
        val cleaned = newName.trim()
        if (file.path.startsWith("content://")) {
            val uri = Uri.parse(file.path)
            val renamed = DocumentsContract.renameDocument(context.contentResolver, uri, cleaned)
                ?: throw IOException("Rename failed")
            invalidateListCache(file.parentFile?.absolutePath)
            return@withContext File(renamed.toString())
        }
        val target = File(file.parentFile, cleaned)
        if (target.exists() && target.absolutePath != file.absolutePath) {
            throw IOException("\"$cleaned\" already exists")
        }
        if (!file.renameTo(target)) {
            if (!(rootAvailable() && RootShell.rename(file.absolutePath, target.absolutePath))) {
                throw IOException("Rename failed")
            }
        }
        invalidateListCache(file.parentFile?.absolutePath)
        target
    }

    fun conflicts(sources: List<File>, destinationDir: File): List<FileConflict> =
        sources.mapNotNull { source ->
            val target = File(destinationDir, source.name)
            if (target.exists()) FileConflict(source, target, target.isDirectory) else null
        }

    suspend fun search(
        root: File,
        options: SearchOptions,
        includeHidden: Boolean = false,
        limit: Int = 300
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val needle = options.query.trim()
        val contentNeedle = options.containsText.trim()
        if (needle.isEmpty() && contentNeedle.isEmpty() && !options.hasFilters) {
            return@withContext emptyList()
        }

        val pattern = if (options.regex && needle.isNotEmpty()) {
            runCatching {
                if (options.matchCase) Regex(needle) else Regex(needle, RegexOption.IGNORE_CASE)
            }.getOrNull() ?: return@withContext emptyList()
        } else {
            null
        }

        val nameMatches: (String) -> Boolean = { name ->
            when {
                needle.isEmpty() -> true
                pattern != null -> pattern.containsMatchIn(name)
                options.matchCase -> name.contains(needle)
                else -> name.contains(needle, ignoreCase = true)
            }
        }

        val now = System.currentTimeMillis()
        val day = 24L * 60L * 60L * 1000L
        val minModified = when (options.timeFilter) {
            TimeFilter.ANY -> 0L
            TimeFilter.TODAY -> now - day
            TimeFilter.WEEK -> now - 7 * day
            TimeFilter.MONTH -> now - 30 * day
        }
        val minSize = when (options.sizeFilter) {
            SizeFilter.ANY, SizeFilter.UNDER_1MB -> 0L
            SizeFilter.ONE_TO_10MB -> 1024L * 1024L
            SizeFilter.TEN_TO_100MB -> 10L * 1024L * 1024L
            SizeFilter.OVER_100MB -> 100L * 1024L * 1024L
        }
        val maxSize = when (options.sizeFilter) {
            SizeFilter.ANY, SizeFilter.OVER_100MB -> Long.MAX_VALUE
            SizeFilter.UNDER_1MB -> 1024L * 1024L - 1L
            SizeFilter.ONE_TO_10MB -> 10L * 1024L * 1024L - 1L
            SizeFilter.TEN_TO_100MB -> 100L * 1024L * 1024L - 1L
        }
        val contentOnlyFiles = contentNeedle.isNotEmpty()
        // Compile the content regex once for the whole scan instead of per file.
        val contentPattern = if (contentOnlyFiles && options.regex) {
            runCatching {
                if (options.matchCase) Regex(contentNeedle) else Regex(contentNeedle, RegexOption.IGNORE_CASE)
            }.getOrNull() ?: return@withContext emptyList()
        } else {
            null
        }

        val results = mutableListOf<FileItem>()
        val walk = root.walkTopDown().let {
            if (options.includeSubdirectories) it else it.maxDepth(1)
        }
        walk.onEnter { dir ->
            dir == root || includeHidden || !dir.name.startsWith(".")
        }
            .onFail { _, _ -> }
            .takeWhile { results.size < limit }
            .forEach { file ->
                coroutineContext.ensureActive()
                if (file == root) return@forEach
                if (!includeHidden && file.name.startsWith(".")) return@forEach
                val isDir = file.isDirectory
                if (!nameMatches(file.name)) return@forEach
                if (isDir && (options.hasFilters)) return@forEach
                if (!isDir && options.sizeFilter != SizeFilter.ANY) {
                    val length = file.length()
                    if (length < minSize || length > maxSize) return@forEach
                }
                if (!isDir && contentOnlyFiles &&
                    !fileContainsText(file, contentNeedle, options.matchCase, contentPattern)
                ) {
                    return@forEach
                }
                if (file.lastModified() < minModified) return@forEach
                results += FileItem(
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = isDir,
                    size = if (isDir) 0L else file.length(),
                    lastModified = file.lastModified(),
                    childCount = if (isDir) runCatching { file.list()?.size }.getOrNull() else null
                )
            }
        results
    }

    /**
     * Content search is limited to the first 2 MiB of each file so a wide scan stays
     * responsive and memory bounded. Plain text uses a streaming window and stops on the
     * first match; regex needs the bounded buffer because a match may span any line.
     */
    private suspend fun fileContainsText(
        file: File,
        needle: String,
        matchCase: Boolean,
        pattern: Regex?
    ): Boolean {
        if (file.length() > 2L * 1024L * 1024L) return false
        return runCatching {
            if (pattern != null) {
                val sb = StringBuilder()
                file.bufferedReader().use { reader ->
                    val buf = CharArray(8192)
                    var n = 0
                    while (reader.read(buf).also { n = it } > 0) {
                        coroutineContext.ensureActive()
                        sb.append(buf, 0, n)
                        if (sb.length >= 2 * 1024 * 1024) break
                    }
                }
                pattern.containsMatchIn(sb)
            } else {
                if (needle.isEmpty()) return@runCatching true
                val overlap = (needle.length - 1).coerceAtLeast(0)
                var carry = ""
                var found = false
                file.bufferedReader().use { reader ->
                    val buf = CharArray(8192)
                    var n = 0
                    while (!found && reader.read(buf).also { n = it } > 0) {
                        coroutineContext.ensureActive()
                        val window = if (carry.isEmpty()) String(buf, 0, n) else carry + String(buf, 0, n)
                        if (window.contains(needle, ignoreCase = !matchCase)) {
                            found = true
                        } else if (overlap > 0 && window.length > overlap) {
                            carry = window.takeLast(overlap)
                        } else {
                            carry = ""
                        }
                    }
                }
                found
            }
        }.getOrDefault(false)
    }

    suspend fun copyInto(
        sources: List<File>,
        destinationDir: File,
        policy: ConflictPolicy = ConflictPolicy.KEEP_BOTH,
        onProgress: ProgressCallback
    ) {
        withContext(Dispatchers.IO) {
            val total = sources.sumOf { sizeOf(it) }
            var copied = 0L
            sources.forEachIndexed { index, source ->
                coroutineContext.ensureActive()
                onProgress(
                    if (total == 0L) index.toFloat() / sources.size else copied.toFloat() / total,
                    "Copying ${source.name}"
                )
                val target = resolveTarget(source, destinationDir, policy) ?: return@forEachIndexed
                if (rootAvailable() && (!source.canRead() || !(destinationDir.canWrite()))) {
                    if (RootShell.copy(source.absolutePath, target.absolutePath)) {
                        copied += runCatching { sizeOf(source) }.getOrDefault(0L)
                        onProgress(if (total == 0L) 1f else copied.toFloat() / total, "Copying ${source.name}")
                    } else {
                        copied = copyRecursive(source, target, copied, total, onProgress)
                    }
                } else {
                    copied = copyRecursive(source, target, copied, total, onProgress)
                }
            }
            onProgress(1f, "Done")
        }
    }

    suspend fun moveInto(
        sources: List<File>,
        destinationDir: File,
        policy: ConflictPolicy = ConflictPolicy.KEEP_BOTH,
        onProgress: ProgressCallback
    ) {
        withContext(Dispatchers.IO) {
            val total = sources.sumOf { sizeOf(it) }
            var moved = 0L
            sources.forEachIndexed { index, source ->
                coroutineContext.ensureActive()
                onProgress(
                    if (total == 0L) index.toFloat() / sources.size else moved.toFloat() / total,
                    "Moving ${source.name}"
                )
                val target = resolveTarget(source, destinationDir, policy) ?: return@forEachIndexed
                if (!source.renameTo(target)) {
                    if (rootAvailable() && RootShell.rename(source.absolutePath, target.absolutePath)) {
                        moved += sizeOf(source)
                    } else {
                        moved = copyRecursive(source, target, moved, total, onProgress)
                        deleteRecursive(source)
                    }
                } else {
                    moved += sizeOf(source)
                }
            }
            onProgress(1f, "Done")
            invalidateListCache(destinationDir.absolutePath)
            sources.map { it.parentFile?.absolutePath }.distinct().forEach { invalidateListCache(it) }
        }
    }

    private fun resolveTarget(source: File, dir: File, policy: ConflictPolicy): File? {
        val existing = File(dir, source.name)
        if (!existing.exists()) return existing
        return when (policy) {
            ConflictPolicy.KEEP_BOTH, ConflictPolicy.ASK -> uniqueTarget(dir, source.name)
            ConflictPolicy.SKIP -> null
            ConflictPolicy.OVERWRITE -> {
                deleteRecursive(existing)
                existing
            }
            ConflictPolicy.MERGE -> {
                if (existing.isDirectory && source.isDirectory) existing
                else {
                    deleteRecursive(existing)
                    existing
                }
            }
        }
    }

    suspend fun deleteAll(targets: List<File>, onProgress: ProgressCallback) {
        withContext(Dispatchers.IO) {
            val total = targets.sumOf { sizeOf(it) }.coerceAtLeast(1L)
            var deleted = 0L
            targets.forEach { target ->
                coroutineContext.ensureActive()
                onProgress(deleted.toFloat() / total, "Deleting ${target.name}")
                val size = sizeOf(target)
                deleteRecursive(target)
                deleted += size
            }
            targets.map { it.parentFile?.absolutePath }.distinct().forEach { invalidateListCache(it) }
            onProgress(1f, "Done")
        }
    }

    suspend fun compress(
        sources: List<File>,
        destination: File,
        onProgress: ProgressCallback,
        password: String? = null
    ) {
        withContext(Dispatchers.IO) {
            destination.parentFile?.mkdirs()
            val total = sources.sumOf { sizeOf(it) }.coerceAtLeast(1L)
            var processed = 0L
            val lower = destination.name.lowercase()
            when {
                lower.endsWith(".7z") -> {
                    val sevenOut = SevenZOutputFile(destination)
                    try {
                        sources.forEach { source ->
                            val baseParent = source.parentFile?.absolutePath.orEmpty()
                            source.walkTopDown().forEach { entry ->
                                coroutineContext.ensureActive()
                                val relative = entry.absolutePath.removePrefix(baseParent).trimStart(File.separatorChar)
                                if (relative.isEmpty()) return@forEach
                                val sevenEntry = sevenOut.createArchiveEntry(entry, relative)
                                sevenOut.putArchiveEntry(sevenEntry)
                                if (entry.isFile) {
                                    FileInputStream(entry).use { input ->
                                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                        while (true) {
                                            val read = input.read(buffer)
                                            if (read <= 0) break
                                            sevenOut.write(buffer, 0, read)
                                            processed += read
                                            if (processed % (DEFAULT_BUFFER_SIZE * 16) == 0L) {
                                                onProgress(
                                                    (processed.toFloat() / total).coerceIn(0f, 0.99f),
                                                    "Compressing $relative"
                                                )
                                            }
                                        }
                                    }
                                }
                                sevenOut.closeArchiveEntry()
                            }
                        }
                    } finally {
                        sevenOut.close()
                    }
                }
                lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ||
                    lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
                    lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> {
                    val fos = FileOutputStream(destination)
                    val compressor = when {
                        lower.endsWith(".gz") || lower.endsWith(".tgz") -> GzipCompressorOutputStream(fos)
                        lower.endsWith(".bz2") || lower.endsWith(".tbz2") -> BZip2CompressorOutputStream(fos, 9)
                        lower.endsWith(".xz") || lower.endsWith(".txz") -> XZCompressorOutputStream(fos)
                        else -> fos
                    }
                    TarArchiveOutputStream(compressor.buffered()).use { tar ->
                        tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_GNU)
                        sources.forEach { source ->
                            val baseParent = source.parentFile?.absolutePath.orEmpty()
                            source.walkTopDown().forEach { entry ->
                                coroutineContext.ensureActive()
                                val relative = entry.absolutePath.removePrefix(baseParent).trimStart(File.separatorChar)
                                if (relative.isEmpty()) return@forEach
                                val tarEntry = TarArchiveEntry(entry, relative)
                                if (entry.isDirectory) tarEntry.size = 0
                                tar.putArchiveEntry(tarEntry)
                                if (entry.isFile) {
                                    FileInputStream(entry).use { input ->
                                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                        while (true) {
                                            val read = input.read(buffer)
                                            if (read <= 0) break
                                            tar.write(buffer, 0, read)
                                            processed += read
                                            if (processed % (DEFAULT_BUFFER_SIZE * 16) == 0L) {
                                                onProgress(
                                                    (processed.toFloat() / total).coerceIn(0f, 0.99f),
                                                    "Compressing $relative"
                                                )
                                            }
                                        }
                                    }
                                }
                                tar.closeArchiveEntry()
                            }
                        }
                        tar.finish()
                    }
                }
                lower.endsWith(".zip") && !password.isNullOrBlank() -> {
                    val zipFile = net.lingala.zip4j.ZipFile(destination, password!!.toCharArray())
                    sources.forEach { source ->
                        coroutineContext.ensureActive()
                        if (source.isDirectory) zipFile.addFolder(source) else zipFile.addFile(source)
                    }
                    onProgress(1f, "Done")
                }
                else -> {
                    java.util.zip.ZipOutputStream(FileOutputStream(destination).buffered()).use { zip ->
                        sources.forEach { source ->
                            val baseParent = source.parentFile?.absolutePath.orEmpty()
                            source.walkTopDown().forEach { entry ->
                                coroutineContext.ensureActive()
                                val relative = entry.absolutePath.removePrefix(baseParent).trimStart(File.separatorChar)
                                if (relative.isEmpty()) return@forEach
                                if (entry.isDirectory) {
                                    zip.putNextEntry(java.util.zip.ZipEntry("$relative/"))
                                    zip.closeEntry()
                                    return@forEach
                                }
                                onProgress(processed.toFloat() / total, "Compressing $relative")
                                zip.putNextEntry(java.util.zip.ZipEntry(relative))
                                FileInputStream(entry).use { input ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read <= 0) break
                                        zip.write(buffer, 0, read)
                                        processed += read
                                        if (processed % (DEFAULT_BUFFER_SIZE * 16) == 0L) {
                                            onProgress(
                                                (processed.toFloat() / total).coerceIn(0f, 0.99f),
                                                "Compressing $relative"
                                            )
                                        }
                                    }
                                }
                                zip.closeEntry()
                            }
                        }
                    }
                }
            }
            invalidateListCache(destination.parentFile?.absolutePath)
            onProgress(1f, "Archive created")
        }
    }

    suspend fun extract(
        archive: File,
        destinationDir: File,
        onProgress: ProgressCallback
    ) {
        withContext(Dispatchers.IO) {
            destinationDir.mkdirs()
            val lower = archive.name.lowercase()
            when {
                lower.endsWith(".zip") -> {
                    ZipFile(archive).use { zip ->
                        val entries = zip.entries.toList()
                        val total = entries.sumOf { it.size }.coerceAtLeast(1L)
                        var done = 0L
                        entries.forEach { entry ->
                            coroutineContext.ensureActive()
                            val out = File(destinationDir, entry.name)
                            if (!out.canonicalPath.startsWith(destinationDir.canonicalPath + File.separator) && out.canonicalPath != destinationDir.canonicalPath) {
                                return@forEach
                            }
                            if (entry.isDirectory) {
                                out.mkdirs()
                                return@forEach
                            }
                            out.parentFile?.mkdirs()
                            zip.getInputStream(entry).use { input ->
                                FileOutputStream(out).use { output ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read <= 0) break
                                        output.write(buffer, 0, read)
                                    }
                                }
                            }
                            done += entry.size
                            onProgress(
                                (done.toFloat() / total).coerceIn(0f, 0.99f),
                                "Extracting ${entry.name}"
                            )
                        }
                    }
                }
                lower.endsWith(".7z") -> {
                    SevenZFile(archive).use { sevenZ ->
                        var entry = sevenZ.nextEntry
                        while (entry != null) {
                            coroutineContext.ensureActive()
                            val out = File(destinationDir, entry.name)
                            if (!out.canonicalPath.startsWith(destinationDir.canonicalPath + File.separator) && out.canonicalPath != destinationDir.canonicalPath) {
                                entry = sevenZ.nextEntry
                                continue
                            }
                            if (entry.isDirectory) {
                                out.mkdirs()
                            } else {
                                out.parentFile?.mkdirs()
                                FileOutputStream(out).use { fos ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    var n: Int
                                    while (sevenZ.read(buffer).also { n = it } > 0) {
                                        fos.write(buffer, 0, n)
                                    }
                                }
                            }
                            entry = sevenZ.nextEntry
                        }
                    }
                }
                lower.endsWith(".rar") -> {
                    Archive(FileInputStream(archive)).use { rar ->
                        rar.fileHeaders.forEach { header ->
                            coroutineContext.ensureActive()
                            val out = File(destinationDir, header.fileNameString)
                            if (!out.canonicalPath.startsWith(destinationDir.canonicalPath + File.separator) && out.canonicalPath != destinationDir.canonicalPath) {
                                return@forEach
                            }
                            if (header.isDirectory) {
                                out.mkdirs()
                            } else {
                                out.parentFile?.mkdirs()
                                rar.extractFile(header, FileOutputStream(out))
                            }
                        }
                    }
                }
                lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ||
                    lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
                    lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> {
                    val fis = FileInputStream(archive)
                    val input = when {
                        lower.endsWith(".gz") || lower.endsWith(".tgz") -> GzipCompressorInputStream(fis.buffered())
                        lower.endsWith(".bz2") || lower.endsWith(".tbz2") -> BZip2CompressorInputStream(fis.buffered())
                        lower.endsWith(".xz") || lower.endsWith(".txz") -> XZCompressorInputStream(fis.buffered())
                        else -> fis.buffered()
                    }
                    TarArchiveInputStream(input).use { tar ->
                        var entry = tar.nextTarEntry
                        while (entry != null) {
                            coroutineContext.ensureActive()
                            val out = File(destinationDir, entry.name)
                            if (!out.canonicalPath.startsWith(destinationDir.canonicalPath + File.separator) && out.canonicalPath != destinationDir.canonicalPath) {
                                entry = tar.nextTarEntry
                                continue
                            }
                            if (entry.isDirectory) {
                                out.mkdirs()
                            } else {
                                out.parentFile?.mkdirs()
                                FileOutputStream(out).use { fos ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    var n: Int
                                    while (tar.read(buffer).also { n = it } != -1) {
                                        fos.write(buffer, 0, n)
                                    }
                                }
                            }
                            entry = tar.nextTarEntry
                        }
                    }
                }
                lower.endsWith(".gz") -> {
                    val outName = archive.name.removeSuffix(".gz").removeSuffix(".gzip")
                    val out = File(destinationDir, outName.ifEmpty { archive.name })
                    GzipCompressorInputStream(FileInputStream(archive).buffered()).use { gz ->
                        FileOutputStream(out).use { output -> gz.copyTo(output) }
                    }
                }
                lower.endsWith(".bz2") -> {
                    val outName = archive.name.removeSuffix(".bz2")
                    val out = File(destinationDir, outName.ifEmpty { archive.name })
                    BZip2CompressorInputStream(FileInputStream(archive).buffered()).use { bz ->
                        FileOutputStream(out).use { output -> bz.copyTo(output) }
                    }
                }
                lower.endsWith(".xz") -> {
                    val outName = archive.name.removeSuffix(".xz")
                    val out = File(destinationDir, outName.ifEmpty { archive.name })
                    XZCompressorInputStream(FileInputStream(archive).buffered()).use { xz ->
                        FileOutputStream(out).use { output -> xz.copyTo(output) }
                    }
                }
                else -> throw IOException("Unsupported archive: ${archive.name}")
            }
            onProgress(1f, "Extracted")
        }
    }

    fun listArchive(archive: File): List<ArchiveItem> {
        val lower = archive.name.lowercase()
        val items = mutableListOf<ArchiveItem>()
        when {
            lower.endsWith(".zip") || lower.matches(Regex(".*\\.zip\\.\\d{3}$")) -> {
                if (lower.matches(Regex(".*\\.zip\\.\\d{3}$"))) {
                    val zipFile = net.lingala.zip4j.ZipFile(archive)
                    zipFile.fileHeaders.forEach { h ->
                        val path = h.fileName.trimEnd('/')
                        if (path.isNotEmpty()) {
                            items += ArchiveItem(path, path.substringAfterLast('/').ifEmpty { path }, h.isDirectory, h.uncompressedSize)
                        }
                    }
                } else {
                    ZipFile(archive).use { zip ->
                        zip.entries.asSequence().forEach { e ->
                            val path = e.name.trimEnd('/')
                            if (path.isNotEmpty()) {
                                items += ArchiveItem(path, path.substringAfterLast('/').ifEmpty { path }, e.isDirectory, e.size)
                            }
                        }
                    }
                }
            }
            lower.endsWith(".7z") -> SevenZFile(archive).use { sz ->
                var e = sz.nextEntry
                while (e != null) {
                    val path = e.name.trimEnd('/')
                    if (path.isNotEmpty()) {
                        items += ArchiveItem(path, path.substringAfterLast('/').ifEmpty { path }, e.isDirectory, e.size)
                    }
                    e = sz.nextEntry
                }
            }
            lower.endsWith(".rar") -> Archive(FileInputStream(archive)).use { rar ->
                rar.fileHeaders.forEach { h ->
                    val path = h.fileNameString.trimEnd('/')
                    if (path.isNotEmpty()) {
                        items += ArchiveItem(path, path.substringAfterLast('/').ifEmpty { path }, h.isDirectory, h.fullUnpackSize)
                    }
                }
            }
            isTar(lower) -> {
                val fis = FileInputStream(archive)
                val input = tarInputStream(fis, lower)
                TarArchiveInputStream(input).use { tar ->
                    var e = tar.nextTarEntry
                    while (e != null) {
                        val path = e.name.trimEnd('/')
                        if (path.isNotEmpty()) {
                            items += ArchiveItem(path, path.substringAfterLast('/').ifEmpty { path }, e.isDirectory, e.size)
                        }
                        e = tar.nextTarEntry
                    }
                }
            }
            else -> throw IOException("Unsupported archive: ${archive.name}")
        }
        return items
    }

    fun readArchiveEntry(archive: File, entryPath: String, maxBytes: Int = 2 * 1024 * 1024): ByteArray {
        val buffer = ByteArrayOutputStream()
        copyArchiveEntry(archive, entryPath, buffer, maxBytes.toLong())
        return buffer.toByteArray()
    }

    suspend fun extractEntry(archive: File, entryPath: String, destination: File, onProgress: ProgressCallback) {
        withContext(Dispatchers.IO) {
            destination.parentFile?.mkdirs()
            val tmp = File(destination.parentFile, ".${destination.name}.nira.part")
            try {
                FileOutputStream(tmp).use { out ->
                    copyArchiveEntry(archive, entryPath, out, Long.MAX_VALUE)
                }
                replaceAtomically(tmp, destination)
                onProgress(1f, "Extracted")
            } catch (e: Exception) {
                tmp.delete()
                throw e
            }
        }
    }

    /** Streams a single archive entry to [output]; never buffers the whole entry in memory. */
    private fun copyArchiveEntry(
        archive: File,
        entryPath: String,
        output: java.io.OutputStream,
        maxBytes: Long
    ) {
        val lower = archive.name.lowercase()
        val target = entryPath.trimEnd('/')
        when {
            lower.matches(Regex(".*\\.zip\\.\\d{3}$")) -> {
                val zipFile = net.lingala.zip4j.ZipFile(archive)
                val h = zipFile.fileHeaders.firstOrNull { it.fileName.trimEnd('/') == target }
                    ?: throw IOException("Entry not found")
                zipFile.getInputStream(h).use { copyLimited(it, output, maxBytes) }
            }
            lower.endsWith(".zip") -> ZipFile(archive).use { zip ->
                val e = zip.entries.asSequence().firstOrNull { it.name.trimEnd('/') == target }
                    ?: throw IOException("Entry not found")
                zip.getInputStream(e).use { copyLimited(it, output, maxBytes) }
            }
            lower.endsWith(".7z") -> SevenZFile(archive).use { sz ->
                var e = sz.nextEntry
                while (e != null) {
                    if (e.name.trimEnd('/') == target) {
                        val b = ByteArray(DEFAULT_BUFFER_SIZE)
                        var written = 0L
                        while (true) {
                            val toRead = if (maxBytes == Long.MAX_VALUE) {
                                b.size
                            } else {
                                minOf(b.size.toLong(), maxBytes - written).toInt()
                            }
                            if (toRead <= 0) break
                            val n = sz.read(b, 0, toRead)
                            if (n <= 0) break
                            output.write(b, 0, n)
                            written += n
                        }
                        return
                    }
                    e = sz.nextEntry
                }
                throw IOException("Entry not found")
            }
            lower.endsWith(".rar") -> Archive(FileInputStream(archive)).use { rar ->
                val h = rar.fileHeaders.firstOrNull { it.fileNameString.trimEnd('/') == target }
                    ?: throw IOException("Entry not found")
                rar.extractFile(h, LimitedOutputStream(output, maxBytes))
                output.flush()
            }
            isTar(lower) -> {
                val fis = FileInputStream(archive)
                val input = tarInputStream(fis, lower)
                TarArchiveInputStream(input).use { tar ->
                    var e = tar.nextTarEntry
                    while (e != null) {
                        if (e.name.trimEnd('/') == target) {
                            copyLimited(tar, output, maxBytes)
                            return
                        }
                        e = tar.nextTarEntry
                    }
                    throw IOException("Entry not found")
                }
            }
            else -> throw IOException("Unsupported archive: ${archive.name}")
        }
    }

    private fun copyLimited(input: java.io.InputStream, output: java.io.OutputStream, maxBytes: Long): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var written = 0L
        while (true) {
            val toRead = if (maxBytes == Long.MAX_VALUE) {
                buffer.size
            } else {
                minOf(buffer.size.toLong(), maxBytes - written).toInt()
            }
            if (toRead <= 0) break
            val n = input.read(buffer, 0, toRead)
            if (n <= 0) break
            output.write(buffer, 0, n)
            written += n
        }
        return written
    }

    /** Output stream that stops storing after [maxBytes], used for archive previews. */
    private class LimitedOutputStream(
        private val delegate: java.io.OutputStream,
        private val maxBytes: Long
    ) : java.io.OutputStream() {
        private var written = 0L
        override fun write(b: Int) {
            if (maxBytes == Long.MAX_VALUE || written < maxBytes) {
                delegate.write(b)
                written++
            }
        }
        override fun write(b: ByteArray, off: Int, len: Int) {
            if (maxBytes == Long.MAX_VALUE) {
                delegate.write(b, off, len)
                written += len
                return
            }
            val remaining = maxBytes - written
            if (remaining <= 0) return
            val allowed = minOf(len.toLong(), remaining).toInt()
            if (allowed > 0) {
                delegate.write(b, off, allowed)
                written += allowed
            }
        }
        override fun flush() = delegate.flush()
        override fun close() = delegate.close()
    }

    private fun isTar(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ||
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
            lower.endsWith(".tar.xz") || lower.endsWith(".txz")
    }

    private fun tarInputStream(input: java.io.InputStream, lowerName: String): java.io.InputStream {
        val buffered = input.buffered()
        return when {
            lowerName.endsWith(".gz") || lowerName.endsWith(".tgz") -> GzipCompressorInputStream(buffered)
            lowerName.endsWith(".bz2") || lowerName.endsWith(".tbz2") -> BZip2CompressorInputStream(buffered)
            lowerName.endsWith(".xz") || lowerName.endsWith(".txz") -> XZCompressorInputStream(buffered)
            else -> buffered
        }
    }

    data class ArchiveItem(val path: String, val name: String, val isDirectory: Boolean, val size: Long)

    fun updateZipEntry(archive: File, entryPath: String, newBytes: ByteArray) {
        val target = entryPath.trimEnd('/')
        val temp = File(archive.parentFile, archive.name + ".nira.tmp")
        try {
            ZipOutputStream(FileOutputStream(temp).buffered()).use { zout ->
                ZipFile(archive).use { zin ->
                    zin.entries.asSequence().forEach { e ->
                        val entryName = e.name
                        val replaced = entryName.trimEnd('/') == target
                        val outEntry = ZipEntry(entryName)
                        outEntry.time = e.time
                        if (e.comment != null) outEntry.comment = e.comment
                        if (!replaced && e.method == ZipEntry.STORED && e.size >= 0 && e.crc >= 0) {
                            // Keep already-stored entries (e.g. resources.arsc) uncompressed.
                            outEntry.method = ZipEntry.STORED
                            outEntry.size = e.size
                            outEntry.compressedSize = e.compressedSize
                            outEntry.crc = e.crc
                        }
                        zout.putNextEntry(outEntry)
                        if (replaced) {
                            zout.write(newBytes)
                        } else if (!e.isDirectory) {
                            zin.getInputStream(e).copyTo(zout)
                        }
                        zout.closeEntry()
                    }
                }
            }
            replaceAtomically(temp, archive)
        } catch (e: Exception) {
            temp.delete()
            throw e
        }
    }

    private fun replaceAtomically(temp: File, target: File) {
        try {
            java.nio.file.Files.move(
                temp.toPath(),
                target.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE
            )
            return
        } catch (_: Exception) {
            // Fall back to a backup-based replace that never destroys the original.
        }
        val backup = File(target.parentFile, target.name + ".nira.bak")
        if (!target.renameTo(backup)) throw IOException("Could not replace ${target.name}")
        if (!temp.renameTo(target)) {
            backup.renameTo(target)
            throw IOException("Could not finalize ${target.name}")
        }
        backup.delete()
    }

    companion object {
        fun isArchive(name: String): Boolean {
            val lower = name.lowercase()
            return lower.endsWith(".zip") || lower.endsWith(".7z") || lower.endsWith(".tar") ||
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") ||
                lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
                lower.endsWith(".tar.xz") || lower.endsWith(".txz") ||
                lower.endsWith(".rar") || lower.endsWith(".gz") || lower.endsWith(".bz2") || lower.endsWith(".xz")
        }

        fun isDexOrArsc(name: String): Boolean {
            val lower = name.lowercase()
            return lower.endsWith(".dex") || lower.endsWith(".arsc") || lower.endsWith(".odex") || lower.endsWith(".vdex")
        }

        fun extractAsciiStrings(file: File, minLength: Int = 4): List<String> {
            val result = mutableListOf<String>()
            val current = StringBuilder()
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    for (i in 0 until read) {
                        val b = buffer[i].toInt() and 0xFF
                        if (b in 0x20..0x7E) {
                            current.append(b.toChar())
                        } else {
                            if (current.length >= minLength) result += current.toString()
                            current.setLength(0)
                        }
                    }
                }
                if (current.length >= minLength) result += current.toString()
            }
            return result.distinct()
        }

        fun isVectorDrawable(file: File): Boolean {
            if (!file.name.lowercase().endsWith(".xml")) return false
            return runCatching {
                file.inputStream().use { input ->
                    val buf = ByteArray(4096)
                    val n = input.read(buf)
                    if (n <= 0) false else String(buf, 0, n, Charsets.UTF_8).contains("<vector", ignoreCase = true)
                }
            }.getOrDefault(false)
        }

        fun decodeVectorBitmap(file: File): androidx.compose.ui.graphics.ImageBitmap? {
            return try {
                val stream = java.io.FileInputStream(file)
                val drawable = android.graphics.drawable.Drawable.createFromStream(stream, file.name)
                stream.close()
                if (drawable == null) return null
                val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 256
                val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 256
                val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                drawable.setBounds(0, 0, w, h)
                drawable.draw(canvas)
                bitmap.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }

        fun checksums(file: File): Map<String, String> = runCatching {
            val digests = mapOf(
                "MD5" to java.security.MessageDigest.getInstance("MD5"),
                "SHA-1" to java.security.MessageDigest.getInstance("SHA-1"),
                "SHA-256" to java.security.MessageDigest.getInstance("SHA-256")
            )
            file.inputStream().use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digests.values.forEach { it.update(buffer, 0, read) }
                }
            }
            digests.mapValues { (_, digest) ->
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        }.getOrDefault(emptyMap())

        fun readChunk(file: File, offset: Long, length: Int): ByteArray {
            java.io.RandomAccessFile(file, "r").use { raf ->
                raf.seek(offset.coerceAtLeast(0L))
                val out = ByteArray(length)
                var read = 0
                while (read < length) {
                    val r = raf.read(out, read, length - read)
                    if (r <= 0) break
                    read += r
                }
                return if (read < length) out.copyOf(read) else out
            }
        }

        fun writeChunk(file: File, offset: Long, bytes: ByteArray, append: Boolean = false) {
            if (append || offset == file.length()) {
                file.appendBytes(bytes)
            } else {
                java.io.RandomAccessFile(file, "rw").use { raf ->
                    raf.seek(offset)
                    raf.write(bytes)
                }
            }
        }

        fun isImageFile(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
        }

        fun isVideoFile(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in setOf("mp4", "mkv", "webm", "avi", "mov", "3gp")
        }

        fun encryptFile(file: File, password: String): File {
            val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
            val iv = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }
            val spec = javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 65536, 256)
            val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val keyBytes = try {
                factory.generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
            val key = javax.crypto.spec.SecretKeySpec(keyBytes, "AES")
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
            val out = File(file.parentFile, file.name + ".enc")
            val tmp = File(file.parentFile, ".${out.name}.${System.currentTimeMillis()}.nira.part")
            try {
                java.io.FileOutputStream(tmp).use { fos ->
                    fos.write(salt); fos.write(iv)
                    file.inputStream().use { ins ->
                        val buf = ByteArray(8192); var r: Int
                        while (ins.read(buf).also { r = it } != -1) {
                            val enc = cipher.update(buf, 0, r)
                            if (enc != null) fos.write(enc)
                        }
                        val fin = cipher.doFinal()
                        fos.write(fin)
                    }
                }
                replaceFileAtomically(tmp, out)
            } catch (e: Exception) {
                tmp.delete()
                throw e
            }
            return out
        }

        fun decryptFile(file: File, password: String): File {
            val outName = file.name.removeSuffix(".enc")
            val out = File(file.parentFile, outName)
            val tmp = File(file.parentFile, ".${outName}.${System.currentTimeMillis()}.nira.part")
            try {
                java.io.DataInputStream(file.inputStream().buffered()).use { fis ->
                    // readFully prevents a short header read from corrupting decryption.
                    val salt = ByteArray(16); val iv = ByteArray(12)
                    fis.readFully(salt); fis.readFully(iv)
                    val spec = javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 65536, 256)
                    val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    val keyBytes = try {
                        factory.generateSecret(spec).encoded
                    } finally {
                        spec.clearPassword()
                    }
                    val key = javax.crypto.spec.SecretKeySpec(keyBytes, "AES")
                    val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
                    javax.crypto.CipherInputStream(fis, cipher).use { cis ->
                        tmp.outputStream().use { fos -> cis.copyTo(fos) }
                    }
                }
                replaceFileAtomically(tmp, out)
            } catch (e: Exception) {
                // Never leave a partially decrypted file behind.
                tmp.delete()
                throw e
            }
            return out
        }

        private fun replaceFileAtomically(temp: File, target: File) {
            try {
                java.nio.file.Files.move(
                    temp.toPath(),
                    target.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
                return
            } catch (_: Exception) {
                // Fall back to a backup-based replace that never destroys the original.
            }
            val backup = File(target.parentFile, target.name + ".nira.bak")
            backup.delete()
            if (!target.renameTo(backup) && target.exists()) throw IOException("Could not replace ${target.name}")
            if (!temp.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                throw IOException("Could not finalize ${target.name}")
            }
            backup.delete()
        }

        fun isAudioFile(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in setOf("mp3", "wav", "ogg", "m4a", "flac", "aac")
        }

        fun isTextFile(name: String): Boolean {
            val lower = name.lowercase()
            if (lower == ".nomedia" || lower.endsWith("/.nomedia")) return true
            val ext = lower.substringAfterLast('.', "")
            return ext in setOf(
                "txt", "md", "markdown", "json", "xml", "html", "htm", "css", "js", "ts", "kt", "kts",
                "svg", "cmk", "cmake",
                "java", "py", "c", "cpp", "cc", "h", "hpp", "sh", "bash", "zsh", "log", "csv", "yaml",
                "yml", "toml", "ini", "cfg", "conf", "properties", "gradle", "sql", "rs", "go",
                "swift", "php", "rb", "pl", "lua", "r", "tex", "svg", "gitignore"
            )
        }
    }

    private suspend fun copyRecursive(
        source: File,
        target: File,
        alreadyDone: Long,
        total: Long,
        onProgress: ProgressCallback
    ): Long {
        var done = alreadyDone
        if (source.isDirectory) {
            target.mkdirs()
            source.listFiles()?.forEach { child ->
                coroutineContext.ensureActive()
                done = copyRecursive(child, File(target, child.name), done, total, onProgress)
            }
            return done
        }
        target.parentFile?.mkdirs()
        FileInputStream(source).use { input ->
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 4)
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    done += read
                    if (total > 0 && done % (DEFAULT_BUFFER_SIZE * 16) == 0L) {
                        onProgress(
                            (done.toFloat() / total).coerceIn(0f, 0.99f),
                            "Copying ${source.name}"
                        )
                    }
                }
            }
        }
        target.setLastModified(source.lastModified())
        return done
    }

    private fun deleteRecursive(target: File) {
        if (target.path.startsWith("content://")) {
            val uri = Uri.parse(target.path)
            if (!DocumentsContract.deleteDocument(context.contentResolver, uri)) throw IOException("Delete failed")
            return
        }
        if (rootAvailable() && !target.canWrite()) {
            RootShell.delete(target.absolutePath)
            return
        }
        if (target.isDirectory) {
            target.listFiles()?.forEach { deleteRecursive(it) }
        }
        if (!target.delete() && rootAvailable()) {
            RootShell.delete(target.absolutePath)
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
}
