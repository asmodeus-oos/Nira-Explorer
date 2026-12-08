@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.nira.explorer.ui

import com.nira.explorer.ui.icons.CoolIcons
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NoEncryption
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nira.explorer.data.FileRepository
import com.nira.explorer.data.model.FileItem
import com.nira.explorer.data.model.PaneState
import com.nira.explorer.data.model.SortField
import com.nira.explorer.data.model.ViewMode
import com.nira.explorer.ui.components.FileTypeBadge
import com.nira.explorer.ui.components.NiraMenu
import com.nira.explorer.ui.components.NiraMenuDivider
import com.nira.explorer.ui.components.NiraMenuHeader
import com.nira.explorer.ui.components.NiraMenuItem
import com.nira.explorer.ui.components.StorageRing
import com.nira.explorer.ui.components.visualFor
import java.io.File
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicLong

enum class FileAction { RENAME, COMPRESS, EXTRACT, SHARE, DELETE, TOGGLE_SELECT, COPY_PATH, EDIT_TEXT, VIEW_STRINGS, DEX2SMALI, DEX2JAR, APK_EDIT, CREATE_NOMEDIA, CHECKSUM, OPEN_HEX, OPEN_SQLITE, LOCK_FOLDER, ENCRYPT, DECRYPT }

@Composable
fun PaneView(
    pane: PaneState,
    active: Boolean,
    onActivate: () -> Unit,
    onOpen: (FileItem) -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onSelectAll: () -> Unit,
    onBack: () -> Unit,
    onSort: (SortField) -> Unit,
    onRefresh: () -> Unit,
    onVolumeClick: () -> Unit,
    onClearSearch: () -> Unit,
    onItemAction: (FileItem, FileAction) -> Unit,
    lockedFolders: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(26.dp)
    Surface(
        modifier = modifier
            .fillMaxSize()
            .shadow(
                elevation = if (active) 3.dp else 1.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.12f)
            )
            .clip(shape),
        onClick = onActivate,
        color = if (active) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        },
        shape = shape
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxWidth < 300.dp
            Column(Modifier.fillMaxSize()) {
                BreadcrumbRow(onBack = onBack, onRefresh = onRefresh)
                VolumeCard(pane = pane, compact = compact, onClick = onVolumeClick)
                if (pane.query.isNotBlank()) {
                    SearchStatusBar(pane = pane, onClear = onClearSearch)
                }
                if (pane.viewMode == ViewMode.LIST) {
                    ListHeader(pane = pane, compact = compact, onSort = onSort, onSelectAll = onSelectAll)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    PaneContent(
                        pane = pane,
                        compact = compact,
                        onOpen = onOpen,
                        onToggleSelect = onToggleSelect,
                        onItemAction = onItemAction,
                        lockedFolders = lockedFolders,
                        onRefresh = onRefresh
                    )
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbRow(
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(
            icon = CoolIcons.ArrowBack,
            description = "Back",
            onClick = onBack
        )
        Spacer(Modifier.weight(1f))
        IconBubble(
            icon = CoolIcons.Refresh,
            description = "Refresh",
            onClick = onRefresh
        )
    }
}

@Composable
private fun IconBubble(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(19.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FileThumbnail(item: FileItem, size: androidx.compose.ui.unit.Dp) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cacheKey = remember(item.path, item.lastModified, item.size) { thumbnailKey("${item.path}:${item.lastModified}:${item.size}") }
    var image by remember(cacheKey) { mutableStateOf(thumbnailCache.get(cacheKey)) }
    LaunchedEffect(cacheKey) {
        if (image == null && !item.isDirectory &&
            (FileRepository.isImageFile(item.name) || item.extension in setOf("pdf", "apk", "apks", "xapk"))
        ) {
            val loaded = thumbnailDecodeSemaphore.withPermit {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { decodePreview(context, item)?.asImageBitmap() }.getOrNull() }
            }
            if (loaded != null) {
                thumbnailCache.put(cacheKey, loaded)
                image = loaded
            }
        }
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) {
            Image(bitmap = image!!, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            FileTypeBadge(item, size = size)
        }
    }
}

@Composable
private fun VolumeCard(pane: PaneState, compact: Boolean, onClick: () -> Unit) {
    val internalRoot = android.os.Environment.getExternalStorageDirectory().absolutePath
    val removable = pane.volumePath != internalRoot && pane.volumePath != "/"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 4.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 40.dp)
                .clip(RoundedCornerShape(if (compact) 10.dp else 13.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (removable) CoolIcons.SdCard else CoolIcons.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(if (compact) 18.dp else 22.dp)
            )
        }
        Spacer(Modifier.width(if (compact) 7.dp else 10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pane.volumeLabel,
                    style = if (compact) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
                    fontSize = if (compact) 13.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = CoolIcons.ArrowDropDown,
                    contentDescription = "Change volume",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
            val storage = pane.storage
            Text(
                text = if (storage != null) {
                    "${formatBytes(storage.usedBytes)} / ${formatBytes(storage.totalBytes)}"
                } else {
                    "Storage unavailable"
                },
                style = MaterialTheme.typography.labelMedium,
                fontSize = if (compact) 10.sp else 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        StorageRing(
            fraction = pane.storage?.usedFraction ?: 0f,
            diameter = if (compact) 40.dp else 46.dp,
            strokeWidth = if (compact) 3.5.dp else 4.5.dp
        )
    }
}

@Composable
private fun SearchStatusBar(pane: PaneState, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (pane.searching) {
            CircularProgressIndicator(
                modifier = Modifier.size(11.dp),
                strokeWidth = 1.5.dp
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Searching ${pane.volumeLabel}…",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = "${pane.visibleItems.size} results in ${pane.volumeLabel}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (!pane.searching) {
            Text(
                text = "Clear",
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClear)
                    .padding(horizontal = 5.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun ListHeader(
    pane: PaneState,
    compact: Boolean,
    onSort: (SortField) -> Unit,
    onSelectAll: () -> Unit
) {
    val allSelected = pane.selected.isNotEmpty() && pane.selected.size == pane.visibleItems.size
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (allSelected) "Clear" else "All",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSelectAll)
                .padding(horizontal = 3.dp, vertical = 3.dp)
        )
        Spacer(Modifier.width(if (compact) 4.dp else 8.dp))
        SortLabel(
            label = "Name",
            selected = pane.sortField == SortField.NAME,
            ascending = pane.ascending,
            onClick = { onSort(SortField.NAME) },
            modifier = Modifier.weight(1f)
        )
        if (!compact) {
            SortLabel(
                label = "Size",
                selected = pane.sortField == SortField.SIZE,
                ascending = pane.ascending,
                onClick = { onSort(SortField.SIZE) }
            )
            Spacer(Modifier.width(30.dp))
        } else {
            Spacer(Modifier.width(26.dp))
        }
    }
}

@Composable
private fun SortLabel(
    label: String,
    selected: Boolean,
    ascending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        if (selected) {
            Icon(
                imageVector = if (ascending) CoolIcons.ArrowUpward else CoolIcons.ArrowDownward,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PaneContent(
    pane: PaneState,
    compact: Boolean,
    onOpen: (FileItem) -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onItemAction: (FileItem, FileAction) -> Unit,
    lockedFolders: Set<String> = emptySet(),
    onRefresh: () -> Unit
) {
    val visible = pane.visibleItems
    when {
        pane.loading && pane.items.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
        }

        pane.error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    CoolIcons.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = pane.error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                RoundedButton(onClick = onRefresh) { Text("Retry") }
            }
        }

        visible.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    CoolIcons.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(36.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (pane.query.isNotBlank()) "No matches" else "This folder is empty",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        pane.viewMode == ViewMode.LIST -> {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().pointerInput(pane.selected.isNotEmpty()) {
                    detectVerticalDragGestures { change, _ ->
                        if (pane.selected.isEmpty()) return@detectVerticalDragGestures
                        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                            change.position.y.toInt() in info.offset..(info.offset + info.size)
                        }
                        val path = info?.key as? String ?: return@detectVerticalDragGestures
                        val item = visible.firstOrNull { it.path == path } ?: return@detectVerticalDragGestures
                        if (item.path !in pane.selected) onToggleSelect(item)
                    }
                },
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
            items(visible, key = { it.path }, contentType = { if (it.isDirectory) "folder" else it.extension }) { item ->
                FileRow(
                    item = item,
                    selected = item.path in pane.selected,
                    selectionMode = pane.selected.isNotEmpty(),
                    compact = compact,
                    onClick = {
                        if (pane.selected.isNotEmpty()) onToggleSelect(item) else onOpen(item)
                    },
                    onToggleSelect = { onToggleSelect(item) },
                    onAction = { action -> onItemAction(item, action) },
                    lockedFolders = lockedFolders
                )
            }
        }
        }

        else ->             LazyVerticalGrid(
                columns = GridCells.Adaptive(if (compact) 76.dp else 100.dp),
                modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(visible, key = { it.path }, contentType = { if (it.isDirectory) "folder" else it.extension }) { item ->
                FileGridCard(
                    item = item,
                    selected = item.path in pane.selected,
                    compact = compact,
                    onClick = {
                        if (pane.selected.isNotEmpty()) onToggleSelect(item) else onOpen(item)
                    },
                                         onLongClick = { onToggleSelect(item) }
                )
            }
        }
    }
}

@Composable
private fun FileRow(
    item: FileItem,
    selected: Boolean,
    selectionMode: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onAction: (FileAction) -> Unit,
    lockedFolders: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    val hapticView = LocalView.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent
            )
            .combinedClickable(onClick = onClick, onLongClick = { hapticView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); onToggleSelect() })
            .padding(horizontal = if (compact) 4.dp else 10.dp, vertical = if (compact) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileThumbnail(item, if (compact) 30.dp else 36.dp)
        Spacer(Modifier.width(if (compact) 5.dp else 9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (item.isDirectory) {
                    item.childCount?.let { formatCount(it) } ?: ""
                } else {
                    formatBytes(item.size)
                },
                fontSize = if (compact) 9.sp else 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!compact) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = formatDate(item.lastModified),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1
            )
            Spacer(Modifier.width(2.dp))
        }
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(if (compact) 24.dp else 30.dp)
            ) {
                Icon(
                    CoolIcons.MoreVert,
                    contentDescription = "More",
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NiraMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                NiraMenuHeader(item.name, maxLines = 3)
                NiraMenuItem(
                    label = "Copy path",
                    icon = CoolIcons.Clipboard,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.COPY_PATH)
                    }
                )
                NiraMenuItem(
                    label = "Rename",
                    icon = CoolIcons.Edit,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.RENAME)
                    }
                )
                NiraMenuItem(
                    label = "Compress",
                    icon = CoolIcons.FolderZip,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.COMPRESS)
                    }
                )
                if (com.nira.explorer.data.FileRepository.isTextFile(item.name)) {
                    NiraMenuItem(
                        label = "Edit text",
                        icon = CoolIcons.Edit,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.EDIT_TEXT)
                        }
                    )
                }
                NiraMenuItem(
                    label = "Open in hex editor",
                    icon = CoolIcons.Code,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.OPEN_HEX)
                    }
                )
                if (item.name.lowercase().endsWith(".db") || item.name.lowercase().endsWith(".sqlite") || item.name.lowercase().endsWith(".sqlite3")) {
                    NiraMenuItem(
                        label = "Open in SQLite viewer",
                        icon = CoolIcons.Storage,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.OPEN_SQLITE)
                        }
                    )
                }
                if (com.nira.explorer.data.FileRepository.isDexOrArsc(item.name)) {
                    NiraMenuItem(
                        label = "View strings",
                        icon = CoolIcons.Search,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.VIEW_STRINGS)
                        }
                    )
                    NiraMenuItem(
                        label = "Dex to Smali",
                        icon = CoolIcons.Code,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.DEX2SMALI)
                        }
                    )
                    NiraMenuItem(
                        label = "Dex to Jar",
                        icon = CoolIcons.FolderZip,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.DEX2JAR)
                        }
                    )
                }
                if (item.name.lowercase().endsWith(".apk")) {
                    NiraMenuItem(
                        label = "Edit APK",
                        icon = CoolIcons.Android,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.APK_EDIT)
                        }
                    )
                }
                if (!item.isDirectory) {
                    NiraMenuItem(
                        label = "Checksums",
                        icon = CoolIcons.Description,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.CHECKSUM)
                        }
                    )
                }
                if (item.isDirectory) {
                    NiraMenuItem(
                        label = "Create .nomedia",
                        icon = CoolIcons.InsertDriveFile,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.CREATE_NOMEDIA)
                        }
                    )
                    NiraMenuItem(
                        label = if (item.path in lockedFolders) "Unlock folder" else "Lock folder",
                        icon = Icons.Filled.Lock,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.LOCK_FOLDER)
                        }
                    )
                }
                NiraMenuItem(
                    label = "Encrypt",
                    icon = Icons.Filled.EnhancedEncryption,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.ENCRYPT)
                    }
                )
                NiraMenuItem(
                    label = "Decrypt",
                    icon = Icons.Filled.LockOpen,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.DECRYPT)
                    }
                )
                if (FileRepository.isArchive(item.name)) {
                    NiraMenuItem(
                        label = "Extract",
                        icon = CoolIcons.FolderZip,
                        onClick = {
                            menuOpen = false
                            onAction(FileAction.EXTRACT)
                        }
                    )
                }
                NiraMenuItem(
                    label = "Share",
                    icon = CoolIcons.Share,
                    enabled = !item.isDirectory,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.SHARE)
                    }
                )
                NiraMenuItem(
                    label = if (selectionMode) "Deselect" else "Select",
                    icon = CoolIcons.CheckCircle,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.TOGGLE_SELECT)
                    }
                )
                NiraMenuDivider()
                NiraMenuItem(
                    label = "Delete",
                    icon = CoolIcons.DeleteOutline,
                    destructive = true,
                    onClick = {
                        menuOpen = false
                        onAction(FileAction.DELETE)
                    }
                )
            }
        }
    }
}

