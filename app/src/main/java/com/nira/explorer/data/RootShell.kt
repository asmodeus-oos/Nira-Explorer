package com.nira.explorer.data

import android.util.Base64
import java.io.File

object RootShell {
    @Volatile
    private var cached: Boolean? = null

    fun isAvailable(): Boolean {
        cached?.let { return it }
        val result = runCatching {
            val proc = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            if (!proc.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
                proc.destroyForcibly()
                false
            } else {
                proc.exitValue() == 0 && out.contains("uid=0")
            }
        }.getOrDefault(false)
        cached = result
        return result
    }

    fun invalidate() { cached = null }

    fun chmod(mode: String, path: String): Boolean {
        if (!mode.matches(Regex("[0-7]{3,4}"))) return false
        if (!safePath(path)) return false
        return exec("chmod $mode \"$path\"") != null
    }

    fun chown(owner: String, path: String): Boolean {
        if (!owner.matches(Regex("[A-Za-z0-9._-]+(:[A-Za-z0-9._-]+)?"))) return false
        if (!safePath(path)) return false
        return exec("chown $owner \"$path\"") != null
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
        val out = proc.inputStream.bufferedReader().readText()
        if (!proc.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
            proc.destroyForcibly()
            null
        } else if (proc.exitValue() != 0) {
            null
        } else {
            out
        }
    }.getOrNull()

    /** Freezes a package; validates the package name before it reaches the shell. */
    fun disablePackage(pkg: String): Boolean {
        if (!pkg.matches(Regex("[A-Za-z0-9._]+"))) return false
        return exec("pm disable-user --user 0 \"$pkg\"") != null
    }

    /** Process listing used by the root toolkit. */
    fun processList(): String? = exec("ps -A") ?: exec("ps")

    fun listNames(path: String): List<String>? {
        if (!safePath(path)) return null
        val out = exec("ls -1 \"$path\"") ?: return null
        return out.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    }

    fun listDetailed(path: String): List<Triple<String, Boolean, Long>>? {
        if (!safePath(path)) return null
        val cmd = "for f in \"$path\"/* \"$path\"/.*; do [ -e \"\$f\" ] || continue; b=\$(basename \"\$f\"); [ \"\$b\" = \".\" ] && continue; [ \"\$b\" = \"..\" ] && continue; if [ -d \"\$f\" ]; then echo \"D|\$b\"; else echo \"F|\$b|\$(stat -c %s \"\$f\" 2>/dev/null)\"; fi; done"
        val out = exec(cmd) ?: return null
        return out.lineSequence().mapNotNull { line ->
            val parts = line.split("|", limit = 3)
            if (parts.size < 2) null
            else Triple(parts[1], parts[0] == "D", parts.getOrElse(2) { "0" }.toLongOrNull() ?: 0L)
        }.toList()
    }

    private fun safePath(path: String): Boolean =
        path.isNotEmpty() &&
            !path.contains('"') && !path.contains('$') && !path.contains('`') &&
            !path.contains('\n') && !path.contains('\r')

    fun exists(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("test -e \"$path\" && echo Y || echo N")?.trim() == "Y"
    }

    fun isDirectory(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("test -d \"$path\" && echo Y || echo N")?.trim() == "Y"
    }

    fun mkdir(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("mkdir -p \"$path\"") != null
    }

    fun createFile(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("touch \"$path\"") != null
    }

    fun writeText(path: String, text: String): Boolean {
        if (!safePath(path)) return false
        val encoded = Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return exec("echo $encoded | base64 -d > \"$path\"") != null
    }

    fun delete(path: String): Boolean {
        if (!safePath(path)) return false
        return exec("rm -rf \"$path\"") != null
    }

    fun rename(from: String, to: String): Boolean {
        if (!safePath(from) || !safePath(to)) return false
        return exec("mv \"$from\" \"$to\"") != null
    }

    fun move(from: String, to: String): Boolean = rename(from, to)

    fun copy(from: String, to: String): Boolean {
        if (!safePath(from) || !safePath(to)) return false
        return exec("cp -r \"$from\" \"$to\"") != null
    }
}

