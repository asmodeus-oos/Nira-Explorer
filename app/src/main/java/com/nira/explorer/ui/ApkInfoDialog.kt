package com.nira.explorer.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nira.explorer.data.model.FileItem
import com.nira.explorer.ui.icons.CoolIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Composable
fun ApkInfoDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onInstall: (Context) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var packageName by remember { mutableStateOf("") }
    var versionName by remember { mutableStateOf("") }
    var versionCode by remember { mutableStateOf(0) }
    var minSdk by remember { mutableStateOf(0) }
    var targetSdk by remember { mutableStateOf(0) }
    var appName by remember { mutableStateOf(item.name) }
    var permissions by remember { mutableStateOf<List<String>>(emptyList()) }
    var signature by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var installState by remember { mutableStateOf(0) } // 0 idle, 1 success, 2 fail
    var showPermissions by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var installDetail by remember { mutableStateOf("") }
    var customSigner by remember { mutableStateOf(false) }
    var signerUri by remember { mutableStateOf<Uri?>(null) }
    var signerPassword by remember { mutableStateOf("") }
    var signing by remember { mutableStateOf(false) }
    val signerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { signerUri = it }

    LaunchedEffect(item.path) {
        withContext(Dispatchers.IO) {
            try {
                val pm = context.packageManager
                val info = pm.getPackageArchiveInfo(item.path, android.content.pm.PackageManager.GET_PERMISSIONS or android.content.pm.PackageManager.GET_SIGNATURES)
                if (info != null) {
                    info.applicationInfo?.let { ai ->
                        ai.sourceDir = item.path
                        ai.publicSourceDir = item.path
                        appName = pm.getApplicationLabel(ai).toString()
                    }
                    packageName = info.packageName ?: ""
                    versionName = info.versionName ?: ""
                    versionCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info).toInt()
                    minSdk = info.applicationInfo?.minSdkVersion ?: 0
                    targetSdk = info.applicationInfo?.targetSdkVersion ?: 0
                    permissions = info.requestedPermissions?.toList() ?: emptyList()
                    val sig = info.signatures?.firstOrNull()
                    signature = sig?.let {
                        val md = java.security.MessageDigest.getInstance("SHA-256")
                        md.digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) }
                    } ?: "Unsigned"
                } else {
                    message = "Could not parse APK"
                }
            } catch (e: Exception) {
                message = e.message ?: "Failed to parse"
            } finally {
                loading = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 420.dp, max = 700.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("APK info", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    androidx.compose.material3.IconButton(onClick = onDismiss) { androidx.compose.material3.Icon(CoolIcons.Close, contentDescription = "Close") }
                }
                Text(item.name, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Spacer(Modifier.height(12.dp))
                if (loading) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                        val rows = listOf(
                            "App" to appName,
                            "Package" to packageName,
                            "Version" to "$versionName ($versionCode)",
                            "Min SDK" to minSdk.toString(),
                            "Target SDK" to targetSdk.toString(),
                            "Size" to formatBytes(File(item.path).length()),
                            "Signature SHA-256" to signature
                        )
                        rows.forEach { (k, v) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Text(k, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(110.dp))
                                Text(v, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { showPermissions = !showPermissions }) {
                            Text("Permissions (${permissions.size})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            Text(if (showPermissions) "Hide" else "Show", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (showPermissions) {
                            Spacer(Modifier.height(4.dp))
                            permissions.forEach { Text("• $it", fontSize = 11.sp) }
                            if (permissions.isEmpty()) Text("None", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    Spacer(Modifier.height(12.dp))
                    if (message != null) {
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                            color = if (installState == 1) Color(0xFF2E7D32).copy(alpha = 0.15f) else MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Icon(
                                    imageVector = if (installState == 1) CoolIcons.Check else CoolIcons.Close,
                                    contentDescription = null,
                                    tint = if (installState == 1) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    message!!,
                                    fontSize = 12.sp,
                                    color = if (installState == 1) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoundedButton(onClick = {
                            installing = true
                            progress = 0f
                            installDetail = "Preparing install files…"
                            scope.launch {
                                try {
                                    val files = ApkInstaller.collectApks(context, File(item.path)) { fraction, detail ->
                                        progress = fraction
                                        installDetail = detail
                                    }
                                    if (files.isEmpty()) {
                                        installing = false
                                        installState = 2
                                        message = "No APK found in bundle"
                                        return@launch
                                    }
                                    val result = ApkInstaller.install(context, files) { p, detail ->
                                        progress = p
                                        installDetail = detail
                                    }
                                    installing = false
                                    result.onSuccess { installState = 1; message = "Installed successfully" }
                                        .onFailure { installState = 2; message = "Install failed: ${it.message}" }
                                } catch (e: Exception) {
                                    installing = false
                                    installState = 2
                                    message = "Install failed: ${e.message}"
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Install (built-in)") }
                        RoundedButton(onClick = { onEdit() }, modifier = Modifier.fillMaxWidth()) { Text("Edit manifest") }
                        RoundedButton(onClick = {
                            scope.launch(Dispatchers.IO) {
                                try {
                                    val src = File(item.path)
                                    val dest = File(src.parentFile, src.nameWithoutExtension + "_nosig.apk")
                                    ZipInputStream(FileInputStream(src)).use { zin ->
                                        ZipOutputStream(FileOutputStream(dest)).use { zout ->
                                            var e = zin.nextEntry
                                            while (e != null) {
                                                if (!e.name.startsWith("META-INF/")) {
                                                    zout.putNextEntry(ZipEntry(e.name))
                                                    zin.copyTo(zout)
                                                    zout.closeEntry()
                                                }
                                                e = zin.nextEntry
                                            }
                                        }
                                    }
                                    withContext(Dispatchers.Main) { message = "Signature removed: ${dest.name}" }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) { message = "Kill signature failed: ${e.message}" }
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Kill signature") }
                        ApkSignerPanel(
                            useKeyFile = customSigner,
                            onUseKeyFileChange = { customSigner = it },
                            keyFileUri = signerUri,
                            onChooseKeyFile = { signerPicker.launch(arrayOf("application/x-pkcs12", "application/octet-stream", "*/*")) },
                            password = signerPassword,
                            onPasswordChange = { signerPassword = it }
                        )
                        RoundedButton(onClick = {
                            signing = true
                            scope.launch(Dispatchers.IO) {
                                try {
                                    val key = if (customSigner) signerUri ?: error("Choose a signing key file") else null
                                    val out = signApk(context, item, key, signerPassword)
                                    withContext(Dispatchers.Main) { message = "Re-signed: ${out.name}" }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) { message = "Re-sign failed: ${e.message}" }
                                } finally {
                                    withContext(Dispatchers.Main) { signing = false }
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth(), enabled = !signing) { Text(if (signing) "Signing…" else "Re-sign APK") }
                        RoundedTextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Close") }
                    }
                    }
                }
            }
        }
    }

    if (installing) {
        Dialog(onDismissRequest = {}) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(progress = { progress })
                    Spacer(Modifier.height(12.dp))
                    Text("Installing... ${(progress * 100).toInt()}%", fontSize = 12.sp)
                    Text(installDetail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}
