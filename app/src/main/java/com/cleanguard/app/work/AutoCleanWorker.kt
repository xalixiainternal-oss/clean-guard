package com.cleanguard.app.work

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.data.quarantine.QuarantineRepository
import com.cleanguard.app.util.Access
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerDeps {
    fun scanRepository(): ScanRepository
    fun cleanExecutor(): CleanExecutor
    fun notifier(): Notifier
    fun quarantine(): QuarantineRepository
}

/** Membersihkan HANYA item AMAN, lalu mengirim notifikasi ringkasan. */
class AutoCleanWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, WorkerDeps::class.java)
        val notifier = deps.notifier()
        if (!Access.hasAllFiles(applicationContext)) {
            notifier.notifySummary("CleanGuard butuh izin", "Akses semua file dicabut, pembersihan terjadwal dilewati.")
            return Result.success()
        }
        deps.quarantine().purgeExpired()
        deps.scanRepository().scanJunk(force = true)
        val out = deps.cleanExecutor().cleanAllSafe("terjadwal")
        notifier.notifySummary(
            "Pembersihan terjadwal selesai",
            if (out.deletedIds.isEmpty()) "Tidak ada sampah aman yang ditemukan." else out.summary(),
        )
        runCatching { StorageWidget().updateAll(applicationContext) }
        return Result.success()
    }
}
