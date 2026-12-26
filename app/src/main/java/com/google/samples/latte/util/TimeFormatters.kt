package com.google.samples.latte.util

import java.util.Locale

object TimeFormatters {
    fun relativeTimeVi(epochMs: Long): String {
        val diffSec = ((System.currentTimeMillis() - epochMs).coerceAtLeast(0L)) / 1000L
        return when {
            diffSec < 45 -> "Vừa xong"
            diffSec < 3600 -> "${diffSec / 60} phút trước"
            diffSec < 86400 -> "${diffSec / 3600} giờ trước"
            else -> "${diffSec / 86400} ngày trước"
        }
    }

    fun formatDurationSeconds(seconds: Float): String {
        val total = seconds.toInt().coerceAtLeast(0)
        val mins = total / 60
        val secs = total % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
