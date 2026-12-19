package com.cleanguard.app.data

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.cleanguard.app.model.DeviceStats
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Membaca penyimpanan, RAM, dan baterai langsung dari perangkat (tanpa izin khusus).
 * Dibaca berkala di Dispatchers.IO; hanya aktif selama ada yang mengumpulkan flow-nya.
 */
@Singleton
class DeviceStatsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun observe(intervalMs: Long = 2_000L): Flow<DeviceStats> = flow {
        while (true) {
            emit(read())
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.IO)

    private fun read(): DeviceStats {
        var total: Long
        var free: Long
        try {
            val ssm = context.getSystemService(StorageStatsManager::class.java)
            total = ssm.getTotalBytes(StorageManager.UUID_DEFAULT)
            free = ssm.getFreeBytes(StorageManager.UUID_DEFAULT)
        } catch (_: Exception) {
            val fs = StatFs(Environment.getDataDirectory().path)
            total = fs.totalBytes
            free = fs.availableBytes
        }

        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

        val bat: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bat?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val status = bat?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        return DeviceStats(
            storageTotalBytes = total,
            storageFreeBytes = free,
            ramTotalBytes = mi.totalMem,
            ramAvailBytes = mi.availMem,
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else 0,
            batteryTempC = temp,
            charging = charging,
            batteryHealthy = (bat?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1).let {
                it != BatteryManager.BATTERY_HEALTH_OVERHEAT && it != BatteryManager.BATTERY_HEALTH_DEAD &&
                    it != BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE && it != BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE
            },
        )
    }
}
