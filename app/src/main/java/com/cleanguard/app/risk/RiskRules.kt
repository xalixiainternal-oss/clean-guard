package com.cleanguard.app.risk

import com.cleanguard.app.model.FileEntry

/**
 * Pendeteksi "apa yang dicari" scanner. PENILAIAN RISIKO (level, alasan, dampak)
 * ada di rule engine (RuleEngine.kt + assets/risk_rules.json), bukan di sini.
 */
object RiskRules {
    val TEMP_EXT = setOf("tmp", "temp", "part", "crdownload", "partial")
    val LOG_EXT = setOf("log")

    fun isTemp(e: FileEntry): Boolean = e.ext in TEMP_EXT || e.name.startsWith("~$") || e.name.endsWith("~")
    fun isLog(e: FileEntry): Boolean = e.ext in LOG_EXT
    fun isThumb(e: FileEntry): Boolean =
        e.path.contains("/.thumbnails/") || e.path.contains("/.thumbs/") || e.name.startsWith(".thumbdata")

    private val PACKAGE_LIKE = Regex("^[a-z][a-z0-9_]*(\\.[a-z0-9_]+)+$")
    fun looksLikePackage(name: String): Boolean = PACKAGE_LIKE.matches(name)
}
