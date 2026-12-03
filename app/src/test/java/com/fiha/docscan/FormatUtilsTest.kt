package com.fiha.docscan

import com.fiha.docscan.data.repository.DocumentRepository
import com.fiha.docscan.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun formatFileSize_handlesZeroAndSmallBytes() {
        assertEquals("—", FormatUtils.formatFileSize(0L))
        assertEquals("512 B", FormatUtils.formatFileSize(512L))
    }

    @Test
    fun formatFileSize_handlesKilobytesAndMegabytes() {
        assertEquals("2 KB", FormatUtils.formatFileSize(2048L))
        val mb = FormatUtils.formatFileSize(2L * 1024L * 1024L)
        assertTrue(mb.endsWith("MB"))
    }

    @Test
    fun calculateInSampleSize_scalesDownLargeImages() {
        assertEquals(1, DocumentRepository.calculateInSampleSize(400, 300, 480))
        assertEquals(4, DocumentRepository.calculateInSampleSize(4000, 3000, 480))
    }
}
