package com.example.chwtracker.report

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.chwtracker.data.local.entity.ProjectEntity
import com.example.chwtracker.presentation.DailyReportData
import com.example.chwtracker.presentation.DashboardStats
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DailyPdfReportGeneratorInstrumentedTest {

    @Test
    fun generatesReadableLocalPdfWithValidHeaderAndClosedStreams() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outputDirectory = File(context.cacheDir, "instrumented-daily-report").apply {
            deleteRecursively()
            check(mkdirs() || isDirectory) { "Could not create test report directory" }
        }
        val data = DailyReportData(
            project = ProjectEntity(
                id = 42L,
                projectCode = "PDF-TEST",
                projectName = "PDF Instrumentation Test",
                projectCategory = "SERVICE",
                clientName = "Test Client",
                createdAtMillis = 1L,
                updatedAtMillis = 1L
            ),
            stats = DashboardStats(serviceLevels = 1, serviceZones = 2, totalStages = 3),
            activity = emptyList(),
            reportDate = "2026-12-07",
            generatedAtMillis = 2_000L
        )

        try {
            val pdf = DailyPdfReportGenerator.generate(data, outputDirectory)
            assertTrue("PDF must be a regular local file", pdf.isFile)
            assertTrue("PDF must contain a non-trivial document", pdf.length() > 500L)

            val header = ByteArray(5)
            pdf.inputStream().use { input ->
                assertEquals("Expected complete PDF header", 5, input.read(header))
            }
            assertEquals("%PDF-", String(header, Charsets.US_ASCII))

            // The generator has closed its output stream and the read stream is closed by use.
            assertTrue("Generated PDF should be removable after streams close", pdf.delete())
            assertFalse(pdf.exists())
        } finally {
            outputDirectory.deleteRecursively()
        }
    }
}
