package com.nira.explorer.ui

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume

object ApkInstaller {
    suspend fun install(context: Context, files: List<File>, onProgress: (Float) -> Unit): Result<String> {
        return suspendCancellableCoroutine { cont ->
            val installer = context.packageManager.packageInstaller
            val pkgName = context.packageManager.getPackageArchiveInfo(files.first().absolutePath, 0)?.packageName
            val installed = try { pkgName != null && context.packageManager.getPackageInfo(pkgName, 0) != null } catch (_: Exception) { false }
            val mode = if (installed) PackageInstaller.SessionParams.MODE_INHERIT_EXISTING else PackageInstaller.SessionParams.MODE_FULL_INSTALL
            val params = PackageInstaller.SessionParams(mode)
            if (pkgName != null) params.setAppPackageName(pkgName)
            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            try {
                files.forEachIndexed { index, file ->
                    session.openWrite(file.name, 0, file.length()).use { out ->
                        FileInputStream(file).use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    onProgress((index + 1f) / files.size.coerceAtLeast(1))
                }
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                        android.util.Log.e("ApkInstaller", "status=$status extras=${intent.extras}")
                        if (status == PackageInstaller.STATUS_SUCCESS) {
                            cont.resume(Result.success("Installed"))
                            try { ctx.unregisterReceiver(this) } catch (_: Exception) {}
                        } else if (status == -1) {
                            val confirmIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                            if (confirmIntent != null) {
                                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(confirmIntent)
                            }
                            val self = this
                            val targetVersion = try {
                                context.packageManager.getPackageArchiveInfo(files.first().absolutePath, 0)
                                    ?.let { androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(it) }
                            } catch (_: Exception) { null }
                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                                val deadline = System.currentTimeMillis() + 120000
                                while (System.currentTimeMillis() < deadline && !cont.isCompleted) {
                                    delay(1000)
                                    try {
                                        val info = if (pkgName != null) context.packageManager.getPackageInfo(pkgName, 0) else null
                                        if (info != null && (targetVersion == null ||
                                                androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info) >= targetVersion)
                                        ) {
                                            if (!cont.isCompleted) cont.resume(Result.success("Installed"))
                                            try { ctx.unregisterReceiver(self) } catch (_: Exception) {}
                                            return@launch
                                        }
                                    } catch (_: Exception) {}
                                }
                                if (!cont.isCompleted) cont.resume(Result.failure(Exception("Installation cancelled or timed out")))
                                try { ctx.unregisterReceiver(self) } catch (_: Exception) {}
                            }
                        } else {
                            val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install failed ($status)"
                            cont.resume(Result.failure(Exception(msg)))
                            try { ctx.unregisterReceiver(this) } catch (_: Exception) {}
                        }
                    }
                }
                val action = "com.nira.explorer.INSTALL_RESULT_$sessionId"
                val filter = IntentFilter(action)
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                cont.invokeOnCancellation {
                    try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
                    try { session.abandon() } catch (_: Exception) {}
                }
                val pending = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    Intent(action).setPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
            } catch (e: Exception) {
                try { session.abandon() } catch (_: Exception) {}
                cont.resume(Result.failure(e))
            }
        }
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
    fun collectApks(context: Context, file: File): List<File> {
        val lower = file.name.lowercase()
        return when {
            lower.endsWith(".apk") -> listOf(file)
            lower.endsWith(".apks") || lower.endsWith(".apkm") || lower.endsWith(".xapk") -> {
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
                                part.outputStream().buffered().use { outStream ->
                                    val buf = ByteArray(8192)
                                    var read: Int
                                    while (zin.read(buf).also { read = it } > 0) {
                                        written += read
                                        total += read
                                        if (written > MAX_APK_ENTRY_BYTES || total > MAX_TOTAL_EXTRACT_BYTES) {
                                            throw IllegalArgumentException("Bundle expands beyond the size limit")
                                        }
                                        outStream.write(buf, 0, read)
                                    }
                                    outStream.flush()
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
