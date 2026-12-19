package com.cleanguard.app.data.scan

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import com.cleanguard.app.model.AppInfo
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.ItemAction
import com.cleanguard.app.risk.FileContext
import com.cleanguard.app.risk.RiskEngineProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppInventory @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val risk: RiskEngineProvider,
) {
    @Volatile private var cached: List<AppInfo>? = null

    @Suppress("DEPRECATION")
    fun hasUsageAccess(): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun load(force: Boolean = false): List<AppInfo> {
        val c = cached
        if (!force && c != null) return c
        return withContext(Dispatchers.IO) { loadInternal().also { cached = it } }
    }

    private fun loadInternal(): List<AppInfo> {
        val pm = ctx.packageManager
        val usage = hasUsageAccess()
        val ssm = ctx.getSystemService(StorageStatsManager::class.java)
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val day = 24L * 60 * 60 * 1000
        val lastUsed = if (usage) usm.queryAndAggregateUsageStats(now - 365 * day, now) else emptyMap()
        val fg: Map<String, Long> = if (usage) {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - day, now)
                .groupBy { it.packageName }
                .mapValues { (_, v) -> v.sumOf { it.totalTimeInForeground } }
        } else emptyMap()
        val user = Process.myUserHandle()

        return pm.getInstalledApplications(0)
            .filter { it.packageName != ctx.packageName }
            .filter { isUserApp(it) }
            .map { ai ->
                var app = -1L
                var data = -1L
                var cache = -1L
                if (usage) {
                    try {
                        val st = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, ai.packageName, user)
                        app = st.appBytes; data = st.dataBytes; cache = st.cacheBytes
                    } catch (_: Exception) {
                    }
                }
                AppInfo(
                    pkg = ai.packageName,
                    label = pm.getApplicationLabel(ai).toString(),
                    appBytes = app, dataBytes = data, cacheBytes = cache,
                    lastUsed = lastUsed[ai.packageName]?.lastTimeUsed ?: 0L,
                    foregroundMs24h = fg[ai.packageName] ?: 0L,
                )
            }
    }

    private fun isUserApp(ai: ApplicationInfo): Boolean {
        val system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val updated = (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        return !system || updated
    }

    /** Cache per aplikasi (>5 MB). Android tidak mengizinkan aplikasi lain menghapusnya langsung. */
    suspend fun cacheItems(): List<CleanItem> =
        if (!hasUsageAccess()) emptyList()
        else load(force = true).filter { it.cacheBytes > 5_000_000L }.map {
            val v = risk.engine.evaluate(FileContext(path = it.pkg, sizeBytes = it.cacheBytes, kind = "appcache"))
            CleanItem(
                "cache:${it.pkg}", it.label, it.cacheBytes, v.risk, v.reason,
                "Android tidak mengizinkan CleanGuard menghapus cache aplikasi lain; tombol BUKA membawa ke pengaturan aplikasinya.",
                ItemAction.OPEN_APP_SETTINGS, it.pkg,
            )
        }
}
