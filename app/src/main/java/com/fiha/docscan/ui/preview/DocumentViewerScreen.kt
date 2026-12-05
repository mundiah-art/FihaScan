package com.fiha.docscan.ui.preview

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fiha.docscan.data.local.ScannedDocumentEntity
import com.fiha.docscan.ui.tools.PageManagerDialog
import com.fiha.docscan.ui.tools.SignaturePadDialog
import com.fiha.docscan.util.FormatUtils
import com.fiha.docscan.util.SignaturePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private val StudioBackdrop = Color(0xFF0E1314)
private val StudioSurface = Color(0xFF182022)
private val StudioSurfaceHigh = Color(0xFF222D30)
private val StudioOnSurface = Color(0xFFF3F1EB)
private val StudioOnSurfaceMuted = Color(0xFF9FB0AC)

@Composable
fun DocumentViewerScreen(
    document: ScannedDocumentEntity,
    pdfRevision: Int,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSavePageToGallery: (pageIndex: Int) -> Unit,
    onSaveAllPagesToGallery: () -> Unit,
    onRunOcr: (pageIndex: Int?) -> Unit,
    onApplySignature: (pageIndex: Int, bitmap: Bitmap, placement: SignaturePlacement) -> Unit,
    onReorderPages: (List<Int>) -> Unit,
    onOpenCompress: () -> Unit,
    onOpenProtect: () -> Unit,
    onOpenCategory: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val pdfFile = remember(document.pdfPath) { File(document.pdfPath) }
    val coroutineScope = rememberCoroutineScope()

    var pageCount by remember(document.id, pdfRevision) { mutableIntStateOf(0) }
    var loadError by remember(document.id, pdfRevision) { mutableStateOf<String?>(null) }
    var rendererHolder by remember(document.id, pdfRevision) { mutableStateOf<PdfRendererHolder?>(null) }
    val renderMutex = remember(document.id, pdfRevision) { Mutex() }

    val bitmapCache = remember(document.id, pdfRevision) {
        object : LruCache<Int, Bitmap>(24 * 1024) {
            override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showGalleryDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showPageManagerDialog by remember { mutableStateOf(false) }
    var isCurrentPageZoomed by remember { mutableStateOf(false) }

    DisposableEffect(document.id, pdfRevision, document.isPasswordProtected) {
        if (document.isPasswordProtected) {
            rendererHolder = null
            onDispose { }
        } else {
            val holder = runCatching {
                if (!pdfFile.exists()) {
                    loadError = "File PDF tidak ditemukan di penyimpanan."
                    null
                } else {
                    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    pageCount = renderer.pageCount
                    PdfRendererHolder(pfd, renderer)
                }
            }.onFailure {
                loadError = "Gagal memuat pratinjau dokumen."
            }.getOrNull()

            rendererHolder = holder

            onDispose {
                rendererHolder = null
                bitmapCache.evictAll()
                runCatching { holder?.close() }
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { pageCount.coerceAtLeast(1) })
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackdrop)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Studio Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = StudioSurface,
                    modifier = Modifier.size(42.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = StudioOnSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val pageMeta = when {
                        document.isPasswordProtected ->
                            "Terkunci • ${FormatUtils.formatFileSize(document.fileSizeBytes)}"
                        pageCount > 0 ->
                            "Hal ${currentPageIndex + 1}/$pageCount • ${FormatUtils.formatFileSize(document.fileSizeBytes)} • ${document.category}"
                        else ->
                            "${FormatUtils.formatFileSize(document.fileSizeBytes)} • ${document.category}"
                    }
                    Text(
                        text = pageMeta,
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioOnSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (document.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorit",
                        tint = if (document.isFavorite) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            StudioOnSurfaceMuted
                        }
                    )
                }

                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Alat Studio",
                            tint = StudioOnSurface
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        if (!document.isPasswordProtected) {
                            if (pageCount > 1) {
                                DropdownMenuItem(
                                    text = { Text("Atur / Hapus Halaman") },
                                    leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showPageManagerDialog = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Kompresi PDF") },
                                leadingIcon = { Icon(Icons.Rounded.Compress, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenCompress()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Kunci Password") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenProtect()
                                }
                            )
                            HorizontalDivider()
                        }
                        DropdownMenuItem(
                            text = { Text("Ubah Kategori (${document.category})") },
                            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onOpenCategory()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Buka di App Lain") },
                            leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onOpenExternal()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Ubah Nama") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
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
                                showMoreMenu = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            // Main Document Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    document.isPasswordProtected -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = StudioSurface,
                                modifier = Modifier.size(84.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "PDF Terkunci Kata Sandi",
                                style = MaterialTheme.typography.titleLarge,
                                color = StudioOnSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Dokumen ini telah dienkripsi 128-bit. Buka di aplikasi pembaca PDF atau bagikan untuk memasukkan kata sandi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioOnSurfaceMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onOpenExternal,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Buka di App Lain")
                                }
                                OutlinedButton(
                                    onClick = onShare,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Bagikan", color = StudioOnSurface)
                                }
                            }
                        }
                    }

                    loadError != null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrokenImage,
                                contentDescription = null,
                                tint = StudioOnSurfaceMuted,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = loadError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioOnSurfaceMuted
                            )
                        }
                    }

                    rendererHolder == null || pageCount == 0 -> {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }

                    else -> {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isCurrentPageZoomed,
                            pageSpacing = 16.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) { pageIndex ->
                            ZoomablePdfPage(
                                holder = rendererHolder!!,
                                mutex = renderMutex,
                                cache = bitmapCache,
                                pageIndex = pageIndex,
                                onZoomChanged = { zoomed ->
                                    if (pageIndex == pagerState.currentPage) {
                                        isCurrentPageZoomed = zoomed
                                    }
                                }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = isCurrentPageZoomed,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = StudioSurfaceHigh,
                                border = BorderStroke(1.dp, StudioOnSurfaceMuted.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomOutMap,
                                        contentDescription = null,
                                        tint = StudioOnSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Ketuk 2x untuk reset zoom",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioOnSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Page Selector Strip
            if (!document.isPasswordProtected && pageCount > 1) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) {
                    items(pageCount) { index ->
                        val selected = index == currentPageIndex
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else StudioSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    isCurrentPageZoomed = false
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    StudioOnSurfaceMuted
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Floating Studio Bottom Action Dock
            if (!document.isPasswordProtected) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioOnSurfaceMuted.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Primary: Save to Gallery
                        Surface(
                            modifier = Modifier
                                .weight(1.3f)
                                .clip(RoundedCornerShape(15.dp))
                                .clickable(enabled = !isBusy && pageCount > 0) {
                                    if (pageCount <= 1) {
                                        onSavePageToGallery(0)
                                    } else {
                                        showGalleryDialog = true
                                    }
                                },
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBusy) "Proses..." else "Galeri",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        // OCR Extract Text
                        StudioDockIconButton(
                            icon = Icons.Rounded.TextFields,
                            label = "OCR",
                            enabled = !isBusy && pageCount > 0,
                            onClick = { onRunOcr(null) },
                            modifier = Modifier.weight(0.9f)
                        )

                        // Digital E-Sign
                        StudioDockIconButton(
                            icon = Icons.Rounded.Draw,
                            label = "TTD",
                            enabled = !isBusy && pageCount > 0,
                            onClick = { showSignatureDialog = true },
                            modifier = Modifier.weight(0.9f)
                        )

                        // Share PDF
                        StudioDockIconButton(
                            icon = Icons.Rounded.Share,
                            label = "Bagikan",
                            enabled = !isBusy,
                            onClick = onShare,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                }
            }
        }
    }

    // Multi-page Save-to-Gallery Options Dialog
    if (showGalleryDialog) {
        AlertDialog(
            onDismissRequest = { showGalleryDialog = false },
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Simpan ke Galeri") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pilih halaman yang ingin disimpan sebagai gambar JPEG ke folder Pictures/FihaScan:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GalleryOptionTile(
                        icon = Icons.Rounded.SaveAlt,
                        title = "Halaman ini saja (Hal ${currentPageIndex + 1})",
                        subtitle = "Simpan 1 gambar beresolusi tinggi",
                        onClick = {
                            showGalleryDialog = false
                            onSavePageToGallery(currentPageIndex)
                        }
                    )
                    GalleryOptionTile(
                        icon = Icons.Rounded.Collections,
                        title = "Semua halaman ($pageCount gambar)",
                        subtitle = "Ekspor seluruh dokumen ke galeri",
                        onClick = {
                            showGalleryDialog = false
                            onSaveAllPagesToGallery()
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showGalleryDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // E-Signature Pad Dialog
    if (showSignatureDialog) {
        SignaturePadDialog(
            pageNumber = currentPageIndex + 1,
            onDismiss = { showSignatureDialog = false },
            onApplySignature = { bitmap, placement ->
                showSignatureDialog = false
                onApplySignature(currentPageIndex, bitmap, placement)
            }
        )
    }

    // Page Reorder / Delete Dialog
    if (showPageManagerDialog && pageCount > 1) {
        PageManagerDialog(
            pageCount = pageCount,
            onDismiss = { showPageManagerDialog = false },
            onApplyOrder = { newOrder ->
                showPageManagerDialog = false
                onReorderPages(newOrder)
            }
        )
    }
}

@Composable
private fun GalleryOptionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StudioDockIconButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) StudioOnSurface else StudioOnSurfaceMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) StudioOnSurfaceMuted else StudioOnSurfaceMuted.copy(alpha = 0.4f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ZoomablePdfPage(
    holder: PdfRendererHolder,
    mutex: Mutex,
    cache: LruCache<Int, Bitmap>,
    pageIndex: Int,
    onZoomChanged: (Boolean) -> Unit
) {
    var renderedBitmap by remember(holder, pageIndex) {
        mutableStateOf(cache.get(pageIndex))
    }
    var scale by remember(pageIndex) { mutableFloatStateOf(1f) }
    var offset by remember(pageIndex) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(scale) {
        onZoomChanged(scale > 1.02f)
    }

    LaunchedEffect(holder, pageIndex) {
        if (renderedBitmap != null && !renderedBitmap!!.isRecycled) return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) {
            cache.get(pageIndex)?.takeIf { !it.isRecycled } ?: mutex.withLock {
                runCatching {
                    holder.renderer.openPage(pageIndex).use { page ->
                        val targetWidth = 1280
                        val ratio = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * ratio).toInt().coerceAtLeast(1)
                        Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).apply {
                            eraseColor(AndroidColor.WHITE)
                            page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }.getOrNull()?.also { rendered ->
                    cache.put(pageIndex, rendered)
                }
            }
        }
        renderedBitmap = bmp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pageIndex) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                    }
                )
            }
            .pointerInput(pageIndex) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val isMultiTouch = event.changes.size > 1
                        if (isMultiTouch || scale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 3.5f)
                            if (newScale > 1.02f) {
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                )
                            } else {
                                offset = Offset.Zero
                            }
                            scale = newScale
                            event.changes.forEach { change ->
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val bitmap = renderedBitmap
        if (bitmap != null && !bitmap.isRecycled) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Halaman ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private class PdfRendererHolder(
    private val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer
) {
    fun close() {
        renderer.close()
        pfd.close()
    }
}
