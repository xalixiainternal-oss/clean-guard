package com.cleanguard.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.cleanguard.app.data.db.CleanLog
import com.cleanguard.app.data.db.CleanLogDao
import com.cleanguard.app.data.quarantine.QuarantineRepository
import com.cleanguard.app.data.scan.StorageIndexer
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.ItemAction
import com.cleanguard.app.ui.theme.RiskLevel
import com.cleanguard.app.util.formatBytes
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class CleanOutcome(
    val deletedIds: Set<String>,
    val movedCount: Int,
    val movedBytes: Long,
    val permanentCount: Int,
    val permanentBytes: Long,
    val failed: Int,
) {
    fun summary(): String {
        if (deletedIds.isEmpty()) return if (failed > 0) "Tidak ada yang berhasil diproses ($failed gagal)." else "Tidak ada yang diproses."
        val parts = ArrayList<String>()
        if (movedCount > 0) parts += "$movedCount item (${formatBytes(movedBytes)}) dipindah ke Karantina; bisa dipulihkan 7 hari"
        if (permanentCount > 0) parts += "$permanentCount item (${formatBytes(permanentBytes)}) dihapus permanen"
        return parts.joinToString(". ") + "." + if (failed > 0) " $failed gagal." else ""
    }
}

/**
 * Satu pintu untuk semua penghapusan. Aturan keselamatan:
 *  - BERISIKO dan HATI-HATI SELALU lewat Karantina (7 hari, bisa dipulihkan).
 *  - AMAN lewat Karantina juga, kecuali pengguna mematikannya di layar Karantina.
 *  - Hanya path di penyimpanan bersama; tidak pernah akar penyimpanan atau folder Android/
 *    (kecuali sisa aplikasi yang sudah di-uninstall).
 */
@Singleton
class CleanExecutor @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val logDao: CleanLogDao,
    private val quarantine: QuarantineRepository,
    private val settings: SettingsStore,
    private val scanRepo: ScanRepository,
) {
    suspend fun clean(items: List<CleanItem>, source: String): CleanOutcome = withContext(Dispatchers.IO) {
        val root = StorageIndexer.root().canonicalPath
        val androidDir = File(root, "Android").canonicalPath
        val quarantineSafe = settings.quarantineSafe.value
        val deleted = HashSet<String>()
        var movedCount = 0; var movedBytes = 0L
        var permCount = 0; var permBytes = 0L
        var failed = 0

        for (item in items) {
            if (!item.deletableNow) { failed++; continue }
            val useQuarantine = item.risk != RiskLevel.AMAN || quarantineSafe
            val ok: Boolean = when (item.action) {
                ItemAction.DELETE_FILE -> {
                    val f = File(item.target)
                    val canon = try { f.canonicalPath } catch (_: Exception) { null }
                    val isLeftover = item.id.startsWith("leftover:")
                    val allowedDir = !f.isDirectory || isLeftover || item.id.startsWith("empty:")
                    when {
                        canon == null || canon == root || !canon.startsWith("$root/") -> false
                        canon.startsWith(androidDir) && !isLeftover -> false
                        !allowedDir -> false
                        useQuarantine -> quarantine.quarantineFile(item)
                        f.isDirectory -> (f.list()?.isEmpty() == true) && f.delete()
                        else -> f.delete()
                    }
                }
                ItemAction.DELETE_DOCUMENT ->
                    if (useQuarantine) quarantine.quarantineDocument(item)
                    else try { DocumentsContract.deleteDocument(ctx.contentResolver, Uri.parse(item.target)) } catch (_: Exception) { false }
                ItemAction.OPEN_APP_SETTINGS -> false
            }
            if (ok) {
                deleted += item.id
                if (useQuarantine) { movedCount++; movedBytes += item.sizeBytes } else { permCount++; permBytes += item.sizeBytes }
            } else failed++
        }
        if (deleted.isNotEmpty()) {
            logDao.insert(CleanLog(timestamp = System.currentTimeMillis(), bytes = movedBytes + permBytes, itemCount = deleted.size, source = source))
            scanRepo.removeFromResult(deleted)
        }
        CleanOutcome(deleted, movedCount, movedBytes, permCount, permBytes, failed)
    }

    /** "Bersihkan yang Aman Saja": hanya item AMAN dari scan terakhir. */
    suspend fun cleanAllSafe(source: String): CleanOutcome {
        val items = scanRepo.result.value?.categories?.flatMap { it.items }?.filter { it.autoSelectable }.orEmpty()
        return clean(items, source)
    }
}
