package com.cleanguard.app.adblock

import com.cleanguard.app.adblock.core.Category
import com.cleanguard.app.adblock.core.StatsBuffer
import com.cleanguard.app.data.db.DnsStat
import com.cleanguard.app.data.db.DnsStatDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StatsRecorder @Inject constructor(private val dao: DnsStatDao) {
    private val buffer = StatsBuffer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun blocked(pkg: String, category: Category) {
        val now = LocalDateTime.now()
        buffer.add(now.toLocalDate().toEpochDay(), now.hour, pkg, category)
    }

    fun flush() {
        scope.launch {
            val rows = buffer.drain()
            if (rows.isNotEmpty()) dao.addAll(rows.map { DnsStat(it.day, it.hour, it.pkg, it.category, it.blocked) })
        }
    }

    suspend fun clear() {
        buffer.drain()
        dao.clear()
    }
}

data class DnsLogEntry(
    val id: Long,
    val time: Long,
    val domain: String,
    val blocked: Boolean,
    val app: String,
)

/** Log hanya di memori (500 baris terakhir); hilang saat proses berhenti. */
@Singleton
class DnsLog @Inject constructor() {
    private val entries = ArrayDeque<DnsLogEntry>()
    private var nextId = 0L

    @Volatile var version = 0L
        private set

    @Synchronized
    fun add(domain: String, blocked: Boolean, app: String) {
        if (entries.size >= 500) entries.removeLast()
        entries.addFirst(DnsLogEntry(nextId++, System.currentTimeMillis(), domain, blocked, app))
        version++
    }

    @Synchronized fun snapshot(): List<DnsLogEntry> = entries.toList()
    @Synchronized fun clear() { entries.clear(); version++ }
}
