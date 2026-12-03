package com.fiha.docscan.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val dateFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault())
        }
    }

    fun formatDate(timestamp: Long): String {
        return dateFormatter.get()?.format(Date(timestamp)).orEmpty()
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytes < kb -> "$bytes B"
            bytes < mb -> String.format(Locale.getDefault(), "%.0f KB", bytes / kb)
            else -> String.format(Locale.getDefault(), "%.1f MB", bytes / mb)
        }
    }
}
