package com.fiha.docscan.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

object GalleryExporter {
    private const val EXPORT_MAX_WIDTH = 1600
    private const val JPEG_QUALITY = 94
    private const val ALBUM_NAME = "FihaScan"

    /**
     * Exports a single PDF page (0-indexed) as a crisp JPEG image to the device Gallery
     * under Pictures/FihaScan.
     */
    suspend fun savePageToGallery(
        context: Context,
        pdfFile: File,
        documentTitle: String,
        pageIndex: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists()) { "File PDF tidak ditemukan." }
            val safeBase = sanitizeFileName(documentTitle)
            val timestamp = System.currentTimeMillis() / 1000L

            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(pageIndex in 0 until renderer.pageCount) {
                        "Halaman tidak valid."
                    }
                    val fileName = if (renderer.pageCount > 1) {
                        "${safeBase}_hal${pageIndex + 1}_$timestamp.jpg"
                    } else {
                        "${safeBase}_$timestamp.jpg"
                    }
                    renderAndSavePage(context, renderer, pageIndex, fileName)
                    fileName
                }
            }
        }
    }

    /**
     * Exports all pages of a PDF document as sequential JPEG images to the device Gallery
     * under Pictures/FihaScan.
     */
    suspend fun saveAllPagesToGallery(
        context: Context,
        pdfFile: File,
        documentTitle: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists()) { "File PDF tidak ditemukan." }
            val safeBase = sanitizeFileName(documentTitle)
            val timestamp = System.currentTimeMillis() / 1000L

            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    require(total > 0) { "Dokumen tidak memiliki halaman." }
                    for (index in 0 until total) {
                        val fileName = if (total > 1) {
                            "${safeBase}_hal${index + 1}_$timestamp.jpg"
                        } else {
                            "${safeBase}_$timestamp.jpg"
                        }
                        renderAndSavePage(context, renderer, index, fileName)
                    }
                    total
                }
            }
        }
    }

    private fun renderAndSavePage(
        context: Context,
        renderer: PdfRenderer,
        pageIndex: Int,
        fileName: String
    ) {
        val bitmap = renderer.openPage(pageIndex).use { page ->
            val srcWidth = page.width.coerceAtLeast(1)
            val srcHeight = page.height.coerceAtLeast(1)
            val scale = EXPORT_MAX_WIDTH.toFloat() / srcWidth
            val targetWidth = EXPORT_MAX_WIDTH
            val targetHeight = (srcHeight * scale).toInt().coerceAtLeast(1)

            Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).apply {
                eraseColor(AndroidColor.WHITE)
                page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            }
        }

        try {
            writeBitmapToGallery(context, bitmap, fileName)
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun writeBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/$ALBUM_NAME"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: error("Gagal membuat file di Galeri.")

            try {
                resolver.openOutputStream(uri)?.use { out: OutputStream ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                        error("Gagal mengompresi gambar halaman.")
                    }
                } ?: error("Tidak dapat menulis ke Galeri.")

                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val picturesDir = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_PICTURES
            )
            val albumDir = File(picturesDir, ALBUM_NAME).apply {
                if (!exists()) mkdirs()
            }
            val targetFile = File(albumDir, fileName)
            targetFile.outputStream().use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                    error("Gagal menyimpan gambar ke penyimpanan.")
                }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf("image/jpeg"),
                null
            )
        }
    }

    internal fun sanitizeFileName(rawTitle: String): String {
        val cleaned = rawTitle
            .trim()
            .replace(Regex("[^a-zA-Z0-9\\-_\\s]"), "")
            .replace(Regex("\\s+"), "_")
            .take(40)
        return cleaned.ifBlank { "FihaScan" }
    }
}
