package com.nira.explorer.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.graphics.drawable.toBitmap
import com.nira.explorer.data.RootShell
import com.nira.explorer.ui.components.NiraMenu
import com.nira.explorer.ui.components.NiraMenuDivider
import com.nira.explorer.ui.components.NiraMenuHeader
import com.nira.explorer.ui.components.NiraMenuItem
import com.nira.explorer.ui.components.SelectionCircle
import com.nira.explorer.ui.icons.CoolIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class InstalledApp(
    val info: ApplicationInfo,
    val label: String,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val size: Long,
    val isSystem: Boolean,
    val installedAt: Long,
    val updatedAt: Long,
    val splitCount: Int
)

private fun scanInstalledApps(pm: PackageManager): List<InstalledApp> {
    return pm.getInstalledApplications(PackageManager.GET_META_DATA)
        .map { info ->
            val pkg = runCatching { pm.getPackageInfo(info.packageName, 0) }.getOrNull()
            InstalledApp(
                info = info,
                label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(info.packageName),
                packageName = info.packageName,
                versionName = pkg?.versionName,
                versionCode = pkg?.let { PackageInfoCompat.getLongVersionCode(it) } ?: 0L,
                size = runCatching { File(info.sourceDir).length() }.getOrDefault(0L),
                isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                installedAt = pkg?.firstInstallTime ?: 0L,
                updatedAt = pkg?.lastUpdateTime ?: 0L,
                splitCount = info.splitSourceDirs?.size ?: 0
            )
        }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

@Composable
fun InstalledAppsDialog(
    currentPath: String,
    onDismiss: () -> Unit,
    onExported: () -> Unit = {}
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val scope = rememberCoroutineScope()

    var showSystem by remember { mutableStateOf(false) }
    var batchMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var detail by remember { mutableStateOf<InstalledApp?>(null) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) { runCatching { scanInstalledApps(pm) } }
        result
            .onSuccess { apps = it }
            .onFailure { error = it.message ?: "The package manager did not respond" }
        loading = false
    }

    val pool = remember(apps, showSystem) { apps.filter { showSystem || !it.isSystem } }
    val visible = remember(pool, query) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            pool
        } else {
            pool.filter {
                it.label.contains(needle, ignoreCase = true) ||
                    it.packageName.contains(needle, ignoreCase = true)
            }
        }
    }
    val poolSize = remember(pool) { pool.sumOf { it.size } }
    val userCount = remember(apps) { apps.count { !it.isSystem } }
    val systemCount = remember(apps) { apps.count { it.isSystem } }

    fun toggleSelection(packageName: String) {
        selected = if (packageName in selected) selected - packageName else selected + packageName
    }

    fun launchApp(app: InstalledApp) {
        val intent = pm.getLaunchIntentForPackage(app.packageName)
        if (intent == null) {
            Toast.makeText(context, "No launchable activity", Toast.LENGTH_SHORT).show()
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { Toast.makeText(context, "Could not open ${app.label}", Toast.LENGTH_SHORT).show() }
    }

    fun uninstall(app: InstalledApp) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { Toast.makeText(context, "No uninstall handler", Toast.LENGTH_SHORT).show() }
    }

    fun exportBaseApk(app: InstalledApp) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val safeLabel = File(app.label).name.ifBlank { app.packageName }
                    val dest = File(currentPath, "$safeLabel.apk")
                    File(app.info.sourceDir).copyTo(dest, overwrite = true)
                    dest.name
                }
            }
            result
                .onSuccess {
                    onExported()
                    Toast.makeText(context, "Exported $it", Toast.LENGTH_SHORT).show()
                }
                .onFailure { Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_SHORT).show() }
        }
    }

    fun exportSplitApks(app: InstalledApp) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(currentPath, app.packageName).apply { mkdirs() }
                    val sources = listOf(app.info.sourceDir) + app.info.splitSourceDirs.orEmpty()
                    sources.forEach { source ->
                        val src = File(source)
                        src.copyTo(File(dir, src.name), overwrite = true)
                    }
                    sources.size
                }
            }
            result
                .onSuccess {
                    onExported()
                    Toast.makeText(context, "Exported $it APK files", Toast.LENGTH_SHORT).show()
                }
                .onFailure { Toast.makeText(context, "Export failed: ${it.message}", Toast.LENGTH_SHORT).show() }
        }
    }

    fun freeze(app: InstalledApp) {
        scope.launch {
            val frozen = withContext(Dispatchers.IO) {
                RootShell.isAvailable() && RootShell.disablePackage(app.packageName)
            }
            Toast.makeText(
                context,
                if (frozen) "Frozen ${app.label}" else "Root access required",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxHeight(0.92f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            CoolIcons.Android,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Installed apps", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (loading) "Reading the package list"
                            else "${pool.size} apps · ${formatBytes(poolSize)} on disk",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AppsIconBubble(
                        icon = CoolIcons.CheckCircle,
                        description = if (batchMode) "Done selecting" else "Select apps",
                        tint = if (batchMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        background = if (batchMode) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        onClick = {
                            batchMode = !batchMode
                            selected = emptySet()
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    AppsIconBubble(
                        icon = CoolIcons.Close,
                        description = "Close",
                        onClick = onDismiss
                    )
                }

                Spacer(Modifier.height(14.dp))
                AppsSearchField(query, { query = it })
                Spacer(Modifier.height(10.dp))

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        .padding(3.dp)
                ) {
                    AppsSegment("User", userCount, !showSystem) {
                        showSystem = false
                        selected = emptySet()
                    }
                    AppsSegment("System", systemCount, showSystem) {
                        showSystem = true
                        selected = emptySet()
                    }
                }

                if (batchMode) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (selected.isEmpty()) "Tap apps to select them"
                            else "${selected.size} selected",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected.isNotEmpty()) {
                            RoundedButton(
                                onClick = {
                                    selected.forEach { packageName ->
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                    selected = emptySet()
                                },
                                shape = RoundedCornerShape(11.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Uninstall", fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                when {
                    loading -> AppsSkeleton(Modifier.weight(1f).fillMaxWidth())
                    error != null -> AppsErrorState(error!!, Modifier.weight(1f).fillMaxWidth()) {
                        reloadKey++
                    }
                    visible.isEmpty() -> AppsEmptyState(query, showSystem, Modifier.weight(1f).fillMaxWidth())
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(visible, key = { it.packageName }) { app ->
                            AppsRow(
                                app = app,
                                selected = app.packageName in selected,
                                batchMode = batchMode,
                                onOpen = { detail = app },
                                onToggle = { toggleSelection(app.packageName) },
                                onLaunch = { launchApp(app) },
                                onExport = { exportBaseApk(app) },
                                onExportSplits = { exportSplitApks(app) },
                                onFreeze = { freeze(app) },
                                onUninstall = { uninstall(app) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Exports are written to ${File(currentPath).name.ifBlank { "this folder" }}.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    detail?.let { app ->
        InstalledAppDetailDialog(
            app = app,
            onDismiss = { detail = null },
            onExport = {
                exportBaseApk(app)
                detail = null
            },
            onUninstall = {
                uninstall(app)
                detail = null
            }
        )
    }
}

@Composable
private fun AppsIconBubble(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    background: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun AppsSearchField(value: String, onValueChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            CoolIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(9.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    "Search apps or packages",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    CoolIcons.Close,
                    contentDescription = "Clear search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun RowScope.AppsSegment(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        label = "apps-segment-fill"
    )
    Row(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(11.dp))
            .background(fill)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        Text(
            count.toString(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun AppsRow(
    app: InstalledApp,
    selected: Boolean,
    batchMode: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onLaunch: () -> Unit,
    onExport: () -> Unit,
    onExportSplits: () -> Unit,
    onFreeze: () -> Unit,
    onUninstall: () -> Unit
) {
    var menuOpen by remember(app.packageName) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
        },
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    if (batchMode) onToggle() else onOpen()
                }
                .padding(start = 10.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (batchMode) {
                SelectionCircle(selected = selected, onClick = onToggle, size = 22.dp)
                Spacer(Modifier.width(10.dp))
            }
            AppIcon(app, size = 44)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isSystem) {
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "SYSTEM",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.9f)
                        )
                    }
                }
                Text(
                    app.packageName,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${app.versionName?.takeIf { it.isNotBlank() } ?: "Unknown version"}  ·  ${formatBytes(app.size)}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                AppsIconBubble(
                    icon = CoolIcons.MoreVert,
                    description = "${app.label} actions",
                    background = Color.Transparent,
                    onClick = { menuOpen = true }
                )
                NiraMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    NiraMenuHeader(app.label, maxLines = 2)
                    NiraMenuItem("Open", icon = CoolIcons.Smartphone) {
                        menuOpen = false
                        onLaunch()
                    }
                    NiraMenuItem("Details", icon = CoolIcons.Info) {
                        menuOpen = false
                        onOpen()
                    }
                    NiraMenuDivider()
                    NiraMenuItem("Export APK", icon = CoolIcons.InsertDriveFile) {
                        menuOpen = false
                        onExport()
                    }
                    NiraMenuItem(
                        "Export split APKs",
                        icon = CoolIcons.FolderZip,
                        enabled = app.splitCount > 0
                    ) {
                        menuOpen = false
                        onExportSplits()
                    }
                    NiraMenuDivider()
                    NiraMenuItem("Freeze with root", icon = CoolIcons.EyeOff) {
                        menuOpen = false
                        onFreeze()
                    }
                    NiraMenuItem(
                        "Uninstall",
                        icon = CoolIcons.DeleteOutline,
                        destructive = true
                    ) {
                        menuOpen = false
                        onUninstall()
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(app: InstalledApp, size: Int) {
    val context = LocalContext.current
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                app.info.loadIcon(context.packageManager).toBitmap(96, 96).asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.3f).dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape((size * 0.3f).dp))
            )
        } else {
            Icon(
                CoolIcons.Android,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size((size * 0.5f).dp)
            )
        }
    }
}

@Composable
private fun AppsSkeleton(modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val soft = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    Column(
        modifier = modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(6) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(soft)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(bar))
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.fillMaxWidth(0.45f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(bar))
                    Box(Modifier.fillMaxWidth(0.32f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(bar.copy(alpha = 0.6f)))
                    Box(Modifier.fillMaxWidth(0.25f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(bar.copy(alpha = 0.45f)))
                }
            }
        }
    }
}

@Composable
private fun AppsEmptyState(query: String, showSystem: Boolean, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Box(
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (query.isBlank()) CoolIcons.Android else CoolIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (query.isBlank()) "No ${if (showSystem) "" else "user "}apps here" else "Nothing matches \u201C$query\u201D",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (query.isBlank()) {
                    "Switch tabs or search for a package name."
                } else {
                    "Try a different name, or clear the search."
                },
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AppsErrorState(message: String, modifier: Modifier = Modifier, onRetry: () -> Unit) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Box(
                Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    CoolIcons.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("Could not read apps", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                message,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            RoundedButton(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                Text("Try again", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun InstalledAppDetailDialog(
    app: InstalledApp,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onUninstall: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager
    var permissions by remember(app.packageName) { mutableStateOf<List<String>>(emptyList()) }
    var permissionsLoading by remember(app.packageName) { mutableStateOf(true) }

    LaunchedEffect(app.packageName) {
        permissionsLoading = true
        val info = withContext(Dispatchers.IO) {
            runCatching {
                pm.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            }.getOrNull()
        }
        permissions = info?.requestedPermissions?.toList().orEmpty()
        permissionsLoading = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, size = 56)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            app.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            app.packageName,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    AppsIconBubble(CoolIcons.Close, "Close", onDismiss)
                }

                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailStat(
                        "Version",
                        "${app.versionName?.takeIf { it.isNotBlank() } ?: "Unknown"} (${app.versionCode})",
                        Modifier.weight(1f)
                    )
                    DetailStat("Size", formatBytes(app.size), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailStat("Installed", formatDate(app.installedAt).ifBlank { "Unknown" }, Modifier.weight(1f))
                    DetailStat("Updated", formatDate(app.updatedAt).ifBlank { "Unknown" }, Modifier.weight(1f))
                }

                Spacer(Modifier.height(14.dp))
                SectionLabel("APK path")
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(start = 12.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        app.info.sourceDir,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    AppsIconBubble(
                        icon = CoolIcons.Clipboard,
                        description = "Copy APK path",
                        background = MaterialTheme.colorScheme.surface,
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("APK path", app.info.sourceDir))
                            Toast.makeText(context, "Path copied", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Permissions")
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (permissionsLoading) "…" else permissions.size.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    when {
                        permissionsLoading -> repeat(3) {
                            Box(
                                Modifier
                                    .padding(vertical = 4.dp)
                                    .fillMaxWidth(if (it == 2) 0.5f else 0.75f)
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                        }
                        permissions.isEmpty() -> Text(
                            "None requested",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                        else -> permissions.forEach { permission ->
                            Row(
                                Modifier.padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    permission,
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoundedButton(
                        onClick = onUninstall,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Uninstall", fontSize = 12.sp)
                    }
                    RoundedButton(
                        onClick = onExport,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Export APK", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                RoundedTextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Close", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DetailStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                label.uppercase(Locale.getDefault()),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(3.dp))
            Text(
                value,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(Locale.getDefault()),
        fontSize = 9.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.primary
    )
}
