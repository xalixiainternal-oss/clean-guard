package com.cleanguard.app.model

import androidx.compose.runtime.Immutable
import com.cleanguard.app.ui.theme.Accent
import com.cleanguard.app.ui.theme.RiskLevel

enum class ItemAction { DELETE_FILE, DELETE_DOCUMENT, OPEN_APP_SETTINGS }

@Immutable
data class FileEntry(val path: String, val size: Long, val modified: Long) {
    val name: String get() = path.substringAfterLast('/')
    val ext: String get() = name.substringAfterLast('.', "").lowercase()
}

@Immutable
data class CleanItem(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val risk: RiskLevel,
    val reason: String,
    val impact: String,
    val action: ItemAction = ItemAction.DELETE_FILE,
    /** Path file (DELETE_FILE), URI dokumen (DELETE_DOCUMENT), atau nama paket (OPEN_APP_SETTINGS). */
    val target: String = "",
    val modified: Long = 0L,
    /** Info pemulihan untuk dokumen SAF: "treeUri|parentDocId|mime". */
    val meta: String = "",
) {
    /** Bisa dipindah ke Karantina/dihapus (cache aplikasi hanya bisa dibuka di pengaturan sistem). */
    val deletableNow: Boolean get() = action != ItemAction.OPEN_APP_SETTINGS
    /** Terpilih otomatis dan masuk "Bersihkan yang Aman Saja": hanya AMAN. BERISIKO tidak pernah otomatis. */
    val autoSelectable: Boolean get() = risk == RiskLevel.AMAN && deletableNow
    /** Ikut pilih-semua per kategori: semua kecuali BERISIKO (merah dipilih satu per satu). */
    val bulkSelectable: Boolean get() = risk != RiskLevel.BERISIKO && deletableNow
}

@Immutable
data class CleanCategory(
    val id: String,
    val name: String,
    val description: String,
    val accent: Accent,
    val items: List<CleanItem>,
) {
    val sizeBytes: Long get() = items.sumOf { it.sizeBytes }
}

@Immutable
data class ScanResult(val categories: List<CleanCategory>, val scannedFiles: Int, val scannedAt: Long) {
    fun bytesByRisk(level: RiskLevel): Long =
        categories.flatMap { it.items }.filter { it.risk == level && it.action != ItemAction.OPEN_APP_SETTINGS }.sumOf { it.sizeBytes }

    val deletableBytes: Long get() = categories.flatMap { it.items }.filter { it.autoSelectable }.sumOf { it.sizeBytes }
}

@Immutable
data class AppInfo(
    val pkg: String,
    val label: String,
    val appBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long,
    val lastUsed: Long,
    val foregroundMs24h: Long,
) {
    val totalBytes: Long get() = (appBytes.coerceAtLeast(0) + dataBytes.coerceAtLeast(0))
    val sizeKnown: Boolean get() = appBytes >= 0
}
