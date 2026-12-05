@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.nira.explorer.ui

import com.nira.explorer.ui.icons.CoolIcons
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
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
import java.util.zip.ZipOutputStream
import javax.security.auth.x500.X500Principal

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
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(item.path) {
        withContext(Dispatchers.IO) {
            try {
                val p = APKParser()
                p.parse(item.path, context)
                parser = p
                val m = p.getManifestAsString() ?: ""
                manifest = m
                editedManifest = m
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoundedButton(onClick = {
                                signing = true
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        try {
                                            val out = signApk(context, item)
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
                                val f = File(item.path)
                                installApk(context, f)
                            }) { Text("Install") }
                        }
                    }
                } else {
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
                                            rewriteApkManifest(context, item, editedManifest)
                                            withContext(Dispatchers.Main) { message = "Manifest saved" }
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
                }

                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(110.dp))
        Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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

fun signApk(context: Context, item: FileItem): File {
    val src = File(item.path)
    val out = File(src.parentFile, src.nameWithoutExtension + "_signed.apk")
    val (priv, certs) = getOrCreateSigningKey(context)
    val signerConfig = ApkSigner.SignerConfig.Builder("nira", priv, certs).build()
    val builder = ApkSigner.Builder(listOf(signerConfig))
        .setInputApk(src)
        .setOutputApk(out)
    builder.build().sign()
    return out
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

private fun shareableFile(context: Context, file: File): File {
    val cache = context.cacheDir
    val files = context.filesDir
    if (file.absolutePath.startsWith(cache.absolutePath) || file.absolutePath.startsWith(files.absolutePath)) return file
    val shareDir = File(cache, "share").apply { mkdirs() }
    val dest = File(shareDir, file.name)
    if (!dest.exists() || dest.length() != file.length()) {
        runCatching { file.copyTo(dest, overwrite = true) }
    }
    return if (dest.exists()) dest else file
}

private fun installApk(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareableFile(context, file))
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
    }
    context.startActivity(intent)
}
