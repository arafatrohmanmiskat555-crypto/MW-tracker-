package com.mw.liveactivitytracker.data.fcm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mw.liveactivitytracker.MainActivity
import com.mw.liveactivitytracker.R

object NotificationHelper {

    const val CHANNEL_DEVICE_LINKING = "channel_device_linking"
    const val CHANNEL_SYNC_STATUS = "channel_sync_status"
    const val CHANNEL_PERMISSIONS = "channel_permissions"
    const val CHANNEL_PRIVACY_REVOKED = "channel_privacy_revoked"
    const val CHANNEL_LIVE_MONITOR = "channel_live_monitor"

    const val LIVE_SHARING_NOTIFICATION_ID = 4001
    const val REMOTE_VIEW_NOTIFICATION_ID = 4002

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_LIVE_MONITOR,
                "Live Activity Notification Bar",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Ongoing live activity status displayed in the top notification bar"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
            NotificationChannel(
                CHANNEL_DEVICE_LINKING,
                "Device Linking & New Devices",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new Android device is paired or requests consent"
            },
            NotificationChannel(
                CHANNEL_SYNC_STATUS,
                "Synchronization Status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background synchronization completion and stale data alerts"
            },
            NotificationChannel(
                CHANNEL_PERMISSIONS,
                "Permission Status",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when Usage Access permission is required or revoked"
            },
            NotificationChannel(
                CHANNEL_PRIVACY_REVOKED,
                "Sharing Revoked",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Immediate alerts when data sharing consent is revoked"
            }
        )

        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun buildOngoingLiveNotification(
        context: Context,
        title: String,
        body: String
    ): Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            LIVE_SHARING_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_LIVE_MONITOR)
            .setSmallIcon(R.drawable.ic_stat_live_monitor)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun updateRemoteLiveNotification(
        context: Context,
        deviceName: String,
        activeApp: String,
        todayDuration: String,
        batteryText: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notification = buildOngoingLiveNotification(
            context = context,
            title = "$deviceName · $activeApp",
            body = "Today: $todayDuration · $batteryText · Live Monitor"
        )
        NotificationManagerCompat.from(context).notify(REMOTE_VIEW_NOTIFICATION_ID, notification)
    }

    fun cancelRemoteLiveNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(REMOTE_VIEW_NOTIFICATION_ID)
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_live_monitor)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
