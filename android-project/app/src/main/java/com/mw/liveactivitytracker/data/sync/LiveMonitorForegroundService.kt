package com.mw.liveactivitytracker.data.sync

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.mw.liveactivitytracker.data.fcm.NotificationHelper
import com.mw.liveactivitytracker.data.local.AppDatabase
import com.mw.liveactivitytracker.data.local.PreferencesManager
import com.mw.liveactivitytracker.data.usage.DeviceInfoCollector
import com.mw.liveactivitytracker.data.usage.UsageTrackerEngine
import com.mw.liveactivitytracker.ui.components.formatDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service keeping live UsageStatsManager synchronization active (every 2s check)
 * and displaying the live current app & device status in the top Android notification bar.
 */
class LiveMonitorForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = NotificationHelper.buildOngoingLiveNotification(
            context = applicationContext,
            title = "MW Live Activity Tracker",
            body = "Live activity sync active"
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationHelper.LIVE_SHARING_NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NotificationHelper.LIVE_SHARING_NOTIFICATION_ID, initialNotification)
        }

        startLiveLoop()
        return START_STICKY
    }

    private fun startLiveLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            val prefs = PreferencesManager(applicationContext)
            val engine = UsageTrackerEngine(applicationContext)
            val db = AppDatabase.getInstance(applicationContext)
            val networkMonitor = NetworkMonitor(applicationContext)
            val syncRepo = SyncRepository(engine, db, prefs, networkMonitor, applicationContext)
            val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            var lastReportedPackage: String? = null
            var lastSyncEpoch = 0L

            while (isActive) {
                val consent = prefs.consentGrantedFlow.first()
                val paused = prefs.sharingPausedFlow.first()
                if (!consent || paused) {
                    stopSelf()
                    break
                }

                val current = engine.getCurrentForegroundActivity()
                val todayTotalMs = engine.queryTodayUsage().sumOf { it.totalForegroundMs }
                val hw = DeviceInfoCollector.collect(applicationContext)

                val appLabel = current.appName ?: "Screen Idle / Home"
                val notif = NotificationHelper.buildOngoingLiveNotification(
                    context = applicationContext,
                    title = "Live: $appLabel",
                    body = "${hw.manufacturer} ${hw.model} · Today: ${formatDuration(todayTotalMs)} · Battery ${hw.batteryPercent}%"
                )
                notifManager.notify(NotificationHelper.LIVE_SHARING_NOTIFICATION_ID, notif)

                val now = System.currentTimeMillis()
                val appChanged = current.packageName != lastReportedPackage
                if (appChanged || (now - lastSyncEpoch) >= 8_000L) {
                    lastReportedPackage = current.packageName
                    lastSyncEpoch = now
                    syncRepo.performSync()
                }

                delay(2000L)
            }
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.mw.liveactivitytracker.ACTION_START_LIVE"
        const val ACTION_STOP = "com.mw.liveactivitytracker.ACTION_STOP_LIVE"

        fun start(context: Context) {
            val intent = Intent(context, LiveMonitorForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LiveMonitorForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
