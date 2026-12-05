package com.fiha.docscan.util

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object OcrProcessor {
    private const val OCR_TARGET_WIDTH = 1400

    /**
     * Extracts text from either a specific page (0-indexed) or all pages of a PDF
     * using offline ML Kit Latin Text Recognition.
     */
    suspend fun extractTextFromPdf(
        pdfFile: File,
        pageIndex: Int? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(pdfFile.exists()) { "File PDF tidak ditemukan." }
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

            try {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val totalPages = renderer.pageCount
                        require(totalPages > 0) { "Dokumen tidak memiliki halaman." }

                        val indices = if (pageIndex != null) {
                            require(pageIndex in 0 until totalPages) { "Halaman tidak valid." }
                            listOf(pageIndex)
                        } else {
                            (0 until totalPages).toList()
                        }

                        val builder = StringBuilder()
                        for ((pos, idx) in indices.withIndex()) {
                            val bitmap = renderer.openPage(idx).use { page ->
                                val srcWidth = page.width.coerceAtLeast(1)
                                val srcHeight = page.height.coerceAtLeast(1)
                                val scale = OCR_TARGET_WIDTH.toFloat() / srcWidth
                                val targetHeight = (srcHeight * scale).toInt().coerceAtLeast(1)
                                Bitmap.createBitmap(
                                    OCR_TARGET_WIDTH,
                                    targetHeight,
                                    Bitmap.Config.ARGB_8888
                                ).apply {
                                    eraseColor(AndroidColor.WHITE)
                                    page.render(
                                        this,
                                        null,
                                        null,
                                        PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                    )
                                }
                            }

                            val pageText = try {
                                recognizeBitmap(recognizer, bitmap).trim()
                            } finally {
                                if (!bitmap.isRecycled) bitmap.recycle()
                            }

                            if (pageText.isNotEmpty()) {
                                if (indices.size > 1) {
                                    if (builder.isNotEmpty()) builder.append("\n\n")
                                    builder.append("— Halaman ${idx + 1} —\n")
                                } else if (pos > 0 && builder.isNotEmpty()) {
                                    builder.append("\n\n")
                                }
                                builder.append(pageText)
                            }
                        }

                        builder.toString().trim()
                    }
                }
            } finally {
                runCatching { recognizer.close() }
            }
        }
    }

    private suspend fun recognizeBitmap(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap
    ): String = suspendCancellableCoroutine { cont ->
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                if (cont.isActive) cont.resume(visionText.text)
            }
            .addOnFailureListener { error ->
                if (cont.isActive) cont.resumeWithException(error)
            }
    }
}
