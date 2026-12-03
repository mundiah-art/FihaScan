package com.fiha.docscan

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fiha.docscan.data.local.FihaScanDatabase
import com.fiha.docscan.data.repository.DocumentRepository
import com.fiha.docscan.ui.home.HomeScreen
import com.fiha.docscan.ui.home.HomeViewModel
import com.fiha.docscan.ui.theme.FihaScanTheme
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.io.File

class MainActivity : ComponentActivity() {

    private val scanner by lazy {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(20)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = FihaScanDatabase.getInstance(applicationContext)
        val repository = DocumentRepository(applicationContext, database.documentDao())

        setContent {
            FihaScanTheme {
                val homeViewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(repository)
                )

                val scannerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartIntentSenderForResult()
                ) { result ->
                    if (result.resultCode == RESULT_OK) {
                        val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
                        val pdfUri = scanResult?.pdf?.uri
                        val pages = scanResult?.pages.orEmpty()
                        if (pdfUri != null) {
                            homeViewModel.saveScanResult(
                                pdfUri = pdfUri,
                                firstPageUri = pages.firstOrNull()?.imageUri,
                                pageCount = pages.size.coerceAtLeast(1)
                            )
                        }
                    }
                }

                HomeScreen(
                    viewModel = homeViewModel,
                    onStartScan = {
                        scanner.getStartScanIntent(this@MainActivity)
                            .addOnSuccessListener { intentSender ->
                                scannerLauncher.launch(
                                    IntentSenderRequest.Builder(intentSender).build()
                                )
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(
                                    this@MainActivity,
                                    "Gagal membuka scanner: ${e.localizedMessage}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    },
                    onSharePdf = { pdfFile -> sharePdfFile(pdfFile) },
                    onOpenPdfExternal = { pdfFile -> openPdfFileExternal(pdfFile) }
                )
            }
        }
    }

    private fun sharePdfFile(file: File) {
        if (!file.exists()) {
            Toast.makeText(this, "File PDF tidak ditemukan", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Bagikan PDF"))
    }

    private fun openPdfFileExternal(file: File) {
        if (!file.exists()) {
            Toast.makeText(this, "File PDF tidak ditemukan", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Tidak ada aplikasi pembuka PDF terpasang", Toast.LENGTH_SHORT).show()
        }
    }
}
