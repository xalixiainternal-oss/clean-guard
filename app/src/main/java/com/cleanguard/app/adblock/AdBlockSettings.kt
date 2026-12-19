package com.cleanguard.app.adblock

import android.content.Context
import androidx.core.content.edit
import com.cleanguard.app.adblock.core.ActiveWindow
import com.cleanguard.app.adblock.core.BlockMode
import com.cleanguard.app.adblock.core.Category
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

val DEFAULT_URLS = mapOf(
    Category.ADS to "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
    Category.TRACKER to "https://raw.githubusercontent.com/AdguardTeam/cname-trackers/master/data/combined_original_trackers_justdomains.txt",
    Category.MALWARE to "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/tif.mini.txt",
    Category.ADULT to "https://raw.githubusercontent.com/StevenBlack/hosts/master/alternates/porn-only/hosts",
)

data class AdConfig(
    val wantOn: Boolean,
    val onlySelected: Boolean,
    val apps: Set<String>,
    val whitelist: Set<String>,
    val custom: Set<String>,
    val packs: Set<Category>,
    val urls: Map<Category, String>,
    val blockMode: BlockMode,
    val autoUpdate: Boolean,
    val startOnBoot: Boolean,
    val window: ActiveWindow,
    val lastUpdate: String,
)

@Singleton
class AdBlockSettings @Inject constructor(@ApplicationContext ctx: Context) {
    private val prefs = ctx.getSharedPreferences("cleanguard_adblock", Context.MODE_PRIVATE)
    private val _config = MutableStateFlow(load())
    val config: StateFlow<AdConfig> = _config.asStateFlow()

    private fun set(key: String) = prefs.getStringSet(key, emptySet()).orEmpty().toSet()

    private fun load() = AdConfig(
        wantOn = prefs.getBoolean("want_on", false),
        onlySelected = prefs.getBoolean("only_selected", false),
        apps = set("apps"),
        whitelist = set("whitelist"),
        custom = set("custom"),
        packs = prefs.getStringSet("packs", null)?.mapNotNull { n -> Category.entries.find { it.name == n } }?.toSet()
            ?: setOf(Category.ADS, Category.TRACKER, Category.MALWARE),
        urls = DEFAULT_URLS.mapValues { (k, v) -> prefs.getString("url_${k.name}", v) ?: v },
        blockMode = if (prefs.getBoolean("nxdomain", false)) BlockMode.NXDOMAIN else BlockMode.ZERO_IP,
        autoUpdate = prefs.getBoolean("auto_update", false),
        startOnBoot = prefs.getBoolean("boot", false),
        window = ActiveWindow(
            enabled = prefs.getBoolean("win_on", false),
            days = prefs.getString("win_days", "1,2,3,4,5,6,7")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet(),
            startMinute = prefs.getInt("win_start", 8 * 60),
            endMinute = prefs.getInt("win_end", 22 * 60),
        ),
        lastUpdate = prefs.getString("last_update", "Belum pernah diperbarui (memakai daftar bawaan).")!!,
    )

    @Synchronized
    fun change(f: (AdConfig) -> AdConfig) {
        _config.update(f)
        val c = _config.value
        prefs.edit {
            putBoolean("want_on", c.wantOn)
            putBoolean("only_selected", c.onlySelected)
            putStringSet("apps", c.apps)
            putStringSet("whitelist", c.whitelist)
            putStringSet("custom", c.custom)
            putStringSet("packs", c.packs.map { it.name }.toSet())
            c.urls.forEach { (k, v) -> putString("url_${k.name}", v) }
            putBoolean("nxdomain", c.blockMode == BlockMode.NXDOMAIN)
            putBoolean("auto_update", c.autoUpdate)
            putBoolean("boot", c.startOnBoot)
            putBoolean("win_on", c.window.enabled)
            putString("win_days", c.window.days.joinToString(","))
            putInt("win_start", c.window.startMinute)
            putInt("win_end", c.window.endMinute)
            putString("last_update", c.lastUpdate)
        }
    }
}
