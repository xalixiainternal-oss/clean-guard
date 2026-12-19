package com.cleanguard.app.util

import java.util.Locale

val IdLocale: Locale = Locale("id", "ID")

fun formatGb(v: Float, decimals: Int = 1): String = String.format(IdLocale, "%.${decimals}f", v)
fun formatInt(v: Int): String = String.format(IdLocale, "%,d", v)
fun formatSizeMb(mb: Int): String = if (mb >= 1000) "${formatGb(mb / 1000f, 2)} GB" else "$mb MB"

fun formatBytes(b: Long): String = when {
    b >= 1_000_000_000L -> "${formatGb(b / 1e9f, 2)} GB"
    b >= 1_000_000L -> "${b / 1_000_000L} MB"
    b >= 1_000L -> "${b / 1_000L} KB"
    else -> "$b B"
}

fun formatAgo(ts: Long, now: Long = System.currentTimeMillis()): String {
    val m = ((now - ts) / 60_000L).coerceAtLeast(0)
    return when {
        m < 1 -> "baru saja"
        m < 60 -> "$m menit lalu"
        m < 60 * 24 -> "${m / 60} jam lalu"
        else -> "${m / (60 * 24)} hari lalu"
    }
}

fun formatDate(ts: Long): String =
    if (ts <= 0L) "—" else java.text.SimpleDateFormat("d MMM yyyy", IdLocale).format(java.util.Date(ts))

fun relPath(p: String): String =
    p.removePrefix(com.cleanguard.app.data.scan.StorageIndexer.root().absolutePath + "/")

fun formatRemaining(ms: Long): String {
    if (ms <= 0) return "segera dihapus"
    val d = ms / 86_400_000L
    val h = (ms / 3_600_000L) % 24
    val m = (ms / 60_000L) % 60
    return when {
        d > 0 -> "$d hr $h j"
        h > 0 -> "$h j $m m"
        else -> "$m m"
    }
}
