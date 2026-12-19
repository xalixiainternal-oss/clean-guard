package com.cleanguard.app.tools.core

import org.json.JSONArray
import org.json.JSONObject

data class Backup(
    val whitelist: Set<String>,
    val customBlock: Set<String>,
    val filteredApps: Set<String>,
    val onlySelected: Boolean,
    val packs: Set<String>,
    val urls: Map<String, String>,
    val autoEnabled: Boolean,
    val autoDays: Int,
    val autoCharging: Boolean,
    val quarantineSafe: Boolean,
    val dataLimitMb: Int,
    val reminderDays: Int,
    /** null = memakai aturan bawaan */
    val riskRules: String?,
)

object BackupCodec {
    private const val VERSION = 1

    fun encode(b: Backup): String = JSONObject()
        .put("app", "cleanguard").put("version", VERSION)
        .put("whitelist", JSONArray(b.whitelist.sorted()))
        .put("customBlock", JSONArray(b.customBlock.sorted()))
        .put("filteredApps", JSONArray(b.filteredApps.sorted()))
        .put("onlySelected", b.onlySelected)
        .put("packs", JSONArray(b.packs.sorted()))
        .put("urls", JSONObject().also { o -> b.urls.forEach { (k, v) -> o.put(k, v) } })
        .put("autoEnabled", b.autoEnabled).put("autoDays", b.autoDays).put("autoCharging", b.autoCharging)
        .put("quarantineSafe", b.quarantineSafe)
        .put("dataLimitMb", b.dataLimitMb).put("reminderDays", b.reminderDays)
        .apply { b.riskRules?.let { put("riskRules", it) } }
        .toString(2)

    /** Melempar IllegalArgumentException / JSONException bila bukan cadangan yang sah. */
    fun decode(text: String): Backup {
        val o = JSONObject(text)
        require(o.optString("app") == "cleanguard" && o.optInt("version") == VERSION) { "Bukan cadangan CleanGuard." }
        fun set(key: String): Set<String> {
            val a = o.getJSONArray(key)
            return (0 until a.length()).map { a.getString(it) }.toSet()
        }
        val u = o.getJSONObject("urls")
        val urls = u.keys().asSequence().associateWith { u.getString(it) }
        require(urls.values.all { it.startsWith("https://") }) { "URL daftar harus https." }
        return Backup(
            set("whitelist"), set("customBlock"), set("filteredApps"), o.getBoolean("onlySelected"), set("packs"), urls,
            o.getBoolean("autoEnabled"), o.getInt("autoDays").coerceIn(1, 90), o.getBoolean("autoCharging"),
            o.getBoolean("quarantineSafe"), o.getInt("dataLimitMb").coerceAtLeast(0), o.getInt("reminderDays").coerceIn(0, 90),
            if (o.has("riskRules")) o.getString("riskRules") else null,
        )
    }
}
