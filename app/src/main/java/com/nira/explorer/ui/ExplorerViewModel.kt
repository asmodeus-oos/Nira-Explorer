package com.nira.explorer.ui

import android.os.Environment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nira.explorer.data.AppPreferences
import com.nira.explorer.data.BinEntry
import com.nira.explorer.data.ConflictPolicy
import com.nira.explorer.data.FileConflict
import com.nira.explorer.data.FileRepository
import com.nira.explorer.data.RootShell
import com.nira.explorer.data.OperationQueue
import com.nira.explorer.data.RecycleBin
import com.nira.explorer.data.StorageAccess
import com.nira.explorer.data.model.FileItem
import com.nira.explorer.data.model.StorageStat
import com.nira.explorer.data.model.sortFileItems
import com.nira.explorer.data.model.*
import com.nira.explorer.data.model.PaneState
import com.nira.explorer.data.model.PaneTab
import com.nira.explorer.data.model.SearchOptions
import com.nira.explorer.data.model.SortField
import com.nira.explorer.data.model.ViewMode
import com.nira.explorer.data.model.Volume
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicBoolean
import org.jf.baksmali.Adaptors.ClassDefinition
import org.jf.baksmali.Baksmali
import org.jf.baksmali.BaksmaliOptions
import org.jf.baksmali.formatter.BaksmaliWriter
import org.jf.dexlib2.DexFileFactory
import org.jf.dexlib2.Opcodes
import org.jf.smali.Smali
import org.jf.smali.SmaliOptions
import com.googlecode.d2j.dex.Dex2jar
import com.googlecode.d2j.reader.DexFileReader
import javax.inject.Inject

sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
    data class OpenFile(val item: FileItem) : UiEvent
    data class Recycled(val ids: List<String>, val count: Int) : UiEvent
}

data class PendingTransfer(
    val paneIndex: Int,
    val destinationPane: Int,
    val move: Boolean,
    val items: List<FileItem>,
    val destination: File,
    val conflicts: List<FileConflict>,
    val fromClipboard: Boolean = false
)

/** Items copied or queued for a move while only one pane is visible. */
data class ClipboardState(
    val items: List<FileItem>,
    val move: Boolean,
    val sourcePane: Int
)

data class DexConversionState(
    val title: String,
    val progress: Float = 0f,
    val detail: String = "",
    val paused: Boolean = false,
    val pausable: Boolean = true
)

data class DeleteProgressState(
    val progress: Float = 0f,
    val detail: String = "",
    val title: String = "Removing files"
)

