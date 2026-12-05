@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.nira.explorer.ui

import com.nira.explorer.ui.icons.CoolIcons
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.graphics.BitmapFactory
import android.content.IntentFilter
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nira.explorer.data.BinEntry
import com.nira.explorer.data.ConflictPolicy
import com.nira.explorer.data.OperationType
import com.nira.explorer.data.OperationUi
import com.nira.explorer.data.StorageAccess
import com.nira.explorer.data.FileRepository
import com.nira.explorer.data.model.FileItem
import com.nira.explorer.data.model.PaneState
import com.nira.explorer.data.model.SearchOptions
import com.nira.explorer.data.model.SizeFilter
import com.nira.explorer.data.model.TimeFilter
import com.nira.explorer.data.model.ViewMode
import com.nira.explorer.data.model.Volume
import com.nira.explorer.ui.components.ActionSpec
import com.nira.explorer.ui.components.BottomActionBar
import com.nira.explorer.ui.components.FileTypeBadge
import com.nira.explorer.ui.components.NiraMenu
import com.nira.explorer.ui.components.NiraMenuDivider
import com.nira.explorer.ui.components.NiraMenuHeader
import com.nira.explorer.ui.components.NiraMenuItem
import com.nira.explorer.ui.components.NiraMenuToggle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ExplorerScreen(
    viewModel: ExplorerViewModel = hiltViewModel(),
    preferences: com.nira.explorer.data.AppPreferences,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    onToggleTheme: () -> Unit,
    onToggleDynamic: () -> Unit
) {
    val panes by viewModel.panes.collectAsStateWithLifecycle()
    val active by viewModel.activePane.collectAsStateWithLifecycle()
    val splitRatio by viewModel.splitRatio.collectAsStateWithLifecycle()
    val dualPane by viewModel.dualPane.collectAsStateWithLifecycle()
    val isIndexing by viewModel.isIndexing.collectAsStateWithLifecycle()
    val operations by viewModel.operationList.collectAsStateWithLifecycle()
    val actionBarVisible by viewModel.actionBarVisible.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    DisposableEffect(context) {
        val callbacks = object : android.content.ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
                    clearThumbnailCache()
                }
            }
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {}
            override fun onLowMemory() { clearThumbnailCache() }
        }
        context.registerComponentCallbacks(callbacks)
        onDispose { context.unregisterComponentCallbacks(callbacks) }
    }
    val pendingTransfer by viewModel.pendingTransfer.collectAsStateWithLifecycle()
    val binEntries by viewModel.binEntries.collectAsStateWithLifecycle()
    val drawerEnabled by viewModel.drawerEnabled.collectAsStateWithLifecycle()
    val menuEnabled by viewModel.menuEnabled.collectAsStateWithLifecycle()
    val volumes by viewModel.volumes.collectAsStateWithLifecycle()
    val dexConversion by viewModel.dexConversion.collectAsStateWithLifecycle()
    val deleteProgress by viewModel.deleteProgress.collectAsStateWithLifecycle()
    val clipboard by viewModel.clipboard.collectAsStateWithLifecycle()
    val showHidden by viewModel.showHidden.collectAsStateWithLifecycle()
    val recycleBinEnabled by viewModel.recycleBinEnabled.collectAsStateWithLifecycle()
    val rootEnabled by viewModel.rootEnabled.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()

    val snackbarHost = remember { SnackbarHostState() }
    var unlocked by remember { mutableStateOf(!preferences.appLockEnabled) }
    val authenticate: () -> Unit = {
        if (preferences.appLockEnabled) {
            val activity = context as? FragmentActivity
            if (activity != null) {
                val executor = ContextCompat.getMainExecutor(context)
                val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true }
                })
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock Nira Explorer")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                    .build()
                prompt.authenticate(info)
            }
        } else unlocked = true
    }
    LaunchedEffect(preferences.appLockEnabled) { if (preferences.appLockEnabled && !unlocked) authenticate() }
    if (preferences.appLockEnabled && !unlocked) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("App locked", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                RoundedButton(onClick = authenticate) { Text("Unlock") }
            }
        }
        return
    }
    val safPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.addSafTree(uri)
        }
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var searchScope by remember { mutableStateOf<Boolean?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showOperations by remember { mutableStateOf(false) }
    var createTarget by remember { mutableStateOf<Int?>(null) }
    var renameTarget by remember { mutableStateOf<Pair<Int, FileItem>?>(null) }
    var compressTarget by remember { mutableStateOf<Pair<Int, List<FileItem>>?>(null) }
    var extractTarget by remember { mutableStateOf<Pair<Int, List<FileItem>>?>(null) }
    var archiveViewTarget by remember { mutableStateOf<FileItem?>(null) }
    var textEditorTarget by remember { mutableStateOf<FileItem?>(null) }
    var checksumTarget by remember { mutableStateOf<FileItem?>(null) }
    var compareTarget by remember { mutableStateOf<Pair<FileItem, FileItem>?>(null) }
    var imageViewerItems by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var imageViewerIndex by remember { mutableStateOf(0) }
    var vectorViewerTarget by remember { mutableStateOf<FileItem?>(null) }
    var videoPreviewTarget by remember { mutableStateOf<FileItem?>(null) }
    var folderLockTarget by remember { mutableStateOf<FileItem?>(null) }
    var encryptTarget by remember { mutableStateOf<FileItem?>(null) }
    var decryptTarget by remember { mutableStateOf<FileItem?>(null) }
    var securityPassword by remember { mutableStateOf("") }
    var folderPinInput by remember { mutableStateOf("") }
    var folderPinError by remember { mutableStateOf("") }
    var audioPreviewTarget by remember { mutableStateOf<FileItem?>(null) }
    var unsupportedFileTarget by remember { mutableStateOf<FileItem?>(null) }
    var dexBrowserTarget by remember { mutableStateOf<FileItem?>(null) }
         var apkEditorTarget by remember { mutableStateOf<FileItem?>(null) }
     var apkInfoTarget by remember { mutableStateOf<FileItem?>(null) }
    var hexEditorTarget by remember { mutableStateOf<FileItem?>(null) }
    var sqliteViewerTarget by remember { mutableStateOf<FileItem?>(null) }
    var dexStringsTarget by remember { mutableStateOf<FileItem?>(null) }
    var archiveTextEntry by remember { mutableStateOf<Pair<FileItem, String>?>(null) }
    var deleteTarget by remember { mutableStateOf<Pair<Int, List<FileItem>>?>(null) }
    var volumePickerTarget by remember { mutableStateOf<Int?>(null) }
    var showBin by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showInstalledApps by remember { mutableStateOf(false) }
    var showRootToolkit by remember { mutableStateOf(false) }
    var showNetwork by remember { mutableStateOf(false) }
    var showStorage by remember { mutableStateOf(false) }
    var showSecurity by remember { mutableStateOf(false) }
    var showPolish by remember { mutableStateOf(false) }

    var hasStorageAccess by remember { mutableStateOf(StorageAccess.hasAllFilesAccess()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = StorageAccess.hasAllFilesAccess()
                if (granted != hasStorageAccess) {
                    hasStorageAccess = granted
                    viewModel.refreshIfPermitted()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep the volume list fresh when a USB-OTG drive is plugged in or removed.
    DisposableEffect(context) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addDataScheme("file")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                viewModel.refreshVolumes()
                viewModel.refresh(0)
                viewModel.refresh(1)
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Message -> snackbarHost.showSnackbar(event.text)
                is UiEvent.OpenFile -> {
                    runCatching { openExternally(context, event.item) }
                        .onFailure { snackbarHost.showSnackbar("No app can open ${event.item.name}") }
                }
                is UiEvent.Recycled -> {
                    val result = snackbarHost.showSnackbar(
                        message = "${event.count} item(s) moved to Recycle Bin",
                        actionLabel = "Restore",
                        withDismissAction = true,
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreFromBin(event.ids)
                    }
                }
            }
        }
    }

    val copyPath: (FileItem) -> Unit = { item ->
        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager.setPrimaryClip(ClipData.newPlainText("Path", item.path))
        scope.launch { snackbarHost.showSnackbar("Path copied") }
    }

    val shareItems: (List<FileItem>) -> Unit = { items ->
        if (items.none { !it.isDirectory }) {
            scope.launch { snackbarHost.showSnackbar("Folders can't be shared directly") }
        } else {
            runCatching { shareFiles(context, items) }
                .onFailure { scope.launch { snackbarHost.showSnackbar("Could not share these files") } }
        }
    }

    LaunchedEffect(drawerEnabled) {
        if (!drawerEnabled) drawerState.close()
    }

    val menuOptions = MenuOptionState(
        dualPane = dualPane,
        actionBarVisible = actionBarVisible,
        drawerEnabled = drawerEnabled,
        menuEnabled = menuEnabled,
        showHidden = showHidden,
        recycleBinEnabled = recycleBinEnabled,
        rootEnabled = rootEnabled,
        shareEnabled = panes[active].selectedItems.any { !it.isDirectory },
        renameEnabled = panes[active].selected.size == 1,
        compressEnabled = panes[active].selected.isNotEmpty(),
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        binCount = binEntries.size,
        indexStorageEnabled = preferences.indexStorageEnabled
    )
    val menuActions = MenuActions(
        onToggleDualPane = viewModel::toggleDualPane,
        onToggleActionBar = viewModel::toggleActionBar,
        onToggleDrawer = { viewModel.setDrawerEnabled(!drawerEnabled) },
        onToggleMenu = { viewModel.setMenuEnabled(!menuEnabled) },
        onToggleHidden = viewModel::toggleHiddenItems,
        onToggleRecycleBin = viewModel::toggleRecycleBin,
        onToggleRoot = viewModel::toggleRootEnabled,
        onAddSafFolder = { safPicker.launch(null) },
        onShare = { shareItems(panes[active].selectedItems) },
        onRename = {
            panes[active].selectedItems.singleOrNull()?.let { renameTarget = active to it }
        },
        onCompress = { compressTarget = active to panes[active].selectedItems },
        onToggleTheme = onToggleTheme,
        onToggleDynamic = onToggleDynamic,
        onToggleIndexStorage = viewModel::toggleIndexStorageEnabled,
        onReindexStorage = viewModel::reindexStorage,
        onOpenBin = { showBin = true },
        onOpenInstalledApps = { showInstalledApps = true },
        onOpenRootToolkit = { showRootToolkit = true },
        onOpenNetwork = { showNetwork = true },
        onOpenStorage = { showStorage = true },
        onOpenSecurity = { showSecurity = true },
        onOpenPolish = { showPolish = true },
        onRefresh = {
            viewModel.refresh(0, announce = true)
            viewModel.refresh(1)
        },
        onAbout = { showAbout = true }
    )

    // System back closes the top-most overlay first, then acts on the active pane:
    // first the selection clears, then navigation goes back/up.
    val overlayOpen = drawerState.isOpen || menuOpen || showOperations ||
        showBin || showAbout || showInstalledApps || showRootToolkit || showNetwork ||
        showStorage || showSecurity || showPolish || searchScope != null ||
        createTarget != null || renameTarget != null || compressTarget != null ||
        extractTarget != null || archiveViewTarget != null || textEditorTarget != null ||
        checksumTarget != null || compareTarget != null || imageViewerItems.isNotEmpty() ||
        vectorViewerTarget != null || videoPreviewTarget != null || folderLockTarget != null ||
        encryptTarget != null || decryptTarget != null || audioPreviewTarget != null ||
        unsupportedFileTarget != null || dexBrowserTarget != null || apkEditorTarget != null ||
        apkInfoTarget != null || hexEditorTarget != null || sqliteViewerTarget != null ||
        dexStringsTarget != null || archiveTextEntry != null || deleteTarget != null ||
        volumePickerTarget != null || panes[active].selected.isNotEmpty() ||
        panes[active].currentPath != panes[active].volumePath
    BackHandler(enabled = overlayOpen) {
        when {
            imageViewerItems.isNotEmpty() -> imageViewerItems = emptyList()
            videoPreviewTarget != null -> videoPreviewTarget = null
            audioPreviewTarget != null -> audioPreviewTarget = null
            archiveTextEntry != null -> archiveTextEntry = null
            textEditorTarget != null -> textEditorTarget = null
            hexEditorTarget != null -> hexEditorTarget = null
            sqliteViewerTarget != null -> sqliteViewerTarget = null
            dexStringsTarget != null -> dexStringsTarget = null
            dexBrowserTarget != null -> dexBrowserTarget = null
            archiveViewTarget != null -> archiveViewTarget = null
            apkEditorTarget != null -> apkEditorTarget = null
            apkInfoTarget != null -> apkInfoTarget = null
            vectorViewerTarget != null -> vectorViewerTarget = null
            checksumTarget != null -> checksumTarget = null
            compareTarget != null -> compareTarget = null
            unsupportedFileTarget != null -> unsupportedFileTarget = null
            encryptTarget != null -> { encryptTarget = null; securityPassword = "" }
            decryptTarget != null -> { decryptTarget = null; securityPassword = "" }
            folderLockTarget != null -> { folderLockTarget = null; folderPinInput = ""; folderPinError = "" }
            deleteTarget != null -> deleteTarget = null
            createTarget != null -> createTarget = null
            renameTarget != null -> renameTarget = null
            compressTarget != null -> compressTarget = null
            extractTarget != null -> extractTarget = null
            volumePickerTarget != null -> volumePickerTarget = null
            searchScope != null -> searchScope = null
            showInstalledApps -> showInstalledApps = false
            showRootToolkit -> showRootToolkit = false
            showNetwork -> showNetwork = false
            showStorage -> showStorage = false
            showSecurity -> showSecurity = false
            showPolish -> showPolish = false
            showOperations -> showOperations = false
            showBin -> showBin = false
            showAbout -> showAbout = false
            menuOpen -> menuOpen = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            panes[active].selected.isNotEmpty() -> viewModel.clearSelection(active)
            viewModel.canGoBack(active) -> viewModel.goBack(active)
            else -> viewModel.goUp(active)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerEnabled,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerShape = RoundedCornerShape(30.dp),
                drawerTonalElevation = 0.dp,
                windowInsets = WindowInsets(0),
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .widthIn(max = 320.dp)
            ) {
                VolumeDrawer(
                    volumes = volumes,
                    options = menuOptions,
                    actions = menuActions,
                    onVolumeClick = { path ->
                        viewModel.openVolume(active, path)
                        scope.launch { drawerState.close() }
                    },
                    onBeforeAction = {
                        scope.launch { drawerState.close() }
                    },
                    animated = preferences.springMotionEnabled
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NiraBackdrop()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Header(
                    onSearchScope = { searchScope = it },
                    viewMode = panes[active].viewMode,
                    onToggleView = { viewModel.toggleViewMode(active) },
                    menuOpen = menuOpen,
                    onMenuOpenChange = { menuOpen = it },
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    options = menuOptions,
                    actions = menuActions
                )

                PathBar(
                    pane = panes[active],
                    dualPane = dualPane,
                    onNavigateHome = { viewModel.openVolume(active, panes[active].volumePath) },
                    onToggleDualPane = viewModel::toggleDualPane
                )

                if (isIndexing) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Indexing storage…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (!hasStorageAccess) {
                    PermissionBanner(
                        onGrant = {
                            runCatching {
                                context.startActivity(StorageAccess.allFilesSettingsIntent(context))
                            }
                        }
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .padding(bottom = if (actionBarVisible) 74.dp else 4.dp)
                ) {
                    val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                    if (dualPane) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ExplorerPane(
                                index = 0,
                                pane = panes[0],
                                active = active == 0,
                                viewModel = viewModel,
                                onRename = { index, item -> renameTarget = index to item },
                                onDelete = { index, items -> deleteTarget = index to items },
                                onCompress = { index, items -> compressTarget = index to items },
                                onExtract = { index, items -> extractTarget = index to items },
                                onEditText = { textEditorTarget = it },
                                onViewStrings = { dexStringsTarget = it },
                                onImageOpen = { item ->
                                val imgs = panes[active].items.filter { com.nira.explorer.data.FileRepository.isImageFile(it.name) }
                                val idx = imgs.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                                imageViewerItems = imgs
                                imageViewerIndex = idx
                            },
                            onVideoOpen = { videoPreviewTarget = it },
                            onAudioOpen = { audioPreviewTarget = it },
                            onVectorOpen = { vectorViewerTarget = it },
                            onDexOpen = { dexBrowserTarget = it },
                                onArchiveOpen = { archiveViewTarget = it },
                                                                 onApkEdit = { apkEditorTarget = it },
                                                                 onApkInfoOpen = { apkInfoTarget = it },
                                 onHexOpen = { hexEditorTarget = it },
                                 onSqliteOpen = { sqliteViewerTarget = it },
                                onChecksum = { checksumTarget = it },
                                onUnsupportedOpen = { unsupportedFileTarget = it },
                                preferences = preferences,
                                onLockedFolderOpen = { folderLockTarget = it },
                                onEncrypt = { encryptTarget = it },
                                onDecrypt = { decryptTarget = it },
                                onShare = shareItems,
                                onCopyPath = copyPath,
                                onVolumeClick = { volumePickerTarget = 0 },
                                modifier = Modifier.weight(splitRatio)
                            )
                            PaneDivider(
                                ratio = splitRatio,
                                containerWidthPx = widthPx,
                                onDrag = viewModel::updateSplitRatio,
                                onCommit = viewModel::commitSplitRatio
                            )
                            ExplorerPane(
                                index = 1,
                                pane = panes[1],
                                active = active == 1,
                                viewModel = viewModel,
                                onRename = { index, item -> renameTarget = index to item },
                                onDelete = { index, items -> deleteTarget = index to items },
                                onCompress = { index, items -> compressTarget = index to items },
                                onExtract = { index, items -> extractTarget = index to items },
                                onEditText = { textEditorTarget = it },
                                onViewStrings = { dexStringsTarget = it },
                                onImageOpen = { item ->
                                val imgs = panes[active].items.filter { com.nira.explorer.data.FileRepository.isImageFile(it.name) }
                                val idx = imgs.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                                imageViewerItems = imgs
                                imageViewerIndex = idx
                            },
                            onVideoOpen = { videoPreviewTarget = it },
                            onAudioOpen = { audioPreviewTarget = it },
                            onVectorOpen = { vectorViewerTarget = it },
                            onDexOpen = { dexBrowserTarget = it },
                                onArchiveOpen = { archiveViewTarget = it },
                                                                 onApkEdit = { apkEditorTarget = it },
                                                                 onApkInfoOpen = { apkInfoTarget = it },
                                 onHexOpen = { hexEditorTarget = it },
                                 onSqliteOpen = { sqliteViewerTarget = it },
                                onChecksum = { checksumTarget = it },
                                onUnsupportedOpen = { unsupportedFileTarget = it },
                                preferences = preferences,
                                onLockedFolderOpen = { folderLockTarget = it },
                                onEncrypt = { encryptTarget = it },
                                onDecrypt = { decryptTarget = it },
                                onShare = shareItems,
                                onCopyPath = copyPath,
                                onVolumeClick = { volumePickerTarget = 1 },
                                modifier = Modifier.weight(1f - splitRatio)
                            )
                        }
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            ExplorerPane(
                                index = active,
                                pane = panes[active],
                                active = true,
                                viewModel = viewModel,
                                onRename = { index, item -> renameTarget = index to item },
                                onDelete = { index, items -> deleteTarget = index to items },
                                onCompress = { index, items -> compressTarget = index to items },
                                onExtract = { index, items -> extractTarget = index to items },
                                onEditText = { textEditorTarget = it },
                                onViewStrings = { dexStringsTarget = it },
                                onImageOpen = { item ->
                                val imgs = panes[active].items.filter { com.nira.explorer.data.FileRepository.isImageFile(it.name) }
                                val idx = imgs.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                                imageViewerItems = imgs
                                imageViewerIndex = idx
                            },
                            onVideoOpen = { videoPreviewTarget = it },
                            onAudioOpen = { audioPreviewTarget = it },
                            onVectorOpen = { vectorViewerTarget = it },
                            onDexOpen = { dexBrowserTarget = it },
                                onArchiveOpen = { archiveViewTarget = it },
                                                                 onApkEdit = { apkEditorTarget = it },
                                                                 onApkInfoOpen = { apkInfoTarget = it },
                                 onHexOpen = { hexEditorTarget = it },
                                 onSqliteOpen = { sqliteViewerTarget = it },
                                onChecksum = { checksumTarget = it },
                                onUnsupportedOpen = { unsupportedFileTarget = it },
                                preferences = preferences,
                                onLockedFolderOpen = { folderLockTarget = it },
                                onEncrypt = { encryptTarget = it },
                                onDecrypt = { decryptTarget = it },
                                onShare = shareItems,
                                onCopyPath = copyPath,
                                onVolumeClick = { volumePickerTarget = active },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            val activePane = panes[active]
            val runningOps = operations.filter { it.running }
            val selectedCount = activePane.selected.size
            val hasSelection = selectedCount > 0
            val actionSpecs = buildList {
                add(
                    ActionSpec(
                        label = "New",
                        icon = CoolIcons.Add,
                        onClick = { createTarget = active }
                    )
                )
                add(
                    ActionSpec(
                        label = "Copy",
                        icon = CoolIcons.ContentCopy,
                        enabled = hasSelection,
                        onClick = { viewModel.copySelection(active) }
                    )
                )
                add(
                    ActionSpec(
                        label = "Move",
                        icon = CoolIcons.DriveFileMove,
                        enabled = hasSelection,
                        onClick = { viewModel.moveSelection(active) }
                    )
                )
                // Single-pane clipboard: paste the copied items into the current folder.
                if (!dualPane && clipboard != null) {
                    add(
                        ActionSpec(
                            label = "Paste",
                            icon = CoolIcons.Clipboard,
                            onClick = { viewModel.pasteClipboard(active) }
                        )
                    )
                }
                add(
                    ActionSpec(
                        label = "Compress",
                        icon = CoolIcons.FolderZip,
                        enabled = hasSelection,
                        onClick = { compressTarget = active to activePane.selectedItems }
                    )
                )
                if (selectedCount == 2) {
                    add(
                        ActionSpec(
                            label = "Compare",
                            icon = CoolIcons.Description,
                            enabled = true,
                            onClick = {
                                val items = activePane.selectedItems
                                compareTarget = items[0] to items[1]
                            }
                        )
                    )
                }
                if (canUndo) {
                    add(
                        ActionSpec(
                            label = "Undo",
                            icon = CoolIcons.ArrowBack,
                            enabled = true,
                            onClick = { viewModel.undo() }
                        )
                    )
                }
                if (canRedo) {
                    add(
                        ActionSpec(
                            label = "Redo",
                            icon = CoolIcons.Refresh,
                            enabled = true,
                            onClick = { viewModel.redo() }
                        )
                    )
                }
                if (activePane.selectedItems.any { com.nira.explorer.data.FileRepository.isArchive(it.name) }) {
                    add(
                        ActionSpec(
                            label = "Extract",
                            icon = CoolIcons.FolderZip,
                            enabled = true,
                            onClick = { extractTarget = active to activePane.selectedItems.filter { com.nira.explorer.data.FileRepository.isArchive(it.name) } }
                        )
                    )
                }
                add(
                    ActionSpec(
                        label = "Delete",
                        icon = CoolIcons.DeleteOutline,
                        enabled = hasSelection,
                        onClick = { deleteTarget = active to activePane.selectedItems }
                    )
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(visible = runningOps.isNotEmpty(), enter = if (preferences.springMotionEnabled) fadeIn() + expandVertically() else EnterTransition.None, exit = if (preferences.springMotionEnabled) fadeOut() + shrinkVertically() else ExitTransition.None) {
                    OperationsPill(running = runningOps, onClick = { showOperations = true })
                }
                AnimatedVisibility(visible = hasSelection, enter = if (preferences.springMotionEnabled) fadeIn() + expandVertically() else EnterTransition.None, exit = if (preferences.springMotionEnabled) fadeOut() + shrinkVertically() else ExitTransition.None) {
                    SelectionPill(
                        count = selectedCount,
                        bytes = activePane.selectionBytes,
                        onClear = { viewModel.clearSelection(active) }
                    )
                }
                AnimatedVisibility(
                    visible = actionBarVisible,
                    enter = if (preferences.springMotionEnabled) fadeIn() + slideInVertically { it / 2 } else EnterTransition.None,
                    exit = if (preferences.springMotionEnabled) fadeOut() + slideOutVertically { it / 2 } else ExitTransition.None
                ) {
                BottomActionBar(actions = actionSpecs)
                }
            }

            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp),
                snackbar = { data ->
                    val visuals = data.visuals
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 12.dp,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    CoolIcons.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = visuals.message,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            visuals.actionLabel?.let { label ->
                                Spacer(Modifier.width(8.dp))
                                RoundedTextButton(onClick = { data.performAction() }) {
                                    Text(
                                        label,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    }

    checksumTarget?.let { item ->
        val checksums = remember(item.path) { mutableStateOf<Map<String, String>>(emptyMap()) }
        LaunchedEffect(item.path) {
            checksums.value = withContext(Dispatchers.IO) {
                FileRepository.checksums(java.io.File(item.path))
            }
        }
        Dialog(onDismissRequest = { checksumTarget = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 20.dp
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(12.dp))
                    checksums.value.forEach { (algo, hash) ->
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Text(algo, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            Text(hash, fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DialogCancelButton(label = "Close", onClick = { checksumTarget = null })
                }
            }
        }
    }

    compareTarget?.let { (a, b) ->
        val result = remember(a.path, b.path) { mutableStateOf<String?>(null) }
        LaunchedEffect(a.path, b.path) {
            result.value = withContext(Dispatchers.IO) {
                val fa = java.io.File(a.path)
                val fb = java.io.File(b.path)
                val sa = fa.length()
                val sb = fb.length()
                val ha = FileRepository.checksums(fa)["SHA-256"]
                val hb = FileRepository.checksums(fb)["SHA-256"]
                buildString {
                    appendLine("${a.name}: $sa bytes")
                    appendLine("${b.name}: $sb bytes")
                    appendLine()
                    appendLine("SHA-256 equal: ${ha == hb && ha != null}")
                    if (ha != null) appendLine("A: $ha")
                    if (hb != null) appendLine("B: $hb")
                }
            }
        }
        Dialog(onDismissRequest = { compareTarget = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 20.dp
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("Compare files", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(result.value ?: "Computing…", fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    Spacer(Modifier.height(12.dp))
                    DialogCancelButton(label = "Close", onClick = { compareTarget = null })
                }
            }
        }
    }

    createTarget?.let { index ->
        CreateDialog(
            onDismiss = { createTarget = null },
            onConfirm = { kind, name ->
                if (kind == CreateKind.FOLDER) {
                    viewModel.createFolder(index, name)
                } else {
                    viewModel.createFile(index, name)
                }
                createTarget = null
            }
        )
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
    if (showInstalledApps) {
                 InstalledAppsDialog(currentPath = panes[active].currentPath, onDismiss = { showInstalledApps = false }, onExported = { viewModel.invalidateListCache(panes[active].currentPath); viewModel.refresh(active) })
    }
    if (showRootToolkit) {
        RootToolkitDialog(onDismiss = { showRootToolkit = false })
    }
    if (showNetwork) {
        NetworkDialog(currentPath = panes[active].currentPath, onDismiss = { showNetwork = false })
    }
    if (showStorage) {
        StorageAnalyzerDialog(currentPath = panes[active].currentPath, onDismiss = { showStorage = false })
    }
    if (showSecurity) {
        SecurityDialog(preferences = preferences, onDismiss = { showSecurity = false })
    }
    if (showPolish) {
        PolishDialog(preferences = preferences, onDismiss = { showPolish = false })
    }

    searchScope?.let { wholePhone ->
        SearchDialog(
            initialWholePhone = wholePhone,
            currentPath = panes[active].currentPath,
            onDismiss = { searchScope = null },
            onSearch = { options ->
                viewModel.runSearch(active, options)
                searchScope = null
            }
        )
    }

    renameTarget?.let { (index, item) ->
        TextPromptDialog(
            title = "Rename",
            label = "New name",
            initialValue = item.name,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { value ->
                viewModel.rename(index, item, value)
                renameTarget = null
            }
        )
    }

    compressTarget?.let { (index, items) ->
        TextPromptDialog(
            title = "Compress",
            label = "Archive name",
            initialValue = defaultArchiveName(items),
            confirmLabel = "Create",
            onDismiss = { compressTarget = null },
            onConfirm = { value ->
                viewModel.compressItems(index, items, value)
                compressTarget = null
            }
        )
    }

    extractTarget?.let { (index, items) ->
        var showDestPrompt by remember { mutableStateOf(false) }
        if (showDestPrompt) {
            TextPromptDialog(
                title = "Extract to",
                label = "Destination folder",
                initialValue = panes[index].currentPath,
                confirmLabel = "Extract",
                onDismiss = { showDestPrompt = false; extractTarget = null },
                onConfirm = { value ->
                    viewModel.extractItems(index, items, ExplorerViewModel.ExtractMode.TO, value)
                    showDestPrompt = false
                    extractTarget = null
                }
            )
        } else {
            Dialog(onDismissRequest = { extractTarget = null }) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 20.dp
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Extract archives", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(12.dp))
                        DialogConfirmButton(label = "Extract here", onClick = {
                            viewModel.extractItems(index, items, ExplorerViewModel.ExtractMode.HERE)
                            extractTarget = null
                        })
                        Spacer(Modifier.height(8.dp))
                        DialogConfirmButton(label = "Extract to own folders", onClick = {
                            viewModel.extractItems(index, items, ExplorerViewModel.ExtractMode.OWN_FOLDER)
                            extractTarget = null
                        })
                        Spacer(Modifier.height(8.dp))
                        DialogConfirmButton(label = "Choose destination…", onClick = { showDestPrompt = true })
                        Spacer(Modifier.height(8.dp))
                        DialogCancelButton(label = "Cancel", onClick = { extractTarget = null })
                    }
                }
            }
        }
    }

    archiveViewTarget?.let { item ->
        ArchiveBrowserDialog(
            archive = item,
            onDismiss = { archiveViewTarget = null },
            onExtractAll = {
                viewModel.extractItems(active, listOf(item))
                archiveViewTarget = null
            },
            onExtractEntry = { entryPath ->
                val pane = panes[active]
                val dest = File(pane.currentPath, entryPath.substringAfterLast('/'))
                viewModel.extractArchiveEntry(active, item, entryPath, dest)
            },
            onOpenText = { entryPath ->
                archiveTextEntry = item to entryPath
            }
        )
    }

    archiveTextEntry?.let { (item, entryPath) ->
        ArchiveTextDialog(
            archive = item,
            entryPath = entryPath,
            onDismiss = { archiveTextEntry = null }
        )
    }

    textEditorTarget?.let { item ->
        TextEditorDialog(
            file = item,
            onDismiss = { textEditorTarget = null },
            onSaved = { viewModel.refresh(active) }
        )
    }

    folderLockTarget?.let { item ->
        val pinSet = remember(item.path) { preferences.hasFolderPin() }
        AlertDialog(
            onDismissRequest = { folderLockTarget = null; folderPinInput = ""; folderPinError = "" },
            title = { Text(if (pinSet) "Enter folder PIN" else "Set folder PIN") },
            text = {
                Column {
                    OutlinedTextField(
                        value = folderPinInput,
                        onValueChange = { folderPinInput = it; folderPinError = "" },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true
                    )
                    if (folderPinError.isNotEmpty()) {
                        Text(folderPinError, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                RoundedTextButton(onClick = {
                    val entered = folderPinInput
                    if (entered.isBlank()) {
                        folderPinError = "PIN cannot be empty"
                    } else {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                if (!preferences.hasFolderPin()) {
                                    preferences.setFolderPin(entered)
                                    true
                                } else {
                                    preferences.verifyFolderPin(entered)
                                }
                            }
                            if (ok) {
                                viewModel.unlockFolder(item.path)
                                folderLockTarget = null
                                folderPinInput = ""
                                folderPinError = ""
                                viewModel.open(active, item)
                            } else {
                                folderPinError = "Wrong PIN"
                                // Slow down repeated guesses.
                                kotlinx.coroutines.delay(800)
                                folderPinInput = ""
                            }
                        }
                    }
                }) { Text(if (pinSet) "Unlock" else "Set & open") }
            },
            dismissButton = { RoundedTextButton(onClick = { folderLockTarget = null; folderPinInput = ""; folderPinError = "" }) { Text("Cancel") } }
        )
    }

    encryptTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { encryptTarget = null; securityPassword = "" },
            title = { Text("Encrypt ${item.name}") },
            text = {
                OutlinedTextField(
                    value = securityPassword,
                    onValueChange = { securityPassword = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true
                )
            },
            confirmButton = {
                RoundedTextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        runCatching { com.nira.explorer.data.FileRepository.encryptFile(java.io.File(item.path), securityPassword) }
                        withContext(Dispatchers.Main) { encryptTarget = null; securityPassword = ""; viewModel.refresh(active) }
                    }
                }) { Text("Encrypt") }
            },
            dismissButton = { RoundedTextButton(onClick = { encryptTarget = null; securityPassword = "" }) { Text("Cancel") } }
        )
    }

    decryptTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { decryptTarget = null; securityPassword = "" },
            title = { Text("Decrypt ${item.name}") },
            text = {
                OutlinedTextField(
                    value = securityPassword,
                    onValueChange = { securityPassword = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true
                )
            },
            confirmButton = {
                RoundedTextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        runCatching { com.nira.explorer.data.FileRepository.decryptFile(java.io.File(item.path), securityPassword) }
                        withContext(Dispatchers.Main) { decryptTarget = null; securityPassword = ""; viewModel.refresh(active) }
                    }
                }) { Text("Decrypt") }
            },
            dismissButton = { RoundedTextButton(onClick = { decryptTarget = null; securityPassword = "" }) { Text("Cancel") } }
        )
    }

    unsupportedFileTarget?.let { item ->
        Dialog(onDismissRequest = { unsupportedFileTarget = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 24.dp
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(CoolIcons.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Can't open ${item.name}", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { unsupportedFileTarget = null }) { Icon(CoolIcons.Close, contentDescription = "Close") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Choose an internal tool or open externally.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoundedButton(onClick = { unsupportedFileTarget = null; textEditorTarget = item }, modifier = Modifier.fillMaxWidth()) { Text("Text editor") }
                        RoundedButton(onClick = { unsupportedFileTarget = null; hexEditorTarget = item }, modifier = Modifier.fillMaxWidth()) { Text("Hex viewer") }
                        RoundedButton(onClick = { unsupportedFileTarget = null; viewModel.open(active, item) }, modifier = Modifier.fillMaxWidth()) { Text("Open externally") }
                    }
                    Spacer(Modifier.height(12.dp))
                    RoundedTextButton(onClick = { unsupportedFileTarget = null }, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
                }
            }
        }
    }

    if (imageViewerItems.isNotEmpty()) {
        ImagePopupDialog(
            images = imageViewerItems,
            initialIndex = imageViewerIndex,
            onDismiss = { imageViewerItems = emptyList() }
        )
    }
    videoPreviewTarget?.let { item ->
        VideoPreviewDialog(file = item, onDismiss = { videoPreviewTarget = null })
    }
    audioPreviewTarget?.let { item ->
        AudioPreviewDialog(file = item, onDismiss = { audioPreviewTarget = null })
    }

    vectorViewerTarget?.let { item ->
        VectorViewerDialog(
            file = item,
            onDismiss = { vectorViewerTarget = null }
        )
    }

    dexBrowserTarget?.let { item ->
        DexBrowserDialog(
            file = item,
            onDismiss = { dexBrowserTarget = null }
        )
    }

    apkEditorTarget?.let { item ->
        ApkEditorDialog(
            item = item,
            onDismiss = { apkEditorTarget = null }
        )
    }
    apkInfoTarget?.let { item ->
        ApkInfoDialog(
            item = item,
            onDismiss = { apkInfoTarget = null },
            onEdit = { apkEditorTarget = item; apkInfoTarget = null },
            onInstall = { context ->
                // Use a granted FileProvider URI; file:// URIs throw on Android 7+.
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uriFor(context, File(item.path)), "application/vnd.android.package-archive")
                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                runCatching { context.startActivity(intent) }
            }
        )
    }
    hexEditorTarget?.let { item ->
        HexEditorDialog(item = item, onDismiss = { hexEditorTarget = null })
    }
    sqliteViewerTarget?.let { item ->
        SqliteViewerDialog(item = item, onDismiss = { sqliteViewerTarget = null })
    }

    deleteProgress?.let { state ->
        Dialog(onDismissRequest = { }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 24.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("Deleting...", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(12.dp))
                    if (state.progress <= 0f) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(state.detail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    dexConversion?.let { state ->
        Dialog(onDismissRequest = { viewModel.cancelConversion() }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 24.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(state.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(state.detail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.pausable) {
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .clickable { if (state.paused) viewModel.resumeConversion() else viewModel.pauseConversion() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) { Text(if (state.paused) "Resume" else "Pause", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
                        }
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                .clickable { viewModel.cancelConversion() }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) { Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }

    dexStringsTarget?.let { item ->
        DexStringsDialog(
            file = item,
            onDismiss = { dexStringsTarget = null }
        )
    }

    deleteTarget?.let { (index, items) ->
        Dialog(
            onDismissRequest = { deleteTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 28.dp
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                CoolIcons.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Delete ${items.size} item${if (items.size == 1) "" else "s"}?",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Moves to the Recycle Bin for 30 days",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { deleteTarget = null }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                CoolIcons.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    items.take(3).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.isDirectory) CoolIcons.FolderOpen else CoolIcons.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                item.name,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (items.size > 3) {
                        Text(
                            "+${items.size - 3} more",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 23.dp, top = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "You can restore the selection from the Recycle Bin within 30 days.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DialogCancelButton(onClick = { deleteTarget = null })
                        Spacer(Modifier.weight(1f))
                        DialogConfirmButton(
                            label = "Delete",
                            destructive = true,
                            onClick = {
                                viewModel.deleteItems(index, items)
                                deleteTarget = null
                            }
                        )
                    }
                }
            }
        }
    }

    pendingTransfer?.let { pending ->
        TransferConflictDialog(
            pending = pending,
            onDismiss = viewModel::cancelTransfer,
            onResolve = viewModel::resolveTransfer
        )
    }

    if (showBin) {
        RecycleBinDialog(
            entries = binEntries,
            onDismiss = { showBin = false },
            onRestore = { viewModel.restoreFromBin(it) },
            onDelete = { viewModel.deleteFromBin(it) },
            onEmpty = { viewModel.emptyBin() }
        )
    }

    volumePickerTarget?.let { index ->
        VolumePickerDialog(
            volumes = volumes,
            currentPath = panes[index].volumePath,
            paneIndex = index,
            onDismiss = { volumePickerTarget = null },
            onSelect = { volume ->
                viewModel.openVolume(index, volume.path)
                volumePickerTarget = null
            }
        )
    }

    if (showOperations) {
        ModalBottomSheet(
            onDismissRequest = { showOperations = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            OperationsSheet(
                operations = operations,
                onCancel = viewModel::cancelOperation,
                onClearFinished = viewModel::clearFinishedOperations
            )
        }
    }
}

@Composable
private fun ExplorerPane(
    index: Int,
    pane: PaneState,
    active: Boolean,
    viewModel: ExplorerViewModel,
    onRename: (Int, FileItem) -> Unit,
    onDelete: (Int, List<FileItem>) -> Unit,
    onCompress: (Int, List<FileItem>) -> Unit,
    onExtract: (Int, List<FileItem>) -> Unit,
    onEditText: (FileItem) -> Unit,
    onViewStrings: (FileItem) -> Unit,
    onImageOpen: (FileItem) -> Unit,
    onVideoOpen: (FileItem) -> Unit,
    onAudioOpen: (FileItem) -> Unit,
    onVectorOpen: (FileItem) -> Unit,
    onDexOpen: (FileItem) -> Unit,
    onArchiveOpen: (FileItem) -> Unit,
    onApkEdit: (FileItem) -> Unit,
    onApkInfoOpen: (FileItem) -> Unit,
    onHexOpen: (FileItem) -> Unit,
    onSqliteOpen: (FileItem) -> Unit,
    onChecksum: (FileItem) -> Unit,
    onUnsupportedOpen: (FileItem) -> Unit,
    preferences: com.nira.explorer.data.AppPreferences,
    onLockedFolderOpen: (FileItem) -> Unit,
    onEncrypt: (FileItem) -> Unit,
    onDecrypt: (FileItem) -> Unit,
    onShare: (List<FileItem>) -> Unit,
    onCopyPath: (FileItem) -> Unit,
    onVolumeClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Any interaction with a pane makes it the active pane, so back and the path bar follow it.
    val activate = { viewModel.setActivePane(index) }
    LaunchedEffect(pane.currentPath) {
        val observer = object : android.os.FileObserver(pane.currentPath, android.os.FileObserver.CREATE or android.os.FileObserver.DELETE or android.os.FileObserver.MOVED_TO or android.os.FileObserver.MOVED_FROM) {
            override fun onEvent(event: Int, path: String?) {
                viewModel.refresh(index)
            }
        }
        observer.startWatching()
        try { kotlinx.coroutines.awaitCancellation() } finally { observer.stopWatching() }
    }
    PaneView(
        pane = pane,
        active = active,
        onActivate = activate,
                    onOpen = open@ {
            if (it.isDirectory && it.path in preferences.lockedFolders) { onLockedFolderOpen(it); return@open }
            activate()
            if (it.isDirectory) { viewModel.open(index, it); return@open }
            val lower = it.name.lowercase()
            if (lower.endsWith(".apk") || lower.endsWith(".apks") || lower.endsWith(".apkm") || lower.endsWith(".xapk")) {
                onApkInfoOpen(it)
                return@open
            }
            if (com.nira.explorer.data.FileRepository.isArchive(it.name)) {
                onArchiveOpen(it)
            } else if (com.nira.explorer.data.FileRepository.isImageFile(it.name)) {
                onImageOpen(it)
            } else if (com.nira.explorer.data.FileRepository.isVideoFile(it.name)) {
                onVideoOpen(it)
            } else if (com.nira.explorer.data.FileRepository.isAudioFile(it.name)) {
                onAudioOpen(it)
            } else if (com.nira.explorer.data.FileRepository.isVectorDrawable(File(it.path))) {
                onVectorOpen(it)
            } else if (it.name.lowercase().endsWith(".dex") || it.name.lowercase().endsWith(".odex") || it.name.lowercase().endsWith(".vdex")) {
                onDexOpen(it)
            } else if (com.nira.explorer.data.FileRepository.isTextFile(it.name)) {
                onEditText(it)
            } else {
                onUnsupportedOpen(it)
            }
        },
        onToggleSelect = {
            activate()
            viewModel.toggleSelection(index, it)
        },
        onSelectAll = {
            activate()
            viewModel.selectAll(index)
        },
        onBack = {
            activate()
            if (viewModel.canGoBack(index)) viewModel.goBack(index) else viewModel.goUp(index)
        },
        onSort = {
            activate()
            viewModel.setSort(index, it)
        },
        onRefresh = {
            activate()
            viewModel.refresh(index, announce = true)
        },
        onVolumeClick = {
            activate()
            onVolumeClick(index)
        },
        onClearSearch = {
            activate()
            viewModel.setQuery(index, "")
        },
        onItemAction = { item, action ->
            activate()
            when (action) {
                FileAction.RENAME -> onRename(index, item)
                FileAction.COMPRESS -> onCompress(index, listOf(item))
                FileAction.EXTRACT -> onExtract(index, listOf(item))
                FileAction.EDIT_TEXT -> onEditText(item)
                FileAction.OPEN_HEX -> onHexOpen(item)
                FileAction.OPEN_SQLITE -> onSqliteOpen(item)
                FileAction.VIEW_STRINGS -> onViewStrings(item)
                FileAction.DEX2SMALI -> viewModel.startDexToSmali(item)
                FileAction.DEX2JAR -> viewModel.startDexToJar(item)
                FileAction.SHARE -> onShare(listOf(item))
                FileAction.DELETE -> onDelete(index, listOf(item))
                FileAction.TOGGLE_SELECT -> viewModel.toggleSelection(index, item)
                FileAction.COPY_PATH -> onCopyPath(item)
                FileAction.APK_EDIT -> onApkEdit(item)
                FileAction.CREATE_NOMEDIA -> viewModel.createNoMedia(index, item)
                FileAction.CHECKSUM -> onChecksum(item)
                FileAction.LOCK_FOLDER -> {
                    val locked = preferences.lockedFolders.toMutableSet()
                    if (item.path in locked) locked -= item.path else locked += item.path
                    preferences.lockedFolders = locked
                }
                FileAction.ENCRYPT -> onEncrypt(item)
                FileAction.DECRYPT -> onDecrypt(item)
            }
                },
        lockedFolders = preferences.lockedFolders,
        modifier = modifier
    )
}


@Composable
private fun NiraBackdrop() {
    val colors = MaterialTheme.colorScheme
    // Dark theme stays flat: no tinted wash and no glowing circles.
    if (colors.background.luminance() < 0.5f) {
        Box(Modifier.fillMaxSize().background(colors.background))
        return
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.background, colors.primary.copy(alpha = 0.10f), colors.background)
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.primary.copy(alpha = 0.16f), Color.Transparent)
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.12f, size.height * 0.04f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.secondary.copy(alpha = 0.13f), Color.Transparent)
                ),
                radius = size.minDimension * 0.5f,
                center = Offset(size.width * 0.98f, size.height * 0.32f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(colors.primary.copy(alpha = 0.09f), Color.Transparent)
                ),
                radius = size.minDimension * 0.6f,
                center = Offset(size.width * 0.08f, size.height * 0.92f)
            )
        }
    }
}

@Composable
private fun PathBar(
    pane: PaneState,
    dualPane: Boolean,
    onNavigateHome: () -> Unit,
    onToggleDualPane: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val hairline = if (dark) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    val relative = pane.currentPath.removePrefix(pane.volumePath).trim('/')
    val pathLabel = buildString {
        append("/  ")
        append(pane.volumeLabel)
        relative.split('/').filter { it.isNotEmpty() }.forEach { part ->
            append("  ›  ")
            append(part)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .shadow(
                elevation = 6.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.12f)
            )
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.74f))
            .border(1.dp, hairline, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                .clickable(onClick = onNavigateHome),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                CoolIcons.Home,
                contentDescription = "Volume root",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = pathLabel,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.07f))
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PaneModeToggle(
                icon = CoolIcons.Smartphone,
                active = !dualPane,
                onClick = { if (dualPane) onToggleDualPane() }
            )
            PaneModeToggle(
                icon = CoolIcons.VerticalSplit,
                active = dualPane,
                onClick = { if (!dualPane) onToggleDualPane() }
            )
        }
    }
}

