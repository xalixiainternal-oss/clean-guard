package com.cleanguard.app.risk

import com.cleanguard.app.ui.theme.RiskLevel
import org.json.JSONObject

data class Verdict(val risk: RiskLevel, val reason: String, val impact: String, val ruleId: String)

/** Bahan penilaian satu item: path, ekstensi, pemilik aplikasi, usia file, dan jenisnya. */
data class FileContext(
    val path: String,
    val sizeBytes: Long = 0L,
    val ageDays: Int = 0,
    val isDir: Boolean = false,
    /** file | emptydir | leftover | appcache | social-status | social-sent | social-voice | social-old */
    val kind: String = "file",
    val owner: String? = RuleEngine.ownerOf(path),
    val apkInstalled: Boolean? = null,
    val ownerUninstalled: Boolean? = null,
) {
    val name: String get() = path.substringAfterLast('/')
    val ext: String get() = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
    val lowerPath: String get() = path.lowercase()
}

/** Semua kondisi yang diisi harus cocok (AND); di dalam satu daftar cukup salah satu (OR). */
data class Rule(
    val id: String,
    val risk: RiskLevel,
    val reason: String,
    val impact: String,
    /** Aturan spesifik mengalahkan aturan umum. Di dalam tingkat yang sama, yang paling berisiko menang. */
    val specific: Boolean = true,
    val ext: Set<String> = emptySet(),
    val pathContains: List<String> = emptyList(),
    val pathRegex: Regex? = null,
    val nameRegex: Regex? = null,
    val owner: Set<String> = emptySet(),
    val kind: Set<String> = emptySet(),
    val minAgeDays: Int? = null,
    val maxAgeDays: Int? = null,
    val minSizeBytes: Long? = null,
    val isDir: Boolean? = null,
    val apkInstalled: Boolean? = null,
    val ownerUninstalled: Boolean? = null,
) {
    fun matches(c: FileContext): Boolean {
        if (kind.isNotEmpty() && c.kind !in kind) return false
        if (ext.isNotEmpty() && c.ext !in ext) return false
        if (pathContains.isNotEmpty() && pathContains.none { c.lowerPath.contains(it) }) return false
        if (pathRegex != null && !pathRegex.containsMatchIn(c.path)) return false
        if (nameRegex != null && !nameRegex.containsMatchIn(c.name)) return false
        if (owner.isNotEmpty()) {
            val o = c.owner ?: return false
            if ("*" !in owner && o !in owner) return false
        }
        if (minAgeDays != null && c.ageDays < minAgeDays) return false
        if (maxAgeDays != null && c.ageDays > maxAgeDays) return false
        if (minSizeBytes != null && c.sizeBytes < minSizeBytes) return false
        if (isDir != null && c.isDir != isDir) return false
        if (apkInstalled != null && c.apkInstalled != apkInstalled) return false
        if (ownerUninstalled != null && c.ownerUninstalled != ownerUninstalled) return false
        return true
    }
}

class RuleEngine(val rules: List<Rule>, val fallback: Verdict) {
    fun evaluate(c: FileContext): Verdict {
        val matched = rules.filter { it.matches(c) }
        val tier = matched.filter { it.specific }.ifEmpty { matched }
        val best = tier.maxByOrNull { it.risk.ordinal } ?: return fallback
        return Verdict(best.risk, best.reason, best.impact, best.id)
    }

    companion object {
        private val ANDROID_OWNER = Regex("/Android/(?:data|media|obb)/([^/]+)")
        private val TOP_OWNER = Regex("^/(?:storage/emulated/\\d+|sdcard|storage/self/primary)/([a-z][a-z0-9_]*(?:\\.[a-z0-9_]+)+)(?:/|$)")

        fun ownerOf(path: String): String? =
            ANDROID_OWNER.find(path)?.groupValues?.get(1) ?: TOP_OWNER.find(path)?.groupValues?.get(1)

        /** Bila berkas aturan gagal dimuat: semuanya HATI-HATI (pilihan paling aman). */
        val SAFE_FALLBACK = Verdict(RiskLevel.HATI_HATI, "Aturan risiko gagal dimuat, jadi semua diperlakukan hati-hati.", "Belum jelas.", "fallback")
    }
}

/** Memuat aturan dari JSON (assets/risk_rules.json). Dipakai juga oleh unit test. */
object RuleJson {
    fun parse(text: String): RuleEngine {
        val root = JSONObject(text)
        val def = root.getJSONObject("default")
        val fallback = Verdict(RiskLevel.valueOf(def.getString("risk")), def.getString("reason"), def.getString("impact"), "default")
        val arr = root.getJSONArray("rules")
        val rules = (0 until arr.length()).map { parseRule(arr.getJSONObject(it)) }
        return RuleEngine(rules, fallback)
    }

    private fun JSONObject.strings(key: String): List<String> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).map { a.getString(it) }
    }

    private fun parseRule(o: JSONObject) = Rule(
        id = o.getString("id"),
        risk = RiskLevel.valueOf(o.getString("risk")),
        reason = o.getString("reason"),
        impact = o.getString("impact"),
        specific = o.optBoolean("specific", true),
        ext = o.strings("ext").map { it.lowercase() }.toSet(),
        pathContains = o.strings("pathContains").map { it.lowercase() },
        pathRegex = if (o.has("pathRegex")) Regex(o.getString("pathRegex")) else null,
        nameRegex = if (o.has("nameRegex")) Regex(o.getString("nameRegex")) else null,
        owner = o.strings("owner").toSet(),
        kind = o.strings("kind").toSet(),
        minAgeDays = if (o.has("minAgeDays")) o.getInt("minAgeDays") else null,
        maxAgeDays = if (o.has("maxAgeDays")) o.getInt("maxAgeDays") else null,
        minSizeBytes = if (o.has("minSizeBytes")) o.getLong("minSizeBytes") else null,
        isDir = if (o.has("isDir")) o.getBoolean("isDir") else null,
        apkInstalled = if (o.has("apkInstalled")) o.getBoolean("apkInstalled") else null,
        ownerUninstalled = if (o.has("ownerUninstalled")) o.getBoolean("ownerUninstalled") else null,
    )
}
