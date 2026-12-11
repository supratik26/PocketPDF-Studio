package app.pocketpdf.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Small pure helpers (no Android types) so they can be unit-tested on the JVM. */
object Formatters {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** "0 B", "1023 B", "1 KB", "5.0 MB", "1.2 GB": binary units, KB without decimals. */
    fun fileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        var value = bytes / 1024.0
        var unit = "KB"
        if (value >= 1023.5) {
            value /= 1024.0
            unit = "MB"
        }
        if (unit == "MB" && value >= 1023.95) {
            value /= 1024.0
            unit = "GB"
        }
        return if (unit == "KB") {
            String.format(Locale.US, "%.0f KB", value)
        } else {
            String.format(Locale.US, "%.1f %s", value, unit)
        }
    }

    fun pagesLabel(count: Int): String = if (count == 1) "1 page" else "$count pages"

    /** Pages are numbered from 1 on disk: page_0001.jpg, page_0002.jpg, … */
    fun pageFileName(pageNumber: Int): String = String.format(Locale.US, "page_%04d.jpg", pageNumber)

    /** "Scan 17 Nov 2026 14.32" */
    fun defaultTitle(
        timeMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
        prefix: String = "Scan",
    ): String {
        val format = SimpleDateFormat("d MMM yyyy HH.mm", locale)
        format.timeZone = zone
        return "$prefix ${format.format(Date(timeMillis))}"
    }

    /** Whole days left before a trashed document is deleted for good (rounded up, never below 0). */
    fun trashDaysLeft(deletedAt: Long, now: Long, retentionDays: Int = 30): Int {
        val remaining = deletedAt + retentionDays * DAY_MS - now
        return if (remaining <= 0) 0 else ((remaining + DAY_MS - 1) / DAY_MS).toInt()
    }

    fun trashLabel(daysLeft: Int): String = when {
        daysLeft <= 0 -> "Deletes today"
        daysLeft == 1 -> "Deletes in 1 day"
        else -> "Deletes in $daysLeft days"
    }
}
