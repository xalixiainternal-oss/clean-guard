package com.cleanguard.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors

/** Harian: menghapus permanen isi karantina yang sudah lewat 7 hari. */
class QuarantinePurgeWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        EntryPointAccessors.fromApplication(applicationContext, WorkerDeps::class.java).quarantine().purgeExpired()
        return Result.success()
    }
}
