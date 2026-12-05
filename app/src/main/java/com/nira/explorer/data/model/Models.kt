package com.nira.explorer.data.model

enum class SortField { NAME, SIZE, DATE, TYPE }

enum class ViewMode { LIST, GRID }

enum class SizeFilter { ANY, UNDER_1MB, ONE_TO_10MB, TEN_TO_100MB, OVER_100MB }

enum class TimeFilter { ANY, TODAY, WEEK, MONTH }

data class SearchOptions(
    val query: String = "",
    val wholePhone: Boolean = false,
    val includeSubdirectories: Boolean = true,
    val matchCase: Boolean = false,
    val regex: Boolean = false,
    val containsText: String = "",
    val sizeFilter: SizeFilter = SizeFilter.ANY,
    val timeFilter: TimeFilter = TimeFilter.ANY
) {
    val hasFilters: Boolean
        get() = sizeFilter != SizeFilter.ANY || timeFilter != TimeFilter.ANY || containsText.isNotBlank()
}

data class PaneTab(
    val id: Long,
    val state: PaneState
)

data class Volume(
    val label: String,
    val path: String,
    val isRemovable: Boolean
)

data class StorageStat(
    val totalBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val childCount: Int? = null
) {
    val extension: String
        get() = if (isDirectory || !name.contains('.')) "" else name.substringAfterLast('.').lowercase()

    fun matches(query: String): Boolean =
        query.isBlank() || name.contains(query, ignoreCase = true)
}

data class PaneState(
    val volumePath: String,
    val volumeLabel: String,
    val currentPath: String,
    val backStack: List<String> = emptyList(),
    val items: List<FileItem> = emptyList(),
    val selected: Set<String> = emptySet(),
    val sortField: SortField = SortField.NAME,
    val ascending: Boolean = true,
    val viewMode: ViewMode = ViewMode.LIST,
    val query: String = "",
    val searchResults: List<FileItem> = emptyList(),
    val searching: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val storage: StorageStat? = null
) {
    val visibleItems: List<FileItem>
        get() = if (query.isBlank()) items else searchResults

    val selectedItems: List<FileItem>
        get() = visibleItems.filter { it.path in selected }

    val selectionBytes: Long
        get() = selectedItems.filterNot { it.isDirectory }.sumOf { it.size }

    fun buildSelected(): List<FileItem> = selectedItems

    fun sortedCopy(): PaneState = copy(
        items = sortFileItems(items, sortField, ascending),
        searchResults = sortFileItems(searchResults, sortField, ascending)
    )

    fun tabLabel(): String =
        currentPath.trimEnd('/').substringAfterLast('/').ifEmpty { volumeLabel }

}

fun sortFileItems(items: List<FileItem>, sortField: SortField, ascending: Boolean): List<FileItem> {
    val valueComparator = Comparator<FileItem> { a, b ->
        when (sortField) {
            SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
            SortField.SIZE -> a.size.compareTo(b.size)
            SortField.DATE -> a.lastModified.compareTo(b.lastModified)
            SortField.TYPE -> a.extension.compareTo(b.extension)
        }
    }
    val comparator = Comparator<FileItem> { a, b ->
        when {
            a.isDirectory != b.isDirectory -> if (a.isDirectory) -1 else 1
            else -> if (ascending) valueComparator.compare(a, b) else valueComparator.compare(b, a)
        }
    }
    return items.sortedWith(comparator)
}
