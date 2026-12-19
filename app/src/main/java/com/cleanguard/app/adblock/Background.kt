package com.cleanguard.app.adblock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AdDeps {
    fun adSettings(): AdBlockSettings
    fun blocklists(): BlocklistRepository
}

private fun deps(ctx: Context) = EntryPointAccessors.fromApplication(ctx.applicationContext, AdDeps::class.java)

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val cfg = deps(context).adSettings().config.value
        if (cfg.startOnBoot && cfg.wantOn && VpnService.prepare(context) == null) {
            runCatching { VpnController.start(context) }
        }
    }
}

class ListUpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val d = deps(applicationContext)
        if (d.adSettings().config.value.autoUpdate) d.blocklists().update()
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(ctx)
            if (!enabled) { wm.cancelUniqueWork("blocklist_update"); return }
            val request = PeriodicWorkRequestBuilder<ListUpdateWorker>(7, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
                .build()
            wm.enqueueUniquePeriodicWork("blocklist_update", ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
