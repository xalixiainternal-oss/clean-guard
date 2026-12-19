package com.cleanguard.app.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.cleanguard.app.ui.motion.MotionSetting
import com.cleanguard.app.ui.motion.ThemeSetting
import javax.inject.Inject
import javax.inject.Singleton

data class ScheduleSettings(val enabled: Boolean, val everyDays: Int, val onlyCharging: Boolean)

/** Pengaturan ringan di SharedPreferences (tidak ada data pribadi). */
@Singleton
class SettingsStore @Inject constructor(@ApplicationContext ctx: Context) {
    private val prefs = ctx.getSharedPreferences("cleanguard_settings", Context.MODE_PRIVATE)

    private val _schedule = MutableStateFlow(
        ScheduleSettings(
            enabled = prefs.getBoolean("auto_enabled", false),
            everyDays = prefs.getInt("auto_days", 7),
            onlyCharging = prefs.getBoolean("auto_charging", true),
        )
    )
    val schedule: StateFlow<ScheduleSettings> = _schedule.asStateFlow()

    private val _quarantineSafe = MutableStateFlow(prefs.getBoolean("quarantine_safe", true))
    /** Item AMAN juga masuk Karantina (bisa dipulihkan 7 hari). Mati = dihapus permanen. */
    val quarantineSafe: StateFlow<Boolean> = _quarantineSafe.asStateFlow()
    fun setQuarantineSafe(v: Boolean) { prefs.edit { putBoolean("quarantine_safe", v) }; _quarantineSafe.value = v }

    fun setSchedule(s: ScheduleSettings) {
        prefs.edit {
            putBoolean("auto_enabled", s.enabled)
            putInt("auto_days", s.everyDays)
            putBoolean("auto_charging", s.onlyCharging)
        }
        _schedule.value = s
    }

    private val _motion = MutableStateFlow(runCatching { MotionSetting.valueOf(prefs.getString("motion", "FULL")!!) }.getOrDefault(MotionSetting.FULL))
    val motion: StateFlow<MotionSetting> = _motion.asStateFlow()
    fun setMotion(v: MotionSetting) { prefs.edit { putString("motion", v.name) }; _motion.value = v }

    private val _theme = MutableStateFlow(runCatching { ThemeSetting.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeSetting.SYSTEM))
    val theme: StateFlow<ThemeSetting> = _theme.asStateFlow()
    fun setTheme(v: ThemeSetting) { prefs.edit { putString("theme", v.name) }; _theme.value = v }

    fun socialTree(key: String): String? = prefs.getString("tree_$key", null)
    fun setSocialTree(key: String, uri: String?) = prefs.edit { if (uri == null) remove("tree_$key") else putString("tree_$key", uri) }
}
