package com.mw.liveactivitytracker.data.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mw.liveactivitytracker.data.local.PreferencesManager
import com.mw.liveactivitytracker.data.usage.UsageTrackerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                UsageSyncWorker.schedulePeriodicSync(context, intervalMinutes = 15L)
                val prefs = PreferencesManager(context)
                val consent = prefs.consentGrantedFlow.first()
                val paused = prefs.sharingPausedFlow.first()
                val engine = UsageTrackerEngine(context)
                if (consent && !paused && engine.hasUsageAccessPermission()) {
                    runCatching {
                        LiveMonitorForegroundService.start(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
