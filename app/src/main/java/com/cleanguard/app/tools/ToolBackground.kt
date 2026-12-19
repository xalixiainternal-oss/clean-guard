package com.cleanguard.app.tools

import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cleanguard.app.data.db.BatteryDao
import com.cleanguard.app.data.db.NotifDao
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.work.Notifier
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Hanya MENGHITUNG notifikasi per paket. Judul dan isi tidak pernah dibaca atau disimpan. */
@AndroidEntryPoint
class NotificationCounterService : NotificationListenerService() {
    @Inject lateinit var dao: NotifDao
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val active = HashSet<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.isOngoing || sbn.packageName == packageName) return
        if (sbn.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) return
        // Pembaruan notifikasi yang sama tidak dihitung ulang.
        if (!active.add(sbn.key)) return
        val pkg = sbn.packageName
        scope.launch { dao.increment(LocalDate.now().toEpochDay(), pkg) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) { active.remove(sbn.key) }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ToolDeps {
    fun toolPrefs(): ToolPrefs
    fun batteryDao(): BatteryDao
    fun notifier(): Notifier
}

private fun deps(ctx: Context) = EntryPointAccessors.fromApplication(ctx.applicationContext, ToolDeps::class.java)

class BatteryWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val now = readBattery(applicationContext) ?: return Result.success()
        val dao = deps(applicationContext).batteryDao()
        dao.insert(now.sample)
        dao.deleteBefore(System.currentTimeMillis() - 14 * 86_400_000L)
        return Result.success()
    }
}

class DataLimitWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val d = deps(applicationContext)
        val prefs = d.toolPrefs()
        val limit = prefs.dataLimitMb * 1_000_000L
        val today = LocalDate.now()
        if (limit <= 0 || prefs.lastLimitDay == today.toEpochDay()) return Result.success()
        val total = DataUsage.deviceTotal(applicationContext, today)
        if (total >= limit) {
            d.notifier().notifySummary("Batas data harian tercapai", "Hari ini sudah ${formatBytes(total)}.", 1002)
            prefs.lastLimitDay = today.toEpochDay()
        }
        return Result.success()
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        deps(applicationContext).notifier().notifySummary("Waktunya cek penyimpanan", "Buka CleanGuard untuk memindai sampah.", 1003)
        return Result.success()
    }
}

object ToolWork {
    fun battery(ctx: Context, on: Boolean) = periodic<BatteryWorker>(ctx, "battery_sample", on, 15, TimeUnit.MINUTES)
    fun dataLimit(ctx: Context, on: Boolean) = periodic<DataLimitWorker>(ctx, "data_limit", on, 1, TimeUnit.HOURS)
    fun reminder(ctx: Context, days: Int) = periodic<ReminderWorker>(ctx, "clean_reminder", days > 0, days.coerceAtLeast(1).toLong(), TimeUnit.DAYS)

    private inline fun <reified W : CoroutineWorker> periodic(ctx: Context, name: String, on: Boolean, every: Long, unit: TimeUnit) {
        val wm = WorkManager.getInstance(ctx)
        if (!on) { wm.cancelUniqueWork(name); return }
        val request = PeriodicWorkRequestBuilder<W>(every, unit).setInitialDelay(every, unit).build()
        wm.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
