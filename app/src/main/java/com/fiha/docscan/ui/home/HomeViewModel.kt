package com.fiha.docscan.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fiha.docscan.data.local.ScannedDocumentEntity
import com.fiha.docscan.data.repository.DocumentRepository
import com.fiha.docscan.util.FormatUtils
import com.fiha.docscan.util.PdfCompressionLevel
import com.fiha.docscan.util.SignaturePlacement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    FAVORITES("Favorit"),
    MULTI_PAGE("Multi-Hal")
}

enum class ViewMode {
    LIST,
    GRID
}

data class OcrDialogState(
    val documentTitle: String,
    val text: String? = null,
    val isLoading: Boolean = true
)

data class HomeUiState(
    val documents: List<ScannedDocumentEntity> = emptyList(),
    val totalDocumentCount: Int = 0,
    val totalPageCount: Int = 0,
    val favoriteCount: Int = 0,
    val totalStorageBytes: Long = 0L,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val filter: DocumentFilter = DocumentFilter.ALL,
    val selectedCategory: String? = null,
    val viewMode: ViewMode = ViewMode.LIST,
    val busyLabel: String? = null,
    val pdfRevision: Int = 0,
    val ocrDialogState: OcrDialogState? = null,
    val userMessage: String? = null
)

class HomeViewModel(
    private val repository: DocumentRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)
    private val _filter = MutableStateFlow(DocumentFilter.ALL)
    private val _selectedCategory = MutableStateFlow<String?>(null)
    private val _viewMode = MutableStateFlow(ViewMode.LIST)
    private val _busyLabel = MutableStateFlow<String?>(null)
    private val _pdfRevision = MutableStateFlow(0)
    private val _ocrDialogState = MutableStateFlow<OcrDialogState?>(null)
    private val _userMessage = MutableStateFlow<String?>(null)

    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val allDocuments = repository.getAllDocuments()

    private val filterControlsFlow = combine(
        _searchQuery,
        _sortOrder,
        _filter,
        _selectedCategory,
        _viewMode
    ) { query, sort, filter, category, viewMode ->
        FilterControlsState(query, sort, filter, category, viewMode)
    }

    private val statusFlow = combine(
        _busyLabel,
        _pdfRevision,
        _ocrDialogState,
        _userMessage
    ) { busyLabel, pdfRevision, ocrState, message ->
        StatusState(busyLabel, pdfRevision, ocrState, message)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        allDocuments,
        filterControlsFlow,
        statusFlow
    ) { all, controls, status ->
        val trimmedQuery = controls.searchQuery.trim()
        val queried = if (trimmedQuery.isEmpty()) {
            all
        } else {
            all.filter { doc ->
                doc.title.contains(trimmedQuery, ignoreCase = true) ||
                    doc.extractedText.contains(trimmedQuery, ignoreCase = true) ||
                    doc.category.contains(trimmedQuery, ignoreCase = true)
            }
        }

        val filtered = when {
            controls.selectedCategory != null ->
                queried.filter { it.category == controls.selectedCategory }
            controls.filter == DocumentFilter.FAVORITES ->
                queried.filter { it.isFavorite }
            controls.filter == DocumentFilter.MULTI_PAGE ->
                queried.filter { it.pageCount > 1 }
            else -> queried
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
            totalPageCount = all.sumOf { it.pageCount },
            favoriteCount = all.count { it.isFavorite },
            totalStorageBytes = all.sumOf { it.fileSizeBytes },
            searchQuery = controls.searchQuery,
            sortOrder = controls.sortOrder,
            filter = controls.filter,
            selectedCategory = controls.selectedCategory,
            viewMode = controls.viewMode,
            busyLabel = status.busyLabel,
            pdfRevision = status.pdfRevision,
            ocrDialogState = status.ocrDialogState,
            userMessage = status.userMessage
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

    fun onCategoryFilterChange(category: String?) {
        _selectedCategory.value = category
    }

    fun onToggleViewMode() {
        _viewMode.value = if (_viewMode.value == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
    }

    fun consumeMessage() {
        _userMessage.value = null
    }

    fun dismissOcrDialog() {
        _ocrDialogState.value = null
    }

    fun saveScanResult(pdfUri: Uri, firstPageUri: Uri?, pageCount: Int) {
        viewModelScope.launch {
            _busyLabel.value = "Menyimpan & mengoptimalkan dokumen..."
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
            _busyLabel.value = null
        }
    }

    fun exportPageToGallery(document: ScannedDocumentEntity, pageIndex: Int) {
        if (_busyLabel.value != null) return
        viewModelScope.launch {
            _busyLabel.value = "Menyimpan halaman ${pageIndex + 1} ke Galeri..."
            repository.exportPageToGallery(document, pageIndex)
                .onSuccess {
                    _userMessage.value = "Halaman ${pageIndex + 1} disimpan ke Galeri (Pictures/FihaScan)"
                }
                .onFailure { error ->
                    _userMessage.value = "Gagal menyimpan ke Galeri: ${error.localizedMessage ?: "Error"}"
                }
            _busyLabel.value = null
        }
    }

    fun exportAllPagesToGallery(document: ScannedDocumentEntity) {
        if (_busyLabel.value != null) return
        viewModelScope.launch {
            _busyLabel.value = "Menyimpan semua halaman ke Galeri..."
            repository.exportAllPagesToGallery(document)
                .onSuccess { count ->
                    _userMessage.value = "$count gambar disimpan ke Galeri (Pictures/FihaScan)"
                }
                .onFailure { error ->
                    _userMessage.value = "Gagal menyimpan ke Galeri: ${error.localizedMessage ?: "Error"}"
                }
            _busyLabel.value = null
        }
    }

    fun runOcr(document: ScannedDocumentEntity, pageIndex: Int?) {
        viewModelScope.launch {
            _ocrDialogState.value = OcrDialogState(
                documentTitle = document.title,
                text = null,
                isLoading = true
            )
            repository.extractOcrText(document, pageIndex)
                .onSuccess { text ->
                    _ocrDialogState.value = OcrDialogState(
                        documentTitle = document.title,
                        text = text,
                        isLoading = false
                    )
                }
                .onFailure { error ->
                    _ocrDialogState.value = null
                    _userMessage.value = "OCR gagal: ${error.localizedMessage ?: "Error"}"
                }
        }
    }

    fun applySignature(
        document: ScannedDocumentEntity,
        pageIndex: Int,
        signatureBitmap: Bitmap,
        placement: SignaturePlacement
    ) {
        if (_busyLabel.value != null) return
        viewModelScope.launch {
            _busyLabel.value = "Menempelkan tanda tangan ke halaman ${pageIndex + 1}..."
            try {
                repository.applySignature(document, pageIndex, signatureBitmap, placement)
                    .onSuccess {
                        _pdfRevision.value += 1
                        _userMessage.value = "Tanda tangan berhasil ditempel ke PDF"
                    }
                    .onFailure { error ->
                        _userMessage.value = "Gagal menempel tanda tangan: ${error.localizedMessage ?: "Error"}"
                    }
            } finally {
                if (!signatureBitmap.isRecycled) signatureBitmap.recycle()
                _busyLabel.value = null
            }
        }
    }

    fun reorderOrDeletePages(document: ScannedDocumentEntity, newPageOrder: List<Int>) {
        if (_busyLabel.value != null) return
        viewModelScope.launch {
            _busyLabel.value = "Menyusun ulang halaman PDF..."
            repository.reorderOrDeletePages(document, newPageOrder)
                .onSuccess { count ->
                    _pdfRevision.value += 1
                    _userMessage.value = "Susunan halaman diperbarui ($count halaman)"
                }
                .onFailure { error ->
                    _userMessage.value = "Gagal mengatur halaman: ${error.localizedMessage ?: "Error"}"
                }
            _busyLabel.value = null
        }
    }

    fun compressDocument(document: ScannedDocumentEntity, level: PdfCompressionLevel) {
        if (_busyLabel.value != null) return
        viewModelScope.launch {
            _busyLabel.value = "Mengompresi PDF (${level.label})..."
            repository.compressDocument(document, level)
                .onSuccess { newSize ->
                    _pdfRevision.value += 1
                    _userMessage.value = "PDF dikompresi menjadi ${FormatUtils.formatFileSize(newSize)}"
                }
                .onFailure { error ->
                    _userMessage.value = "Gagal mengompresi PDF: ${error.localizedMessage ?: "Error"}"
                }
            _busyLabel.value = null
        }
    }

    fun protectDocument(document: ScannedDocumentEntity, password: String) {
        if (_busyLabel.value != null) return
        viewModelScope.launch {
            _busyLabel.value = "Mengenkripsi PDF dengan kata sandi..."
            repository.protectDocumentWithPassword(document, password)
                .onSuccess {
                    _pdfRevision.value += 1
                    _userMessage.value = "PDF berhasil dikunci dengan kata sandi"
                }
                .onFailure { error ->
                    _userMessage.value = "Gagal mengunci PDF: ${error.localizedMessage ?: "Error"}"
                }
            _busyLabel.value = null
        }
    }

    fun updateCategory(document: ScannedDocumentEntity, category: String) {
        viewModelScope.launch {
            runCatching {
                repository.updateCategory(document, category)
            }.onSuccess {
                _userMessage.value = "Kategori diubah ke \"$category\""
            }.onFailure {
                _userMessage.value = "Gagal mengubah kategori"
            }
        }
    }

    fun mergeDocuments(documents: List<ScannedDocumentEntity>) {
        if (_busyLabel.value != null || documents.size < 2) return
        viewModelScope.launch {
            _busyLabel.value = "Menggabungkan ${documents.size} dokumen PDF..."
            repository.mergeDocuments(documents)
                .onSuccess { totalPages ->
                    _userMessage.value = "Berhasil digabung menjadi 1 PDF ($totalPages halaman)"
                }
                .onFailure { error ->
                    _userMessage.value = "Gagal menggabungkan PDF: ${error.localizedMessage ?: "Error"}"
                }
            _busyLabel.value = null
        }
    }

    fun createIdCardDocument(frontUri: Uri, backUri: Uri, title: String) {
        if (_busyLabel.value != null) return
        viewModelScope.launch {
            _busyLabel.value = "Menyusun PDF KTP 2 Sisi (A4)..."
            repository.createIdCardDocument(frontUri, backUri, title)
                .onSuccess {
                    _userMessage.value = "PDF KTP 2 Sisi berhasil dibuat"
                }
                .onFailure { error ->
                    _userMessage.value = "Gagal membuat PDF KTP: ${error.localizedMessage ?: "Error"}"
                }
            _busyLabel.value = null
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

    private data class FilterControlsState(
        val searchQuery: String,
        val sortOrder: SortOrder,
        val filter: DocumentFilter,
        val selectedCategory: String?,
        val viewMode: ViewMode
    )

    private data class StatusState(
        val busyLabel: String?,
        val pdfRevision: Int,
        val ocrDialogState: OcrDialogState?,
        val userMessage: String?
    )

    class Factory(private val repository: DocumentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
