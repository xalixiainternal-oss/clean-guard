package com.cleanguard.app.tools

import android.content.Context
import android.net.Uri
import com.cleanguard.app.adblock.AdBlockSettings
import com.cleanguard.app.adblock.core.BlocklistParser
import com.cleanguard.app.adblock.core.Category
import com.cleanguard.app.data.ScheduleSettings
import com.cleanguard.app.data.SettingsStore
import com.cleanguard.app.risk.RiskEngineProvider
import com.cleanguard.app.tools.core.Backup
import com.cleanguard.app.tools.core.BackupCodec
import com.cleanguard.app.work.Scheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class BackupRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val ad: AdBlockSettings,
    private val settings: SettingsStore,
    private val scheduler: Scheduler,
    private val prefs: ToolPrefs,
    private val rules: RiskEngineProvider,
) {
    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val c = ad.config.value
        val s = settings.schedule.value
        val backup = Backup(
            c.whitelist, c.custom, c.apps, c.onlySelected, c.packs.map { it.name }.toSet(), c.urls.mapKeys { it.key.name },
            s.enabled, s.everyDays, s.onlyCharging, settings.quarantineSafe.value, prefs.dataLimitMb, prefs.reminderDays,
            rules.customText(),
        )
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(BackupCodec.encode(backup).toByteArray()) }
    }

    suspend fun read(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val bytes = ctx.contentResolver.openInputStream(uri)!!.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                require(out.size() <= 1_000_000) { "File terlalu besar." }
            }
            out.toByteArray()
        }
        BackupCodec.decode(String(bytes))
    }

    suspend fun apply(b: Backup) = withContext(Dispatchers.IO) {
        rules.setCustom(b.riskRules) // divalidasi dulu; gagal berarti tidak ada yang berubah
        fun domains(set: Set<String>) = set.mapNotNull(BlocklistParser::normalize).toSet()
        ad.change { c ->
            c.copy(
                whitelist = domains(b.whitelist), custom = domains(b.customBlock), apps = b.filteredApps,
                onlySelected = b.onlySelected,
                packs = Category.entries.filter { it.name in b.packs }.toSet(),
                urls = c.urls + b.urls.mapNotNull { (k, v) -> Category.entries.find { it.name == k }?.let { it to v } },
            )
        }
        val schedule = ScheduleSettings(b.autoEnabled, b.autoDays, b.autoCharging)
        settings.setSchedule(schedule)
        scheduler.apply(schedule)
        settings.setQuarantineSafe(b.quarantineSafe)
        prefs.dataLimitMb = b.dataLimitMb
        prefs.reminderDays = b.reminderDays
        ToolWork.dataLimit(ctx, b.dataLimitMb > 0)
        ToolWork.reminder(ctx, b.reminderDays)
    }
}
