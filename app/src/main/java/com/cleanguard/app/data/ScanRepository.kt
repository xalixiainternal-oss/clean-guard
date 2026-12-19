package com.cleanguard.app.data

import android.content.Context
import com.cleanguard.app.data.scan.AppInventory
import com.cleanguard.app.data.scan.JunkScanner
import com.cleanguard.app.data.scan.StorageIndex
import com.cleanguard.app.data.scan.StorageIndexer
import com.cleanguard.app.model.ScanResult
import com.cleanguard.app.risk.RiskEngineProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScanRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val inventory: AppInventory,
    private val risk: RiskEngineProvider,
) {
    private val mutex = Mutex()
    @Volatile private var cachedIndex: StorageIndex? = null

    private val _result = MutableStateFlow<ScanResult?>(null)
    val result: StateFlow<ScanResult?> = _result.asStateFlow()
    private val _scannedFiles = MutableStateFlow(0)
    val scannedFiles: StateFlow<Int> = _scannedFiles.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    /** Indeks file bersama; dipakai ulang 10 menit agar fitur lain tidak menelusuri ulang. */
    suspend fun index(force: Boolean = false): StorageIndex = mutex.withLock {
        val c = cachedIndex
        if (!force && c != null && System.currentTimeMillis() - c.createdAt < INDEX_TTL) c
        else StorageIndexer.build { _scannedFiles.value = it }.also { cachedIndex = it }
    }

    suspend fun scanJunk(force: Boolean = true): ScanResult {
        _scanning.value = true
        try {
            val idx = index(force)
            val cache = inventory.cacheItems()
            val cats = withContext(Dispatchers.IO) { JunkScanner(ctx, risk.engine).scan(idx, cache) }
            return ScanResult(cats, idx.files.size, System.currentTimeMillis()).also { _result.value = it }
        } finally {
            _scanning.value = false
        }
    }

    fun removeFromResult(ids: Set<String>) {
        if (ids.isEmpty()) return
        _result.update { r ->
            r?.copy(categories = r.categories.map { c -> c.copy(items = c.items.filter { it.id !in ids }) }.filter { it.items.isNotEmpty() })
        }
        cachedIndex = null
    }

    fun invalidateIndex() { cachedIndex = null }

    private companion object { const val INDEX_TTL = 10 * 60_000L }
}
