package com.cleanguard.app

import android.app.Application
import com.cleanguard.app.work.Scheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class CleanGuardApplication : Application() {
    @Inject lateinit var scheduler: Scheduler

    override fun onCreate() {
        super.onCreate()
        scheduler.ensurePurge()
    }
}
