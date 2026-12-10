package com.maheshgkraj.pulsestride.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

class CsvReportExporter(private val context: Context) {

    suspend fun exportAllLogs(dao: HealthDao): Intent? {
        val rows = dao.observeRecentDays(limit = 365)
        var latestRows: List<DailyHealthEntity> = emptyList()
        // Collect first emitted snapshot from Flow
        kotlinx.coroutines.withTimeoutOrNull(2000L) {
            rows.collect { list ->
                latestRows = list.sortedBy { it.date }
                throw StopCollectingException()
            }
        }

        if (latestRows.isEmpty()) return null

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val csvFile = File(reportsDir, "pulsestride_health_report.csv")

        val sb = StringBuilder()
        sb.appendLine("date,steps,daily_goal,brisk_minutes,cardio_minutes,post_meal_walks,distance_km,calories_kcal")
        for (row in latestRows) {
            val briskMin = row.briskSeconds / 60
            val cardioMin = row.cardioSeconds / 60
            val distKm = row.distanceMeters / 1000f
            sb.appendLine(
                String.format(
                    Locale.US,
                    "%s,%d,%d,%d,%d,%d,%.2f,%.1f",
                    row.date,
                    row.steps,
                    row.dailyGoal,
                    briskMin,
                    cardioMin,
                    row.postMealWalks,
                    distKm,
                    row.caloriesKcal
                )
            )
        }
        csvFile.writeText(sb.toString(), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            csvFile
        )

        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "PulseStride Health & Activity Report")
            putExtra(Intent.EXTRA_TEXT, "Exported daily step, brisk cadence, and post-meal walk log from PulseStride.")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private class StopCollectingException : Throwable()
}
