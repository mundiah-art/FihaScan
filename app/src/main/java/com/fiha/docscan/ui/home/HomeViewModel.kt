package com.fiha.docscan.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fiha.docscan.data.local.ScannedDocumentEntity
import com.fiha.docscan.data.repository.DocumentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortOrder(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    NAME_ASC("Nama A–Z"),
    SIZE_DESC("Ukuran Terbesar")
}

enum class DocumentFilter(val label: String) {
    ALL("Semua"),
    FAVORITES("Favorit")
}

enum class ViewMode {
    LIST,
    GRID
}

data class HomeUiState(
    val documents: List<ScannedDocumentEntity> = emptyList(),
    val totalDocumentCount: Int = 0,
    val totalStorageBytes: Long = 0L,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val filter: DocumentFilter = DocumentFilter.ALL,
    val viewMode: ViewMode = ViewMode.LIST,
    val isSaving: Boolean = false,
    val userMessage: String? = null
)

class HomeViewModel(
    private val repository: DocumentRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    private val _filter = MutableStateFlow(DocumentFilter.ALL)
    private val _viewMode = MutableStateFlow(ViewMode.LIST)
    private val _isSaving = MutableStateFlow(false)
    private val _userMessage = MutableStateFlow<String?>(null)

    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private val queriedDocuments = _searchQuery
        .debounce(180L)
        .distinctUntilChanged()
        .flatMapLatest { query ->
            if (query.isBlank()) {
                repository.getAllDocuments()
            } else {
                repository.searchDocuments(query.trim())
            }
        }

    private val allDocuments = repository.getAllDocuments()

    private val controlsFlow = combine(
        _searchQuery,
        _sortOrder,
        _filter,
        _viewMode,
        _isSaving
    ) { query, sort, filter, viewMode, isSaving ->
        ControlsState(query, sort, filter, viewMode, isSaving)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        queriedDocuments,
        allDocuments,
        controlsFlow,
        _userMessage
    ) { queried, all, controls, message ->
        val filtered = when (controls.filter) {
            DocumentFilter.ALL -> queried
            DocumentFilter.FAVORITES -> queried.filter { it.isFavorite }
        }
        val sorted = when (controls.sortOrder) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt }
            SortOrder.OLDEST -> filtered.sortedBy { it.createdAt }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.fileSizeBytes }
        }
        HomeUiState(
            documents = sorted,
            totalDocumentCount = all.size,
            totalStorageBytes = all.sumOf { it.fileSizeBytes },
            searchQuery = controls.searchQuery,
            sortOrder = controls.sortOrder,
            filter = controls.filter,
            viewMode = controls.viewMode,
            isSaving = controls.isSaving,
            userMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSortOrderChange(sortOrder: SortOrder) {
        _sortOrder.value = sortOrder
    }

    fun onFilterChange(filter: DocumentFilter) {
        _filter.value = filter
    }

    fun onToggleViewMode() {
        _viewMode.value = if (_viewMode.value == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
    }

    fun consumeMessage() {
        _userMessage.value = null
    }

    fun saveScanResult(pdfUri: Uri, firstPageUri: Uri?, pageCount: Int) {
        viewModelScope.launch {
            _isSaving.value = true
            runCatching {
                repository.saveScannedDocument(
                    pdfUri = pdfUri,
                    firstPageUri = firstPageUri,
                    pageCount = pageCount
                )
            }.onSuccess {
                _userMessage.value = "Dokumen berhasil disimpan ($pageCount halaman)"
            }.onFailure { error ->
                _userMessage.value = "Gagal menyimpan dokumen: ${error.localizedMessage ?: "Error"}"
            }
            _isSaving.value = false
        }
    }

    fun renameDocument(document: ScannedDocumentEntity, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty() || trimmed == document.title) return
        viewModelScope.launch {
            runCatching {
                repository.renameDocument(document, trimmed)
            }.onSuccess {
                _userMessage.value = "Nama dokumen diperbarui"
            }.onFailure {
                _userMessage.value = "Gagal mengubah nama dokumen"
            }
        }
    }

    fun toggleFavorite(document: ScannedDocumentEntity) {
        viewModelScope.launch {
            runCatching {
                repository.toggleFavorite(document)
            }
        }
    }

    fun deleteDocument(document: ScannedDocumentEntity) {
        viewModelScope.launch {
            runCatching {
                repository.deleteDocument(document)
            }.onSuccess {
                _userMessage.value = "\"${document.title}\" dihapus"
            }.onFailure {
                _userMessage.value = "Gagal menghapus dokumen"
            }
        }
    }

    private data class ControlsState(
        val searchQuery: String,
        val sortOrder: SortOrder,
        val filter: DocumentFilter,
        val viewMode: ViewMode,
        val isSaving: Boolean
    )

    class Factory(private val repository: DocumentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
