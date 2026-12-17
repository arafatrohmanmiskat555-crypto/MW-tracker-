package com.mw.liveactivitytracker

import android.app.Application
import com.google.firebase.database.FirebaseDatabase
import com.mw.liveactivitytracker.data.fcm.NotificationHelper
import com.mw.liveactivitytracker.data.sync.UsageSyncWorker

class MwActivityTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true)
        }
        NotificationHelper.createChannels(this)
        UsageSyncWorker.schedulePeriodicSync(this, intervalMinutes = 15L)
    }
}
