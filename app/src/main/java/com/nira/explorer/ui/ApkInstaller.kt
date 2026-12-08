package com.nira.explorer.ui

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

object ApkInstaller {
    suspend fun install(context: Context, files: List<File>, onProgress: (Float, String) -> Unit): Result<String> =
        withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val appContext = context.applicationContext
            val completed = AtomicBoolean(false)
            val receiverRef = AtomicReference<BroadcastReceiver?>(null)
            val installer = context.packageManager.packageInstaller
            val pkgName = context.packageManager.getPackageArchiveInfo(files.first().absolutePath, 0)?.packageName
            val installed = try { pkgName != null && context.packageManager.getPackageInfo(pkgName, 0) != null } catch (_: Exception) { false }
            val mode = if (installed) PackageInstaller.SessionParams.MODE_INHERIT_EXISTING else PackageInstaller.SessionParams.MODE_FULL_INSTALL
            val params = PackageInstaller.SessionParams(mode)
            if (pkgName != null) params.setAppPackageName(pkgName)
            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            try {
                val totalBytes = files.sumOf { it.length() }.coerceAtLeast(1L)
                var copiedBytes = 0L
                files.forEach { file ->
                    var lastReported = 0L
                    session.openWrite(file.name, 0, file.length()).use { out ->
                        FileInputStream(file).use { input ->
                            val buffer = ByteArray(1024 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                                copiedBytes += read
                                val fraction = copiedBytes.toFloat() / totalBytes
                                if (copiedBytes - lastReported >= 1024L * 1024 || fraction >= 1f) {
                                    onProgress(
                                        fraction.coerceIn(0f, 1f),
                                        "${formatInstallSize(copiedBytes)} / ${formatInstallSize(totalBytes)} · ${file.name}"
                                    )
                                    lastReported = copiedBytes
                                }
                            }
                        }
                        session.fsync(out)
                    }
                }
                onProgress(1f, "${formatInstallSize(totalBytes)} · Handing off to Android installer")
                fun finish(result: Result<String>) {
                    if (!completed.compareAndSet(false, true)) return
                    if (cont.isActive) cont.resume(result)
                    receiverRef.get()?.let { runCatching { appContext.unregisterReceiver(it) } }
                    runCatching { session.close() }
                }
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                        if (status == PackageInstaller.STATUS_SUCCESS) {
                            finish(Result.success("Installed"))
                        } else if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                            val confirmIntent = if (android.os.Build.VERSION.SDK_INT >= 33) {
                                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(Intent.EXTRA_INTENT)
                            }
                            if (confirmIntent != null) {
                                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(confirmIntent)
                            }
                        } else {
                            val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install failed ($status)"
                            finish(Result.failure(Exception(msg)))
                        }
                    }
                }
                val action = "com.nira.explorer.INSTALL_RESULT_$sessionId"
                val filter = IntentFilter(action)
                ContextCompat.registerReceiver(
                    appContext,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                receiverRef.set(receiver)
                cont.invokeOnCancellation {
                    try { appContext.unregisterReceiver(receiver) } catch (_: Exception) {}
                    try { session.abandon() } catch (_: Exception) {}
                    try { session.close() } catch (_: Exception) {}
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    Intent(action).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
                session.close()
            } catch (e: Exception) {
                try { session.abandon() } catch (_: Exception) {}
                try { session.close() } catch (_: Exception) {}
                if (completed.compareAndSet(false, true) && cont.isActive) cont.resume(Result.failure(e))
            }
        }
    }

    private fun formatInstallSize(bytes: Long): String {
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

    private const val MAX_APK_ENTRY_BYTES = 1_500L * 1024 * 1024
    private const val MAX_TOTAL_EXTRACT_BYTES = 4L * 1024 * 1024 * 1024
    private const val MAX_APKS = 80

    /**
     * Expands `.apks`/`.apkm`/`.xapk` bundles into individual APK files.
     *
     * The archive is untrusted input, so extraction is bounded (per-entry and total
     * size, entry count), entry names are reduced to their base name to prevent path
     * traversal, and the temp directory is removed again if anything goes wrong.
     * Stale extraction directories from previous runs are cleaned up first.
     */
    suspend fun collectApks(context: Context, file: File, onProgress: (Float, String) -> Unit = { _, _ -> }): List<File> = withContext(Dispatchers.IO) {
        collectApksBlocking(context, file, onProgress)
    }

    private fun collectApksBlocking(context: Context, file: File, onProgress: (Float, String) -> Unit): List<File> {
        val lower = file.name.lowercase()
        return when {
            lower.endsWith(".apk") -> listOf(file)
            lower.endsWith(".apks") || lower.endsWith(".apkm") || lower.endsWith(".xapk") -> {
                onProgress(0f, "Reading APK bundle · ${file.name}")
                val bundleBytes = runCatching {
                    java.util.zip.ZipFile(file).use { zip ->
                        zip.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".apk", true) }
                            .sumOf { it.size.coerceAtLeast(0L) }
                    }
                }.getOrDefault(0L).coerceAtLeast(1L)
                cleanStaleDirs(context)
                val dir = File(context.cacheDir, "apkinstall_${System.currentTimeMillis()}")
                if (!dir.mkdirs()) return emptyList()
                val out = mutableListOf<File>()
                try {
                    ZipInputStream(file.inputStream().buffered()).use { zin ->
                        var entry = zin.nextEntry
                        var total = 0L
                        while (entry != null) {
                            val name = entry.name
                            if (!entry.isDirectory && name.endsWith(".apk", ignoreCase = true)) {
                                if (out.size >= MAX_APKS) throw IllegalArgumentException("Too many APKs in bundle")
                                if (entry.size > MAX_APK_ENTRY_BYTES) throw IllegalArgumentException("APK entry too large")
                                val dest = File(dir, File(name).name)
                                val part = File(dir, "${dest.name}.part")
                                var written = 0L
                                var lastReported = 0L
                                part.outputStream().buffered().use { outStream ->
                                    val buf = ByteArray(1024 * 1024)
                                    var read: Int
                                    while (zin.read(buf).also { read = it } > 0) {
                                        written += read
                                        total += read
                                        if (written > MAX_APK_ENTRY_BYTES || total > MAX_TOTAL_EXTRACT_BYTES) {
                                            throw IllegalArgumentException("Bundle expands beyond the size limit")
                                        }
                                        outStream.write(buf, 0, read)
                                        if (total - lastReported >= 1024L * 1024) {
                                            onProgress(
                                                (total.toFloat() / bundleBytes).coerceIn(0f, 0.99f),
                                                "Expanding · ${formatInstallSize(total)} / ${formatInstallSize(bundleBytes)} · ${dest.name}"
                                            )
                                            lastReported = total
                                        }
                                    }
                                    outStream.flush()
                                }
                                if (total != lastReported) {
                                    onProgress(
                                        (total.toFloat() / bundleBytes).coerceIn(0f, 0.99f),
                                        "Expanding · ${formatInstallSize(total)} / ${formatInstallSize(bundleBytes)} · ${dest.name}"
                                    )
                                }
                                if (!part.renameTo(dest)) {
                                    part.copyTo(dest, overwrite = true)
                                    part.delete()
                                }
                                out += dest
                            }
                            entry = zin.nextEntry
                        }
                    }
                    return out
                } catch (e: Exception) {
                    dir.deleteRecursively()
                    throw e
                }
            }
            else -> emptyList()
        }
    }

    private fun cleanStaleDirs(context: Context) {
        runCatching {
            context.cacheDir.listFiles()
                ?.filter { it.isDirectory && it.name.startsWith("apkinstall_") }
                ?.forEach { it.deleteRecursively() }
        }
    }
}
