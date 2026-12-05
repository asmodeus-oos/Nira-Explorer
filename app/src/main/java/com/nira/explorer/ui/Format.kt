package com.nira.explorer.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (unit == 0) {
        "${value.toLong()} ${units[unit]}"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[unit])
    }
}

fun formatCount(count: Int, singular: String = "item"): String = when {
    count == 0 -> "No ${singular}s"
    count == 1 -> "1 $singular"
    count < 0 -> "$count ${singular}s"
    else -> "$count ${singular}s"
}

// SimpleDateFormat is not thread-safe, so each thread gets its own instance.
private val dateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("MMM d", Locale.getDefault())
}
private val dateTimeFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault())
}

fun formatDate(epochMillis: Long): String {
    if (epochMillis <= 0) return ""
    val now = System.currentTimeMillis()
    val delta = now - epochMillis
    return when {
        delta in 0..86_400_000L -> "Today"
        delta in 86_400_001L..172_800_000L -> "Yesterday"
        else -> dateFormatter.get()!!.format(Date(epochMillis))
    }
}

fun formatModified(epochMillis: Long): String =
    dateTimeFormatter.get()!!.format(Date(epochMillis))
