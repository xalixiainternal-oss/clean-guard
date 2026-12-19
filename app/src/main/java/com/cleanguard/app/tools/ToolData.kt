package com.cleanguard.app.tools

import android.Manifest
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.edit
import com.cleanguard.app.data.db.BatterySample
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ToolPrefs @Inject constructor(@ApplicationContext ctx: Context) {
    private val p = ctx.getSharedPreferences("cleanguard_tools", Context.MODE_PRIVATE)
    var batteryRecording: Boolean get() = p.getBoolean("battery", false); set(v) = p.edit { putBoolean("battery", v) }
    /** 0 = tanpa batas */
    var dataLimitMb: Int get() = p.getInt("data_limit", 0); set(v) = p.edit { putInt("data_limit", v) }
    var lastLimitDay: Long get() = p.getLong("data_notified", -1); set(v) = p.edit { putLong("data_notified", v) }
    /** 0 = mati */
    var reminderDays: Int get() = p.getInt("reminder", 0); set(v) = p.edit { putInt("reminder", v) }
}

fun usageGranted(ctx: Context): Boolean {
    val ops = ctx.getSystemService(android.app.AppOpsManager::class.java)
    @Suppress("DEPRECATION")
    val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName)
    else ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName)
    return mode == android.app.AppOpsManager.MODE_ALLOWED
}

data class UidUsage(val uid: Int, val wifi: Long, val mobile: Long) { val total get() = wifi + mobile }

/** Butuh Akses data penggunaan. Panggil di Dispatchers.IO. */
object DataUsage {
    @Suppress("DEPRECATION")
    private val types = listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)

    private fun startOf(day: LocalDate) = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Data seluler tanpa subscriberId hanya tersedia di Android 10+; kegagalan dianggap nol. */
    fun perUid(ctx: Context, day: LocalDate): List<UidUsage> {
        val nsm = ctx.getSystemService(NetworkStatsManager::class.java)
        val sums = HashMap<Int, LongArray>()
        types.forEachIndexed { i, type ->
            runCatching {
                nsm.querySummary(type, null, startOf(day), startOf(day.plusDays(1))).use { stats ->
                    val b = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(b)
                        sums.getOrPut(b.uid) { LongArray(2) }[i] += b.rxBytes + b.txBytes
                    }
                }
            }
        }
        return sums.map { UidUsage(it.key, it.value[0], it.value[1]) }.sortedByDescending { it.total }
    }

    fun deviceTotal(ctx: Context, day: LocalDate): Long {
        val nsm = ctx.getSystemService(NetworkStatsManager::class.java)
        return types.sumOf { type ->
            runCatching {
                val b = nsm.querySummaryForDevice(type, null, startOf(day), startOf(day.plusDays(1)))
                b.rxBytes + b.txBytes
            }.getOrDefault(0L)
        }
    }
}

data class AppProfile(
    val pkg: String,
    val label: String,
    val sensitive: List<String>,
    val fromStore: Boolean,
    val accessibility: Boolean,
    val overlay: Boolean,
    val install: Boolean,
    val daysSinceUpdate: Long,
    /** null = tidak diketahui (tanpa akses penggunaan) */
    val daysSinceUsed: Long?,
)

object AppProfiles {
    private val groups = mapOf(
        "Kamera" to listOf(Manifest.permission.CAMERA),
        "Mikrofon" to listOf(Manifest.permission.RECORD_AUDIO),
        "Lokasi" to listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        "SMS" to listOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS),
        "Kontak" to listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS),
    )
    private val stores = setOf(
        "com.android.vending", "com.amazon.venezia", "com.sec.android.app.samsungapps", "com.huawei.appmarket",
        "com.xiaomi.mipicks", "com.xiaomi.market", "com.heytap.market", "com.oppo.market", "com.vivo.appstore",
    )

    /** Hanya aplikasi pengguna (bukan sistem). */
    fun load(ctx: Context, usageAllowed: Boolean): List<AppProfile> {
        val pm = ctx.packageManager
        val now = System.currentTimeMillis()
        val used = if (usageAllowed) {
            ctx.getSystemService(UsageStatsManager::class.java)
                .queryAndAggregateUsageStats(now - 365L * DAY, now).mapValues { it.value.lastTimeUsed }
        } else null
        return pm.getInstalledPackages(PackageManager.GET_PERMISSIONS).mapNotNull { info ->
            val app = info.applicationInfo ?: return@mapNotNull null
            if (app.flags and ApplicationInfo.FLAG_SYSTEM != 0 || info.packageName == ctx.packageName) return@mapNotNull null
            val requested = info.requestedPermissions.orEmpty()
            AppProfile(
                pkg = info.packageName,
                label = app.loadLabel(pm).toString(),
                sensitive = groups.filter { (_, perms) -> perms.any { granted(info, it) } }.keys.toList(),
                fromStore = installer(pm, info.packageName) in stores,
                accessibility = declaresAccessibility(pm, info.packageName),
                overlay = Manifest.permission.SYSTEM_ALERT_WINDOW in requested,
                install = Manifest.permission.REQUEST_INSTALL_PACKAGES in requested,
                daysSinceUpdate = (now - info.lastUpdateTime) / DAY,
                // Tidak ada catatan dalam setahun = dianggap sangat jarang dipakai.
                daysSinceUsed = used?.let { m -> m[info.packageName]?.takeIf { it > 0 }?.let { (now - it) / DAY } ?: 365 },
            )
        }.sortedBy { it.label.lowercase() }
    }

    private fun granted(info: PackageInfo, permission: String): Boolean {
        val i = info.requestedPermissions?.indexOf(permission) ?: -1
        return i >= 0 && ((info.requestedPermissionsFlags?.get(i) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
    }

    private fun declaresAccessibility(pm: PackageManager, pkg: String): Boolean =
        pm.queryIntentServices(Intent("android.accessibilityservice.AccessibilityService").setPackage(pkg), 0).isNotEmpty()

    @Suppress("DEPRECATION")
    private fun installer(pm: PackageManager, pkg: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
        else pm.getInstallerPackageName(pkg)
    }.getOrNull()

    private const val DAY = 86_400_000L
}

data class BatteryNow(val sample: BatterySample, val cycles: Int?)

fun readBattery(ctx: Context): BatteryNow? {
    val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale
    val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
    val charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    val cycles = if (Build.VERSION.SDK_INT >= 34) i.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1).takeIf { it > 0 } else null
    return BatteryNow(BatterySample(System.currentTimeMillis(), level, temp, charging), cycles)
}
