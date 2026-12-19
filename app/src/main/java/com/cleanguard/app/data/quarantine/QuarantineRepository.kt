package com.cleanguard.app.data.quarantine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.cleanguard.app.data.db.QuarantineDao
import com.cleanguard.app.data.db.QuarantineEntry
import com.cleanguard.app.model.CleanItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class RestoreResult(val restored: Int, val failed: Int)

/**
 * Karantina: berkas dipindah ke folder privat aplikasi (volume yang sama, jadi cepat) dan disimpan
 * 7 hari. Dokumen SAF disalin lalu dihapus dari asalnya. Catatan: menghapus data aplikasi atau
 * meng-uninstall CleanGuard ikut menghapus isi karantina.
 */
@Singleton
class QuarantineRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val dao: QuarantineDao,
) {
    val entries: Flow<List<QuarantineEntry>> = dao.observeAll()

    private fun dir(): File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "quarantine").also { it.mkdirs() }

    suspend fun quarantineFile(item: CleanItem): Boolean = withContext(Dispatchers.IO) {
        val src = File(item.target)
        if (!src.exists()) return@withContext false
        val stored = File(dir(), "${System.nanoTime()}_${src.name}")
        if (!FileMover.move(src, stored)) return@withContext false
        val now = System.currentTimeMillis()
        dao.insert(QuarantineEntry(
            originalPath = src.absolutePath, storedPath = stored.absolutePath, name = item.name,
            sizeBytes = item.sizeBytes, risk = item.risk.name, deletedAt = now,
            expiresAt = Quarantine.expiresAt(now), kind = "FILE", meta = "",
        ))
        true
    }

    suspend fun quarantineDocument(item: CleanItem): Boolean = withContext(Dispatchers.IO) {
        val uri = Uri.parse(item.target)
        val stored = File(dir(), "${System.nanoTime()}_${item.name}")
        try {
            ctx.contentResolver.openInputStream(uri)?.use { ins -> stored.outputStream().use { ins.copyTo(it) } }
                ?: return@withContext false
            if (!DocumentsContract.deleteDocument(ctx.contentResolver, uri)) {
                stored.delete()
                return@withContext false
            }
        } catch (_: Exception) {
            stored.delete()
            return@withContext false
        }
        val now = System.currentTimeMillis()
        dao.insert(QuarantineEntry(
            originalPath = item.target, storedPath = stored.absolutePath, name = item.name,
            sizeBytes = item.sizeBytes, risk = item.risk.name, deletedAt = now,
            expiresAt = Quarantine.expiresAt(now), kind = "DOCUMENT", meta = item.meta,
        ))
        true
    }

    suspend fun restore(ids: List<Long>): RestoreResult = withContext(Dispatchers.IO) {
        var ok = 0
        var bad = 0
        for (chunk in ids.chunked(500)) {
            for (e in dao.byIds(chunk)) {
                val stored = File(e.storedPath)
                val success = when {
                    !stored.exists() -> false
                    e.kind == "FILE" -> FileMover.move(stored, FileMover.uniqueDest(File(e.originalPath)))
                    else -> restoreDocument(e, stored)
                }
                // Entri dibuang bila berhasil, atau bila berkasnya memang sudah tidak ada.
                if (success || !stored.exists()) dao.deleteByIds(listOf(e.id))
                if (success) ok++ else bad++
            }
        }
        RestoreResult(ok, bad)
    }

    private fun restoreDocument(e: QuarantineEntry, stored: File): Boolean {
        val parts = e.meta.split("|", limit = 3)
        if (parts.size < 3) return false
        return try {
            val parent = DocumentsContract.buildDocumentUriUsingTree(Uri.parse(parts[0]), parts[1])
            val created = DocumentsContract.createDocument(ctx.contentResolver, parent, parts[2], e.name) ?: return false
            ctx.contentResolver.openOutputStream(created)?.use { out -> stored.inputStream().use { it.copyTo(out) } } ?: return false
            stored.delete()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Hapus permanen entri tertentu. Mengembalikan (jumlah, ukuran). */
    suspend fun deleteNow(ids: List<Long>): Pair<Int, Long> = withContext(Dispatchers.IO) {
        var n = 0
        var bytes = 0L
        for (chunk in ids.chunked(500)) {
            val es = dao.byIds(chunk)
            es.forEach { File(it.storedPath).deleteRecursively(); bytes += it.sizeBytes; n++ }
            dao.deleteByIds(es.map { it.id })
        }
        n to bytes
    }

    suspend fun purgeExpired(now: Long = System.currentTimeMillis()): Pair<Int, Long> = withContext(Dispatchers.IO) {
        deleteNow(dao.expired(now).map { it.id })
    }
}
