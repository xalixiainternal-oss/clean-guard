package com.cleanguard.app.risk

import android.content.Context
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.model.ItemAction
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RiskEngineProvider @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val customFile get() = java.io.File(ctx.filesDir, "risk_rules_custom.json")
    @Volatile private var cached: RuleEngine? = null

    private fun builtIn(): RuleEngine = try {
        RuleJson.parse(ctx.assets.open("risk_rules.json").bufferedReader().use { it.readText() })
    } catch (_: Exception) {
        RuleEngine(emptyList(), RuleEngine.SAFE_FALLBACK)
    }

    val engine: RuleEngine
        get() = cached ?: synchronized(this) {
            cached ?: run {
                val base = builtIn()
                val custom = customText()?.let { runCatching { RuleJson.parse(it) }.getOrNull() }
                // Aturan BERISIKO bawaan selalu ikut, jadi aturan sendiri tidak bisa melonggarkannya.
                (if (custom == null) base
                else RuleEngine(base.rules.filter { it.risk == com.cleanguard.app.ui.theme.RiskLevel.BERISIKO && it.specific } + custom.rules, custom.fallback))
                    .also { cached = it }
            }
        }

    fun customText(): String? = customFile.takeIf { it.exists() }?.readText()

    /** null = kembali ke aturan bawaan. Melempar exception bila JSON tidak sah (tidak ada yang berubah). */
    fun setCustom(text: String?) {
        if (text == null) customFile.delete() else {
            RuleJson.parse(text)
            customFile.writeText(text)
        }
        cached = null
    }

    fun verdictFor(e: FileEntry): Verdict =
        engine.evaluate(FileContext(path = e.path, sizeBytes = e.size, ageDays = ageDays(e.modified)))

    /** Item siap-hapus dari satu file (dipakai layar Duplikat dan File Besar). */
    fun itemFor(e: FileEntry): CleanItem {
        val v = verdictFor(e)
        return CleanItem("file:${e.path}", e.name, e.size, v.risk, v.reason, v.impact, ItemAction.DELETE_FILE, e.path, e.modified)
    }

    companion object {
        fun ageDays(modified: Long, now: Long = System.currentTimeMillis()): Int =
            ((now - modified) / 86_400_000L).coerceAtLeast(0).toInt()
    }
}
