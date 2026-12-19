package com.cleanguard.app.data.scan

import com.cleanguard.app.model.FileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class DupGroup(val id: String, val sizeBytes: Long, val files: List<FileEntry>) {
    val wastedBytes: Long get() = sizeBytes * (files.size - 1)
}

object DuplicateFinder {
    private const val MIN_SIZE = 50_000L
    private const val PARTIAL = 64L * 1024

    /** Ukuran dulu, lalu hash 64 KB pertama (pangkas cepat), lalu SHA-256 penuh. */
    suspend fun findExact(index: StorageIndex, onProgress: (done: Int, total: Int) -> Unit): List<DupGroup> =
        withContext(Dispatchers.IO) {
            val bySize = index.files
                .filter { it.size >= MIN_SIZE && !it.name.startsWith(".") && !it.path.contains("/.thumbnails/") }
                .groupBy { it.size }
                .filterValues { it.size > 1 }
            val candidates = bySize.values.flatten()
            val total = candidates.size
            var done = 0
            val sem = Semaphore(3)

            val groups = coroutineScope {
                bySize.values.map { sameSize ->
                    async {
                        sem.withPermit {
                            val partial = sameSize.groupBy { sha(it.path, PARTIAL) }.filterKeys { it != null }.values.filter { it.size > 1 }
                            val full = partial.flatMap { g -> g.groupBy { sha(it.path, Long.MAX_VALUE) }.filterKeys { it != null }.values.filter { it.size > 1 } }
                            synchronized(this@DuplicateFinder) { done += sameSize.size; onProgress(done, total) }
                            full
                        }
                    }
                }.awaitAll().flatten()
            }
            groups.map { g ->
                val sorted = g.sortedBy { it.modified }
                DupGroup(sorted.first().path, sorted.first().size, sorted)
            }.sortedByDescending { it.wastedBytes }
        }

    private suspend fun sha(path: String, limit: Long): String? = withContext(Dispatchers.IO) {
        try {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            var left = limit
            File(path).inputStream().use { ins ->
                while (left > 0) {
                    ensureActive()
                    val n = ins.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                    if (n < 0) break
                    md.update(buf, 0, n)
                    left -= n
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}
