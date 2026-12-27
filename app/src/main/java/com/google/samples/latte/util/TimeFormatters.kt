package com.google.samples.latte.util

import java.text.SimpleDateFormat
import java.util.Date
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

    fun lastSeenVi(epochMs: Long, serverClockOffsetMs: Long = 0L): String {
        if (epochMs <= 0L) return "Ngoại tuyến"
        val nowMs = System.currentTimeMillis() + serverClockOffsetMs
        val diffSec = ((nowMs - epochMs).coerceAtLeast(0L)) / 1000L
        return when {
            diffSec < 60 -> "Hoạt động vừa xong"
            diffSec < 3600 -> "Hoạt động ${diffSec / 60} phút trước"
            diffSec < 86400 -> "Hoạt động ${diffSec / 3600} giờ trước"
            diffSec < 7L * 86400 -> "Hoạt động ${diffSec / 86400} ngày trước"
            else -> try {
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                "Ngoại tuyến • ${sdf.format(Date(epochMs))}"
            } catch (_: Exception) {
                "Ngoại tuyến"
            }
        }
    }

    fun formatDurationSeconds(seconds: Float): String {
        val total = seconds.toInt().coerceAtLeast(0)
        val mins = total / 60
        val secs = total % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun fullDateTimeVi(epochMs: Long): String {
        if (epochMs <= 0L) return "Không rõ"
        return try {
            val sdf = SimpleDateFormat("HH:mm • dd/MM/yyyy", Locale.getDefault())
            sdf.format(Date(epochMs))
        } catch (_: Exception) {
            relativeTimeVi(epochMs)
        }
    }
}
