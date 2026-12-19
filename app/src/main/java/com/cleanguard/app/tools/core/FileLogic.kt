package com.cleanguard.app.tools.core

/** Pencegah zip-slip: mengembalikan segmen path yang aman, atau null bila entri harus ditolak. */
object ZipGuard {
    fun safeSegments(entry: String): List<String>? {
        if (entry.startsWith('/') || entry.contains('\\') || entry.contains('\u0000')) return null
        val parts = entry.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." } || parts.first().endsWith(':')) return null
        return parts
    }
}

data class Savings(val bytes: Long, val percent: Int)

fun savings(before: Long, after: Long): Savings {
    val diff = before - after
    return Savings(diff, if (before <= 0) 0 else (diff * 100 / before).toInt())
}

enum class PhotoKind { SCREENSHOT, FORWARDED, OTHER }

/** Heuristik dari path dan nama; "forward" tidak bisa dibuktikan dari file. */
fun classifyPhoto(path: String): PhotoKind {
    val p = path.lowercase()
    val name = p.substringAfterLast('/')
    return when {
        "screenshot" in p -> PhotoKind.SCREENSHOT
        Regex("img-\\d{8}-wa\\d+.*").matches(name) || "/whatsapp images/" in p || "/telegram/" in p -> PhotoKind.FORWARDED
        else -> PhotoKind.OTHER
    }
}
