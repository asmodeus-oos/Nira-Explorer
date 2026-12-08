package com.nira.explorer.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object RootShell {
    @Volatile
    private var cached: Boolean? = null

    fun isAvailable(): Boolean {
        cached?.let { return it }
        val result = exec("id")?.contains("uid=0") == true
        cached = result
        return result
    }

    fun invalidate() { cached = null }

    fun chmod(mode: String, path: String): Boolean {
        if (!mode.matches(Regex("[0-7]{3,4}"))) return false
        if (!safePath(path)) return false
        return exec("chmod $mode -- ${shellQuote(path)}") != null
    }

    fun chown(owner: String, path: String): Boolean {
        if (!owner.matches(Regex("[A-Za-z0-9._-]+(:[A-Za-z0-9._-]+)?"))) return false
        if (!safePath(path)) return false
        return exec("chown $owner -- ${shellQuote(path)}") != null
    }

    fun remount(rw: Boolean): Boolean {
        val mode = if (rw) "rw" else "ro"
        return exec("mount -o remount,$mode /system") != null
    }

    fun killPid(pid: String): Boolean {
        if (pid.isBlank() || !pid.all { it.isDigit() }) return false
        return exec("kill -9 $pid") != null
    }

    /** Runs a root command with stderr merged in and a hard timeout. */
    private fun exec(command: String): String? = runCatching {
        val proc = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val output = java.io.ByteArrayOutputStream()
        val drain = Thread {
            runCatching { proc.inputStream.use { it.copyTo(output) } }
        }.apply { isDaemon = true; name = "nira-root-output"; start() }
        if (!proc.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
            proc.destroyForcibly()
            drain.join(250)
            null
        } else if (proc.exitValue() != 0) {
            drain.join(250)
            null
        } else {
            drain.join(1000)
            output.toString(Charsets.UTF_8.name())
        }
    }.getOrNull()

    /** Freezes a package; validates the package name before it reaches the shell. */
    fun disablePackage(pkg: String): Boolean {
        if (!pkg.matches(Regex("[A-Za-z0-9._]+"))) return false
        return exec("pm disable-user --user 0 ${shellQuote(pkg)}") != null
    }

    /** Process listing used by the root toolkit. */
    fun processList(): String? = exec("ps -A") ?: exec("ps")

    fun listNames(path: String): List<String>? {
        if (!safePath(path)) return null
        val out = exec("ls -1 -- ${shellQuote(path)}") ?: return null
        return out.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    }

    fun listDetailed(path: String): List<Triple<String, Boolean, Long>>? {
        if (!safePath(path)) return null
        val quotedPath = shellQuote(path)
        val cmd = "for f in $quotedPath/* $quotedPath/.*; do [ -e \"\$f\" ] || continue; b=\$(basename \"\$f\"); [ \"\$b\" = \".\" ] && continue; [ \"\$b\" = \"..\" ] && continue; if [ -d \"\$f\" ]; then echo \"D|\$b\"; else echo \"F|\$b|\$(stat -c %s \"\$f\" 2>/dev/null)\"; fi; done"
        val out = exec(cmd) ?: return null
        return out.lineSequence().mapNotNull { line ->
            val parts = line.split("|", limit = 3)
            if (parts.size < 2) null
            else Triple(parts[1], parts[0] == "D", parts.getOrElse(2) { "0" }.toLongOrNull() ?: 0L)
        }.toList()
    }

    private fun safePath(path: String): Boolean = path.isNotEmpty() && '\u0000' !in path

    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    fun exists(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("test -e ${shellQuote(path)} && echo Y || echo N")?.trim() == "Y"
    }

    fun isDirectory(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("test -d ${shellQuote(path)} && echo Y || echo N")?.trim() == "Y"
    }

    fun mkdir(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("mkdir -p -- ${shellQuote(path)}") != null
    }

    fun createFile(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("touch -- ${shellQuote(path)}") != null
    }

    fun writeText(path: String, text: String): Boolean {
        if (!safePath(path)) return false
        val encoded = Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return exec("echo $encoded | base64 -d > ${shellQuote(path)}") != null
    }

    fun delete(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("rm -rf -- ${shellQuote(path)}") != null
    }

    fun rename(from: String, to: String): Boolean {
        if (!safePath(from) || !safePath(to)) return false
        return exec("mv -- ${shellQuote(from)} ${shellQuote(to)}") != null
    }

    fun move(from: String, to: String): Boolean = rename(from, to)

    fun copy(from: String, to: String): Boolean {
        if (!safePath(from) || !safePath(to)) return false
        return exec("cp -r -- ${shellQuote(from)} ${shellQuote(to)}") != null
    }

    /** Streams a root-only source through the app so progress is reported as bytes move. */
    suspend fun copyStreaming(
        from: String,
        to: String,
        onBytesCopied: suspend (Long) -> Unit
    ): Long? = withContext(Dispatchers.IO) {
        if (!safePath(from) || !safePath(to)) return@withContext null
        val reader = runCatching { ProcessBuilder("su", "-c", "cat -- ${shellQuote(from)}").start() }.getOrNull()
            ?: return@withContext null
        val writer = runCatching { ProcessBuilder("su", "-c", "cat > ${shellQuote(to)}").start() }.getOrElse {
            reader.destroyForcibly()
            return@withContext null
        }
        val readerErrors = drain(reader.errorStream)
        val writerErrors = drain(writer.errorStream)
        var copied = 0L
        try {
            reader.inputStream.use { input -> writer.outputStream.use { output ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    copied += count
                    onBytesCopied(copied)
                }
                output.flush()
            } }
            val readerDone = reader.waitFor(15, java.util.concurrent.TimeUnit.MINUTES)
            val writerDone = writer.waitFor(15, java.util.concurrent.TimeUnit.MINUTES)
            if (!readerDone || !writerDone) return@withContext null
            readerErrors.join(500)
            writerErrors.join(500)
            if (reader.exitValue() == 0 && writer.exitValue() == 0) copied else null
        } finally {
            if (reader.isAlive) reader.destroyForcibly()
            if (writer.isAlive) writer.destroyForcibly()
        }
    }

    private fun drain(stream: java.io.InputStream): Thread = Thread {
        runCatching {
            stream.use {
                val buffer = ByteArray(4096)
                while (it.read(buffer) >= 0) Unit
            }
        }
    }.apply { isDaemon = true; name = "nira-root-stderr"; start() }
}

