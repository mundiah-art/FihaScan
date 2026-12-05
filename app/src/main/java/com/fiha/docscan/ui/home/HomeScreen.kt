package com.fiha.docscan.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fiha.docscan.data.local.DocumentCategories
import com.fiha.docscan.data.local.ScannedDocumentEntity
import com.fiha.docscan.ui.components.FihaScanLogoMark
import com.fiha.docscan.ui.preview.DocumentViewerScreen
import com.fiha.docscan.ui.tools.CategoryPickerDialog
import com.fiha.docscan.ui.tools.CompressionDialog
import com.fiha.docscan.ui.tools.IdCardScanDialog
import com.fiha.docscan.ui.tools.OcrResultDialog
import com.fiha.docscan.ui.tools.PasswordProtectDialog
import com.fiha.docscan.util.FormatUtils
import java.io.File

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onStartScan: () -> Unit,
    onSharePdf: (File) -> Unit,
    onOpenPdfExternal: (File) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var renamingDoc by remember { mutableStateOf<ScannedDocumentEntity?>(null) }
    var deletingDoc by remember { mutableStateOf<ScannedDocumentEntity?>(null) }
    var compressingDoc by remember { mutableStateOf<ScannedDocumentEntity?>(null) }
    var protectingDoc by remember { mutableStateOf<ScannedDocumentEntity?>(null) }
    var categorizingDoc by remember { mutableStateOf<ScannedDocumentEntity?>(null) }
    var previewingDocId by remember { mutableStateOf<Long?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showIdCardDialog by remember { mutableStateOf(false) }

    // Multi-select Merge PDF mode
    var isMergeMode by remember { mutableStateOf(false) }
    val selectedMergeIds = remember { mutableStateListOf<Long>() }

    val previewingDoc = remember(previewingDocId, uiState.documents) {
        previewingDocId?.let { id -> uiState.documents.firstOrNull { it.id == id } }
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.consumeMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Bespoke Editorial Studio Header
            StudioHeader(
                totalDocs = uiState.totalDocumentCount,
                totalStorageBytes = uiState.totalStorageBytes,
                viewMode = uiState.viewMode,
                isMergeMode = isMergeMode,
                canMerge = uiState.totalDocumentCount >= 2,
                onToggleMergeMode = {
                    isMergeMode = !isMergeMode
                    selectedMergeIds.clear()
                },
                onToggleViewMode = viewModel::onToggleViewMode
            )

            // Compact Studio Stats Strip
            AnimatedVisibility(visible = uiState.totalDocumentCount > 0 && !isMergeMode) {
                StudioMetricsStrip(
                    totalDocs = uiState.totalDocumentCount,
                    totalPages = uiState.totalPageCount,
                    favoriteCount = uiState.favoriteCount,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Merge Mode Banner
            AnimatedVisibility(visible = isMergeMode) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MergeType,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Pilih 2+ dokumen untuk digabungkan (${selectedMergeIds.size} dipilih)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Custom Tonal Search Capsule (searches title, OCR text, and category!)
            StudioSearchCapsule(
                query = uiState.searchQuery,
                onQueryChange = viewModel::onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            // Custom Animated Filter & Category Pill Bar + Sort Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DocumentFilter.entries.forEach { filter ->
                        val isSelected = uiState.selectedCategory == null && uiState.filter == filter
                        StudioFilterPill(
                            label = filter.label,
                            selected = isSelected,
                            icon = when (filter) {
                                DocumentFilter.ALL -> null
                                DocumentFilter.FAVORITES -> Icons.Rounded.Star
                                DocumentFilter.MULTI_PAGE -> Icons.Rounded.Layers
                            },
                            onClick = {
                                viewModel.onCategoryFilterChange(null)
                                viewModel.onFilterChange(filter)
                            }
                        )
                    }

                    // Category folder pills
                    DocumentCategories.ALL.filter { it != DocumentCategories.GENERAL }.forEach { cat ->
                        StudioFilterPill(
                            label = cat,
                            selected = uiState.selectedCategory == cat,
                            icon = Icons.Rounded.Folder,
                            onClick = {
                                val next = if (uiState.selectedCategory == cat) null else cat
                                viewModel.onCategoryFilterChange(next)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showSortMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Urutkan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = uiState.sortOrder.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.label) },
                                trailingIcon = {
                                    if (uiState.sortOrder == order) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                onClick = {
                                    viewModel.onSortOrderChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Active Operation Banner
            AnimatedVisibility(
                visible = uiState.busyLabel != null,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut() + slideOutVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = uiState.busyLabel.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            // Main Document Library Content
            if (uiState.documents.isEmpty()) {
                val isFilteredEmpty = uiState.totalDocumentCount > 0 ||
                    uiState.searchQuery.isNotBlank() ||
                    uiState.filter != DocumentFilter.ALL ||
                    uiState.selectedCategory != null
                EmptyStudioState(
                    isFilteredEmpty = isFilteredEmpty,
                    onResetFilters = {
                        viewModel.onSearchQueryChange("")
                        viewModel.onCategoryFilterChange(null)
                        viewModel.onFilterChange(DocumentFilter.ALL)
                    }
                )
            } else {
                AnimatedContent(
                    targetState = uiState.viewMode,
                    label = "view_mode_transition",
                    modifier = Modifier.weight(1f)
                ) { mode ->
                    when (mode) {
                        ViewMode.LIST -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 112.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(uiState.documents, key = { it.id }) { doc ->
                                    val isSelectedForMerge = selectedMergeIds.contains(doc.id)
                                    DocumentFolioListCard(
                                        document = doc,
                                        isMergeMode = isMergeMode,
                                        isSelectedForMerge = isSelectedForMerge,
                                        onClick = {
                                            if (isMergeMode) {
                                                if (!doc.isPasswordProtected) {
                                                    if (isSelectedForMerge) {
                                                        selectedMergeIds.remove(doc.id)
                                                    } else {
                                                        selectedMergeIds.add(doc.id)
                                                    }
                                                }
                                            } else {
                                                previewingDocId = doc.id
                                            }
                                        },
                                        onSaveToGallery = { viewModel.exportAllPagesToGallery(doc) },
                                        onRunOcr = { viewModel.runOcr(doc, null) },
                                        onCompress = { compressingDoc = doc },
                                        onProtect = { protectingDoc = doc },
                                        onChangeCategory = { categorizingDoc = doc },
                                        onShare = { onSharePdf(File(doc.pdfPath)) },
                                        onOpenExternal = { onOpenPdfExternal(File(doc.pdfPath)) },
                                        onToggleFavorite = { viewModel.toggleFavorite(doc) },
                                        onRename = { renamingDoc = doc },
                                        onDelete = { deletingDoc = doc }
                                    )
                                }
                            }
                        }

                        ViewMode.GRID -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 112.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(uiState.documents, key = { it.id }) { doc ->
                                    val isSelectedForMerge = selectedMergeIds.contains(doc.id)
                                    DocumentEditorialGridCard(
                                        document = doc,
                                        isMergeMode = isMergeMode,
                                        isSelectedForMerge = isSelectedForMerge,
                                        onClick = {
                                            if (isMergeMode) {
                                                if (!doc.isPasswordProtected) {
                                                    if (isSelectedForMerge) {
                                                        selectedMergeIds.remove(doc.id)
                                                    } else {
                                                        selectedMergeIds.add(doc.id)
                                                    }
                                                }
                                            } else {
                                                previewingDocId = doc.id
                                            }
                                        },
                                        onSaveToGallery = { viewModel.exportAllPagesToGallery(doc) },
                                        onRunOcr = { viewModel.runOcr(doc, null) },
                                        onCompress = { compressingDoc = doc },
                                        onProtect = { protectingDoc = doc },
                                        onChangeCategory = { categorizingDoc = doc },
                                        onShare = { onSharePdf(File(doc.pdfPath)) },
                                        onOpenExternal = { onOpenPdfExternal(File(doc.pdfPath)) },
                                        onToggleFavorite = { viewModel.toggleFavorite(doc) },
                                        onRename = { renamingDoc = doc },
                                        onDelete = { deletingDoc = doc }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Bottom Dock (either Merge Action Dock or Scan + KTP 2 Sisi Dock)
        if (previewingDoc == null) {
            if (isMergeMode) {
                FloatingMergeDock(
                    selectedCount = selectedMergeIds.size,
                    onConfirmMerge = {
                        val docsToMerge = selectedMergeIds.mapNotNull { id ->
                            uiState.documents.firstOrNull { it.id == id }
                        }
                        if (docsToMerge.size >= 2) {
                            viewModel.mergeDocuments(docsToMerge)
                            isMergeMode = false
                            selectedMergeIds.clear()
                        }
                    },
                    onCancel = {
                        isMergeMode = false
                        selectedMergeIds.clear()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                )
            } else {
                FloatingScanDock(
                    onStartScan = onStartScan,
                    onStartIdCard = { showIdCardDialog = true },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                )
            }
        }

        // Snackbar positioned cleanly above the floating dock
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (previewingDoc == null) 84.dp else 88.dp, start = 16.dp, end = 16.dp)
        )

        // Full-Screen Immersive Document Studio Viewer
        AnimatedVisibility(
            visible = previewingDoc != null,
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                slideInVertically(initialOffsetY = { it / 10 }),
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                slideOutVertically(targetOffsetY = { it / 10 })
        ) {
            previewingDoc?.let { doc ->
                DocumentViewerScreen(
                    document = doc,
                    pdfRevision = uiState.pdfRevision,
                    isBusy = uiState.busyLabel != null,
                    onDismiss = { previewingDocId = null },
                    onSavePageToGallery = { pageIndex ->
                        viewModel.exportPageToGallery(doc, pageIndex)
                    },
                    onSaveAllPagesToGallery = {
                        viewModel.exportAllPagesToGallery(doc)
                    },
                    onRunOcr = { pageIndex ->
                        viewModel.runOcr(doc, pageIndex)
                    },
                    onApplySignature = { pageIndex, bitmap, placement ->
                        viewModel.applySignature(doc, pageIndex, bitmap, placement)
                    },
                    onReorderPages = { newOrder ->
                        viewModel.reorderOrDeletePages(doc, newOrder)
                    },
                    onOpenCompress = { compressingDoc = doc },
                    onOpenProtect = { protectingDoc = doc },
                    onOpenCategory = { categorizingDoc = doc },
                    onShare = { onSharePdf(File(doc.pdfPath)) },
                    onOpenExternal = { onOpenPdfExternal(File(doc.pdfPath)) },
                    onToggleFavorite = { viewModel.toggleFavorite(doc) },
                    onRename = { renamingDoc = doc },
                    onDelete = { deletingDoc = doc }
                )
            }
        }
    }

    // OCR Result Dialog
    uiState.ocrDialogState?.let { ocrState ->
        OcrResultDialog(
            documentTitle = ocrState.documentTitle,
            extractedText = ocrState.text,
            isProcessing = ocrState.isLoading,
            onDismiss = viewModel::dismissOcrDialog
        )
    }

    // Compression Dialog
    compressingDoc?.let { doc ->
        CompressionDialog(
            onDismiss = { compressingDoc = null },
            onSelectLevel = { level ->
                compressingDoc = null
                viewModel.compressDocument(doc, level)
            }
        )
    }

    // Password Protection Dialog
    protectingDoc?.let { doc ->
        PasswordProtectDialog(
            onDismiss = { protectingDoc = null },
            onConfirmPassword = { password ->
                protectingDoc = null
                viewModel.protectDocument(doc, password)
            }
        )
    }

    // Category Picker Dialog
    categorizingDoc?.let { doc ->
        CategoryPickerDialog(
            currentCategory = doc.category,
            onDismiss = { categorizingDoc = null },
            onSelectCategory = { category ->
                categorizingDoc = null
                viewModel.updateCategory(doc, category)
            }
        )
    }

    // ID Card (KTP 2 Sisi) Dialog
    if (showIdCardDialog) {
        IdCardScanDialog(
            onDismiss = { showIdCardDialog = false },
            onCreateIdCardPdf = { frontUri, backUri, title ->
                showIdCardDialog = false
                viewModel.createIdCardDocument(frontUri, backUri, title)
            }
        )
    }

    // Rename Dialog
    renamingDoc?.let { doc ->
        var newTitle by remember(doc.id) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { renamingDoc = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Ubah Nama Dokumen") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Nama dokumen") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameDocument(doc, newTitle)
                        renamingDoc = null
                    },
                    enabled = newTitle.isNotBlank(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingDoc = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Delete Confirmation Dialog
    deletingDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { deletingDoc = null },
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Hapus Dokumen?") },
            text = {
                Text(
                    text = "Dokumen \"${doc.title}\" dan file PDF-nya akan dihapus secara permanen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (previewingDocId == doc.id) previewingDocId = null
                        viewModel.deleteDocument(doc)
                        deletingDoc = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingDoc = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun StudioHeader(
    totalDocs: Int,
    totalStorageBytes: Long,
    viewMode: ViewMode,
    isMergeMode: Boolean,
    canMerge: Boolean,
    onToggleMergeMode: () -> Unit,
    onToggleViewMode: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FihaScanLogoMark(size = 44.dp)

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "FihaScan",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            val subtitle = if (totalDocs == 0) {
                "Studio Dokumen Digital"
            } else {
                "$totalDocs arsip • ${FormatUtils.formatFileSize(totalStorageBytes)}"
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (canMerge) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isMergeMode) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = if (isMergeMode) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleMergeMode)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MergeType,
                        contentDescription = "Gabung PDF",
                        tint = if (isMergeMode) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        // Segmented List/Grid Pill Toggle
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ViewToggleChip(
                    icon = Icons.AutoMirrored.Rounded.ViewList,
                    contentDescription = "Tampilan Daftar",
                    selected = viewMode == ViewMode.LIST,
                    onClick = { if (viewMode != ViewMode.LIST) onToggleViewMode() }
                )
                ViewToggleChip(
                    icon = Icons.Rounded.GridView,
                    contentDescription = "Tampilan Grid",
                    selected = viewMode == ViewMode.GRID,
                    onClick = { if (viewMode != ViewMode.GRID) onToggleViewMode() }
                )
            }
        }
    }
}

@Composable
private fun ViewToggleChip(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        label = "view_toggle_bg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "view_toggle_tint"
    )
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = bg,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun StudioMetricsStrip(
    totalDocs: Int,
    totalPages: Int,
    favoriteCount: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricChipCard(
            value = "$totalDocs",
            label = "Dokumen",
            accentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        MetricChipCard(
            value = "$totalPages",
            label = "Halaman",
            accentColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
        MetricChipCard(
            value = "$favoriteCount",
            label = "Favorit",
            accentColor = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricChipCard(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun StudioSearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Cari judul, isi teks OCR, atau kategori...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hapus pencarian",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioFilterPill(
    label: String,
    selected: Boolean,
    icon: ImageVector?,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.inverseSurface
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "filter_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.inverseOnSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "filter_pill_fg"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected && icon == Icons.Rounded.Star) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        contentColor
                    },
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun FloatingScanDock(
    onStartScan: () -> Unit,
    onStartIdCard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onStartScan)
                    .padding(start = 10.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Scan Dokumen",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                    Text(
                        text = "Kamera / Galeri",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.72f)
                    )
                }
            }
        }

        // Quick KTP / ID Card 2-Sided Mode button
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onStartIdCard)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Badge,
                    contentDescription = "Scan KTP 2 Sisi",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "KTP",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun FloatingMergeDock(
    selectedCount: Int,
    onConfirmMerge: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = onCancel) {
                Text(
                    text = "Batal",
                    color = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
            Button(
                onClick = onConfirmMerge,
                enabled = selectedCount >= 2,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Rounded.MergeType,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gabung ($selectedCount)")
            }
        }
    }
}

@Composable
private fun DocumentFolioListCard(
    document: ScannedDocumentEntity,
    isMergeMode: Boolean,
    isSelectedForMerge: Boolean,
    onClick: () -> Unit,
    onSaveToGallery: () -> Unit,
    onRunOcr: () -> Unit,
    onCompress: () -> Unit,
    onProtect: () -> Unit,
    onChangeCategory: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelectedForMerge) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelectedForMerge) 1.8.dp else 1.dp,
            color = if (isSelectedForMerge) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isMergeMode) {
                Icon(
                    imageVector = if (isSelectedForMerge) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = null,
                    tint = if (document.isPasswordProtected) {
                        MaterialTheme.colorScheme.outlineVariant
                    } else if (isSelectedForMerge) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(24.dp)
                )
            }

            // Subtle stacked paper silhouette for multi-page documents
            Box(
                modifier = Modifier
                    .width(66.dp)
                    .height(84.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (document.pageCount > 1) {
                    Surface(
                        modifier = Modifier
                            .width(56.dp)
                            .height(74.dp)
                            .offset(x = 6.dp, y = (-3).dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {}
                }
                DocumentThumbnail(
                    thumbnailPath = document.thumbnailPath,
                    title = document.title,
                    pageCount = document.pageCount,
                    isLocked = document.isPasswordProtected,
                    modifier = Modifier
                        .width(60.dp)
                        .height(78.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = FormatUtils.formatDate(document.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaPill(
                        text = "${document.pageCount} hal",
                        highlighted = document.pageCount > 1
                    )
                    if (document.fileSizeBytes > 0L) {
                        MetaPill(text = FormatUtils.formatFileSize(document.fileSizeBytes))
                    }
                    if (document.category != DocumentCategories.GENERAL) {
                        MetaPill(text = document.category, accent = true)
                    }
                }
            }

            if (!isMergeMode) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (document.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favorit",
                            tint = if (document.isFavorite) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Opsi lainnya",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DocumentActionMenu(
                            expanded = menuExpanded,
                            isLocked = document.isPasswordProtected,
                            onDismiss = { menuExpanded = false },
                            onSaveToGallery = onSaveToGallery,
                            onRunOcr = onRunOcr,
                            onCompress = onCompress,
                            onProtect = onProtect,
                            onChangeCategory = onChangeCategory,
                            onShare = onShare,
                            onOpenExternal = onOpenExternal,
                            onRename = onRename,
                            onDelete = onDelete
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentEditorialGridCard(
    document: ScannedDocumentEntity,
    isMergeMode: Boolean,
    isSelectedForMerge: Boolean,
    onClick: () -> Unit,
    onSaveToGallery: () -> Unit,
    onRunOcr: () -> Unit,
    onCompress: () -> Unit,
    onProtect: () -> Unit,
    onChangeCategory: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelectedForMerge) 2.dp else 1.dp,
            color = if (isSelectedForMerge) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.80f)
            ) {
                DocumentThumbnail(
                    thumbnailPath = document.thumbnailPath,
                    title = document.title,
                    pageCount = document.pageCount,
                    isLocked = document.isPasswordProtected,
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-right badge (merge check OR favorite star)
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (isMergeMode) onClick() else onToggleFavorite()
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isMergeMode) {
                            Icon(
                                imageVector = if (isSelectedForMerge) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = if (isSelectedForMerge) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (document.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Favorit",
                                tint = if (document.isFavorite) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${FormatUtils.formatFileSize(document.fileSizeBytes)} • ${document.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isMergeMode) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Opsi lainnya",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DocumentActionMenu(
                            expanded = menuExpanded,
                            isLocked = document.isPasswordProtected,
                            onDismiss = { menuExpanded = false },
                            onSaveToGallery = onSaveToGallery,
                            onRunOcr = onRunOcr,
                            onCompress = onCompress,
                            onProtect = onProtect,
                            onChangeCategory = onChangeCategory,
                            onShare = onShare,
                            onOpenExternal = onOpenExternal,
                            onRename = onRename,
                            onDelete = onDelete
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentThumbnail(
    thumbnailPath: String?,
    title: String,
    pageCount: Int,
    isLocked: Boolean = false,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    val context = LocalContext.current
    val thumbFile = remember(thumbnailPath) {
        thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (thumbFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(thumbFile)
                    .crossfade(true)
                    .build(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                        )
                    )
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(28.dp)
            )
        }

        if (isLocked) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp),
                shape = CircleShape,
                color = Color(0xCC121717)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Terkunci",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(12.dp)
                )
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(5.dp),
            shape = RoundedCornerShape(7.dp),
            color = Color(0xCC121717)
        ) {
            Text(
                text = "${pageCount}p",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    highlighted: Boolean = false,
    accent: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = when {
            accent -> MaterialTheme.colorScheme.tertiaryContainer
            highlighted -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainer
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                accent -> MaterialTheme.colorScheme.onTertiaryContainer
                highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun DocumentActionMenu(
    expanded: Boolean,
    isLocked: Boolean,
    onDismiss: () -> Unit,
    onSaveToGallery: () -> Unit,
    onRunOcr: () -> Unit,
    onCompress: () -> Unit,
    onProtect: () -> Unit,
    onChangeCategory: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        if (!isLocked) {
            DropdownMenuItem(
                text = { Text("Simpan ke Galeri") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                onClick = {
                    onDismiss()
                    onSaveToGallery()
                }
            )
            DropdownMenuItem(
                text = { Text("Ekstrak Teks (OCR)") },
                leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onRunOcr()
                }
            )
            DropdownMenuItem(
                text = { Text("Kompresi PDF") },
                leadingIcon = { Icon(Icons.Rounded.Compress, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onCompress()
                }
            )
            DropdownMenuItem(
                text = { Text("Kunci Password") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onProtect()
                }
            )
            HorizontalDivider()
        }
        DropdownMenuItem(
            text = { Text("Ubah Kategori") },
            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
            onClick = {
                onDismiss()
                onChangeCategory()
            }
        )
        DropdownMenuItem(
            text = { Text("Bagikan PDF") },
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
            onClick = {
                onDismiss()
                onShare()
            }
        )
        DropdownMenuItem(
            text = { Text("Buka di App Lain") },
            leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenExternal()
            }
        )
        DropdownMenuItem(
            text = { Text("Ubah Nama") },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            onClick = {
                onDismiss()
                onRename()
            }
        )
        DropdownMenuItem(
            text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
    }
}

@Composable
private fun EmptyStudioState(
    isFilteredEmpty: Boolean,
    onResetFilters: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isFilteredEmpty) {
                Surface(
                    modifier = Modifier.size(88.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.size(104.dp),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {}
                    FihaScanLogoMark(size = 72.dp)
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = if (isFilteredEmpty) "Dokumen Tidak Ditemukan" else "Ruang Arsip Masih Kosong",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isFilteredEmpty) {
                    "Coba kata kunci lain atau reset filter untuk menampilkan semua dokumen."
                } else {
                    "Scan dokumen, kwitansi, atau KTP 2 sisi menjadi PDF tajam — lengkap dengan OCR, tanda tangan, & simpan ke galeri."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (isFilteredEmpty) {
                OutlinedButton(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Reset Filter")
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tekan Scan Dokumen atau KTP di bawah",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
