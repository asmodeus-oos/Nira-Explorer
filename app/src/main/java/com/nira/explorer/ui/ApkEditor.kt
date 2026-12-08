@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.nira.explorer.ui

import com.nira.explorer.ui.icons.CoolIcons
import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apk.axml.APKParser
import com.apk.axml.aXMLEncoder
import com.android.apksig.ApkSigner
import com.nira.explorer.data.model.FileItem
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Date
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.security.auth.x500.X500Principal

private suspend fun createApkWorkingCopy(sourcePath: String): File = withContext(Dispatchers.IO) {
    val source = File(sourcePath)
    var out = File(source.parentFile, source.nameWithoutExtension + "_edited.apk")
    var suffix = 1
    while (out.exists()) {
        out = File(source.parentFile, source.nameWithoutExtension + "_edited_$suffix.apk")
        suffix++
    }
    try {
        FileInputStream(source).use { input ->
            FileOutputStream(out).use { output ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
            }
        }
        out
    } catch (e: Exception) {
        out.delete()
        throw e
    }
}
@Composable
fun ApkEditorDialog(item: FileItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var parser by remember { mutableStateOf<APKParser?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var manifest by remember { mutableStateOf("") }
    var editedManifest by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var signing by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var installProgress by remember { mutableStateOf(0f) }
    var installDetail by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var customSigner by remember { mutableStateOf(false) }
    var signerUri by remember { mutableStateOf<Uri?>(null) }
    var signerPassword by remember { mutableStateOf("") }
    var apkEntries by remember { mutableStateOf<List<ApkEntryInfo>>(emptyList()) }
    var selectedEntry by remember { mutableStateOf<String?>(null) }
    var entryText by remember { mutableStateOf("") }
    var entryEditable by remember { mutableStateOf(false) }
    var entrySearch by remember { mutableStateOf("") }
    var newEntryName by remember { mutableStateOf("") }
    var pendingAddPath by remember { mutableStateOf<String?>(null) }
    var entryBusy by remember { mutableStateOf(false) }
    var deleteEntryConfirm by remember { mutableStateOf<String?>(null) }
    var workingApkPath by remember(item.path) { mutableStateOf(item.path) }
    var hasLocalEdits by remember(item.path) { mutableStateOf(false) }
    val signerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> signerUri = uri }
    val entryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val path = pendingAddPath ?: selectedEntry
        val adding = pendingAddPath != null
        pendingAddPath = null
        if (uri != null && path != null) {
            entryBusy = true
            scope.launch {
                try {
                    val work = if (hasLocalEdits) File(workingApkPath) else createApkWorkingCopy(item.path).also {
                        workingApkPath = it.absolutePath
                        hasLocalEdits = true
                    }
                    withContext(Dispatchers.IO) { rewriteApkEntry(context, work, path, replacementUri = uri, add = adding) }
                    apkEntries = withContext(Dispatchers.IO) { listApkEntries(work) }
                    message = if (adding) "File added to edited copy. Re-sign before installing." else "File replaced in edited copy. Re-sign before installing."
                } catch (e: Exception) { message = e.message ?: "Could not update APK file" }
                finally { entryBusy = false }
            }
        }
    }

    suspend fun prepareWorkingApk(): File {
        if (hasLocalEdits) return File(workingApkPath)
        val candidate = createApkWorkingCopy(item.path)
        workingApkPath = candidate.absolutePath
        hasLocalEdits = true
        return candidate
    }

    LaunchedEffect(item.path) {
        withContext(Dispatchers.IO) {
            try {
                val p = APKParser()
                p.parse(item.path, context)
                parser = p
                val m = p.getManifestAsString() ?: ""
                manifest = m
                editedManifest = m
                apkEntries = listApkEntries(File(item.path))
            } catch (e: Exception) {
                error = e.message ?: "Failed to parse APK"
            } finally {
                loading = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("APK Editor", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    RoundedTextButton(onClick = onDismiss) { Text("Close") }
                }
                Text(item.name, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                if (hasLocalEdits) Text("Editing copy: ${File(workingApkPath).name} · original kept", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    return@Column
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    return@Column
                }
                val p = parser ?: return@Column

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Info") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Manifest") })
                    FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Files") })
                }
                Spacer(Modifier.height(8.dp))

                if (tab == 0) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        InfoRow("Package", p.getPackageName())
                        InfoRow("App name", p.getAppName())
                        InfoRow("Version", "${p.getVersionName()} (${p.getVersionCode()})")
                        InfoRow("Min SDK", p.getMinSDKVersion())
                        InfoRow("Target SDK", p.getTargetSDKVersion())
                        InfoRow("Compile SDK", p.getCompiledSDKVersion())
                        InfoRow("Size", formatBytes(p.getAPKSize()))
                        InfoRow("Certificate", p.getCertificate().take(120))
                        Spacer(Modifier.height(8.dp))
                        Text("Permissions", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        p.getPermissions().forEach { perm ->
                            Text(perm, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Components", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Activities: ${p.getActivities().size}, Services: ${p.getServices().size}, Receivers: ${p.getReceivers().size}, Providers: ${p.getProviders().size}", fontSize = 11.sp)
                        Spacer(Modifier.height(12.dp))
                        ApkSignerPanel(
                            useKeyFile = customSigner,
                            onUseKeyFileChange = { customSigner = it },
                            keyFileUri = signerUri,
                            onChooseKeyFile = { signerPicker.launch(arrayOf("application/x-pkcs12", "application/octet-stream", "*/*")) },
                            password = signerPassword,
                            onPasswordChange = { signerPassword = it },
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundedButton(onClick = {
                                signing = true
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        try {
                                            val out = if (customSigner) {
                                                val uri = signerUri ?: error("Choose a signing key file")
                                                signApk(context, item.copy(path = workingApkPath, name = File(workingApkPath).name), uri, signerPassword)
                                            } else signApk(context, item.copy(path = workingApkPath, name = File(workingApkPath).name))
                                            withContext(Dispatchers.Main) { message = "Signed: ${out.name}" }
                                        } catch (e: Exception) {
                                            withContext(Dispatchers.Main) { message = "Sign failed: ${e.message}" }
                                        } finally {
                                            signing = false
                                        }
                                    }
                                }
                            }, enabled = !signing) {
                                Text(if (signing) "Signing..." else "Re-sign")
                            }
                            RoundedButton(onClick = {
                                installing = true
                                installProgress = 0f
                                installDetail = "Preparing install files…"
                                scope.launch {
                                    try {
                                        val files = ApkInstaller.collectApks(context, File(workingApkPath)) { fraction, detail ->
                                            installProgress = fraction
                                            installDetail = detail
                                        }
                                        if (files.isEmpty()) error("No installable APK found")
                                        val result = ApkInstaller.install(context, files) { fraction, detail ->
                                            installProgress = fraction
                                            installDetail = detail
                                        }
                                        result.onSuccess { message = "Installed successfully" }
                                            .onFailure { message = "Install failed: ${it.message}" }
                                    } catch (e: Exception) {
                                        message = "Install failed: ${e.message}"
                                    } finally { installing = false }
                                }
                            }, enabled = !installing) { Text(if (installing) "Installing…" else "Install (built-in)") }
                        }
                        if (installing) {
                            LinearProgressIndicator(progress = { installProgress }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                            Text(installDetail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                } else if (tab == 1) {
                    Column(Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = editedManifest,
                            onValueChange = { editedManifest = it },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundedButton(onClick = {
                                saving = true
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        try {
                                            val work = prepareWorkingApk()
                                            rewriteApkManifest(context, item.copy(path = work.absolutePath, name = work.name), editedManifest)
                                            val refreshed = APKParser().also { it.parse(work.absolutePath, context) }
                                            parser = refreshed
                                            manifest = refreshed.getManifestAsString() ?: editedManifest
                                            apkEntries = listApkEntries(work)
                                            message = "Manifest saved to ${work.name}. Re-sign before installing."
                                        } catch (e: Exception) {
                                            withContext(Dispatchers.Main) { message = "Save failed: ${e.message}" }
                                        } finally {
                                            saving = false
                                        }
                                    }
                                }
                            }, enabled = !saving) {
                                Text(if (saving) "Saving..." else "Save manifest")
                            }
                            RoundedTextButton(onClick = { editedManifest = manifest }) { Text("Reset") }
                        }
                    }
                } else {
                    Column(Modifier.weight(1f)) {
                        OutlinedTextField(value = entrySearch, onValueChange = { entrySearch = it }, label = { Text("Filter APK files") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                            OutlinedTextField(value = newEntryName, onValueChange = { newEntryName = it }, label = { Text("Add at path") }, singleLine = true, modifier = Modifier.weight(1f))
                            RoundedTextButton(onClick = {
                                val path = newEntryName.trim()
                                if (path.isNotEmpty()) { pendingAddPath = path; entryPicker.launch(arrayOf("*/*")) }
                            }, enabled = !entryBusy && newEntryName.isNotBlank()) { Text("Add file") }
                        }
                        LazyColumn(Modifier.weight(0.52f).fillMaxWidth()) {
                            items(apkEntries.filter { entrySearch.isBlank() || it.name.contains(entrySearch, true) }, key = { it.name }) { entry ->
                                Row(
                                    Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                        .background(if (selectedEntry == entry.name) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
                                        .clickable {
                                            selectedEntry = entry.name
                                            entryBusy = true
                                            scope.launch {
                                                val loadedText = withContext(Dispatchers.IO) { readApkTextEntry(File(workingApkPath), entry) }
                                                entryText = loadedText.orEmpty()
                                                entryEditable = loadedText != null && entry.isEditableText && entry.size <= MAX_EDITABLE_APK_ENTRY_BYTES
                                                entryBusy = false
                                            }
                                        }.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(entry.name, modifier = Modifier.weight(1f), fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text(formatBytes(entry.size), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        selectedEntry?.let { name ->
                            Spacer(Modifier.height(6.dp))
                            if (entryEditable) {
                                OutlinedTextField(value = entryText, onValueChange = { entryText = it }, modifier = Modifier.weight(1f).fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp))
                            } else {
                                Text("${apkEntries.firstOrNull { it.name == name }?.let { formatBytes(it.size) } ?: "APK resource"} · select Replace to swap this entry, or edit a text file up to 1 MiB.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(8.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (entryEditable) RoundedButton(onClick = {
                                    entryBusy = true
                                    scope.launch {
                                        try {
                                            val work = prepareWorkingApk()
                                            withContext(Dispatchers.IO) { rewriteApkEntry(context, work, name, replacementBytes = entryText.toByteArray(Charsets.UTF_8)) }
                                            apkEntries = withContext(Dispatchers.IO) { listApkEntries(work) }
                                            message = "APK file saved to ${work.name}. Re-sign before installing."
                                        } catch (e: Exception) { message = e.message ?: "Could not save APK file" }
                                        finally { entryBusy = false }
                                    }
                                }, enabled = !entryBusy) { Text("Save text") }
                                RoundedTextButton(onClick = { entryPicker.launch(arrayOf("*/*")) }, enabled = !entryBusy) { Text("Replace") }
                                RoundedTextButton(onClick = { deleteEntryConfirm = name }, enabled = !entryBusy) { Text("Delete") }
                            }
                        }
                        if (entryBusy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 5.dp))
                    }
                }

                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    deleteEntryConfirm?.let { name ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteEntryConfirm = null },
            title = { Text("Delete APK entry?") },
            text = { Text("Remove $name from this APK? The package may no longer install. You can re-sign the edited APK afterward.") },
            confirmButton = { TextButton(onClick = {
                deleteEntryConfirm = null
                entryBusy = true
                scope.launch {
                    try {
                        val work = prepareWorkingApk()
                        withContext(Dispatchers.IO) { rewriteApkEntry(context, work, name, remove = true) }
                        apkEntries = withContext(Dispatchers.IO) { listApkEntries(work) }
                        selectedEntry = null
                        entryText = ""
                        message = "APK entry removed. Re-sign before installing."
                    } catch (e: Exception) { message = e.message ?: "Could not delete entry" }
                    finally { entryBusy = false }
                }
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteEntryConfirm = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(110.dp))
        Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val MAX_EDITABLE_APK_ENTRY_BYTES = 1024L * 1024

private data class ApkEntryInfo(
    val name: String,
    val size: Long,
    val isDirectory: Boolean,
    val isEditableText: Boolean
)

private fun listApkEntries(apk: File): List<ApkEntryInfo> = ZipFile(apk).use { zip ->
    val out = mutableListOf<ApkEntryInfo>()
    val entries = zip.entries()
    while (entries.hasMoreElements()) {
        val entry = entries.nextElement()
        val lower = entry.name.lowercase()
        val text = !entry.isDirectory && !entry.name.equals("AndroidManifest.xml", true) &&
            lower.substringAfterLast('.', "") in setOf("txt", "json", "properties", "xml", "html", "htm", "css", "js", "kt", "java", "smali", "cfg", "ini", "csv", "md", "yml", "yaml", "sh")
        out += ApkEntryInfo(entry.name, entry.size.coerceAtLeast(0L), entry.isDirectory, text)
    }
    out.sortedWith(compareBy<ApkEntryInfo> { !it.isDirectory }.thenBy { it.name.lowercase() })
}

private fun readApkTextEntry(apk: File, info: ApkEntryInfo): String? {
    if (!info.isEditableText || info.size > MAX_EDITABLE_APK_ENTRY_BYTES) return null
    return ZipFile(apk).use { zip ->
        val entry = zip.getEntry(info.name) ?: return null
        zip.getInputStream(entry).use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_EDITABLE_APK_ENTRY_BYTES) return null
                if ((0 until read).any { buffer[it] == 0.toByte() }) return null
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }
}

private fun rewriteApkEntry(
    context: Context,
    archive: File,
    entryPath: String,
    replacementBytes: ByteArray? = null,
    replacementUri: Uri? = null,
    add: Boolean = false,
    remove: Boolean = false
) {
    val target = entryPath.trim().replace('\\', '/')
    require(target.isNotBlank() && !target.startsWith('/') && target.split('/').none { it == ".." || it.isBlank() }) { "Invalid APK entry path" }
    require(!(add && remove) && (replacementBytes == null || replacementUri == null)) { "Invalid APK edit" }
    require(remove || replacementBytes != null || replacementUri != null) { "Choose replacement data" }
    require(!target.endsWith('/')) { "Choose a file entry" }
    val temp = File(archive.parentFile, ".${archive.name}.${System.currentTimeMillis()}.edit.tmp")
    var found = false
    try {
        ZipFile(archive).use { inputZip ->
            ZipOutputStream(FileOutputStream(temp).buffered()).use { outputZip ->
                val enumeration = inputZip.entries()
                while (enumeration.hasMoreElements()) {
                    val entry = enumeration.nextElement()
                    if (isApkSignatureEntry(entry.name)) continue
                    val selected = entry.name == target
                    if (selected) {
                        found = true
                        if (remove) continue
                    }
                    val outEntry = ZipEntry(entry.name).apply {
                        time = entry.time
                        entry.comment?.let { comment = it }
                        if (!selected && entry.method == ZipEntry.STORED && entry.size >= 0 && entry.crc >= 0) {
                            method = ZipEntry.STORED
                            size = entry.size
                            compressedSize = entry.compressedSize
                            crc = entry.crc
                        }
                    }
                    outputZip.putNextEntry(outEntry)
                    if (selected) {
                        when {
                            replacementBytes != null -> outputZip.write(replacementBytes)
                            replacementUri != null -> context.contentResolver.openInputStream(replacementUri)?.use { it.copyTo(outputZip, 1024 * 1024) }
                                ?: throw IOException("Cannot read replacement file")
                        }
                    } else if (!entry.isDirectory) {
                        inputZip.getInputStream(entry).use { it.copyTo(outputZip, 1024 * 1024) }
                    }
                    outputZip.closeEntry()
                }
                if (add) {
                    if (found) throw IOException("An APK entry already uses this path")
                    outputZip.putNextEntry(ZipEntry(target))
                    when {
                        replacementBytes != null -> outputZip.write(replacementBytes)
                        replacementUri != null -> context.contentResolver.openInputStream(replacementUri)?.use { it.copyTo(outputZip, 1024 * 1024) }
                            ?: throw IOException("Cannot read replacement file")
                    }
                    outputZip.closeEntry()
                    found = true
                }
            }
        }
        if (!found) throw IOException("APK entry not found")
        replaceAtomically(temp, archive)
    } catch (e: Exception) {
        temp.delete()
        throw e
    }
}

private fun isApkSignatureEntry(path: String): Boolean {
    if (!path.startsWith("META-INF/", ignoreCase = true)) return false
    val name = path.substringAfterLast('/').uppercase()
    return name == "MANIFEST.MF" || name.startsWith("SIG-") ||
        name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC")
}

private fun rewriteApkManifest(context: Context, item: FileItem, newText: String) {
    val src = File(item.path)
    val tmp = File(src.parentFile, ".${src.name}.${System.currentTimeMillis()}.nira.tmp")
    try {
        FileInputStream(src).use { fis ->
            ZipInputStream(fis).use { zin ->
                FileOutputStream(tmp).use { fos ->
                    ZipOutputStream(fos).use { zout ->
                        var e = zin.nextEntry
                        while (e != null) {
                            if (isApkSignatureEntry(e.name)) {
                                e = zin.nextEntry
                                continue
                            }
                            val isManifest = e.name.equals("AndroidManifest.xml", ignoreCase = true)
                            val outEntry = ZipEntry(e.name)
                            outEntry.time = e.time
                            if (e.comment != null) outEntry.comment = e.comment
                            if (!isManifest && e.method == ZipEntry.STORED && e.size >= 0 && e.crc >= 0) {
                                outEntry.method = ZipEntry.STORED
                                outEntry.size = e.size
                                outEntry.compressedSize = e.compressedSize
                                outEntry.crc = e.crc
                            }
                            zout.putNextEntry(outEntry)
                            if (isManifest) {
                                zout.write(aXMLEncoder().encode(newText))
                            } else {
                                zin.copyTo(zout)
                            }
                            zout.closeEntry()
                            e = zin.nextEntry
                        }
                    }
                }
            }
        }
        replaceAtomically(tmp, src)
    } catch (e: Exception) {
        tmp.delete()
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
    backup.delete()
    if (!target.renameTo(backup)) throw IOException("Cannot replace original APK")
    if (!temp.renameTo(target)) {
        backup.renameTo(target)
        throw IOException("Rename failed")
    }
    backup.delete()
}

fun signApk(context: Context, item: FileItem, keyFile: Uri? = null, password: String = ""): File {
    val src = File(item.path)
    val out = File(src.parentFile, src.nameWithoutExtension + "_signed.apk")
    val (priv, certs) = if (keyFile == null) getOrCreateSigningKey(context) else loadSigningKey(context, keyFile, password)
    val signerConfig = ApkSigner.SignerConfig.Builder("nira", priv, certs).build()
    val builder = ApkSigner.Builder(listOf(signerConfig))
        .setInputApk(src)
        .setOutputApk(out)
    builder.build().sign()
    return out
}

private fun loadSigningKey(context: Context, uri: Uri, password: String): Pair<PrivateKey, List<X509Certificate>> {
    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            require(total <= 8 * 1024 * 1024) { "Signing key file is too large" }
            output.write(buffer, 0, read)
        }
        output.toByteArray()
    } ?: error("Cannot read signing key")
    val storePassword = password.toCharArray()
    val store = runCatching { KeyStore.getInstance("PKCS12").apply { load(bytes.inputStream(), storePassword) } }
        .recoverCatching { KeyStore.getInstance("JKS").apply { load(bytes.inputStream(), storePassword) } }
        .getOrElse { throw IllegalArgumentException("Cannot open key file. Check the file and password.", it) }
    val alias = store.aliases().toList().firstOrNull { store.isKeyEntry(it) }
        ?: error("No private key found in this file")
    val entry = store.getEntry(alias, KeyStore.PasswordProtection(storePassword)) as? KeyStore.PrivateKeyEntry
        ?: error("No usable private key found")
    val chain = entry.certificateChain.mapNotNull { it as? X509Certificate }
    require(chain.isNotEmpty()) { "Signing key has no certificate" }
    return entry.privateKey to chain
}

fun getOrCreateSigningKey(context: Context): Pair<PrivateKey, List<X509Certificate>> {
    val ks = KeyStore.getInstance("AndroidKeyStore")
    ks.load(null)
    val alias = "nira_apk_signer"
    if (!ks.containsAlias(alias)) {
        val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            .setCertificateSubject(X500Principal("CN=Nira Explorer"))
            .setCertificateSerialNumber(BigInteger.valueOf(1))
            .setCertificateNotBefore(Date())
            .setCertificateNotAfter(Date(System.currentTimeMillis() + 30L * 365 * 24 * 60 * 60 * 1000))
            .setKeySize(2048)
            .build()
        kpg.initialize(spec)
        kpg.generateKeyPair()
    }
    val entry = ks.getEntry(alias, null) as KeyStore.PrivateKeyEntry
    return entry.privateKey to entry.certificateChain.map { it as X509Certificate }
}
