package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {
    fun relativeTime(timestampMillis: Long): String {
        val diff = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / 86_400_000L

        return when {
            minutes < 1 -> "Baru saja"
            minutes < 60 -> "$minutes mnt lalu"
            hours < 24 -> "$hours jam lalu"
            days == 1L -> "Kemarin"
            days < 7 -> "$days hari lalu"
            else -> SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(timestampMillis))
        }
    }

    fun formatDateTime(timestampMillis: Long): String {
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(timestampMillis))
    }

    fun formatCoordinates(lat: Double, lon: Double): String {
        return String.format(Locale.US, "%.4f, %.4f", lat, lon)
    }
}
