package com.mw.liveactivitytracker

import android.app.Application
import com.mw.liveactivitytracker.data.fcm.NotificationHelper
import com.mw.liveactivitytracker.data.firebase.FirebaseAvailability
import com.mw.liveactivitytracker.data.sync.UsageSyncWorker

class MwActivityTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseAvailability.isConfigured(this)) {
            runCatching {
                FirebaseAvailability.databaseOrNull()?.setPersistenceEnabled(true)
            }
        }
        NotificationHelper.createChannels(this)
        UsageSyncWorker.schedulePeriodicSync(this, intervalMinutes = 15L)
    }
}
