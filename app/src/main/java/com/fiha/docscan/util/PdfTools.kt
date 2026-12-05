package com.fiha.docscan.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

enum class PdfCompressionLevel(
    val label: String,
    val subtitle: String,
    val targetWidth: Int,
    val jpegQuality: Int
) {
    LIGHT("Ringan", "Ukuran terkecil, hemat kuota & cepat dikirim", 860, 58),
    BALANCED("Standar", "Seimbang antara ketajaman teks & ukuran file", 1180, 76),
    HIGH("HD", "Resolusi tajam untuk cetak & arsip penting", 1560, 88)
}

enum class SignaturePlacement(val label: String) {
    BOTTOM_RIGHT("Kanan Bawah"),
    BOTTOM_CENTER("Tengah Bawah"),
    BOTTOM_LEFT("Kiri Bawah")
}

object PdfTools {
    @Volatile
    private var pdfBoxInitialized = false

    private const val A4_WIDTH = 1240
    private const val A4_HEIGHT = 1754

    private fun ensurePdfBoxInitialized(context: Context) {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    /**
     * Compresses a PDF by re-rendering pages at target dimensions and JPEG quality,
     * replacing the original file atomically. Returns the new file size in bytes.
     */
    suspend fun compressPdf(
        pdfFile: File,
        level: PdfCompressionLevel
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists()) { "File PDF tidak ditemukan." }
            val tempFile = File(pdfFile.parentFile, "${pdfFile.nameWithoutExtension}_cmp.tmp")

            val outPdf = PdfDocument()
            try {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (index in 0 until renderer.pageCount) {
                            val rendered = renderPageBitmap(
                                renderer = renderer,
                                pageIndex = index,
                                targetWidth = level.targetWidth
                            )
                            val compressed = reencodeAsJpegBitmap(rendered, level.jpegQuality)
                            try {
                                val pageInfo = PdfDocument.PageInfo.Builder(
                                    compressed.width,
                                    compressed.height,
                                    index + 1
                                ).create()
                                val outPage = outPdf.startPage(pageInfo)
                                outPage.canvas.drawColor(AndroidColor.WHITE)
                                outPage.canvas.drawBitmap(compressed, 0f, 0f, null)
                                outPdf.finishPage(outPage)
                            } finally {
                                if (!rendered.isRecycled) rendered.recycle()
                                if (compressed !== rendered && !compressed.isRecycled) {
                                    compressed.recycle()
                                }
                            }
                        }
                    }
                }
                tempFile.outputStream().use { outPdf.writeTo(it) }
            } finally {
                outPdf.close()
            }

            replaceAtomically(tempFile, pdfFile)
            pdfFile.length()
        }
    }

    /**
     * Encrypts a PDF file in-place using standard 128-bit password protection via PDFBox.
     */
    suspend fun protectPdfWithPassword(
        context: Context,
        pdfFile: File,
        password: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists()) { "File PDF tidak ditemukan." }
            require(password.length >= 4) { "Kata sandi minimal 4 karakter." }

            ensurePdfBoxInitialized(context)
            val tempFile = File(pdfFile.parentFile, "${pdfFile.nameWithoutExtension}_enc.tmp")

            PDDocument.load(pdfFile).use { pdDoc ->
                val accessPermission = AccessPermission()
                val policy = StandardProtectionPolicy(password, password, accessPermission).apply {
                    encryptionKeyLength = 128
                }
                pdDoc.protect(policy)
                pdDoc.save(tempFile)
            }

            replaceAtomically(tempFile, pdfFile)
            pdfFile.length()
        }
    }

    /**
     * Merges multiple PDF files into a single multi-page PDF and generates a thumbnail
     * from the first page. Returns the total page count.
     */
    suspend fun mergePdfs(
        sourceFiles: List<File>,
        targetPdfFile: File,
        targetThumbFile: File
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFiles.size >= 2) { "Pilih minimal 2 dokumen untuk digabungkan." }

            val outPdf = PdfDocument()
            var outPageNumber = 0
            var thumbSaved = false

            try {
                for (src in sourceFiles) {
                    if (!src.exists()) continue
                    ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (index in 0 until renderer.pageCount) {
                                val bmp = renderPageBitmap(renderer, index, targetWidth = 1240)
                                try {
                                    if (!thumbSaved) {
                                        saveThumbnailBitmap(bmp, targetThumbFile)
                                        thumbSaved = true
                                    }
                                    outPageNumber++
                                    val pageInfo = PdfDocument.PageInfo.Builder(
                                        bmp.width,
                                        bmp.height,
                                        outPageNumber
                                    ).create()
                                    val outPage = outPdf.startPage(pageInfo)
                                    outPage.canvas.drawColor(AndroidColor.WHITE)
                                    outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                                    outPdf.finishPage(outPage)
                                } finally {
                                    if (!bmp.isRecycled) bmp.recycle()
                                }
                            }
                        }
                    }
                }
                require(outPageNumber > 0) { "Tidak ada halaman valid yang dapat digabungkan." }
                targetPdfFile.outputStream().use { outPdf.writeTo(it) }
            } finally {
                outPdf.close()
            }

            outPageNumber
        }
    }

    /**
     * Rebuilds a PDF keeping only the specified 0-indexed pages in the requested order.
     * Supports both reordering and deleting pages.
     */
    suspend fun rebuildPdfWithPageOrder(
        pdfFile: File,
        pageIndices: List<Int>,
        thumbFile: File?
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists()) { "File PDF tidak ditemukan." }
            require(pageIndices.isNotEmpty()) { "Dokumen harus memiliki minimal 1 halaman." }

            val tempFile = File(pdfFile.parentFile, "${pdfFile.nameWithoutExtension}_ord.tmp")
            val outPdf = PdfDocument()

            try {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageIndices.forEachIndexed { outIdx, srcPageIdx ->
                            require(srcPageIdx in 0 until renderer.pageCount) {
                                "Indeks halaman tidak valid."
                            }
                            val bmp = renderPageBitmap(renderer, srcPageIdx, targetWidth = 1280)
                            try {
                                if (outIdx == 0 && thumbFile != null) {
                                    saveThumbnailBitmap(bmp, thumbFile)
                                }
                                val pageInfo = PdfDocument.PageInfo.Builder(
                                    bmp.width,
                                    bmp.height,
                                    outIdx + 1
                                ).create()
                                val outPage = outPdf.startPage(pageInfo)
                                outPage.canvas.drawColor(AndroidColor.WHITE)
                                outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                                outPdf.finishPage(outPage)
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }
                    }
                }
                tempFile.outputStream().use { outPdf.writeTo(it) }
            } finally {
                outPdf.close()
            }

            replaceAtomically(tempFile, pdfFile)
            pageIndices.size
        }
    }

    /**
     * Stamps a transparent hand-drawn signature bitmap onto the chosen page of the PDF.
     */
    suspend fun applySignatureToPage(
        pdfFile: File,
        pageIndex: Int,
        signatureBitmap: Bitmap,
        placement: SignaturePlacement,
        thumbFile: File?
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists()) { "File PDF tidak ditemukan." }
            val tempFile = File(pdfFile.parentFile, "${pdfFile.nameWithoutExtension}_sig.tmp")
            val outPdf = PdfDocument()

            try {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        require(pageIndex in 0 until renderer.pageCount) { "Halaman tidak valid." }
                        for (index in 0 until renderer.pageCount) {
                            val bmp = renderPageBitmap(renderer, index, targetWidth = 1360)
                            try {
                                if (index == pageIndex) {
                                    val canvas = Canvas(bmp)
                                    val sigTargetW = bmp.width * 0.30f
                                    val sigAspect = signatureBitmap.height.toFloat() /
                                        signatureBitmap.width.coerceAtLeast(1)
                                    val sigTargetH = (sigTargetW * sigAspect)
                                        .coerceAtMost(bmp.height * 0.16f)
                                    val marginX = bmp.width * 0.08f
                                    val marginBottom = bmp.height * 0.06f

                                    val left = when (placement) {
                                        SignaturePlacement.BOTTOM_LEFT -> marginX
                                        SignaturePlacement.BOTTOM_CENTER -> (bmp.width - sigTargetW) / 2f
                                        SignaturePlacement.BOTTOM_RIGHT -> bmp.width - sigTargetW - marginX
                                    }
                                    val top = bmp.height - sigTargetH - marginBottom
                                    val destRect = RectF(left, top, left + sigTargetW, top + sigTargetH)

                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                                    canvas.drawBitmap(signatureBitmap, null, destRect, paint)
                                }

                                if (index == 0 && thumbFile != null) {
                                    saveThumbnailBitmap(bmp, thumbFile)
                                }

                                val pageInfo = PdfDocument.PageInfo.Builder(
                                    bmp.width,
                                    bmp.height,
                                    index + 1
                                ).create()
                                val outPage = outPdf.startPage(pageInfo)
                                outPage.canvas.drawColor(AndroidColor.WHITE)
                                outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                                outPdf.finishPage(outPage)
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }
                    }
                }
                tempFile.outputStream().use { outPdf.writeTo(it) }
            } finally {
                outPdf.close()
            }

            replaceAtomically(tempFile, pdfFile)
            pdfFile.length()
        }
    }

    /**
     * Combines front and back photos of an ID Card / KTP / SIM onto a single clean A4 PDF page.
     */
    suspend fun createIdCardPdf(
        context: Context,
        frontUri: Uri,
        backUri: Uri,
        targetPdfFile: File,
        targetThumbFile: File
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val frontBmp = decodeSampledBitmap(context, frontUri, maxDim = 1100)
                ?: error("Gagal memuat foto sisi depan.")
            val backBmp = decodeSampledBitmap(context, backUri, maxDim = 1100)
                ?: run {
                    frontBmp.recycle()
                    error("Gagal memuat foto sisi belakang.")
                }

            val pageBitmap = Bitmap.createBitmap(A4_WIDTH, A4_HEIGHT, Bitmap.Config.ARGB_8888)
            val outPdf = PdfDocument()
            try {
                val canvas = Canvas(pageBitmap)
                canvas.drawColor(AndroidColor.WHITE)

                val cardMaxW = A4_WIDTH * 0.72f
                val cardMaxH = A4_HEIGHT * 0.34f
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.parseColor("#CBD5E1")
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

                // Draw Front Card (top center)
                val frontRect = fitRectCentered(
                    srcW = frontBmp.width,
                    srcH = frontBmp.height,
                    centerX = A4_WIDTH / 2f,
                    centerY = A4_HEIGHT * 0.28f,
                    maxW = cardMaxW,
                    maxH = cardMaxH
                )
                canvas.drawBitmap(frontBmp, null, frontRect, bmpPaint)
                canvas.drawRect(frontRect, borderPaint)

                // Draw Back Card (bottom center)
                val backRect = fitRectCentered(
                    srcW = backBmp.width,
                    srcH = backBmp.height,
                    centerX = A4_WIDTH / 2f,
                    centerY = A4_HEIGHT * 0.68f,
                    maxW = cardMaxW,
                    maxH = cardMaxH
                )
                canvas.drawBitmap(backBmp, null, backRect, bmpPaint)
                canvas.drawRect(backRect, borderPaint)

                saveThumbnailBitmap(pageBitmap, targetThumbFile)

                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
                val page = outPdf.startPage(pageInfo)
                page.canvas.drawBitmap(pageBitmap, 0f, 0f, null)
                outPdf.finishPage(page)

                targetPdfFile.outputStream().use { outPdf.writeTo(it) }
                targetPdfFile.length()
            } finally {
                outPdf.close()
                if (!frontBmp.isRecycled) frontBmp.recycle()
                if (!backBmp.isRecycled) backBmp.recycle()
                if (!pageBitmap.isRecycled) pageBitmap.recycle()
            }
        }
    }

    private fun renderPageBitmap(
        renderer: PdfRenderer,
        pageIndex: Int,
        targetWidth: Int
    ): Bitmap {
        return renderer.openPage(pageIndex).use { page ->
            val srcW = page.width.coerceAtLeast(1)
            val srcH = page.height.coerceAtLeast(1)
            val scale = targetWidth.toFloat() / srcW
            val targetH = (srcH * scale).toInt().coerceAtLeast(1)
            Bitmap.createBitmap(targetWidth, targetH, Bitmap.Config.ARGB_8888).apply {
                eraseColor(AndroidColor.WHITE)
                page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            }
        }
    }

    private fun reencodeAsJpegBitmap(source: Bitmap, quality: Int): Bitmap {
        val baos = ByteArrayOutputStream()
        source.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        val bytes = baos.toByteArray()
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: source
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= maxDim ||
            bounds.outHeight / (sampleSize * 2) >= maxDim
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private fun saveThumbnailBitmap(source: Bitmap, targetFile: File) {
        val maxDim = 480f
        val scale = minOf(maxDim / source.width.coerceAtLeast(1), maxDim / source.height.coerceAtLeast(1), 1f)
        val w = (source.width * scale).toInt().coerceAtLeast(1)
        val h = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, w, h, true)
        try {
            targetFile.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
        } finally {
            if (scaled !== source && !scaled.isRecycled) scaled.recycle()
        }
    }

    internal fun fitRectCentered(
        srcW: Int,
        srcH: Int,
        centerX: Float,
        centerY: Float,
        maxW: Float,
        maxH: Float
    ): RectF {
        val scale = minOf(
            maxW / srcW.coerceAtLeast(1).toFloat(),
            maxH / srcH.coerceAtLeast(1).toFloat()
        )
        val w = srcW * scale
        val h = srcH * scale
        return RectF(
            centerX - w / 2f,
            centerY - h / 2f,
            centerX + w / 2f,
            centerY + h / 2f
        )
    }

    private fun replaceAtomically(tempFile: File, targetFile: File) {
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
    }
}
