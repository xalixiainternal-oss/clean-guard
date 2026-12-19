package com.cleanguard.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cleanguard.app.data.ScheduleSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Scheduler @Inject constructor(@ApplicationContext private val ctx: Context) {
    fun apply(s: ScheduleSettings) {
        val wm = WorkManager.getInstance(ctx)
        if (!s.enabled) { wm.cancelUniqueWork(UNIQUE); return }
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresCharging(s.onlyCharging)
            .build()
        val req = PeriodicWorkRequestBuilder<AutoCleanWorker>(s.everyDays.toLong(), TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    /** Pembersihan harian isi karantina yang kedaluwarsa; aman dipanggil berulang. */
    fun ensurePurge() {
        val req = PeriodicWorkRequestBuilder<QuarantinePurgeWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("quarantine_purge", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun runNow() {
        WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<AutoCleanWorker>().build())
    }

    private companion object { const val UNIQUE = "auto_clean" }
}