@Composable
private fun PaneModeToggle(
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 32.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (active) MaterialTheme.colorScheme.surface else Color.Transparent
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun Header(
    onSearchScope: (Boolean) -> Unit,
    viewMode: ViewMode,
    onToggleView: () -> Unit,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onOpenDrawer: () -> Unit,
    options: MenuOptionState,
    actions: MenuActions
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (options.drawerEnabled) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .clickable(onClick = onOpenDrawer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CoolIcons.PanelLeftOpen,
                    contentDescription = "Open drawer",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = "Nira Explorer",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        var searchMenuOpen by remember { mutableStateOf(false) }
        Box {
            HeaderAction(
                icon = CoolIcons.Search,
                description = "Search",
                active = searchMenuOpen,
                onClick = { searchMenuOpen = true }
            )
            NiraMenu(expanded = searchMenuOpen, onDismissRequest = { searchMenuOpen = false }) {
                NiraMenuHeader("Search in")
                NiraMenuItem(
                    label = "Current folder",
                    icon = CoolIcons.Folder,
                    onClick = {
                        searchMenuOpen = false
                        onSearchScope(false)
                    }
                )
                NiraMenuItem(
                    label = "Whole phone",
                    icon = CoolIcons.Smartphone,
                    onClick = {
                        searchMenuOpen = false
                        onSearchScope(true)
                    }
                )
            }
        }
        HeaderAction(
            icon = if (viewMode == ViewMode.LIST) CoolIcons.GridView else CoolIcons.ListUnordered,
            description = if (viewMode == ViewMode.LIST) "Grid view" else "List view",
            onClick = onToggleView
        )
        if (options.menuEnabled) {
            Box {
                HeaderAction(
                    icon = CoolIcons.MoreVert,
                    description = "More options",
                    onClick = { onMenuOpenChange(true) }
                )
                NiraMenu(expanded = menuOpen, onDismissRequest = { onMenuOpenChange(false) }) {
                    MenuOptionsContent(
                        options = options,
                        actions = actions,
                        onBeforeAction = { onMenuOpenChange(false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderAction(
    icon: ImageVector,
    description: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .padding(start = 4.dp)
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (active) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
    }
}

private data class MenuOptionState(
    val dualPane: Boolean,
    val actionBarVisible: Boolean,
    val drawerEnabled: Boolean,
    val menuEnabled: Boolean,
    val showHidden: Boolean,
    val recycleBinEnabled: Boolean,
    val rootEnabled: Boolean,
    val shareEnabled: Boolean,
    val renameEnabled: Boolean,
    val compressEnabled: Boolean,
    val darkTheme: Boolean,
    val dynamicColor: Boolean,
    val binCount: Int,
    val indexStorageEnabled: Boolean
)

private class MenuActions(
    val onToggleDualPane: () -> Unit,
    val onToggleActionBar: () -> Unit,
    val onToggleDrawer: () -> Unit,
    val onToggleMenu: () -> Unit,
    val onToggleHidden: () -> Unit,
    val onToggleRecycleBin: () -> Unit,
    val onToggleRoot: () -> Unit,
    val onAddSafFolder: () -> Unit,
    val onShare: () -> Unit,
    val onRename: () -> Unit,
    val onCompress: () -> Unit,
    val onToggleTheme: () -> Unit,
    val onToggleDynamic: () -> Unit,
    val onToggleIndexStorage: () -> Unit,
    val onReindexStorage: () -> Unit,
    val onOpenBin: () -> Unit,
    val onOpenInstalledApps: () -> Unit,
    val onOpenRootToolkit: () -> Unit,
    val onOpenNetwork: () -> Unit,
    val onOpenStorage: () -> Unit,
    val onOpenSecurity: () -> Unit,
    val onOpenPolish: () -> Unit,
    val onRefresh: () -> Unit,
    val onAbout: () -> Unit
)

/** Single source of truth for the option list, shared by the top bar menu and the drawer. */
@Composable
private fun MenuOptionsContent(
    options: MenuOptionState,
    actions: MenuActions,
    onBeforeAction: () -> Unit,
    animated: Boolean = true
) {
    NiraMenuHeader("Interface")
    NiraMenuToggle(
        label = "Drawer",
        icon = CoolIcons.PanelLeftOpen,
        checked = options.drawerEnabled,
        onToggle = actions.onToggleDrawer,
        animated = animated
    )
    NiraMenuToggle(
        label = "Top bar menu",
        icon = CoolIcons.MoreVert,
        checked = options.menuEnabled,
        onToggle = actions.onToggleMenu,
        animated = animated
    )
    NiraMenuDivider()
    NiraMenuHeader("View")
    NiraMenuToggle(
        label = "Two panes",
        icon = CoolIcons.VerticalSplit,
        checked = options.dualPane,
        onToggle = actions.onToggleDualPane,
        animated = animated
    )
    NiraMenuToggle(
        label = "Action bar",
        icon = CoolIcons.ViewList,
        checked = options.actionBarVisible,
        onToggle = actions.onToggleActionBar,
        animated = animated
    )
    NiraMenuToggle(
        label = "Hidden items",
        icon = if (options.showHidden) CoolIcons.Eye else CoolIcons.EyeOff,
        checked = options.showHidden,
        onToggle = actions.onToggleHidden,
        animated = animated
    )
    NiraMenuToggle(
        label = "Recycle Bin",
        icon = CoolIcons.DeleteOutline,
        checked = options.recycleBinEnabled,
        onToggle = actions.onToggleRecycleBin,
        animated = animated
    )
    NiraMenuToggle(
        label = "Root access",
        icon = CoolIcons.Folder,
        checked = options.rootEnabled,
        onToggle = actions.onToggleRoot,
        animated = animated
    )
    NiraMenuDivider()
    NiraMenuHeader("Indexing")
    NiraMenuToggle(
        label = "Background index",
        icon = CoolIcons.Storage,
        checked = options.indexStorageEnabled,
        onToggle = actions.onToggleIndexStorage,
        animated = animated
    )
    NiraMenuItem(
        label = "Re-index storage",
        icon = CoolIcons.Refresh,
        onClick = {
            onBeforeAction()
            actions.onReindexStorage()
        }
    )
    NiraMenuItem(
        label = "Add SAF folder",
        icon = CoolIcons.FolderOpen,
        enabled = true,
        onClick = {
            onBeforeAction()
            actions.onAddSafFolder()
        }
    )
    NiraMenuDivider()
    NiraMenuHeader("Selection")
    NiraMenuItem(
        label = "Share",
        icon = CoolIcons.Share,
        enabled = options.shareEnabled,
        onClick = {
            onBeforeAction()
            actions.onShare()
        }
    )
    NiraMenuItem(
        label = "Rename",
        icon = CoolIcons.Edit,
        enabled = options.renameEnabled,
        onClick = {
            onBeforeAction()
            actions.onRename()
        }
    )
    NiraMenuItem(
        label = "Compress",
        icon = CoolIcons.FolderZip,
        enabled = options.compressEnabled,
        onClick = {
            onBeforeAction()
            actions.onCompress()
        }
    )
    NiraMenuDivider()
    NiraMenuHeader("Appearance")
    NiraMenuToggle(
        label = "Dark theme",
        icon = CoolIcons.DarkMode,
        checked = options.darkTheme,
        onToggle = actions.onToggleTheme,
        animated = animated
    )
    NiraMenuToggle(
        label = "Dynamic color",
        icon = CoolIcons.Palette,
        checked = options.dynamicColor,
        onToggle = actions.onToggleDynamic,
        animated = animated
    )
    NiraMenuDivider()
    NiraMenuItem(
        label = if (options.binCount > 0) "Recycle Bin (${options.binCount})" else "Recycle Bin",
        icon = CoolIcons.DeleteOutline,
        onClick = {
            onBeforeAction()
            actions.onOpenBin()
        }
    )
    NiraMenuItem(
        label = "Refresh both panes",
        icon = CoolIcons.Refresh,
        onClick = {
            onBeforeAction()
            actions.onRefresh()
        }
    )
    NiraMenuDivider()
    NiraMenuItem(
        label = "Polish & customization",
        icon = null,
        onClick = {
            onBeforeAction()
            actions.onOpenPolish()
        }
    )
    NiraMenuItem(
        label = "Security",
        icon = null,
        onClick = {
            onBeforeAction()
            actions.onOpenSecurity()
        }
    )
    NiraMenuItem(
        label = "Storage analyzer",
        icon = CoolIcons.Storage,
        onClick = {
            onBeforeAction()
            actions.onOpenStorage()
        }
    )
    NiraMenuItem(
        label = "Network (FTP)",
        icon = CoolIcons.Storage,
        onClick = {
            onBeforeAction()
            actions.onOpenNetwork()
        }
    )
    NiraMenuItem(
        label = "Root toolkit",
        icon = CoolIcons.Folder,
        onClick = {
            onBeforeAction()
            actions.onOpenRootToolkit()
        }
    )
    NiraMenuItem(
        label = "Installed apps",
        icon = CoolIcons.Info,
        onClick = {
            onBeforeAction()
            actions.onOpenInstalledApps()
        }
    )
    NiraMenuItem(
        label = "About Nira Explorer",
        icon = CoolIcons.Info,
        onClick = {
            onBeforeAction()
            actions.onAbout()
        }
    )
}

@Composable
private fun PermissionBanner(onGrant: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                CoolIcons.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "All files access is off — android/data, android/obb and protected folders stay hidden.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            RoundedTextButton(onClick = onGrant) { Text("Allow") }
        }
    }
}

@Composable
private fun TransferConflictDialog(
    pending: PendingTransfer,
    onDismiss: () -> Unit,
    onResolve: (ConflictPolicy) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 20.dp
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            CoolIcons.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${pending.conflicts.size} conflict" +
                                if (pending.conflicts.size == 1) "" else "s",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (pending.move) "Move into ${pending.destination.name}" else "Copy into ${pending.destination.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                pending.conflicts.take(4).forEach { conflict ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (conflict.isDirectory) {
                                CoolIcons.FolderOpen
                            } else {
                                CoolIcons.Storage
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = conflict.source.name,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "exists",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (pending.conflicts.size > 4) {
                    Text(
                        text = "+${pending.conflicts.size - 4} more",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 23.dp, top = 2.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                ConflictOption(
                    title = "Keep both",
                    subtitle = "Copy the new item under a new name",
                    icon = CoolIcons.ContentCopy,
                    onClick = { onResolve(ConflictPolicy.KEEP_BOTH) }
                )
                ConflictOption(
                    title = "Skip existing",
                    subtitle = "Leave the destination untouched",
                    icon = CoolIcons.Close,
                    onClick = { onResolve(ConflictPolicy.SKIP) }
                )
                ConflictOption(
                    title = "Overwrite",
                    subtitle = "Replace existing files",
                    icon = CoolIcons.Refresh,
                    destructive = true,
                    onClick = { onResolve(ConflictPolicy.OVERWRITE) }
                )
                ConflictOption(
                    title = "Merge folders",
                    subtitle = "Combine folders, overwrite same-name files",
                    icon = CoolIcons.FolderOpen,
                    onClick = { onResolve(ConflictPolicy.MERGE) }
                )
                Spacer(Modifier.height(6.dp))
                DialogCancelButton(onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun ConflictOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecycleBinDialog(
    entries: List<BinEntry>,
    onDismiss: () -> Unit,
    onRestore: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onEmpty: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 20.dp
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Recycle Bin", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (entries.isEmpty()) {
                                "Empty · items are kept for 30 days"
                            } else {
                                "${entries.size} items · auto-deleted after 30 days"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(CoolIcons.Close, contentDescription = "Close")
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (entries.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            CoolIcons.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Deleted items will appear here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(entries, key = { it.id }) { entry ->
                            BinRow(
                                entry = entry,
                                onRestore = { onRestore(listOf(entry.id)) },
                                onDelete = { onDelete(listOf(entry.id)) }
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DialogCancelButton(
                            label = "Empty bin",
                            destructive = true,
                            onClick = onEmpty
                        )
                        Spacer(Modifier.weight(1f))
                        DialogConfirmButton(label = "Close", onClick = onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun BinRow(entry: BinEntry, onRestore: () -> Unit, onDelete: () -> Unit) {
    val item = FileItem(
        name = entry.name,
        path = entry.originalPath,
        isDirectory = entry.isDirectory,
        size = entry.size,
        lastModified = entry.deletedAt
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileTypeBadge(item, size = 34.dp)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "From ${entry.originalParent}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatBytes(entry.size)} · ${formatDate(entry.deletedAt)}",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
        IconButton(onClick = onRestore, modifier = Modifier.size(32.dp)) {
            Icon(
                CoolIcons.Restore,
                contentDescription = "Restore",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(
                CoolIcons.DeleteOutline,
                contentDescription = "Delete permanently",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun VolumePickerDialog(
    volumes: List<Volume>,
    currentPath: String,
    paneIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Volume) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 20.dp
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Choose volume", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Pane ${paneIndex + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(CoolIcons.Close, contentDescription = "Close")
                    }
                }
                Spacer(Modifier.height(10.dp))
                volumes.forEach { volume ->
                    val selected = volume.path == currentPath
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable { onSelect(volume) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (volume.isRemovable) {
                                    CoolIcons.SdCard
                                } else {
                                    CoolIcons.Storage
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = volume.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = volume.path,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = CoolIcons.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun PaneDivider(
    ratio: Float,
    containerWidthPx: Float,
    onDrag: (Float) -> Unit,
    onCommit: (Float) -> Unit
) {
    val latestRatio by rememberUpdatedState(ratio)
    val dragState = rememberDraggableState { delta ->
        onDrag((latestRatio + delta / containerWidthPx).coerceIn(0.3f, 0.7f))
    }
    Box(
        modifier = Modifier
            .width(2.dp)
            .fillMaxHeight()
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStopped = { onCommit(latestRatio) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .width(1.5.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
        )
    }
}

@Composable
private fun SelectionPill(
    count: Int,
    bytes: Long,
    onClear: () -> Unit
) {
    Surface(
        onClick = onClear,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                CoolIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$count selected · ${formatBytes(bytes)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                CoolIcons.Close,
                contentDescription = "Clear selection",
                tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun OperationsPill(running: List<OperationUi>, onClick: () -> Unit) {
    val current = running.firstOrNull() ?: return
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                progress = { current.progress },
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "${current.title} · ${(current.progress * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (running.size > 1) {
                Text(
                    text = "+${running.size - 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                CoolIcons.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OperationsSheet(
    operations: List<OperationUi>,
    onCancel: (Long) -> Unit,
    onClearFinished: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Operations", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            RoundedTextButton(onClick = onClearFinished, enabled = operations.any { it.finished }) {
                Text("Clear finished")
            }
        }
        if (operations.isEmpty()) {
            Text(
                "Nothing in the queue.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }
        LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
            items(operations, key = { it.id }) { op ->
                OperationRow(op = op, onCancel = onCancel)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun OperationRow(op: OperationUi, onCancel: (Long) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when (op.type) {
                OperationType.COPY -> CoolIcons.ContentCopy
                OperationType.MOVE -> CoolIcons.DriveFileMove
                OperationType.DELETE -> CoolIcons.DeleteOutline
                OperationType.COMPRESS -> CoolIcons.FolderZip
                OperationType.EXTRACT -> CoolIcons.FolderZip
            },
            contentDescription = null,
            tint = when {
                op.failed -> MaterialTheme.colorScheme.error
                op.finished -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = op.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = op.detail.ifEmpty { if (op.running) "Working…" else "" },
                style = MaterialTheme.typography.labelMedium,
                color = if (op.failed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (op.running) {
                LinearProgressIndicator(
                    progress = { op.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }
        if (op.running) {
            RoundedTextButton(onClick = { onCancel(op.id) }) { Text("Cancel") }
        } else {
            Icon(
                imageVector = if (op.failed) CoolIcons.ErrorOutline else CoolIcons.Check,
                contentDescription = null,
                tint = if (op.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .size(18.dp)
            )
        }
    }
}

@Composable
private fun VolumeDrawer(
    volumes: List<com.nira.explorer.data.model.Volume>,
    options: MenuOptionState,
    actions: MenuActions,
    onVolumeClick: (String) -> Unit,
    onBeforeAction: () -> Unit,
    animated: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(top = 24.dp)
    ) {
        Text(
            "Nira Explorer",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            Text(
                "Volumes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 10.dp, top = 18.dp, bottom = 6.dp)
            )
            volumes.forEach { volume ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onVolumeClick(volume.path) }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (volume.isRemovable) CoolIcons.SdCard else CoolIcons.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(volume.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            volume.path,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            MenuOptionsContent(
                options = options,
                actions = actions,
                onBeforeAction = onBeforeAction,
                animated = animated
            )
        }
        Text(
            text = "Version 1.0.0",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun SearchDialog(
    initialWholePhone: Boolean,
    currentPath: String,
    onDismiss: () -> Unit,
    onSearch: (SearchOptions) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var contains by remember { mutableStateOf("") }
    var wholePhone by remember { mutableStateOf(initialWholePhone) }
    var subdirectories by remember { mutableStateOf(true) }
    var matchCase by remember { mutableStateOf(false) }
    var regex by remember { mutableStateOf(false) }
    var sizeFilter by remember { mutableStateOf(SizeFilter.ANY) }
    var timeFilter by remember { mutableStateOf(TimeFilter.ANY) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val valid = query.isNotBlank() || contains.isNotBlank() ||
        sizeFilter != SizeFilter.ANY || timeFilter != TimeFilter.ANY

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 28.dp
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            CoolIcons.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Search",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        )
                        Text(
                            text = if (wholePhone) "Whole phone storage" else currentPath,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            CoolIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "File name contains…",
                    focus = focus
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    "ADVANCED",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                SearchCheckRow(
                    label = "Search subdirectories",
                    checked = subdirectories
                ) { subdirectories = it }
                Row {
                    SearchCheckRow(
                        label = "Match case",
                        checked = matchCase,
                        modifier = Modifier.weight(1f)
                    ) { matchCase = it }
                    SearchCheckRow(
                        label = "Regex",
                        checked = regex,
                        modifier = Modifier.weight(1f)
                    ) { regex = it }
                }

                Spacer(Modifier.height(6.dp))

                SearchField(
                    value = contains,
                    onValueChange = { contains = it },
                    placeholder = "Text inside files (optional)"
                )
                Text(
                    "Content search reads the first 2 MiB of each file and stops at 300 results.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    "SIZE",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SearchFilterChip("Any", sizeFilter == SizeFilter.ANY) { sizeFilter = SizeFilter.ANY }
                    SearchFilterChip("< 1 MB", sizeFilter == SizeFilter.UNDER_1MB) { sizeFilter = SizeFilter.UNDER_1MB }
                    SearchFilterChip("1–10 MB", sizeFilter == SizeFilter.ONE_TO_10MB) { sizeFilter = SizeFilter.ONE_TO_10MB }
                    SearchFilterChip("10–100 MB", sizeFilter == SizeFilter.TEN_TO_100MB) { sizeFilter = SizeFilter.TEN_TO_100MB }
                    SearchFilterChip("> 100 MB", sizeFilter == SizeFilter.OVER_100MB) { sizeFilter = SizeFilter.OVER_100MB }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    "MODIFIED",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SearchFilterChip("Any time", timeFilter == TimeFilter.ANY) { timeFilter = TimeFilter.ANY }
                    SearchFilterChip("Today", timeFilter == TimeFilter.TODAY) { timeFilter = TimeFilter.TODAY }
                    SearchFilterChip("7 days", timeFilter == TimeFilter.WEEK) { timeFilter = TimeFilter.WEEK }
                    SearchFilterChip("30 days", timeFilter == TimeFilter.MONTH) { timeFilter = TimeFilter.MONTH }
                }

                Spacer(Modifier.height(18.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    DialogCancelButton(onClick = onDismiss)
                    Spacer(Modifier.weight(1f))
                    DialogConfirmButton(label = "Search", enabled = valid) {
                        onSearch(
                            SearchOptions(
                                query = query,
                                wholePhone = wholePhone,
                                includeSubdirectories = subdirectories,
                                matchCase = matchCase,
                                regex = regex,
                                containsText = contains,
                                sizeFilter = sizeFilter,
                                timeFilter = timeFilter
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchScopeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent
        )
    ) {
        Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun SearchCheckRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    val boxShape = RoundedCornerShape(7.dp)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(boxShape)
                .background(if (checked) MaterialTheme.colorScheme.primary else Color.Transparent)
                .border(
                    1.5.dp,
                    if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    boxShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    CoolIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SearchFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        }
    ) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    focus: FocusRequester? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                placeholder,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            textStyle = TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .let { if (focus != null) it.focusRequester(focus) else it }
        )
    }
}

@Composable
private fun ArchiveBrowserDialog(
    archive: FileItem,
    onDismiss: () -> Unit,
    onExtractAll: () -> Unit,
    onExtractEntry: (String) -> Unit,
    onOpenText: (String) -> Unit
) {
    val viewModel = hiltViewModel<ExplorerViewModel>()
    var currentPath by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<com.nira.explorer.data.FileRepository.ArchiveItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(archive, currentPath) {
        loading = true
        entries = withContext(Dispatchers.IO) { viewModel.archiveEntries(archive) }
        loading = false
    }
    val visible = entries.filter { entry ->
        val parent = entry.path.substringBeforeLast('/', "")
        parent == currentPath
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable(onClick = {
                                if (currentPath.isEmpty()) onDismiss() else currentPath = currentPath.substringBeforeLast('/', "")
                            }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (currentPath.isEmpty()) CoolIcons.Close else CoolIcons.ArrowBack,
                            contentDescription = "Back",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(archive.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (currentPath.isEmpty()) "Archive contents" else currentPath,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (visible.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Empty folder", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 480.dp)) {
                        items(visible, key = { it.path }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (entry.isDirectory) {
                                            currentPath = entry.path
                                        } else if (com.nira.explorer.data.FileRepository.isTextFile(entry.name)) {
                                            onOpenText(entry.path)
                                        } else {
                                            onExtractEntry(entry.path)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (entry.isDirectory) CoolIcons.Folder else CoolIcons.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(entry.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!entry.isDirectory) {
                                        Text(
                                            formatBytes(entry.size),
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (!entry.isDirectory && !com.nira.explorer.data.FileRepository.isTextFile(entry.name)) {
                                    IconButton(onClick = { onExtractEntry(entry.path) }, modifier = Modifier.size(32.dp)) {
                                        Icon(CoolIcons.ArrowDownward, "Extract", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = onExtractAll)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(CoolIcons.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Extract all", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ArchiveTextDialog(
    archive: FileItem,
    entryPath: String,
    onDismiss: () -> Unit
) {
    val viewModel = hiltViewModel<ExplorerViewModel>()
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(archive, entryPath) {
        text = withContext(Dispatchers.IO) { viewModel.readArchiveEntry(archive, entryPath) }
        loading = false
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entryPath.substringAfterLast('/'), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                val editable = archive.name.lowercase().endsWith(".zip")
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    BasicTextField(
                        value = text,
                        onValueChange = { if (editable) text = it },
                        readOnly = !editable,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 460.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                    )
                    if (editable) {
                        Spacer(Modifier.height(8.dp))
                        Row {
                            Spacer(Modifier.weight(1f))
                            RoundedButton(onClick = {
                                viewModel.updateZipEntry(archive, entryPath, text)
                                onDismiss()
                            }) { Text("Save") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextEditorDialog(
    file: FileItem,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var truncated by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    val lang = file.name.substringAfterLast('.', "").lowercase()
    val scroll = rememberScrollState()
    LaunchedEffect(file) {
        val preview = withContext(Dispatchers.IO) {
            val f = File(file.path)
            if (f.length() > 2 * 1024 * 1024) {
                // Large files are preview-only so Save can never truncate the original.
                com.nira.explorer.data.FileRepository.readChunk(f, 0, 512 * 1024).toString(Charsets.UTF_8) to true
            } else {
                runCatching { f.readText() }.getOrDefault("") to false
            }
        }
        text = preview.first
        truncated = preview.second
        loading = false
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(file.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    if (truncated) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                        ) {
                            Text(
                                "Large file — read-only preview (first 512 KB).",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.verticalScroll(scroll).padding(end = 6.dp)) {
                            text.lines().forEachIndexed { i, _ ->
                                Text("${i + 1}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
                            }
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 200.dp, max = 360.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(8.dp)
                                .verticalScroll(scroll),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                            visualTransformation = SyntaxHighlightTransformation(lang),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = find, onValueChange = { find = it }, label = { Text("Find") }, modifier = Modifier.weight(1f), textStyle = TextStyle(fontSize = 12.sp))
                        Spacer(Modifier.width(6.dp))
                        OutlinedTextField(value = replace, onValueChange = { replace = it }, label = { Text("Replace") }, modifier = Modifier.weight(1f), textStyle = TextStyle(fontSize = 12.sp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = useRegex, onClick = { useRegex = !useRegex }, label = { Text("Regex") })
                        Spacer(Modifier.weight(1f))
                        RoundedTextButton(onClick = {
                            text = try {
                                if (useRegex) text.replace(Regex(find), replace) else text.replace(find, replace)
                            } catch (e: Exception) { text }
                        }) { Text("Replace all") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Spacer(Modifier.weight(1f))
                        RoundedButton(
                            onClick = {
                                if (!truncated) {
                                    saving = true
                                    scope.launch {
                                        withContext(Dispatchers.IO) { runCatching { File(file.path).writeText(text) } }
                                        saving = false
                                        onSaved()
                                        onDismiss()
                                    }
                                }
                            },
                            enabled = !saving && !truncated
                        ) {
                            Text(when { truncated -> "Read-only"; saving -> "Saving…"; else -> "Save" })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DexStringsDialog(file: FileItem, onDismiss: () -> Unit) {
    var strings by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(file) {
        strings = withContext(Dispatchers.IO) { com.nira.explorer.data.FileRepository.extractAsciiStrings(File(file.path)) }
        loading = false
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Strings: ${file.name}", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    Text("${strings.size} strings found", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(Modifier.heightIn(max = 520.dp)) {
                        items(strings.take(2000)) { s ->
                            Text(s, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(vertical = 1.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImagePopupDialog(images: List<FileItem>, initialIndex: Int, onDismiss: () -> Unit) {
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0)), pageCount = { images.size })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.Black
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val file = images[page]
                    var bitmap by remember(file) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                    var loading by remember(file) { mutableStateOf(true) }
                    LaunchedEffect(file) {
                        bitmap = withContext(Dispatchers.IO) {
                            runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()
                        }
                        loading = false
                    }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (loading) {
                            CircularProgressIndicator(color = Color.White)
                        } else if (bitmap == null) {
                            Text("Unable to load image", color = Color.White)
                        } else {
                            var scale by remember { mutableStateOf(1f) }
                            var offsetX by remember { mutableStateOf(0f) }
                            var offsetY by remember { mutableStateOf(0f) }
                            val state = rememberTransformableState { zoomChange, panChange, _ ->
                                scale = (scale * zoomChange).coerceIn(1f, 5f)
                                offsetX += panChange.x
                                offsetY += panChange.y
                            }
                            Image(
                                bitmap = bitmap!!,
                                contentDescription = file.name,
                                modifier = Modifier.fillMaxSize()
                                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offsetX, translationY = offsetY)
                                    .transformable(state),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
                // page indicator
                if (images.size > 1) {
                    Text(
                        "${pagerState.currentPage + 1} / ${images.size}",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.2f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(CoolIcons.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun VectorViewerDialog(file: FileItem, onDismiss: () -> Unit) {
    var bitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(file) {
        bitmap = withContext(Dispatchers.IO) { com.nira.explorer.data.FileRepository.decodeVectorBitmap(File(file.path)) }
        loading = false
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.Black
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loading) {
                    CircularProgressIndicator(color = Color.White)
                } else if (bitmap == null) {
                    Text("Unable to render vector", color = Color.White)
                } else {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = file.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.2f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(CoolIcons.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun DexBrowserDialog(file: FileItem, onDismiss: () -> Unit) {
    val viewModel = hiltViewModel<ExplorerViewModel>()
    val scope = rememberCoroutineScope()
    var classes by remember { mutableStateOf<List<String>>(emptyList()) }
    var strings by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<String?>(null) }
    var view by remember { mutableStateOf(0) } // 0 classes, 1 strings, 2 methods
    var treeView by remember { mutableStateOf(false) }
    var selectedClasses by remember { mutableStateOf<Set<String>>(emptySet()) }
    var smali by remember { mutableStateOf("") }
    var smaliLoading by remember { mutableStateOf(false) }
    var methods by remember { mutableStateOf<List<String>>(emptyList()) }
    var decompiled by remember { mutableStateOf<String?>(null) }
    var decompiling by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceWith by remember { mutableStateOf("") }
    var listSearch by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    LaunchedEffect(file) {
        classes = viewModel.dexClassNames(file)
        strings = viewModel.dexStrings(file)
        loading = false
    }
    LaunchedEffect(selected) {
        if (selected != null) {
            smaliLoading = true
            smali = viewModel.dexSmali(file, selected!!)
            methods = viewModel.dexMethods(file, selected!!)
            decompiled = null
            smaliLoading = false
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 720.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) { Icon(CoolIcons.Close, "Close", modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Dex Browser", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(file.name, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider()
                // quick-find search (classes/strings)
                if (selected == null) {
                    BasicTextField(
                        value = listSearch,
                        onValueChange = { listSearch = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .padding(10.dp),
                        textStyle = TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface),
                        singleLine = true,
                        decorationBox = { inner -> if (listSearch.isEmpty()) Text("Search ${if (view == 0) "classes" else "strings"}...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) else inner() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Classes", "Strings").forEachIndexed { i, label ->
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .background(if (view == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable { view = i; selected = null }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (view == i) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    // Tree view toggle
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .background(if (treeView) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { treeView = !treeView }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("Tree", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                }
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else if (view == 0 && classes.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("No classes found") }
                } else if (view == 1 && strings.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("No strings found") }
                } else if (selected == null && view == 0) {
                    // batch delete bar
                    if (selectedClasses.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${selectedClasses.size} selected", fontSize = 12.sp, modifier = Modifier.weight(1f))
                            RoundedButton(
                                onClick = {
                                    deleting = true
                                    scope.launch {
                                        val res = viewModel.deleteDexClasses(file, selectedClasses.toList())
                                        deleting = false
                                        if (res.isSuccess) {
                                            classes = classes.filter { it !in selectedClasses }
                                            selectedClasses = emptySet()
                                            viewModel.send(UiEvent.Message("Deleted"))
                                        } else {
                                            viewModel.send(UiEvent.Message(res.exceptionOrNull()?.message ?: "Delete failed"))
                                        }
                                    }
                                },
                                enabled = !deleting
                            ) { Text(if (deleting) "Deleting..." else "Delete selected") }
                        }
                    }
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 560.dp)) {
                        val filtered = if (listSearch.isBlank()) classes else classes.filter { it.contains(listSearch, ignoreCase = true) }
                        val displayList = if (treeView) {
                            filtered.groupBy { it.substringBeforeLast('/', "").ifEmpty { "(default)" } }
                                .flatMap { (pkg, clsList) -> listOf("__PKG__$pkg") + clsList }
                        } else filtered
                        items(displayList) { item ->
                            if (item.startsWith("__PKG__")) {
                                Text(item.removePrefix("__PKG__"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                            } else {
                                val cls = item
                                val isSel = cls in selectedClasses
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            if (selectedClasses.isNotEmpty()) {
                                                selectedClasses = if (isSel) selectedClasses - cls else selectedClasses + cls
                                            } else {
                                                selected = cls
                                                smaliLoading = true
                                            }
                                        }
                                        .background(if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(CoolIcons.InsertDriveFile, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(10.dp))
                                    Text(cls, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    // long-press to toggle selection
                                    Box(
                                        modifier = Modifier.size(24.dp).clickable { selectedClasses = if (isSel) selectedClasses - cls else selectedClasses + cls },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSel) Icon(CoolIcons.Check, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                } else if (view == 1 && selected == null) {
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 600.dp)) {
                        items(if (listSearch.isBlank()) strings else strings.filter { it.contains(listSearch, ignoreCase = true) }) { s ->
                            Text(s, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable { selected = null },
                            contentAlignment = Alignment.Center
                        ) { Icon(CoolIcons.ArrowBack, "Back", modifier = Modifier.size(16.dp)) }
                        Spacer(Modifier.width(8.dp))
                        Text(selected!!, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    if (smaliLoading) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else {
                        val scope = rememberCoroutineScope()
                        var saving by remember { mutableStateOf(false) }
                        var showJava by remember { mutableStateOf(false) }
                        var javaCode by remember { mutableStateOf("") }
                        var loadingJava by remember { mutableStateOf(false) }
                        // methods chips
                        if (methods.isNotEmpty()) {
                            LazyRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(methods) { m ->
                                    Box(
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) { Text(m, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1) }
                                }
                            }
                        }
                        // search/replace bar
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)).padding(6.dp),
                                textStyle = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface),
                                singleLine = true,
                                decorationBox = { inner -> if (searchQuery.isEmpty()) Text("Search...", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) else inner() }
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)).clickable {
                                    if (searchQuery.isNotEmpty()) smali = smali.replace(searchQuery, replaceWith)
                                }.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) { Text("Replace", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
                        }
                        BasicTextField(
                            value = if (showJava) javaCode else smali,
                            onValueChange = { if (!showJava) smali = it },
                            readOnly = showJava,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 360.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .clickable {
                                        if (!showJava) {
                                            decompiling = true
                                            scope.launch {
                                                javaCode = viewModel.dexDecompile(file, selected!!)
                                                decompiling = false
                                                showJava = true
                                            }
                                        } else {
                                            showJava = false
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) { Text(if (decompiling) "Decompiling..." else if (showJava) "Show Smali" else "Decompile Java", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
                            Spacer(Modifier.weight(1f))
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                    .background(if (!saving && !showJava) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                                    .clickable(enabled = !saving && !showJava) {
                                        saving = true
                                        scope.launch {
                                            val res = viewModel.saveDexClass(file, selected!!, smali)
                                            saving = false
                                            if (res.isSuccess) viewModel.send(UiEvent.Message("Saved")) else viewModel.send(UiEvent.Message(res.exceptionOrNull()?.message ?: "Save failed"))
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(if (saving) "Saving..." else "Save", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
                        }
                    }
                }
                }
            }
        }
}

private enum class CreateKind { FOLDER, FILE }

/** Soft rounded Cancel used by every dialog so no popup falls back to a stock text button. */
@Composable
private fun DialogCancelButton(
    label: String = "Cancel",
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.12f)
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun DialogConfirmButton(
    label: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val base = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val content = if (destructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) base else base.copy(alpha = 0.35f)
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = content,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun CreateDialog(
    onDismiss: () -> Unit,
    onConfirm: (CreateKind, String) -> Unit
) {
    var kind by remember { mutableStateOf(CreateKind.FOLDER) }
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val valid = name.isNotBlank()

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 28.dp
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (kind == CreateKind.FOLDER) CoolIcons.Folder else CoolIcons.InsertDriveFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Create new",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        )
                        Text(
                            if (kind == CreateKind.FOLDER) "A new empty folder" else "A new empty file",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            CoolIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CreateTypeTab(
                        label = "Folder",
                        icon = CoolIcons.Folder,
                        selected = kind == CreateKind.FOLDER,
                        onClick = { kind = CreateKind.FOLDER },
                        modifier = Modifier.weight(1f)
                    )
                    CreateTypeTab(
                        label = "File",
                        icon = CoolIcons.InsertDriveFile,
                        selected = kind == CreateKind.FILE,
                        onClick = { kind = CreateKind.FILE },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (kind == CreateKind.FILE) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(".txt", ".md", ".json", ".html", ".sh", ".kt").forEach { ext ->
                            Surface(
                                onClick = { name = "new$ext" },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            ) {
                                Text(
                                    ext,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    "NAME",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    if (name.isEmpty()) {
                        Text(
                            if (kind == CreateKind.FOLDER) "Folder name" else "File name",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Created inside the active pane",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(20.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    DialogCancelButton(onClick = onDismiss)
                    Spacer(Modifier.weight(1f))
                    Surface(
                        onClick = { if (valid) onConfirm(kind, name.trim()) },
                        enabled = valid,
                        shape = RoundedCornerShape(16.dp),
                        color = if (valid) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                CoolIcons.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                if (kind == CreateKind.FOLDER) "Create folder" else "Create file",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateTypeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun TextPromptDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 28.dp
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.11f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            CoolIcons.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        )
                        Text(
                            label,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            CoolIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    label.uppercase(),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    if (value.isEmpty()) {
                        Text(
                            label,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = { value = it },
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DialogCancelButton(onClick = onDismiss)
                    Spacer(Modifier.weight(1f))
                    DialogConfirmButton(
                        label = confirmLabel,
                        enabled = value.isNotBlank(),
                        onClick = { onConfirm(value.trim()) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 36.dp)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 28.dp
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF343B55), Color(0xFF1C2030))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "N",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Nira Explorer",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            )
                            Text(
                                "Version 1.0.0",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(
                                CoolIcons.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "A dual-pane file manager built for speed, clarity and control.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(Modifier.padding(20.dp)) {
                    AboutFeature(
                        icon = CoolIcons.VerticalSplit,
                        title = "Dual panes",
                        text = "Two independent folders side by side, each remembering where it was."
                    )
                    AboutFeature(
                        icon = CoolIcons.Search,
                        icon2 = CoolIcons.FolderZip,
                        title = "Search and archive",
                        text = "Volume-wide search, zip creation and a 30-day recycle bin."
                    )
                    AboutFeature(
                        icon = CoolIcons.Palette,
                        title = "Made yours",
                        text = "Monochrome base, optional Monet colour and dark theme."
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        "Built with Kotlin, Jetpack Compose and Hilt.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Icons: Coolicons by Kryston Schwarze (MIT).",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            Modifier.padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Close",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutFeature(
    icon: ImageVector,
    title: String,
    text: String,
    icon2: ImageVector? = null
) {
    Row(
        modifier = Modifier.padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            if (icon2 != null) {
                Icon(
                    icon2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(11.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 15.sp
            )
        }
    }
}

private fun defaultArchiveName(items: List<FileItem>): String {
    val single = items.singleOrNull()
    return if (single != null && !single.isDirectory) {
        single.name.substringBeforeLast('.').ifEmpty { "Archive" } + ".zip"
    } else {
        "Archive.zip"
    }
}

private fun mimeOf(name: String): String {
    val extension = name.substringAfterLast('.', "").lowercase()
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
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

private fun uriFor(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareableFile(context, file))

private fun openExternally(context: Context, item: FileItem) {
    val file = File(item.path)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uriFor(context, file), mimeOf(item.name))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

private fun shareFiles(context: Context, items: List<FileItem>) {
    val files = items.filterNot { it.isDirectory }
        .map { File(it.path) }
        .filter { it.exists() }
    if (files.isEmpty()) return

    val uris = ArrayList(files.map { uriFor(context, it) })
    val intent = if (files.size == 1) {
        Intent(Intent.ACTION_SEND)
            .setType(mimeOf(files.first().name))
            .putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType("*/*")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
@Composable
private fun InstalledAppsDialog(currentPath: String, onDismiss: () -> Unit, onExported: () -> Unit = {}) {
    val context = LocalContext.current
    val pm = context.packageManager
    val scope = rememberCoroutineScope()
    var showSystem by remember { mutableStateOf(false) }
    var batchMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateOf<Set<String>>(emptySet()) }
    var detail by remember { mutableStateOf<android.content.pm.ApplicationInfo?>(null) }
    var query by remember { mutableStateOf("") }
    var apps by remember {
        mutableStateOf<List<Triple<android.content.pm.ApplicationInfo, android.content.pm.PackageInfo?, Long>>>(emptyList())
    }
    var appsLoading by remember { mutableStateOf(true) }
    LaunchedEffect(showSystem, query) {
        appsLoading = true
        // Debounce typing so a full package scan does not run on every keystroke.
        if (query.isNotEmpty()) kotlinx.coroutines.delay(180)
        apps = withContext(Dispatchers.IO) {
            pm.getInstalledApplications(android.content.pm.PackageManager.GET_META_DATA)
                .filter { showSystem || (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
                .filter { query.isBlank() || it.loadLabel(pm).toString().contains(query, true) || it.packageName.contains(query, true) }
                .map { info ->
                    val pkgInfo = runCatching { pm.getPackageInfo(info.packageName, 0) }.getOrNull()
                    val size = runCatching { java.io.File(info.sourceDir).length() }.getOrDefault(0L)
                    Triple(info, pkgInfo, size)
                }
                .sortedBy { it.first.loadLabel(pm).toString() }
        }
        appsLoading = false
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 700.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Installed apps", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(CoolIcons.Close, contentDescription = "Close") }
                }
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search apps") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = !showSystem, onClick = { showSystem = false }, label = { Text("User") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = showSystem, onClick = { showSystem = true }, label = { Text("System") })
                    Spacer(Modifier.weight(1f))
                    FilterChip(selected = batchMode, onClick = { batchMode = !batchMode; selected.value = emptySet() }, label = { Text("Batch") })
                }
                if (batchMode && selected.value.isNotEmpty()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        RoundedButton(onClick = {
                            selected.value.forEach { pkg ->
                                val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
                                context.startActivity(intent)
                            }
                        }) { Text("Uninstall selected (${selected.value.size})") }
                    }
                }
                if (appsLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                }
                LazyColumn(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        items(apps) { (info, pkgInfo, size) ->
                            val label = info.loadLabel(pm).toString()
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { detail = info }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (batchMode) {
                                    Checkbox(
                                        checked = info.packageName in selected.value,
                                        onCheckedChange = { checked ->
                                            selected.value = if (checked) selected.value + info.packageName else selected.value - info.packageName
                                        }
                                    )
                                }
                                Image(bitmap = info.loadIcon(pm).toBitmap().asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(info.packageName, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatBytes(size)} • ${pkgInfo?.versionName ?: ""}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row {
                                    IconButton(onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                val dest = java.io.File(currentPath, "$label.apk")
                                                java.io.File(info.sourceDir).copyTo(dest, overwrite = true)
                                                withContext(Dispatchers.Main) { onExported(); Toast.makeText(context, "Exported to ${dest.absolutePath}", Toast.LENGTH_SHORT).show() }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) { Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show() }
                                            }
                                        }
                                    }) { Icon(CoolIcons.Share, contentDescription = "Export APK") }
                                    IconButton(onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            if (com.nira.explorer.data.RootShell.isAvailable()) {
                                                com.nira.explorer.data.RootShell.disablePackage(info.packageName)
                                                withContext(Dispatchers.Main) { Toast.makeText(context, "Frozen ${info.packageName}", Toast.LENGTH_SHORT).show() }
                                            } else {
                                                withContext(Dispatchers.Main) { Toast.makeText(context, "Root required to freeze", Toast.LENGTH_SHORT).show() }
                                            }
                                        }
                                    }) { Icon(Icons.Filled.AcUnit, contentDescription = "Freeze") }
                                    IconButton(onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                val dir = java.io.File(currentPath, info.packageName)
                                                dir.mkdirs()
                                                java.io.File(info.sourceDir).copyTo(java.io.File(dir, java.io.File(info.sourceDir).name), overwrite = true)
                                                info.splitSourceDirs?.forEach { split ->
                                                                                                    java.io.File(split).copyTo(java.io.File(dir, java.io.File(split).name), overwrite = true)
                                        }
                                        withContext(Dispatchers.Main) { onExported(); Toast.makeText(context, "Exported split APK to ${dir.absolutePath}", Toast.LENGTH_SHORT).show() }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) { Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show() }
                                            }
                                        }
                                    }) { Icon(CoolIcons.FolderZip, contentDescription = "Export split") }
                                    IconButton(onClick = {
                                        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${info.packageName}"))
                                        context.startActivity(intent)
                                    }) { Icon(CoolIcons.DeleteOutline, contentDescription = "Uninstall") }
                                }
                            }
                        }
                    }
                }
            }
        }
    detail?.let { info ->
        val pkgInfo = runCatching { pm.getPackageInfo(info.packageName, android.content.pm.PackageManager.GET_PERMISSIONS) }.getOrNull()
        Dialog(onDismissRequest = { detail = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 24.dp
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(bitmap = info.loadIcon(pm).toBitmap().asImageBitmap(), contentDescription = null, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(info.loadLabel(pm).toString(), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(info.packageName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { detail = null }) { Icon(CoolIcons.Close, contentDescription = "Close") }
                    }
                    Spacer(Modifier.height(16.dp))
                    val rows = listOf(
                        "Version" to "${pkgInfo?.versionName ?: "?"} (${pkgInfo?.let { androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(it) } ?: 0})",
                        "Size" to formatBytes(java.io.File(info.sourceDir).length()),
                        "APK path" to info.sourceDir,
                        "Installed" to (pkgInfo?.firstInstallTime?.let { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(it)) } ?: "?"),
                        "Updated" to (pkgInfo?.lastUpdateTime?.let { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(it)) } ?: "?")
                    )
                    rows.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                            Text(k, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.width(90.dp), color = MaterialTheme.colorScheme.primary)
                            Text(v, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val perms = pkgInfo?.requestedPermissions ?: emptyArray()
                    Text("Permissions (${perms.size})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                        perms.forEach { Text("• $it", fontSize = 11.sp) }
                        if (perms.isEmpty()) Text("None", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(16.dp))
                    RoundedButton(onClick = { detail = null }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Text("Close")
                    }
                }
            }
        }
    }
    return
}

@Composable
private fun HexEditorDialog(item: FileItem, onDismiss: () -> Unit) {
    var bytes by remember { mutableStateOf<ByteArray?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(item) {
        bytes = withContext(Dispatchers.IO) {
            runCatching {
                com.nira.explorer.data.FileRepository.readChunk(File(item.path), 0, 65536)
            }.getOrNull()
        }
        loading = false
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hex: ${item.name}", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp)) }
                }
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    val data = bytes ?: byteArrayOf()
                    LazyColumn(Modifier.heightIn(max = 520.dp)) {
                        val rows = (data.size + 15) / 16
                        items(rows) { r ->
                            val start = r * 16
                            val chunk = data.sliceArray(start until minOf(start + 16, data.size))
                            val hex = chunk.joinToString(" ") { "%02X".format(it) }
                            val ascii = chunk.map { c -> if (c in 32..126) c.toInt().toChar() else '.' }.joinToString("")
                            Row {
                                Text("%08X".format(start), fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Text(hex.padEnd(16 * 3 - 1), fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                Text(ascii, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text("Showing first ${data.size} bytes", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SqliteViewerDialog(item: FileItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tables by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedTable by remember { mutableStateOf<String?>(null) }
    var rows by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    var columns by remember { mutableStateOf<List<String>>(emptyList()) }
    var sql by remember { mutableStateOf("") }
    var sqlResult by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(item) {
        withContext(Dispatchers.IO) {
            try {
                val db = android.database.sqlite.SQLiteDatabase.openDatabase(item.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
                tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                    val list = mutableListOf<String>()
                    while (c.moveToNext()) list += c.getString(0)
                    list
                }
                db.close()
            } catch (e: Exception) {
                sqlResult = "Error: ${e.message}"
            }
        }
        loading = false
    }
    fun loadTable(name: String) {
        if (name !in tables) return
        scope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val db = android.database.sqlite.SQLiteDatabase.openDatabase(item.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
                    db.rawQuery("SELECT * FROM \"$name\" LIMIT 200", null).use { c ->
                        columns = (0 until c.columnCount).map { c.getColumnName(it) }
                        val list = mutableListOf<List<String>>()
                        while (c.moveToNext()) {
                            list += (0 until c.columnCount).map { idx -> c.getString(idx) ?: "NULL" }
                        }
                        rows = list
                    }
                    db.close()
                } catch (e: Exception) {
                    sqlResult = "Error: ${e.message}"
                }
            }
                }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SQLite: ${item.name}", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp)) }
                }
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    LazyRow { items(tables) { t -> FilterChip(selected = selectedTable == t, onClick = { selectedTable = t; loadTable(t) }, label = { Text(t) }) } }
                    Spacer(Modifier.height(6.dp))
                    if (columns.isNotEmpty()) {
                        LazyColumn(Modifier.heightIn(max = 260.dp)) {
                            item {
                                Row { columns.forEach { Text(it, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(4.dp)) } }
                            }
                            items(rows) { r ->
                                Row { r.forEach { Text(it, fontSize = 11.sp, modifier = Modifier.padding(4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = sql, onValueChange = { sql = it }, label = { Text("Raw SQL") }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp))
                    Row {
                        Spacer(Modifier.weight(1f))
                        RoundedButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    try {
                                        val db = android.database.sqlite.SQLiteDatabase.openDatabase(item.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)
                                        db.execSQL(sql)
                                        db.close()
                                        sqlResult = "Executed"
                                    } catch (e: Exception) {
                                        sqlResult = "Error: ${e.message}"
                                    }
                                }
                            }
                        }) { Text("Run") }
                    }
                    if (sqlResult.isNotEmpty()) Text(sqlResult, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}@Composable
private fun RootToolkitDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("755") }
    var owner by remember { mutableStateOf("root:root") }
    var targetPath by remember { mutableStateOf("") }
    var processes by remember { mutableStateOf<List<String>>(emptyList()) }
    var result by remember { mutableStateOf("") }
    var remountRw by remember { mutableStateOf(false) }
    var showProcesses by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 720.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(CoolIcons.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Root toolkit", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(CoolIcons.Close, contentDescription = "Close") }
                }
                if (!com.nira.explorer.data.RootShell.isAvailable()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text("Root not available", color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
                    Text("Target path", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = targetPath,
                        onValueChange = { targetPath = it },
                        placeholder = { Text("/path/to/file or folder") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        textStyle = TextStyle(fontSize = 13.sp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Permissions", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = mode,
                                    onValueChange = { mode = it },
                                    label = { Text("chmod mode") },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = TextStyle(fontSize = 12.sp)
                                )
                                Spacer(Modifier.width(8.dp))
                                RoundedButton(onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        val ok = com.nira.explorer.data.RootShell.chmod(mode, targetPath)
                                        withContext(Dispatchers.Main) { result = if (ok) "chmod applied" else "chmod failed" }
                                    }
                                }, modifier = Modifier.height(56.dp)) { Text("Apply") }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = owner,
                                    onValueChange = { owner = it },
                                    label = { Text("chown owner") },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = TextStyle(fontSize = 12.sp)
                                )
                                Spacer(Modifier.width(8.dp))
                                RoundedButton(onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        val ok = com.nira.explorer.data.RootShell.chown(owner, targetPath)
                                        withContext(Dispatchers.Main) { result = if (ok) "chown applied" else "chown failed" }
                                    }
                                }, modifier = Modifier.height(56.dp)) { Text("Apply") }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("/system remount", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(if (remountRw) "Read-write" else "Read-only", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = remountRw, onCheckedChange = { checked ->
                                remountRw = checked
                                scope.launch(Dispatchers.IO) {
                                    val ok = com.nira.explorer.data.RootShell.remount(checked)
                                    withContext(Dispatchers.Main) { result = if (ok) (if (checked) "remounted rw" else "remounted ro") else "remount failed" }
                                }
                            })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        RoundedButton(onClick = {
                            scope.launch(Dispatchers.IO) {
                                val out = com.nira.explorer.data.RootShell.processList() ?: ""
                                withContext(Dispatchers.Main) { processes = out.lines().take(120); showProcesses = true }
                            }
                        }) { Text("List processes") }
                        Spacer(Modifier.width(8.dp))
                        Text(result, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    }
                    if (showProcesses) {
                        Spacer(Modifier.height(8.dp))
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            LazyColumn(Modifier.heightIn(max = 260.dp).padding(8.dp)) {
                                items(processes) { line ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(line, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val pid = line.trim().split(Regex("\\s+")).getOrNull(1)
                                        if (pid != null && pid.all { it.isDigit() }) {
                                            RoundedTextButton(onClick = {
                                                scope.launch(Dispatchers.IO) {
                                                    com.nira.explorer.data.RootShell.killPid(pid)
                                                    withContext(Dispatchers.Main) { result = "Killed $pid" }
                                                }
                                            }) { Text("Kill", fontSize = 10.sp) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    RoundedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Close") }
                }
            }
        }
    }
    return
}


class SyntaxHighlightTransformation(private val lang: String) : androidx.compose.ui.text.input.VisualTransformation {
    companion object {
        private val cache = android.util.LruCache<String, androidx.compose.ui.text.AnnotatedString>(8)
    }
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val raw = text.text
        // Highlighting the whole buffer on every keystroke is the main editor jank source.
        // Large files fall back to plain text; the editor already gates >2 MB files.
        if (raw.length > 128 * 1024) {
            return androidx.compose.ui.text.input.TransformedText(text, androidx.compose.ui.text.input.OffsetMapping.Identity)
        }
        val key = "$lang:${raw.length}:${raw.hashCode()}"
        cache.get(key)?.let { return androidx.compose.ui.text.input.TransformedText(it, androidx.compose.ui.text.input.OffsetMapping.Identity) }
        val builder = androidx.compose.ui.text.AnnotatedString.Builder(raw)
        val keywords = when (lang) {
            "kt", "kts" -> listOf("fun","val","var","class","interface","object","if","else","when","for","while","return","import","package","true","false","null","const","lateinit","suspend","override","private","public","protected","internal")
            "java" -> listOf("public","private","protected","class","interface","if","else","for","while","return","import","package","true","false","null","new","static","final","void","int","long","boolean","String")
            "py" -> listOf("def","class","if","else","elif","for","while","return","import","from","True","False","None","as","with","try","except","lambda","pass","break","continue")
            "js", "ts", "jsx", "tsx" -> listOf("function","const","let","var","if","else","for","while","return","import","export","class","new","true","false","null","undefined","async","await")
            "xml", "html" -> listOf()
            else -> emptyList()
        }
        fun applyRegex(regex: Regex, style: androidx.compose.ui.text.SpanStyle) {
            regex.findAll(raw).forEach { m ->
                builder.addStyle(style, m.range.first, m.range.last + 1)
            }
        }
        // comments
        when (lang) {
            "py" -> applyRegex(Regex("#.*", RegexOption.MULTILINE), androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(0xFF808080)))
            "xml", "html" -> applyRegex(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(0xFF808080)))
            else -> applyRegex(Regex("//.*", RegexOption.MULTILINE), androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(0xFF808080)))
        }
        // strings
        applyRegex(Regex("\"(?:\\\\.|[^\"\\\\])*\""), androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(0xFF008000)))
        applyRegex(Regex("'(?:\\\\.|[^'\\\\])*'"), androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(0xFF008000)))
        // numbers
        applyRegex(Regex("\\b\\d+\\b"), androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(0xFFFF8C00)))
        // keywords
        if (keywords.isNotEmpty()) {
            applyRegex(Regex("\\b(" + keywords.joinToString("|") + ")\\b"), androidx.compose.ui.text.SpanStyle(color = androidx.compose.ui.graphics.Color(0xFF0000FF), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        }
                 val result = builder.toAnnotatedString()
         cache.put(key, result)
         return androidx.compose.ui.text.input.TransformedText(result, androidx.compose.ui.text.input.OffsetMapping.Identity)
    }
}@Composable
private fun NetworkDialog(currentPath: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = context.getSharedPreferences("nira_network", Context.MODE_PRIVATE)
    fun loadConnections(): List<String> {
        val raw = prefs.getStringSet("conns", emptySet()) ?: emptySet()
        if (raw.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        val migrated = mutableSetOf<String>()
        for (entry in raw) {
            if (com.nira.explorer.data.SecureStore.isEncrypted(entry)) {
                val plain = com.nira.explorer.data.SecureStore.decrypt(entry) ?: continue
                result += plain
                migrated += entry
            } else {
                // Legacy plaintext entry: "$host|$port|$user|$pass".
                val encoded = com.nira.explorer.data.SecureStore.encodeFields(entry.split("|"))
                result += encoded
                migrated += com.nira.explorer.data.SecureStore.encrypt(encoded)
            }
        }
        if (migrated != raw) prefs.edit().putStringSet("conns", migrated).apply()
        return result
    }
    var protocol by remember { mutableStateOf("FTP") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("21") }
    var user by remember { mutableStateOf("anonymous") }
    var pass by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var remoteFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var saved by remember { mutableStateOf(loadConnections()) }
    var qrBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var ftpServerRunning by remember { mutableStateOf(false) }
    var ftpServer by remember { mutableStateOf<org.apache.ftpserver.FtpServer?>(null) }
    var ftpExposeLan by remember { mutableStateOf(false) }
    var ftpCreds by remember { mutableStateOf("") }
    var ftpUserFile by remember { mutableStateOf<java.io.File?>(null) }
    fun saveConn() {
        val entry = com.nira.explorer.data.SecureStore.encrypt(
            com.nira.explorer.data.SecureStore.encodeFields(listOf(host, port, user, pass))
        )
        val set = (prefs.getStringSet("conns", emptySet()) ?: emptySet()).toMutableSet()
        set += entry
        prefs.edit().putStringSet("conns", set).apply()
        saved = loadConnections()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Network (FTP)", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp)) }
                }
                Spacer(Modifier.height(8.dp))
                Row { listOf("FTP","SFTP","SMB","WebDAV").forEach { p -> FilterChip(selected = protocol == p, onClick = { protocol = p }, label = { Text(p) }); Spacer(Modifier.width(4.dp)) } }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host") }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = 12.sp))
                Row {
                    OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, modifier = Modifier.weight(1f), textStyle = TextStyle(fontSize = 12.sp))
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("User") }, modifier = Modifier.weight(1f), textStyle = TextStyle(fontSize = 12.sp))
                }
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 12.sp),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true
                )
                Spacer(Modifier.height(6.dp))
                Row {
                    RoundedButton(onClick = {
                        scope.launch(Dispatchers.IO) {
                            try {
                                val p = port.toIntOrNull() ?: when (protocol) { "SFTP" -> 22; "FTP" -> 21; else -> 80 }
                                val files: List<String> = when (protocol) {
                                    "FTP" -> {
                                        val ftp = org.apache.commons.net.ftp.FTPClient()
                                        ftp.connectTimeout = 15000
                                        ftp.defaultTimeout = 15000
                                        ftp.connect(host, p)
                                        try {
                                            if (!ftp.login(user, pass)) throw java.io.IOException("FTP login failed")
                                            ftp.enterLocalPassiveMode()
                                            ftp.listFiles().map { it.name }.filterNot { it == "." || it == ".." }
                                        } finally {
                                            runCatching { ftp.disconnect() }
                                        }
                                    }
                                    "SFTP" -> {
                                        val jsch = com.jcraft.jsch.JSch()
                                        jsch.hostKeyRepository =
                                            com.nira.explorer.data.PinnedHostKeyRepository.forContext(context)
                                        val session = jsch.getSession(user, host, p)
                                        try {
                                            session.setPassword(pass)
                                            session.setConfig("StrictHostKeyChecking", "yes")
                                            session.connect(15000)
                                            val channel = session.openChannel("sftp") as com.jcraft.jsch.ChannelSftp
                                            try {
                                                channel.connect(15000)
                                                channel.ls(".").map { (it as com.jcraft.jsch.ChannelSftp.LsEntry).filename }
                                                    .filterNot { it == "." || it == ".." }
                                            } finally {
                                                channel.disconnect()
                                            }
                                        } finally {
                                            session.disconnect()
                                        }
                                    }
                                    "SMB" -> {
                                        val url = "smb://$host/$user" // placeholder
                                        listOf("SMB listing not fully implemented")
                                    }
                                    "WebDAV" -> {
                                        val raw = host.trim()
                                        val urlText = when {
                                            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
                                            else -> "https://$raw"
                                        }
                                        val url = java.net.URL(urlText)
                                        if (!url.protocol.equals("https", ignoreCase = true)) {
                                            throw IllegalArgumentException("HTTPS is required for WebDAV")
                                        }
                                        val conn = url.openConnection() as java.net.HttpURLConnection
                                        conn.connectTimeout = 15000
                                        conn.readTimeout = 15000
                                        // Never forward Basic credentials to a redirect target.
                                        conn.instanceFollowRedirects = false
                                        conn.requestMethod = "PROPFIND"
                                        conn.setRequestProperty("Depth", "1")
                                        conn.setRequestProperty("Content-Length", "0")
                                        if (user.isNotEmpty()) {
                                            val auth = android.util.Base64.encodeToString("$user:$pass".toByteArray(), android.util.Base64.NO_WRAP)
                                            conn.setRequestProperty("Authorization", "Basic $auth")
                                        }
                                        val code = conn.responseCode
                                        if (code !in 200..299) throw java.io.IOException("WebDAV HTTP $code")
                                        conn.inputStream.bufferedReader().readText().lines().take(50)
                                    }
                                    else -> emptyList()
                                }
                                withContext(Dispatchers.Main) { remoteFiles = files; status = "Connected: ${files.size} items" }
                            } catch (e: Exception) {
                                // Redact the saved password if a library echoes it back.
                                val safe = e.message
                                    ?.let { if (pass.isNotEmpty()) it.replace(pass, "***") else it }
                                    ?.take(160)
                                withContext(Dispatchers.Main) { status = "Error: ${safe ?: "connection failed"}" }
                            }
                        }
                    }) { Text("Connect") }
                    Spacer(Modifier.width(8.dp))
                    RoundedButton(onClick = { saveConn() }) { Text("Save") }
                    Spacer(Modifier.width(8.dp))
                    RoundedButton(onClick = {
                        try {
                            val writer = com.google.zxing.qrcode.QRCodeWriter()
                            val bitMatrix = writer.encode("$user@$host:$port", com.google.zxing.BarcodeFormat.QR_CODE, 256, 256)
                            val bmp = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.RGB_565)
                            for (x in 0 until 256) for (y in 0 until 256) {
                                bmp.setPixel(x, y, if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                            }
                            qrBitmap = bmp.asImageBitmap()
                        } catch (e: Exception) { status = "QR error: ${e.message}" }
                    }) { Text("QR") }
                }
                if (status.isNotEmpty()) Text(status, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (saved.isNotEmpty()) {
                    Text("Saved connections", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    saved.forEach { entry ->
                        val parts = com.nira.explorer.data.SecureStore.decodeFields(entry)
                        RoundedTextButton(onClick = {
                            host = parts.getOrElse(0) { "" }
                            port = parts.getOrElse(1) { "21" }
                            user = parts.getOrElse(2) { "anonymous" }
                            pass = parts.getOrElse(3) { "" }
                        }) { Text("${parts.getOrElse(0) { "" }}:${parts.getOrElse(1) { "21" }}") }
                    }
                }
                qrBitmap?.let { bm ->
                    Spacer(Modifier.height(8.dp))
                    Image(bitmap = bm, contentDescription = "QR", modifier = Modifier.size(160.dp))
                }
                Text("Local FTP server", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ftpExposeLan, onCheckedChange = { ftpExposeLan = it }, enabled = !ftpServerRunning, modifier = Modifier.size(28.dp))
                    Text("Expose to LAN", fontSize = 11.sp, modifier = Modifier.weight(1f))
                }
                if (ftpExposeLan) {
                    Text(
                        "Any device on your network can connect with the password below.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (ftpServerRunning) "Running on ${if (ftpExposeLan) "LAN" else "127.0.0.1"}:2121" else "Stopped", fontSize = 11.sp, modifier = Modifier.weight(1f))
                    RoundedButton(onClick = {
                        scope.launch(Dispatchers.IO) {
                            if (ftpServerRunning) {
                                ftpServer?.stop()
                                ftpServer = null
                                ftpUserFile?.delete()
                                ftpUserFile = null
                                withContext(Dispatchers.Main) { ftpServerRunning = false; ftpCreds = ""; status = "FTP server stopped" }
                            } else {
                                try {
                                    val ftpUser = "nira"
                                    val ftpPass = java.util.UUID.randomUUID().toString().replace("-", "").take(12)
                                    val userFile = java.io.File(context.cacheDir, "ftpusers.properties")
                                    userFile.writeText(
                                        "ftpserver.user.$ftpUser.homedirectory=$currentPath\n" +
                                            "ftpserver.user.$ftpUser.userpassword=$ftpPass\n" +
                                            "ftpserver.user.$ftpUser.enableflag=true\n" +
                                            "ftpserver.user.$ftpUser.writepermission=false\n" +
                                            "ftpserver.user.$ftpUser.maxloginnumber=10\n" +
                                            "ftpserver.user.$ftpUser.maxloginperip=5\n" +
                                            "ftpserver.user.$ftpUser.idletime=300\n" +
                                            "ftpserver.user.$ftpUser.uploadrate=0\n" +
                                            "ftpserver.user.$ftpUser.downloadrate=0\n"
                                    )
                                    val umFactory = org.apache.ftpserver.usermanager.PropertiesUserManagerFactory()
                                    umFactory.file = userFile
                                    val userManager = umFactory.createUserManager()
                                    val factory = org.apache.ftpserver.FtpServerFactory()
                                    factory.userManager = userManager
                                    val listenerFactory = org.apache.ftpserver.listener.ListenerFactory()
                                    listenerFactory.port = 2121
                                    listenerFactory.serverAddress = if (ftpExposeLan) "0.0.0.0" else "127.0.0.1"
                                    factory.addListener("default", listenerFactory.createListener())
                                    val server = factory.createServer()
                                    server.start()
                                    ftpServer = server
                                    ftpUserFile = userFile
                                    withContext(Dispatchers.Main) {
                                        ftpServerRunning = true
                                        ftpCreds = "user=$ftpUser  password=$ftpPass"
                                        status = "FTP server running on ${if (ftpExposeLan) "LAN" else "127.0.0.1"}:2121"
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) { status = "FTP server error: ${e.message}" }
                                }
                            }
                        }
                    }) { Text(if (ftpServerRunning) "Stop" else "Start") }
                }
                if (ftpCreds.isNotEmpty()) {
                    Text(ftpCreds, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Remote files", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(remoteFiles) { name ->
                        Row(Modifier.fillMaxWidth().clickable {
                            scope.launch(Dispatchers.IO) {
                                try {
                                    if (name == "." || name == ".." || name.isBlank()) return@launch
                                    val safeName = java.io.File(name).name
                                    if (safeName.isBlank() || safeName == "." || safeName == "..") {
                                        withContext(Dispatchers.Main) { status = "Refused unsafe remote name" }
                                        return@launch
                                    }
                                    val base = java.io.File(currentPath).canonicalFile
                                    var out = java.io.File(base, safeName)
                                    val basePrefix = if (base.canonicalPath.endsWith(java.io.File.separator)) {
                                        base.canonicalPath
                                    } else {
                                        base.canonicalPath + java.io.File.separator
                                    }
                                    if (!out.canonicalPath.startsWith(basePrefix)) {
                                        withContext(Dispatchers.Main) { status = "Refused path outside current folder" }
                                        return@launch
                                    }
                                    var attempt = 1
                                    while (out.exists() && attempt <= 1000) {
                                        val stem = safeName.substringBeforeLast('.', safeName)
                                        val ext = safeName.substringAfterLast('.', "")
                                        val candidate = if (ext.isEmpty()) "$stem ($attempt)" else "$stem ($attempt).$ext"
                                        out = java.io.File(base, candidate)
                                        attempt++
                                    }
                                    val part = java.io.File(base, ".${out.name}.nira.part")
                                    val ok = if (protocol == "SFTP") {
                                        val p = port.toIntOrNull() ?: 22
                                        val jsch = com.jcraft.jsch.JSch()
                                        jsch.hostKeyRepository =
                                            com.nira.explorer.data.PinnedHostKeyRepository.forContext(context)
                                        val session = jsch.getSession(user, host, p)
                                        session.setPassword(pass)
                                        session.setConfig("StrictHostKeyChecking", "yes")
                                        session.connect(15000)
                                        val channel = session.openChannel("sftp") as com.jcraft.jsch.ChannelSftp
                                        channel.connect(15000)
                                        try {
                                            java.io.FileOutputStream(part).use { os -> channel.get(name, os) }
                                            true
                                        } finally {
                                            channel.disconnect(); session.disconnect()
                                        }
                                    } else {
                                        val ftp = org.apache.commons.net.ftp.FTPClient()
                                        ftp.connectTimeout = 15000
                                        ftp.defaultTimeout = 15000
                                        ftp.connect(host, port.toIntOrNull() ?: 21)
                                        try {
                                            if (!ftp.login(user, pass)) throw java.io.IOException("FTP login failed")
                                            ftp.enterLocalPassiveMode()
                                            java.io.FileOutputStream(part).use { os -> ftp.retrieveFile(name, os) }
                                        } finally {
                                            runCatching { ftp.disconnect() }
                                        }
                                    }
                                    if (!ok) {
                                        part.delete()
                                        withContext(Dispatchers.Main) { status = "Download failed" }
                                    } else if (!part.renameTo(out)) {
                                        part.delete()
                                        withContext(Dispatchers.Main) { status = "Could not save $safeName" }
                                    } else {
                                        withContext(Dispatchers.Main) { status = "Downloaded ${out.name}" }
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) { status = "Download error: ${e.message}" }
                                }
                            }
                        }.padding(vertical = 4.dp)) {
                            Text(name, fontSize = 12.sp)
                        }
                    }
                }
                Text("SFTP/SMB/WebDAV/local server pending", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}@Composable
private fun StorageAnalyzerDialog(currentPath: String, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }
    var sizes by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var emptyFolders by remember { mutableStateOf<List<String>>(emptyList()) }
    var duplicates by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    var cacheFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf("Analyzing...") }
    var showCleanConfirm by remember { mutableStateOf(false) }
    var dupLoading by remember { mutableStateOf(false) }
    var dupLoaded by remember { mutableStateOf(false) }
    var analysisJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var dupJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val tabs = listOf("Overview", "Empty", "Duplicates", "Cleaner")

    fun isCacheFile(f: java.io.File): Boolean {
        val parent = f.parentFile?.name?.lowercase() ?: ""
        val path = f.absolutePath.lowercase()
        if (parent in setOf("cache", "tmp", "temp")) return true
        return path.contains("/android/data/") && (path.contains("/cache/") || path.contains("/tmp/") || path.contains("/temp/"))
    }

    fun analyzeOverview() {
        analysisJob?.cancel()
        analysisJob = scope.launch(Dispatchers.IO) {
            try {
                val root = java.io.File(currentPath).takeIf { it.isDirectory && it.canRead() } ?: java.io.File("/storage/emulated/0")
                val topChildren = root.listFiles()?.filter { it.isDirectory } ?: emptyList()
                val sizeByTop = linkedMapOf<String, Long>().apply { topChildren.forEach { put(it.name, 0L) } }
                val empties = mutableListOf<String>()
                val caches = mutableListOf<String>()
                root.walkTopDown().forEach { f ->
                    coroutineContext.ensureActive()
                    if (f == root) return@forEach
                    if (!f.exists()) return@forEach
                    if (f.isDirectory) {
                        if (f.listFiles()?.isEmpty() == true) empties += f.absolutePath
                    } else if (f.isFile) {
                        val top = topChildren.firstOrNull { f.absolutePath.startsWith(it.absolutePath + java.io.File.separator) }?.name
                        if (top != null) sizeByTop[top] = (sizeByTop[top] ?: 0L) + f.length()
                        if (isCacheFile(f)) caches += f.absolutePath
                    }
                }
                val list = sizeByTop.map { it.key to it.value }.sortedByDescending { it.second }
                withContext(Dispatchers.Main) {
                    sizes = list
                    emptyFolders = empties
                    cacheFiles = caches
                    status = "Analyzed ${topChildren.size} folders (${list.size} with sizes)"
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { status = "Error: ${e.message}" }
            }
        }
    }

    fun analyzeDuplicates() {
        if (dupLoaded || dupLoading) return
        dupLoading = true
        dupJob?.cancel()
        dupJob = scope.launch(Dispatchers.IO) {
            try {
                val root = java.io.File(currentPath).takeIf { it.isDirectory && it.canRead() } ?: java.io.File("/storage/emulated/0")
                val bySize = mutableMapOf<Long, MutableList<java.io.File>>()
                root.walkTopDown().forEach { f ->
                    coroutineContext.ensureActive()
                    if (f.isFile && f.length() in 1..100_000_000L) {
                        bySize.getOrPut(f.length()) { mutableListOf() } += f
                    }
                }
                val dupGroups = bySize.values.filter { it.size > 1 }.flatMap { group ->
                    group.groupBy { file ->
                        runCatching {
                            val md = java.security.MessageDigest.getInstance("SHA-256")
                            file.inputStream().use { ins ->
                                val buf = ByteArray(8192)
                                var total = 0L
                                var r: Int
                                while (ins.read(buf).also { r = it } != -1 && total < 1_048_576) {
                                    md.update(buf, 0, r)
                                    total += r
                                }
                            }
                            md.digest().joinToString("") { "%02x".format(it) }
                        }.getOrDefault("")
                    }.values.filter { it.size > 1 }.map { it.map { f -> f.absolutePath } }
                }.filter { it.isNotEmpty() }
                withContext(Dispatchers.Main) {
                    duplicates = dupGroups
                    dupLoaded = true
                    dupLoading = false
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { dupLoading = false }
            }
        }
    }

    LaunchedEffect(Unit) { analyzeOverview() }
    LaunchedEffect(tab) { if (tab == 2) analyzeDuplicates() }
    DisposableEffect(Unit) { onDispose { analysisJob?.cancel(); dupJob?.cancel() } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 520.dp, max = 760.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Storage analyzer", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(currentPath, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) { Icon(CoolIcons.Close, contentDescription = "Close") }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { i, t ->
                        FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(t, fontSize = 12.sp) })
                    }
                }
                Text(status, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                    when (tab) {
                        0 -> {
                            Column(Modifier.fillMaxSize()) {
                                val total = sizes.sumOf { it.second }.coerceAtLeast(1L)
                                Canvas(Modifier.size(150.dp).align(Alignment.CenterHorizontally).padding(8.dp)) {
                                    var start = -90f
                                    val colors = listOf(Color(0xFF6750A4), Color(0xFFB39DDB), Color(0xFF9575CD), Color(0xFF7E57C2), Color(0xFF5E35B1))
                                    sizes.take(5).forEachIndexed { idx, (_, sz) ->
                                        val sweep = 360f * sz / total
                                        drawArc(color = colors.getOrElse(idx) { Color.Gray }, startAngle = start, sweepAngle = sweep, useCenter = true)
                                        start += sweep
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                LazyColumn(Modifier.weight(1f)) {
                                    items(sizes) { (name, sz) ->
                                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(name, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(formatSize(sz), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> LazyColumn(Modifier.fillMaxSize()) {
                            items(emptyFolders) { p ->
                                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Text(p, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                                }
                            }
                        }
                        2 -> {
                            if (dupLoading) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            } else {
                                Column(Modifier.fillMaxSize()) {
                                    Text("Hash: size + first 1 MB prefix", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    LazyColumn(Modifier.weight(1f)) {
                                        items(duplicates) { group ->
                                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                                Column(Modifier.padding(10.dp)) {
                                                    Text("Duplicate group (${group.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    group.forEach { p -> Text(p, fontSize = 10.sp) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        3 -> {
                            Column(Modifier.fillMaxSize()) {
                                Text("Cache/residual files: ${cacheFiles.size}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                LazyColumn(Modifier.weight(1f).padding(top = 6.dp)) {
                                    items(cacheFiles) { p ->
                                        Text(p, fontSize = 10.sp, modifier = Modifier.padding(vertical = 2.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RoundedButton(onClick = { analyzeOverview() }, modifier = Modifier.weight(1f)) { Text("Refresh") }
                    if (tab == 3) {
                        RoundedButton(onClick = { showCleanConfirm = true }, modifier = Modifier.weight(1f)) { Text("Clean") }
                    }
                    RoundedTextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Close") }
                }
            }
        }
    }
    if (showCleanConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanConfirm = false },
            title = { Text("Clean cache/residual files?") },
            text = { Text("Delete ${cacheFiles.size} files.") },
            confirmButton = {
                RoundedTextButton(onClick = {
                    showCleanConfirm = false
                    scope.launch(Dispatchers.IO) {
                        cacheFiles.forEach { p -> try { java.io.File(p).delete() } catch (_: Exception) {} }
                        withContext(Dispatchers.Main) { cacheFiles = emptyList(); status = "Cleaned" }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { RoundedTextButton(onClick = { showCleanConfirm = false }) { Text("Cancel") } }
        )
    }
}

// Kept as a thin alias for existing call sites; formatting lives in Format.kt so it
// is locale-stable and not duplicated.
fun formatSize(bytes: Long): String = formatBytes(bytes)

@Composable
private fun VideoPreviewDialog(file: FileItem, onDismiss: () -> Unit) {
    val videoRef = remember { mutableStateOf<android.widget.VideoView?>(null) }
    // Stop playback and drop the native surface/decoder when the dialog leaves the tree.
    DisposableEffect(Unit) {
        onDispose {
            videoRef.value?.let { v ->
                runCatching { v.stopPlayback() }
                runCatching { v.setMediaController(null) }
            }
            videoRef.value = null
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize().padding(12.dp), shape = RoundedCornerShape(20.dp), color = Color.Black) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AndroidView(factory = { ctx ->
                    android.widget.VideoView(ctx).apply {
                        videoRef.value = this
                        setVideoPath(file.path)
                        val mc = android.widget.MediaController(ctx)
                        mc.setAnchorView(this)
                        setMediaController(mc)
                        start()
                    }
                }, modifier = Modifier.fillMaxSize())
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(40.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.2f)).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Icon(CoolIcons.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

@Composable
private fun AudioPreviewDialog(file: FileItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    val player = remember { android.media.MediaPlayer() }
    LaunchedEffect(file) {
        try {
            player.setDataSource(file.path)
            player.prepare()
        } catch (_: Exception) {}
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(24.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(file.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(16.dp))
                Row {
                    RoundedButton(onClick = {
                        if (playing) { player.pause(); playing = false } else { player.start(); playing = true }
                    }) { Text(if (playing) "Pause" else "Play") }
                    Spacer(Modifier.width(8.dp))
                    RoundedButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}@Composable
private fun SecurityDialog(preferences: com.nira.explorer.data.AppPreferences, onDismiss: () -> Unit) {
    var appLock by remember { mutableStateOf(preferences.appLockEnabled) }
    var purgeDays by remember { mutableStateOf(preferences.recyclePurgeDays.toString()) }
    var pin by remember { mutableStateOf("") }
    var pinSet by remember { mutableStateOf(preferences.hasFolderPin()) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 500.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Security", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp)) }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("App lock (biometric/PIN)", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Switch(checked = appLock, onCheckedChange = { appLock = it; preferences.appLockEnabled = it })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it },
                    label = { Text(if (pinSet) "Folder PIN (enter a new PIN to replace)" else "Set folder PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 12.sp)
                )
                if (pinSet) {
                    RoundedTextButton(onClick = { preferences.setFolderPin(""); pinSet = false; pin = "" }) {
                        Text("Clear folder PIN", fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = purgeDays, onValueChange = { purgeDays = it }, label = { Text("Recycle auto-purge days") }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = 12.sp))
                Spacer(Modifier.height(8.dp))
                RoundedButton(onClick = {
                    preferences.recyclePurgeDays = purgeDays.toIntOrNull() ?: 30
                    if (pin.isNotBlank()) {
                        preferences.setFolderPin(pin)
                        pinSet = true
                        pin = ""
                    }
                }) { Text("Save") }
            }
        }
    }
}@Composable
private fun PolishDialog(preferences: com.nira.explorer.data.AppPreferences, onDismiss: () -> Unit) {
    var notifications by remember { mutableStateOf(preferences.notificationsEnabled) }
    var grid by remember { mutableStateOf(preferences.defaultGridView) }
    var haptics by remember { mutableStateOf(preferences.hapticsEnabled) }
    var spring by remember { mutableStateOf(preferences.springMotionEnabled) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).heightIn(max = 500.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp
        ) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Polish & customization", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) { Icon(CoolIcons.Close, "Close", modifier = Modifier.size(18.dp)) }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Notifications", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Switch(checked = notifications, onCheckedChange = { notifications = it; preferences.notificationsEnabled = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Default grid view", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Switch(checked = grid, onCheckedChange = { grid = it; preferences.defaultGridView = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Haptics", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Switch(checked = haptics, onCheckedChange = { haptics = it; preferences.hapticsEnabled = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Spring motion", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Switch(checked = spring, onCheckedChange = { spring = it; preferences.springMotionEnabled = it })
                }
                Text("Shared-element transitions, icon pack swap, and localization pending", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}