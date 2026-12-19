package com.cleanguard.app.ui.screens.schedule

import androidx.lifecycle.ViewModel
import com.cleanguard.app.data.ScheduleSettings
import com.cleanguard.app.data.SettingsStore
import com.cleanguard.app.work.Scheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val store: SettingsStore,
    private val scheduler: Scheduler,
) : ViewModel() {
    val settings: StateFlow<ScheduleSettings> = store.schedule

    fun update(s: ScheduleSettings) {
        store.setSchedule(s)
        scheduler.apply(s)
    }

    fun runNow() = scheduler.runNow()
}