@HiltViewModel
class ExplorerViewModel @Inject constructor(
    private val repository: FileRepository,
    private val operations: OperationQueue,
    private val bin: RecycleBin,
    private val prefs: AppPreferences,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context
) : ViewModel() {

    private val _isIndexing = MutableStateFlow(false)
    val isIndexing: StateFlow<Boolean> = _isIndexing.asStateFlow()

    private val _volumes = MutableStateFlow<List<Volume>>(emptyList())
    val volumes: StateFlow<List<Volume>> = _volumes.asStateFlow()

    private val startZero = prefs.lastPaneZero?.takeIf { File(it).isDirectory }
        ?: repository.defaultStartPath()
    private val startOne = prefs.lastPaneOne?.takeIf { File(it).isDirectory }
        ?: File(startZero, "Download").takeIf { it.isDirectory }?.absolutePath
        ?: startZero

    private val _panes = MutableStateFlow(
        listOf(
            PaneState(
                volumePath = startZero,
                volumeLabel = labelFor(startZero),
                currentPath = startZero,
                viewMode = if (prefs.gridMode) ViewMode.GRID else ViewMode.LIST,
                storage = null
            ),
            PaneState(
                volumePath = startOne,
                volumeLabel = labelFor(startOne),
                currentPath = startOne,
                viewMode = if (prefs.gridMode) ViewMode.GRID else ViewMode.LIST,
                storage = null
            )
        )
    )
    val panes: StateFlow<List<PaneState>> = _panes.asStateFlow()

    private val _activePane = MutableStateFlow(0)
    val activePane: StateFlow<Int> = _activePane.asStateFlow()

    private val _splitRatio = MutableStateFlow(prefs.splitRatio)
    val splitRatio: StateFlow<Float> = _splitRatio.asStateFlow()

    private val _dualPane = MutableStateFlow(prefs.dualPane)
    val dualPane: StateFlow<Boolean> = _dualPane.asStateFlow()

    private val _tabs = MutableStateFlow(
        listOf(
            listOf(PaneTab(1L, _panes.value[0])),
            listOf(PaneTab(2L, _panes.value[1]))
        )
    )
    val tabs: StateFlow<List<List<PaneTab>>> = _tabs.asStateFlow()

    private val _activeTab = MutableStateFlow(listOf(0, 0))
    val activeTab: StateFlow<List<Int>> = _activeTab.asStateFlow()

    private val _pendingTransfer = MutableStateFlow<PendingTransfer?>(null)
    val pendingTransfer: StateFlow<PendingTransfer?> = _pendingTransfer.asStateFlow()

    private val _clipboard = MutableStateFlow<ClipboardState?>(null)
    val clipboard: StateFlow<ClipboardState?> = _clipboard.asStateFlow()

    val binEntries = bin.entries

    private var nextTabId = 3L
    private val searchJobs = mutableMapOf<Int, Job>()
    private val paneGeneration = mutableMapOf<Int, Int>()
    private val paneJobs = mutableMapOf<Int, kotlinx.coroutines.Job>()
    private val childCountJobs = mutableMapOf<Int, kotlinx.coroutines.Job>()
    private val fileWatcherRefreshJobs = mutableMapOf<Int, Job>()
    private val transferPaneCounts = intArrayOf(0, 0)
    private val lastTransferRefreshAt = longArrayOf(0L, 0L)
    private val unlockedFolders = mutableSetOf<String>()

    private val _dexConversion = MutableStateFlow<DexConversionState?>(null)
    val dexConversion: StateFlow<DexConversionState?> = _dexConversion.asStateFlow()
    private val _deleteProgress = MutableStateFlow<DeleteProgressState?>(null)
    val deleteProgress: StateFlow<DeleteProgressState?> = _deleteProgress.asStateFlow()
    private var conversionJob: Job? = null
    private val conversionPaused = AtomicBoolean(false)
    private val conversionCancelled = AtomicBoolean(false)

    val operationList = operations.operations

    private val _messages = Channel<UiEvent>(Channel.BUFFERED)
    val events = _messages.receiveAsFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _volumes.value = repository.volumes()
        }
        load(0, startZero, push = false, clearSelection = true)
        load(1, startOne, push = false, clearSelection = true)
        if (prefs.indexStorageEnabled && !prefs.storageIndexed) {
            startIndexing()
        }
    }

    fun onFilesystemChanged(index: Int) {
        val eventTime = android.os.SystemClock.elapsedRealtime()
        viewModelScope.launch {
            if (transferPaneCounts[index] > 0 || eventTime <= lastTransferRefreshAt[index]) return@launch
            fileWatcherRefreshJobs[index]?.cancel()
            fileWatcherRefreshJobs[index] = launch {
                delay(220L)
                if (transferPaneCounts[index] == 0 && eventTime > lastTransferRefreshAt[index]) {
                    refresh(index)
                }
            }
        }
    }

    // ----- Navigation -------------------------------------------------------

    fun setActivePane(index: Int) {
        _activePane.value = index
    }

    fun open(index: Int, item: FileItem) {
        if (item.isDirectory) {
            load(index, item.path, push = true, clearSelection = true)
        } else {
            send(UiEvent.OpenFile(item))
        }
    }

    fun openPath(index: Int, path: String) {
        if (path == _panes.value[index].currentPath) return
        load(index, path, push = true, clearSelection = true)
    }

    fun openVolume(index: Int, path: String) {
        updatePane(index) { it.copy(backStack = emptyList()) }
        load(index, path, push = false, clearSelection = true)
    }

    fun toggleDualPane() {
        val next = !_dualPane.value
        _dualPane.value = next
        viewModelScope.launch(Dispatchers.IO) { prefs.dualPane = next }
    }

    fun startIndexing() {
        if (_isIndexing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isIndexing.value = true
            runCatching { repository.indexStorage(Environment.getExternalStorageDirectory().absolutePath) }
            prefs.storageIndexed = true
            _isIndexing.value = false
        }
    }

    fun toggleIndexStorageEnabled() {
        val next = !prefs.indexStorageEnabled
        prefs.indexStorageEnabled = next
        if (next) {
            prefs.storageIndexed = false
            startIndexing()
        } else {
            prefs.storageIndexed = false
        }
    }

    fun reindexStorage() {
        prefs.storageIndexed = false
        startIndexing()
    }

    private val _actionBarVisible = MutableStateFlow(prefs.showActionBar)
    val actionBarVisible: StateFlow<Boolean> = _actionBarVisible.asStateFlow()

    fun toggleActionBar() {
        val next = !_actionBarVisible.value
        _actionBarVisible.value = next
        prefs.showActionBar = next
    }

    private val _drawerEnabled = MutableStateFlow(prefs.drawerEnabled)
    val drawerEnabled: StateFlow<Boolean> = _drawerEnabled.asStateFlow()

    private val _menuEnabled = MutableStateFlow(prefs.menuButtonEnabled)
    val menuEnabled: StateFlow<Boolean> = _menuEnabled.asStateFlow()

    private val _showHidden = MutableStateFlow(prefs.showHidden)
    val showHidden: StateFlow<Boolean> = _showHidden.asStateFlow()

    private val _recycleBinEnabled = MutableStateFlow(prefs.recycleBinEnabled)
    val recycleBinEnabled: StateFlow<Boolean> = _recycleBinEnabled.asStateFlow()

    private val _rootEnabled = MutableStateFlow(prefs.rootEnabled)
    val rootEnabled: StateFlow<Boolean> = _rootEnabled.asStateFlow()

    private data class UndoEntry(val pairs: List<Pair<String, String>>)
    private val undoStack = ArrayDeque<UndoEntry>()
    private val redoStack = ArrayDeque<UndoEntry>()
    private val _canUndo = MutableStateFlow(false)
    private val _canRedo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private fun pushUndo(pairs: List<Pair<String, String>>) {
        undoStack.addLast(UndoEntry(pairs))
        redoStack.clear()
        _canUndo.value = true
        _canRedo.value = false
    }

    fun undo() {
        val entry = undoStack.lastOrNull() ?: return
        viewModelScope.launch {
            if (!applyUndoEntry(entry, undo = true)) {
                send(UiEvent.Message("Undo could not be completed; the action remains available to retry"))
                return@launch
            }
            undoStack.removeLast()
            refresh(0)
            refresh(1)
            redoStack.addLast(entry)
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = true
        }
    }

    fun redo() {
        val entry = redoStack.lastOrNull() ?: return
        viewModelScope.launch {
            if (!applyUndoEntry(entry, undo = false)) {
                send(UiEvent.Message("Redo could not be completed; the action remains available to retry"))
                return@launch
            }
            redoStack.removeLast()
            refresh(0)
            refresh(1)
            undoStack.addLast(entry)
            _canUndo.value = true
            _canRedo.value = redoStack.isNotEmpty()
        }
    }

    private suspend fun applyUndoEntry(entry: UndoEntry, undo: Boolean): Boolean = withContext(Dispatchers.IO) {
        val pairs = if (undo) entry.pairs.asReversed().map { it.second to it.first }
            else entry.pairs.map { it.first to it.second }
        val completed = mutableListOf<Pair<String, String>>()
        for ((from, to) in pairs) {
            if (File(to).exists() || !repository.movePath(File(from), File(to))) {
                completed.asReversed().forEach { (rollbackFrom, rollbackTo) ->
                    repository.movePath(File(rollbackTo), File(rollbackFrom))
                }
                return@withContext false
            }
            completed += from to to
        }
        true
    }

    fun toggleRootEnabled() {
        val next = !_rootEnabled.value
        _rootEnabled.value = next
        prefs.rootEnabled = next
        RootShell.invalidate()
        refresh(0)
        refresh(1)
    }

    fun toggleHiddenItems() {
        val next = !_showHidden.value
        _showHidden.value = next
        prefs.showHidden = next
        refresh(0)
        refresh(1)
    }

    fun toggleRecycleBin() {
        val next = !_recycleBinEnabled.value
        _recycleBinEnabled.value = next
        prefs.recycleBinEnabled = next
    }

    /** At least one entry point (drawer or top-bar menu) always stays enabled. */
    fun setDrawerEnabled(enabled: Boolean) {
        if (!enabled && !_menuEnabled.value) {
            _menuEnabled.value = true
            prefs.menuButtonEnabled = true
        }
        _drawerEnabled.value = enabled
        prefs.drawerEnabled = enabled
    }

    fun setMenuEnabled(enabled: Boolean) {
        if (!enabled && !_drawerEnabled.value) {
            _drawerEnabled.value = true
            prefs.drawerEnabled = true
        }
        _menuEnabled.value = enabled
        prefs.menuButtonEnabled = enabled
    }

    fun goBack(index: Int) {
        val pane = _panes.value[index]
        val previous = pane.backStack.lastOrNull() ?: return
        updatePane(index) { it.copy(backStack = it.backStack.dropLast(1)) }
        load(index, previous, push = false, clearSelection = true)
    }

    fun goUp(index: Int) {
        val pane = _panes.value[index]
        if (pane.currentPath == repository.volumeRoot(pane.currentPath)) return
        val parent = repository.parentPath(pane.currentPath) ?: return
        if (parent == pane.currentPath) return
        load(index, parent, push = false, clearSelection = true)
    }

    fun canGoBack(index: Int): Boolean = _panes.value[index].backStack.isNotEmpty()

    /** Marks a locked folder as unlocked for this process after a valid PIN. */
    fun unlockFolder(path: String) {
        unlockedFolders += path
    }

    private fun nextGeneration(index: Int): Int {
        val next = (paneGeneration[index] ?: 0) + 1
        paneGeneration[index] = next
        return next
    }

    private fun load(index: Int, path: String, push: Boolean, clearSelection: Boolean) {
        // Enforce the folder lock for every navigation path (back, up, search, persisted
        // tabs, child open), not just taps on the locked row.
        if (prefs.hasFolderPin() && path in prefs.lockedFolders && path !in unlockedFolders) {
            send(UiEvent.Message("Folder is locked"))
            return
        }
        val previous = _panes.value[index]
        paneJobs.remove(index)?.cancel()
        childCountJobs.remove(index)?.cancel()
        val generation = nextGeneration(index)
        updatePane(index) {
            it.copy(
                loading = true,
                error = null,
                query = "",
                searchResults = emptyList(),
                searching = false,
                selected = if (clearSelection) emptySet() else it.selected
            )
        }
        val job = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val items = repository.list(path)
                    val root = repository.volumeRoot(path)
                    val storage = repository.storageStat(path)
                    val filtered = if (_showHidden.value) items else items.filterNot { it.name.startsWith(".") }
                    val sorted = sortFileItems(filtered, previous.sortField, previous.ascending)
                    LoadResult(items, filtered, sorted, root, storage)
                }
            }
            result.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
            if (generation != paneGeneration[index]) return@launch
            val lr = result.getOrNull()
            if (lr != null) {
                updatePane(index) { pane ->
                    pane.copy(
                        currentPath = path,
                        backStack = if (push) previous.backStack + previous.currentPath else pane.backStack,
                        items = lr.sorted,
                        selected = if (clearSelection) emptySet() else pane.selected.intersect(lr.items.map { it.path }.toSet()),
                        loading = false,
                        error = null,
                        volumePath = lr.root,
                        volumeLabel = labelFor(lr.root),
                        storage = lr.storage,
                        query = "",
                        searchResults = emptyList(),
                        searching = false
                    )
                }
                persistPane(index)
                val dirs = lr.items.asSequence().filter { it.isDirectory }.take(48).map { it.path }.toList()
                if (dirs.isNotEmpty()) {
                    childCountJobs[index] = viewModelScope.launch {
                        val counts = repository.childCounts(dirs)
                        if (generation != paneGeneration[index]) return@launch
                        updatePane(index) { pane ->
                            pane.copy(items = pane.items.map { item ->
                                if (item.isDirectory) item.copy(childCount = counts[item.path]) else item
                            })
                        }
                        repository.cacheChildCounts(path, counts)
                    }
                }
            } else {
                if (generation != paneGeneration[index]) return@launch
                val error = result.exceptionOrNull()
                updatePane(index) {
                    it.copy(
                        loading = false,
                        error = error?.message ?: "Cannot open this folder"
                    )
                }
                send(UiEvent.Message(error?.message ?: "Cannot open this folder"))
            }
        }
        paneJobs[index] = job
    }

    private data class LoadResult(
        val items: List<FileItem>,
        val filtered: List<FileItem>,
        val sorted: List<FileItem>,
        val root: String,
        val storage: StorageStat?
    )

    fun invalidateListCache(path: String) = repository.invalidateListCache(path)

    fun refresh(index: Int, announce: Boolean = false): Job {
        val pane = _panes.value[index]
        val path = pane.currentPath
        paneJobs.remove(index)?.cancel()
        childCountJobs.remove(index)?.cancel()
        val generation = nextGeneration(index)
        val job = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val items = repository.list(path, true)
                    val storage = repository.storageStat(path)
                    val filtered = if (_showHidden.value) items else items.filterNot { it.name.startsWith(".") }
                    val sorted = sortFileItems(filtered, pane.sortField, pane.ascending)
                    RefreshResult(items, filtered, sorted, storage)
                }
            }
            result.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
            if (generation != paneGeneration[index]) return@launch
            val rr = result.getOrNull()
            if (rr != null) {
                val previousCounts = _panes.value[index].items.associate { it.path to it.childCount }
                updatePane(index) { current ->
                    current.copy(
                        items = rr.sorted.map { item ->
                            if (item.isDirectory) item.copy(childCount = previousCounts[item.path] ?: item.childCount) else item
                        },
                        selected = current.selected.intersect(rr.items.map { it.path }.toSet()),
                        query = "",
                        searchResults = emptyList(),
                        searching = false,
                        loading = false,
                        error = null,
                        storage = rr.storage
                    )
                }
                val dirs = rr.items.asSequence().filter { it.isDirectory }.take(48).map { it.path }.toList()
                if (dirs.isNotEmpty()) {
                    childCountJobs[index] = viewModelScope.launch {
                        val counts = repository.childCounts(dirs)
                        if (generation != paneGeneration[index]) return@launch
                        updatePane(index) { pane ->
                            pane.copy(items = pane.items.map { item ->
                                if (item.isDirectory) item.copy(childCount = counts[item.path]) else item
                            })
                        }
                        repository.cacheChildCounts(path, counts)
                    }
                }
                if (announce) send(UiEvent.Message("Folder refreshed"))
            } else {
                if (generation != paneGeneration[index]) return@launch
                val error = result.exceptionOrNull()
                updatePane(index) { it.copy(loading = false, error = error?.message) }
            }
        }
        paneJobs[index] = job
        return job
    }

    private data class RefreshResult(
        val items: List<FileItem>,
        val filtered: List<FileItem>,
        val sorted: List<FileItem>,
        val storage: StorageStat?
    )

    fun refreshIfPermitted() {
        if (StorageAccess.hasAllFilesAccess() || _panes.value.all { it.items.isNotEmpty() }) {
            refresh(0)
            refresh(1)
        }
    }

    // ----- Sorting, view mode, filter --------------------------------------

    fun setSort(index: Int, field: SortField) {
        val pane = _panes.value[index]
        val ascending = if (pane.sortField == field) !pane.ascending else true
        viewModelScope.launch(Dispatchers.IO) {
            val sortedItems = sortFileItems(pane.items, field, ascending)
            val sortedSearch = sortFileItems(pane.searchResults, field, ascending)
            withContext(Dispatchers.Main) {
                updatePane(index) { it.copy(sortField = field, ascending = ascending, items = sortedItems, searchResults = sortedSearch) }
            }
        }
    }

    fun toggleViewMode(index: Int) {
        updatePane(index) { pane ->
            pane.copy(viewMode = if (pane.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
        }
        prefs.gridMode = _panes.value[index].viewMode == ViewMode.GRID
    }

    /** Clears the search results shown in a pane. */
    fun setQuery(index: Int, query: String) {
        searchJobs.remove(index)?.cancel()
        updatePane(index) {
            it.copy(
                query = query,
                searching = false,
                searchResults = if (query.isBlank()) emptyList() else it.searchResults
            )
        }
    }

    /** Runs an advanced search from the current folder or across the whole phone. */
    fun runSearch(index: Int, options: SearchOptions) {
        val pane = _panes.value[index]
        val root = if (options.wholePhone) {
            File("/storage").takeIf { it.isDirectory } ?: File(repository.defaultStartPath())
        } else {
            File(pane.currentPath)
        }
        searchJobs.remove(index)?.cancel()
        updatePane(index) {
            it.copy(
                query = options.query.trim().ifBlank { "filters" },
                searching = true,
                searchResults = emptyList()
            )
        }
        searchJobs[index] = viewModelScope.launch {
            val results = runCatching {
                repository.search(root, options, includeHidden = _showHidden.value)
            }.getOrElse { emptyList() }
            if (_panes.value[index].searching) {
                updatePane(index) {
                    it.copy(searchResults = results, searching = false).sortedCopy()
                }
            }
        }
    }

    // ----- Selection --------------------------------------------------------

    fun toggleSelection(index: Int, item: FileItem) {
        updatePane(index) { pane ->
            val selected = if (item.path in pane.selected) {
                pane.selected - item.path
            } else {
                pane.selected + item.path
            }
            pane.copy(selected = selected)
        }
    }

    fun selectAll(index: Int) {
        val pane = _panes.value[index]
        val all = pane.visibleItems.map { it.path }.toSet()
        updatePane(index) { it.copy(selected = if (it.selected.size == all.size) emptySet() else all) }
    }

    fun clearSelection(index: Int) {
        updatePane(index) { it.copy(selected = emptySet()) }
    }

    // ----- File actions -----------------------------------------------------

    fun copySelection(index: Int) {
        if (_dualPane.value) transfer(index, move = false) else holdSelection(index, move = false)
    }

    fun moveSelection(index: Int) {
        if (_dualPane.value) transfer(index, move = true) else holdSelection(index, move = true)
    }

    /** Single-pane mode: keep the selection on a clipboard until it is pasted elsewhere. */
    private fun holdSelection(index: Int, move: Boolean) {
        val selected = _panes.value[index].selectedItems
        if (selected.isEmpty()) {
            send(UiEvent.Message("Select files first"))
            return
        }
        _clipboard.value = ClipboardState(items = selected, move = move, sourcePane = index)
        updatePane(index) { it.copy(selected = emptySet()) }
        send(
            UiEvent.Message(
                "${if (move) "Ready to move" else "Copied"} ${selected.size} item(s) — open a folder and tap Paste"
            )
        )
    }

    fun pasteClipboard(index: Int) {
        val clip = _clipboard.value ?: run {
            send(UiEvent.Message("Nothing to paste"))
            return
        }
        val destination = File(_panes.value[index].currentPath)
        if (!destination.canWrite()) {
            send(UiEvent.Message("No write access to this folder"))
            return
        }
        viewModelScope.launch {
            val conflicts = withContext(Dispatchers.IO) {
                runCatching {
                    repository.conflicts(clip.items.map { File(it.path) }, destination)
                }.getOrElse { emptyList() }
            }
            if (conflicts.isEmpty()) {
                startTransfer(
                    sourcePane = clip.sourcePane,
                    destinationPane = index,
                    move = clip.move,
                    selected = clip.items,
                    destination = destination,
                    policy = ConflictPolicy.KEEP_BOTH,
                    fromClipboard = true
                )
            } else {
                _pendingTransfer.value = PendingTransfer(
                    paneIndex = clip.sourcePane,
                    destinationPane = index,
                    move = clip.move,
                    items = clip.items,
                    destination = destination,
                    conflicts = conflicts,
                    fromClipboard = true
                )
            }
        }
    }

    private fun transfer(index: Int, move: Boolean) {
        val sourcePane = _panes.value[index]
        val selected = sourcePane.selectedItems
        if (selected.isEmpty()) {
            send(UiEvent.Message("Select files first"))
            return
        }
        val targetIndex = 1 - index
        val destination = File(_panes.value[targetIndex].currentPath)
        if (destination.absolutePath == sourcePane.currentPath) {
            send(UiEvent.Message("Open a different folder in the other pane first"))
            return
        }
        if (!destination.canWrite()) {
            send(UiEvent.Message("No write access to ${_panes.value[targetIndex].volumeLabel}"))
            return
        }
        viewModelScope.launch {
            val conflicts = withContext(Dispatchers.IO) {
                runCatching {
                    repository.conflicts(selected.map { File(it.path) }, destination)
                }.getOrElse { emptyList() }
            }
            if (conflicts.isEmpty()) {
                startTransfer(
                    sourcePane = index,
                    destinationPane = targetIndex,
                    move = move,
                    selected = selected,
                    destination = destination,
                    policy = ConflictPolicy.KEEP_BOTH
                )
            } else {
                _pendingTransfer.value = PendingTransfer(
                    paneIndex = index,
                    destinationPane = targetIndex,
                    move = move,
                    items = selected,
                    destination = destination,
                    conflicts = conflicts
                )
            }
        }
    }

    fun resolveTransfer(policy: ConflictPolicy) {
        val pending = _pendingTransfer.value ?: return
        _pendingTransfer.value = null
        startTransfer(
            sourcePane = pending.paneIndex,
            destinationPane = pending.destinationPane,
            move = pending.move,
            selected = pending.items,
            destination = pending.destination,
            policy = policy,
            fromClipboard = pending.fromClipboard
        )
    }

    fun cancelTransfer() {
        _pendingTransfer.value = null
    }

    private fun startTransfer(
        sourcePane: Int,
        destinationPane: Int,
        move: Boolean,
        selected: List<FileItem>,
        destination: File,
        policy: ConflictPolicy,
        fromClipboard: Boolean = false
    ) {
        val affectedPanes = if (sourcePane == destinationPane) listOf(sourcePane) else listOf(sourcePane, destinationPane)
        affectedPanes.forEach { pane ->
            transferPaneCounts[pane]++
            fileWatcherRefreshJobs.remove(pane)?.cancel()
        }
        val refreshPanes: suspend () -> Unit = {
            val refreshJobs = affectedPanes.map { refresh(it) }
            refreshJobs.forEach { it.join() }
        }
        val jobId = if (move) {
            operations.move(selected, destination, policy, beforeFinish = refreshPanes)
        } else {
            operations.copy(selected, destination, policy, beforeFinish = refreshPanes)
        }
        send(
            UiEvent.Message(
                if (move) "Moving ${selected.size} item(s)" else "Copying ${selected.size} item(s)"
            )
        )
        if (fromClipboard) {
            _clipboard.value = null
        } else {
            updatePane(sourcePane) { it.copy(selected = emptySet()) }
        }
        awaitCompletion(jobId) { succeeded ->
            affectedPanes.forEach { pane ->
                transferPaneCounts[pane] = (transferPaneCounts[pane] - 1).coerceAtLeast(0)
                if (transferPaneCounts[pane] == 0) {
                    lastTransferRefreshAt[pane] = android.os.SystemClock.elapsedRealtime()
                }
            }
            val receipt = operations.consumeMoveReceipt(jobId)
            if (move && succeeded && receipt.isNotEmpty()) pushUndo(receipt)
            if (!succeeded) {
                refresh(sourcePane)
                if (destinationPane != sourcePane) refresh(destinationPane)
            }
        }
    }

    fun deleteItems(index: Int, items: List<FileItem>, moveToRecycleBin: Boolean = _recycleBinEnabled.value) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            ensureNotificationChannel()
            val files = items.map { File(it.path) }
            val title = if (files.size == 1) files.first().name else "${files.size} items"
            val progressTitle = if (moveToRecycleBin) "Moving to Recycle Bin" else "Deleting permanently"
            postDeleteNotification(title, "Preparing...", 0f, false)
            _deleteProgress.value = DeleteProgressState(0f, "Preparing…", progressTitle)
            try {
                val recycleEnabled = moveToRecycleBin
                if (recycleEnabled) {
                    val entries = bin.recycle(files) { fraction, detail ->
                        val visibleProgress = if (fraction.isFinite()) fraction else -1f
                        _deleteProgress.value = DeleteProgressState(visibleProgress, detail, progressTitle)
                        postDeleteNotification(title, detail, visibleProgress, false)
                    }
                    val completion = _deleteProgress.value?.detail ?: "Recycle Bin move complete"
                    _deleteProgress.value = DeleteProgressState(1f, completion, progressTitle)
                    postDeleteNotification(title, completion, 1f, true)
                    kotlinx.coroutines.delay(600)
                    _deleteProgress.value = null
                    updatePane(index) { it.copy(selected = emptySet()) }
                    if (entries.isNotEmpty()) {
                        send(UiEvent.Recycled(entries.map { it.id }, entries.size))
                    } else {
                        send(UiEvent.Message("Could not delete: grant All files access in settings"))
                    }
                } else {
                    repository.deleteAll(files) { fraction, detail ->
                        val visibleProgress = if (fraction.isFinite()) fraction else -1f
                        _deleteProgress.value = DeleteProgressState(visibleProgress, detail, progressTitle)
                        postDeleteNotification(title, detail, visibleProgress, false)
                    }
                    val completion = _deleteProgress.value?.detail ?: "Delete complete"
                    _deleteProgress.value = DeleteProgressState(1f, completion, progressTitle)
                    postDeleteNotification(title, completion, 1f, true)
                    kotlinx.coroutines.delay(600)
                    _deleteProgress.value = null
                    updatePane(index) { it.copy(selected = emptySet()) }
                    send(UiEvent.Message("${files.size} item(s) deleted"))
                }
                repository.invalidateListCache(_panes.value[index].currentPath)
                refresh(index)
            } catch (e: Exception) {
                _deleteProgress.value = null
                postDeleteNotification(title, e.message ?: "Could not delete", 0f, true)
                send(UiEvent.Message(e.message ?: "Could not delete"))
            }
        }
    }

    private fun ensureNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val nm = appContext.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (nm.getNotificationChannel(OperationQueue.CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    android.app.NotificationChannel(
                        OperationQueue.CHANNEL_ID,
                        "File operations",
                        android.app.NotificationManager.IMPORTANCE_LOW
                    ).apply { description = "Progress for file operations" }
                )
            }
        }
    }

    private fun postDeleteNotification(title: String, detail: String, progress: Float, finished: Boolean) {
        ensureNotificationChannel()
        val nm = appContext.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val builder = androidx.core.app.NotificationCompat.Builder(appContext, OperationQueue.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Deleting $title")
            .setContentText(detail.ifBlank { if (finished) "Done" else "In progress" })
            .setOngoing(!finished)
            .setOnlyAlertOnce(true)
        if (!finished) {
            val value = if (progress.isFinite()) progress else 0f
            builder.setProgress(100, (value * 100).toInt().coerceIn(0, 100), !progress.isFinite() || progress <= 0f)
        } else {
            builder.setProgress(0, 0, false)
            builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
        }
        nm.notify(DELETE_NOTIFICATION_ID, builder.build())
        if (finished) {
            viewModelScope.launch {
                kotlinx.coroutines.delay(4000)
                nm.cancel(DELETE_NOTIFICATION_ID)
            }
        }
    }

    companion object {
        private const val DELETE_NOTIFICATION_ID = 7001
    }

    fun restoreFromBin(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val restored = runCatching { bin.restore(ids) }.getOrDefault(0)
            send(UiEvent.Message("Restored $restored item(s)"))
            refresh(0)
            refresh(1)
        }
    }

    fun deleteFromBin(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching { bin.deletePermanently(ids) }
                .onSuccess { send(UiEvent.Message("Deleted from Recycle Bin")) }
                .onFailure { send(UiEvent.Message(it.message ?: "Could not delete")) }
        }
    }

    fun emptyBin() {
        viewModelScope.launch {
            val count = runCatching { bin.empty() }.getOrDefault(0)
            send(UiEvent.Message("Recycle Bin emptied ($count)"))
        }
    }

    fun deleteSelection(index: Int) = deleteItems(index, _panes.value[index].selectedItems)

    fun createFolder(index: Int, name: String) {
        val parent = File(_panes.value[index].currentPath)
        viewModelScope.launch {
            runCatching { repository.createFolder(parent, name.trim()) }
                .onSuccess {
                    send(UiEvent.Message("Folder created"))
                    refresh(index)
                }
                .onFailure { send(UiEvent.Message(it.message ?: "Could not create folder")) }
        }
    }

    fun createFile(index: Int, name: String) {
        val parent = File(_panes.value[index].currentPath)
        viewModelScope.launch {
            runCatching { repository.createFile(parent, name.trim()) }
                .onSuccess {
                    send(UiEvent.Message("File created"))
                    refresh(index)
                }
                .onFailure { send(UiEvent.Message(it.message ?: "Could not create file")) }
        }
    }

    fun createNoMedia(index: Int, item: FileItem) {
        viewModelScope.launch {
            runCatching { repository.createNoMedia(File(item.path)) }
                .onSuccess {
                    send(UiEvent.Message(".nomedia created"))
                    refresh(index)
                }
                .onFailure { send(UiEvent.Message(it.message ?: "Could not create .nomedia")) }
        }
    }

    fun rename(index: Int, item: FileItem, newName: String) {
        viewModelScope.launch {
            runCatching { repository.rename(File(item.path), newName) }
                .onSuccess { target ->
                    pushUndo(listOf(item.path to target.absolutePath))
                    send(UiEvent.Message("Renamed to ${target.name}"))
                    refresh(index)
                }
                .onFailure { send(UiEvent.Message(it.message ?: "Rename failed")) }
        }
    }

    fun compressItems(index: Int, items: List<FileItem>, archiveName: String, password: String? = null) {
        val pane = _panes.value[index]
        val selected = items
        if (selected.isEmpty()) {
            send(UiEvent.Message("Select files first"))
            return
        }
        val targetIndex = 1 - index
        val targetPane = _panes.value[targetIndex]
        val destinationDir = if (targetPane.currentPath == pane.currentPath) {
            File(pane.currentPath)
        } else {
            File(targetPane.currentPath)
        }
        val knownExts = listOf(".tar.xz", ".tar.bz2", ".tar.gz", ".tgz", ".tbz2", ".txz", ".zip", ".7z", ".tar", ".gz", ".bz2", ".xz")
        val trimmed = archiveName.trim().ifEmpty { "Archive.zip" }
        val hasExt = knownExts.any { trimmed.lowercase().endsWith(it) }
        var archive = File(destinationDir, if (hasExt) trimmed else "$trimmed.zip")
        var counter = 1
        val ext = archive.name.substringAfterLast('.', "")
        val extPart = if (ext.isNotEmpty() && ext != archive.name) ".$ext" else ""
        val baseName = archive.name.removeSuffix(extPart)
        while (archive.exists()) {
            archive = File(destinationDir, "$baseName ($counter)$extPart")
            counter++
        }
        val jobId = operations.compress(selected, archive, password)
        updatePane(index) { it.copy(selected = emptySet()) }
        awaitCompletion(jobId) { _ ->
            refresh(index)
            refresh(targetIndex)
        }
    }

    enum class ExtractMode { HERE, OWN_FOLDER, TO }

    fun extractItems(index: Int, items: List<FileItem>, mode: ExtractMode = ExtractMode.OWN_FOLDER, destinationPath: String? = null) {
        val pane = _panes.value[index]
        val archives = items.filter { FileRepository.isArchive(it.name) }
        if (archives.isEmpty()) {
            send(UiEvent.Message("Select an archive first"))
            return
        }
        val parentDir = File(destinationPath ?: pane.currentPath)
        archives.forEach { item ->
            val dest = when (mode) {
                ExtractMode.HERE -> parentDir
                ExtractMode.OWN_FOLDER -> {
                    val base = item.name.substringBeforeLast('.').ifEmpty { item.name }
                    var d = File(parentDir, base)
                    var counter = 1
                    val original = d
                    while (d.exists()) {
                        d = File(parentDir, "${original.name} ($counter)")
                        counter++
                    }
                    d.mkdirs()
                    d
                }
                ExtractMode.TO -> parentDir
            }
            if (mode != ExtractMode.OWN_FOLDER) dest.mkdirs()
            val jobId = operations.extract(item, dest)
            awaitCompletion(jobId) { _ ->
                refresh(index)
            }
        }
        updatePane(index) { it.copy(selected = emptySet()) }
    }

    fun archiveEntries(archive: FileItem): List<com.nira.explorer.data.FileRepository.ArchiveItem> =
        runCatching { repository.listArchive(File(archive.path)) }.getOrElse { emptyList() }

    fun updateZipEntry(archive: FileItem, entryPath: String, text: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.updateZipEntry(File(archive.path), entryPath, text.toByteArray(Charsets.UTF_8))
                }
                send(UiEvent.Message("Saved ${entryPath.substringAfterLast('/')}"))
            } catch (e: Exception) {
                send(UiEvent.Message(e.message ?: "Save failed"))
            }
        }
    }

    fun readArchiveEntry(archive: FileItem, path: String): String =
        runCatching { repository.readArchiveEntry(File(archive.path), path).toString(Charsets.UTF_8) }.getOrElse { "" }

    suspend fun dexClassNames(file: FileItem): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dex = DexFileFactory.loadDexFile(File(file.path), Opcodes.getDefault())
            dex.classes.map { it.type }.sorted()
        }.getOrElse { emptyList() }
    }

    suspend fun dexSmali(file: FileItem, className: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val dex = DexFileFactory.loadDexFile(File(file.path), Opcodes.getDefault())
            val cls = dex.classes.firstOrNull { it.type == className } ?: return@withContext ""
            val opts = BaksmaliOptions()
            val sw = StringWriter()
            val bw = BaksmaliWriter(sw)
            ClassDefinition(opts, cls).writeTo(bw)
            sw.toString()
        }.getOrElse { it.stackTraceToString() }
    }

    suspend fun dexStrings(file: FileItem): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dex = DexFileFactory.loadDexFile(File(file.path), Opcodes.getDefault()) as org.jf.dexlib2.dexbacked.DexBackedDexFile
            dex.stringSection.toList()
        }.getOrElse { emptyList() }
    }

    suspend fun dexMethods(file: FileItem, className: String): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dex = DexFileFactory.loadDexFile(File(file.path), Opcodes.getDefault())
            val cls = dex.classes.firstOrNull { it.type == className } ?: return@withContext emptyList()
            cls.methods.map { "${it.name}${it.parameters.map { p -> p.type } } : ${it.returnType}" }
        }.getOrElse { emptyList() }
    }

    suspend fun dexDecompile(file: FileItem, className: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val args = jadx.api.JadxArgs()
            args.inputFiles = listOf(File(file.path))
            val decompiler = jadx.api.JadxDecompiler(args)
            decompiler.load()
            val targetName = className.removePrefix("L").removeSuffix(";").replace('/', '.')
            val cls = decompiler.classes.firstOrNull { it.fullName == targetName }
            val code = cls?.code ?: "// Class not found"
            decompiler.close()
            code
        }.getOrElse { it.stackTraceToString() }
    }

    suspend fun deleteDexClasses(file: FileItem, classNames: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(file.path)
            val dir = File(src.parentFile, "dexwork").apply { deleteRecursively(); mkdirs() }
            val dex = DexFileFactory.loadDexFile(src, Opcodes.getDefault())
            val opcodes = dex.opcodes
            val opts = BaksmaliOptions().apply { apiLevel = opcodes.api }
            Baksmali.disassembleDexFile(dex, dir, opcodes.api, opts)
            classNames.forEach { cn ->
                val rel = cn.removePrefix("L").removeSuffix(";") + ".smali"
                File(dir, rel).delete()
            }
            val smaliFiles = dir.walkTopDown().filter { it.isFile && it.extension == "smali" }.map { it.absolutePath }.toList()
            val outDex = File(dir, "out.dex")
            val sopts = SmaliOptions().apply {
                apiLevel = opcodes.api
                outputDexFile = outDex.absolutePath
            }
            Smali.assemble(sopts, smaliFiles)
            if (!outDex.exists()) throw IOException("Assembly failed")
            val backup = File(src.absolutePath + ".bak")
            src.copyTo(backup, overwrite = true)
            outDex.copyTo(src, overwrite = true)
            Unit
        }
    }

    suspend fun saveDexClass(file: FileItem, className: String, newSmali: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(file.path)
            val dir = File(src.parentFile, "dexwork").apply { deleteRecursively(); mkdirs() }
            val dex = DexFileFactory.loadDexFile(src, Opcodes.getDefault())
            val opcodes = dex.opcodes
            val opts = BaksmaliOptions().apply { apiLevel = opcodes.api }
            Baksmali.disassembleDexFile(dex, dir, opcodes.api, opts)
            // locate target smali file
            val rel = className.removePrefix("L").removeSuffix(";").replace('.', '/') + ".smali"
            // class type uses / already; className uses / (e.g. Lcom/foo/Bar;)
            val rel2 = className.removePrefix("L").removeSuffix(";") + ".smali"
            val target = File(dir, rel2)
            target.parentFile?.let { if (!it.exists()) it.mkdirs() }
            target.writeText(newSmali)
            // collect smali files
            val smaliFiles = dir.walkTopDown().filter { it.isFile && it.extension == "smali" }.map { it.absolutePath }.toList()
            val outDex = File(dir, "out.dex")
            val sopts = SmaliOptions().apply {
                apiLevel = opcodes.api
                outputDexFile = outDex.absolutePath
            }
            Smali.assemble(sopts, smaliFiles)
            if (!outDex.exists()) throw IOException("Assembly failed")
            // backup + replace
            val backup = File(src.absolutePath + ".bak")
            src.copyTo(backup, overwrite = true)
            outDex.copyTo(src, overwrite = true)
            Unit
        }
    }

    suspend fun dexToSmali(file: FileItem): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(file.path)
            val work = File(src.parentFile, "dex2smali_work").apply { deleteRecursively(); mkdirs() }
            val dex = DexFileFactory.loadDexFile(src, Opcodes.getDefault())
            val opcodes = dex.opcodes
            val opts = BaksmaliOptions().apply { apiLevel = opcodes.api }
            Baksmali.disassembleDexFile(dex, work, opcodes.api, opts)
            val out = File(src.parentFile, src.nameWithoutExtension + "-dex2smali.zip")
            java.util.zip.ZipOutputStream(FileOutputStream(out).buffered()).use { zip ->
                work.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = f.relativeTo(work).path.replace('\\', '/')
                    zip.putNextEntry(java.util.zip.ZipEntry(rel))
                    FileInputStream(f).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            work.deleteRecursively()
            out
        }
    }

    suspend fun dexToJar(file: FileItem): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(file.path)
            val out = File(src.parentFile, src.nameWithoutExtension + "-dex2jar.jar")
            val data = src.readBytes()
            val reader = DexFileReader(data)
            Dex2jar.from(reader).to(out)
            out
        }
    }

    fun startDexToSmali(file: FileItem) {
        conversionPaused.set(false)
        conversionCancelled.set(false)
        conversionJob = viewModelScope.launch(Dispatchers.IO) {
            _dexConversion.value = DexConversionState("Dex to Smali", 0f, "Preparing...")
            try {
                val src = File(file.path)
                val work = File(src.parentFile, "dex2smali_work").apply { deleteRecursively(); mkdirs() }
                val dex = DexFileFactory.loadDexFile(src, Opcodes.getDefault())
                val opcodes = dex.opcodes
                val opts = BaksmaliOptions().apply { apiLevel = opcodes.api }
                val classes = dex.classes.toList()
                val total = classes.size.coerceAtLeast(1)
                classes.forEachIndexed { i, cls ->
                    if (conversionCancelled.get()) throw CancellationException()
                    while (conversionPaused.get()) {
                        if (conversionCancelled.get()) throw CancellationException()
                        kotlinx.coroutines.delay(100)
                    }
                    _dexConversion.value = DexConversionState("Dex to Smali", i.toFloat() / total, cls.type)
                    val sw = StringWriter()
                    val bw = BaksmaliWriter(sw)
                    ClassDefinition(opts, cls).writeTo(bw)
                    val rel = cls.type.removePrefix("L").removeSuffix(";") + ".smali"
                    val outFile = File(work, rel)
                    outFile.parentFile?.mkdirs()
                    outFile.writeText(sw.toString())
                }
                _dexConversion.value = DexConversionState("Dex to Smali", 0.95f, "Zipping...")
                val out = File(src.parentFile, src.nameWithoutExtension + "-dex2smali.zip")
                java.util.zip.ZipOutputStream(FileOutputStream(out).buffered()).use { zip ->
                    work.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(work).path.replace('\\', '/')
                        zip.putNextEntry(java.util.zip.ZipEntry(rel))
                        FileInputStream(f).use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                work.deleteRecursively()
                _dexConversion.value = DexConversionState("Dex to Smali", 1f, "Done: ${out.name}")
                kotlinx.coroutines.delay(1200)
                _dexConversion.value = null
                refresh(0)
                refresh(1)
            } catch (e: CancellationException) {
                _dexConversion.value = null
            } catch (e: Exception) {
                _dexConversion.value = null
                send(UiEvent.Message(e.message ?: "Conversion failed"))
            }
        }
    }

    fun startDexToJar(file: FileItem) {
        conversionPaused.set(false)
        conversionCancelled.set(false)
        conversionJob = viewModelScope.launch(Dispatchers.IO) {
            _dexConversion.value = DexConversionState("Dex to Jar", 0f, "Converting...", pausable = false)
            try {
                val src = File(file.path)
                val out = File(src.parentFile, src.nameWithoutExtension + "-dex2jar.jar")
                val data = src.readBytes()
                val reader = DexFileReader(data)
                Dex2jar.from(reader).to(out)
                _dexConversion.value = DexConversionState("Dex to Jar", 1f, "Done: ${out.name}", pausable = false)
                kotlinx.coroutines.delay(1200)
                _dexConversion.value = null
                refresh(0)
                refresh(1)
            } catch (e: CancellationException) {
                _dexConversion.value = null
            } catch (e: Exception) {
                _dexConversion.value = null
                send(UiEvent.Message(e.message ?: "Conversion failed"))
            }
        }
    }

    fun pauseConversion() {
        conversionPaused.set(true)
        _dexConversion.value = _dexConversion.value?.copy(paused = true)
    }

    fun resumeConversion() {
        conversionPaused.set(false)
        _dexConversion.value = _dexConversion.value?.copy(paused = false)
    }

    fun cancelConversion() {
        conversionCancelled.set(true)
        conversionPaused.set(false)
        conversionJob?.cancel()
        _dexConversion.value = null
    }

    fun extractArchiveEntry(index: Int, archive: FileItem, entryPath: String, destination: File) {
        viewModelScope.launch {
            try {
                repository.extractEntry(File(archive.path), entryPath, destination) { _, _ -> }
                send(UiEvent.Message("Extracted ${entryPath.substringAfterLast('/')}"))
                refresh(index)
            } catch (e: Exception) {
                send(UiEvent.Message(e.message ?: "Extract failed"))
            }
        }
    }

    // ----- Tabs -------------------------------------------------------------

    fun newTab(index: Int) {
        val tab = PaneTab(
            id = nextTabId++,
            state = _panes.value[index].copy(
                selected = emptySet(),
                query = "",
                searchResults = emptyList(),
                searching = false
            )
        )
        _tabs.update { all ->
            all.mapIndexed { i, tabs -> if (i == index) tabs + tab else tabs }
        }
        val newActive = _tabs.value[index].lastIndex
        _activeTab.update { values ->
            values.mapIndexed { i, value -> if (i == index) newActive else value }
        }
        _panes.update { panes ->
            panes.mapIndexed { i, pane -> if (i == index) tab.state else pane }
        }
    }

    fun selectTab(index: Int, tabIndex: Int) {
        val tabs = _tabs.value[index]
        if (tabIndex !in tabs.indices || _activeTab.value[index] == tabIndex) return
        _activeTab.update { values ->
            values.mapIndexed { i, value -> if (i == index) tabIndex else value }
        }
        _panes.update { panes ->
            panes.mapIndexed { i, pane -> if (i == index) tabs[tabIndex].state else pane }
        }
        persistPane(index)
    }

    fun closeTab(index: Int, tabIndex: Int) {
        val tabs = _tabs.value[index]
        if (tabs.size <= 1 || tabIndex !in tabs.indices) return
        val active = _activeTab.value[index]
        val remaining = tabs.filterIndexed { i, _ -> i != tabIndex }
        _tabs.update { all ->
            all.mapIndexed { i, list -> if (i == index) remaining else list }
        }
        val newActive = when {
            tabIndex < active -> active - 1
            tabIndex == active -> active.coerceAtMost(remaining.lastIndex)
            else -> active
        }
        _activeTab.update { values ->
            values.mapIndexed { i, value -> if (i == index) newActive else value }
        }
        if (tabIndex == active) {
            _panes.update { panes ->
                panes.mapIndexed { i, pane ->
                    if (i == index) remaining[newActive].state else pane
                }
            }
            persistPane(index)
        }
    }

    fun clearFinishedOperations() {
        operations.dismissFinished()
    }

    fun cancelOperation(id: Long) {
        operations.cancel(id)
    }

    // ----- Divider ----------------------------------------------------------

    fun updateSplitRatio(ratio: Float) {
        _splitRatio.value = ratio.coerceIn(0.3f, 0.7f)
    }

    fun commitSplitRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.3f, 0.7f)
        val settled = if (kotlin.math.abs(clamped - 0.5f) < 0.05f) 0.5f else clamped
        _splitRatio.value = settled
        prefs.splitRatio = settled
    }

    // ----- Helpers ----------------------------------------------------------

    private fun updatePane(index: Int, transform: (PaneState) -> PaneState) {
        _panes.update { panes ->
            panes.mapIndexed { i, pane -> if (i == index) transform(pane) else pane }
        }
        val updated = _panes.value[index]
        _tabs.update { all ->
            all.mapIndexed { i, tabs ->
                if (i != index) {
                    tabs
                } else {
                    tabs.mapIndexed { tabIndex, tab ->
                        if (tabIndex == _activeTab.value[index]) tab.copy(state = updated) else tab
                    }
                }
            }
        }
    }

    /** Re-scans mounted volumes so a USB drive plugged in later shows up without a restart. */
    fun addSafTree(uri: android.net.Uri) {
        val current = prefs.safTreeUris
        prefs.safTreeUris = current + uri.toString()
        refreshVolumes()
    }

    fun refreshVolumes() {
        viewModelScope.launch(Dispatchers.IO) {
            val latest = repository.volumes()
            if (latest == _volumes.value) return@launch
            _volumes.value = latest
            val updated = _panes.value.map { pane ->
                pane.copy(
                    volumeLabel = labelFor(pane.volumePath),
                    storage = repository.storageStat(pane.currentPath)
                )
            }
            _panes.value = updated
        }
    }

    private fun labelFor(path: String): String {
        val volumes = _volumes.value
        val root = repository.volumeRoot(path)
        return volumes.firstOrNull { it.path == root }?.label
            ?: when (root) {
                volumes.firstOrNull()?.path -> volumes.firstOrNull()?.label ?: "Storage"
                "/" -> "Device root"
                else -> File(root).name.ifEmpty { "Storage" }
            }
    }

    private fun applyHiddenFilter(items: List<FileItem>): List<FileItem> =
        if (_showHidden.value) items else items.filterNot { it.name.startsWith(".") }

    private fun persistPane(index: Int) {
        val path = _panes.value[index].currentPath
        if (index == 0) prefs.lastPaneZero = path else prefs.lastPaneOne = path
    }

    private fun awaitCompletion(jobId: Long, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            // The operation can be dismissed from the UI before it finishes, which removes
            // it from the state flow. Waiting only for `finished == true` would then hang,
            // so treat a missing entry as completed and bound the wait.
            val succeeded = kotlinx.coroutines.withTimeoutOrNull(6 * 60 * 60 * 1000L) {
                val ops = operations.operations.first { ops ->
                    val op = ops.firstOrNull { it.id == jobId }
                    op == null || op.finished
                }
                ops.firstOrNull { it.id == jobId }?.let { it.finished && !it.failed && !it.cancelled }
                    ?: operations.completedSuccessfully(jobId)
            } ?: false
            onDone(succeeded)
        }
    }

    fun send(event: UiEvent) {
        _messages.trySend(event)
    }
}