// Count-based LRU; each entry is already downsampled to ~120 px.
private val thumbnailCache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(128)
private val thumbnailDecodeSemaphore = Semaphore(2)
private val lastThumbPruneAt = AtomicLong(0L)

fun clearThumbnailCache() { thumbnailCache.evictAll() }

private fun thumbnailKey(path: String): String =
    java.security.MessageDigest.getInstance("SHA-256")
        .digest(path.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/** Decodes a bitmap at a reduced sample size instead of loading the full-size image. */
private fun decodeSampledThumbnail(path: String, reqSize: Int): android.graphics.Bitmap? {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    val maxDimension = maxOf(bounds.outWidth, bounds.outHeight)
    while (maxDimension / (sample * 2) >= reqSize) {
        sample *= 2
    }
    val opts = android.graphics.BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
    return android.graphics.BitmapFactory.decodeFile(path, opts)
}

private fun decodePreview(context: android.content.Context, item: FileItem): android.graphics.Bitmap? {
    if (FileRepository.isImageFile(item.name)) return decodeSampledThumbnail(item.path, 240)
    if (item.extension in setOf("apk", "apks", "xapk")) {
        val info = context.packageManager.getPackageArchiveInfo(item.path, 0) ?: return null
        info.applicationInfo?.apply {
            sourceDir = item.path
            publicSourceDir = item.path
        }
        return info.applicationInfo?.loadIcon(context.packageManager)?.toBitmap(240, 240)
    }
    if (item.extension == "pdf") {
        val descriptor = android.os.ParcelFileDescriptor.open(File(item.path), android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        return descriptor.use { pfd ->
            android.graphics.pdf.PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 0) return null
                renderer.openPage(0).use { page ->
                    val scale = minOf(240f / page.width, 240f / page.height)
                    val width = (page.width * scale).toInt().coerceAtLeast(1)
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.RGB_565).also {
                        it.eraseColor(android.graphics.Color.WHITE)
                        page.render(it, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    }
    return null
}

private fun pruneThumbnailDir(dir: java.io.File) {
    val now = android.os.SystemClock.elapsedRealtime()
    val last = lastThumbPruneAt.get()
    if (now - last < 10 * 60 * 1000L || !lastThumbPruneAt.compareAndSet(last, now)) return
    val files = dir.listFiles() ?: return
    if (files.size <= 400) return
    files.sortedBy { it.lastModified() }.take(files.size - 400).forEach { it.delete() }
}

@Composable
private fun FileGridCard(
    item: FileItem,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val scale = if (selected) 0.97f else 1f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(if (compact) 5.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (compact) 1.1f else 1.25f),
            contentAlignment = Alignment.Center
        ) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val thumbDir = remember { java.io.File(context.cacheDir, "thumbs") }
            val cacheKey = remember(item.path, item.lastModified, item.size) { thumbnailKey("${item.path}:${item.lastModified}:${item.size}") }
            val thumbFile = remember(cacheKey) { java.io.File(thumbDir, cacheKey + ".png") }
            var thumb by remember(cacheKey) { mutableStateOf(thumbnailCache.get(cacheKey)) }
            LaunchedEffect(cacheKey) {
                if (thumb == null && !item.isDirectory && (FileRepository.isImageFile(item.name) || item.extension in setOf("pdf", "apk", "apks", "xapk"))) {
                    val loaded = thumbnailDecodeSemaphore.withPermit {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                val diskThumb = if (thumbFile.exists()) decodeSampledThumbnail(thumbFile.absolutePath, 120) else null
                                val scaled = diskThumb ?: run {
                                    val sampled = decodePreview(context, item) ?: return@runCatching null
                                    val result = if (sampled.width > 120 || sampled.height > 120) {
                                        val ratio = minOf(120f / sampled.width, 120f / sampled.height)
                                        android.graphics.Bitmap.createScaledBitmap(
                                            sampled,
                                            (sampled.width * ratio).toInt().coerceAtLeast(1),
                                            (sampled.height * ratio).toInt().coerceAtLeast(1),
                                            true
                                        )
                                    } else sampled
                                    if (result !== sampled) sampled.recycle()
                                    result
                                }
                                if (diskThumb == null) {
                                    runCatching {
                                        thumbFile.parentFile?.mkdirs()
                                        pruneThumbnailDir(thumbFile.parentFile ?: thumbDir)
                                        java.io.FileOutputStream(thumbFile).use { out ->
                                            scaled.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, out)
                                        }
                                    }
                                }
                                scaled.asImageBitmap()
                            }.getOrNull()
                        }
                    }
                    if (loaded != null) {
                        thumbnailCache.put(cacheKey, loaded)
                        thumb = loaded
                    }
                }
            }
            if (thumb != null) {
                Image(bitmap = thumb!!, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                FileTypeBadge(item, size = if (compact) 36.dp else 46.dp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.name,
            fontSize = if (compact) 10.sp else 12.sp,
            lineHeight = if (compact) 13.sp else 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (item.isDirectory) (item.childCount?.let { formatCount(it) } ?: "") else formatBytes(item.size),
            fontSize = if (compact) 9.sp else 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
