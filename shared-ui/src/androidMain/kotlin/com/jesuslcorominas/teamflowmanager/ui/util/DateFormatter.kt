package com.jesuslcorominas.teamflowmanager.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual object DateFormatter {
    // A new formatter per call picks up the current default time zone and locale.
    private fun format(
        pattern: String,
        timestamp: Long,
    ): String = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))

    actual fun formatDate(timestamp: Long): String = format("dd/MM/yyyy", timestamp)

    actual fun formatTime(timestamp: Long): String = format("HH:mm", timestamp)

    actual fun formatDateTime(timestamp: Long): String = format("dd/MM/yyyy HH:mm", timestamp)

    actual fun formatTimeOfDay(timeOfDayMillis: Long): String {
        val hours = (timeOfDayMillis / (60 * 60 * 1000)) % 24
        val minutes = (timeOfDayMillis / (60 * 1000)) % 60
        return String.format(Locale.getDefault(), "%02d:%02d", hours, minutes)
    }
}
