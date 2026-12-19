package com.cleanguard.app.adblock

import android.content.Context
import com.cleanguard.app.adblock.core.Category
import com.cleanguard.app.adblock.core.DomainMatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection

@Singleton
class BlocklistRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val settings: AdBlockSettings,
) {
    @Volatile var matcher = DomainMatcher()
        private set
    private var loadedPacks: Set<Category>? = null
    private val mutex = Mutex()
    private val _counts = MutableStateFlow<Map<Category, Int>>(emptyMap())
    val counts: StateFlow<Map<Category, Int>> = _counts.asStateFlow()

    private fun downloaded(c: Category) = File(ctx.filesDir, "blocklists/${c.name}.txt")

    /** Membangun ulang hanya bila paket berubah atau [force]. */
    suspend fun load(force: Boolean = false) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val packs = settings.config.value.packs
            if (!force && packs == loadedPacks) return@withLock
            val builder = DomainMatcher.Builder()
            val counts = HashMap<Category, Int>()
            packs.forEach { cat ->
                // Daftar bawaan selalu ikut; unduhan menambahinya.
                var n = ctx.assets.open("blocklists/${cat.name.lowercase()}.txt").bufferedReader()
                    .useLines { builder.add(it, cat) }
                val f = downloaded(cat)
                if (f.exists()) n += f.bufferedReader().useLines { builder.add(it, cat) }
                counts[cat] = n
            }
            matcher = builder.build()
            loadedPacks = packs
            _counts.value = counts
        }
    }

    /** Hanya dipanggil atas aksi pengguna atau jadwal yang diaktifkan pengguna. */
    suspend fun update(): String = withContext(Dispatchers.IO) {
        val cfg = settings.config.value
        val results = cfg.packs.filter { it in cfg.urls }.map { cat ->
            runCatching { download(cfg.urls.getValue(cat), downloaded(cat)); "${cat.label}: OK" }
                .getOrElse { "${cat.label}: gagal (${it.message ?: it.javaClass.simpleName})" }
        }
        val status = java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("id")).format(java.util.Date()) +
            " - " + results.joinToString("; ")
        settings.change { it.copy(lastUpdate = status) }
        load(force = true)
        status
    }

    private fun download(url: String, target: File) {
        require(url.startsWith("https://")) { "URL harus https" }
        val con = URL(url).openConnection() as HttpsURLConnection
        con.connectTimeout = 15_000
        con.readTimeout = 30_000
        target.parentFile?.mkdirs()
        val tmp = File(target.path + ".tmp")
        try {
            check(con.responseCode == 200) { "HTTP ${con.responseCode}" }
            con.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        check(total <= MAX_BYTES) { "berkas terlalu besar" }
                        out.write(buf, 0, n)
                    }
                }
            }
            val valid = tmp.bufferedReader().useLines { DomainMatcher.Builder().add(it, Category.ADS) }
            check(valid > 0) { "tidak ada aturan yang terbaca" }
            check(tmp.renameTo(target)) { "tidak bisa menyimpan" }
        } finally {
            tmp.delete()
            con.disconnect()
        }
    }

    private companion object { const val MAX_BYTES = 12L * 1024 * 1024 }
}
