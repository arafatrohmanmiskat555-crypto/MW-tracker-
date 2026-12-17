package com.mw.liveactivitytracker.data.fcm

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.mw.liveactivitytracker.data.firebase.DeviceLinkingRepository
import com.mw.liveactivitytracker.data.local.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MwMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val prefs = PreferencesManager(applicationContext)
        val deviceRepo = DeviceLinkingRepository(prefs)
        serviceScope.launch {
            runCatching { deviceRepo.updateFcmToken(token) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val eventType = message.data["eventType"] ?: "GENERAL"
        val title = message.notification?.title ?: message.data["title"] ?: "MW Live Activity Tracker"
        val body = message.notification?.body ?: message.data["body"] ?: return

        val (channelId, notifId) = when (eventType) {
            "DEVICE_LINKED", "NEW_DEVICE" -> NotificationHelper.CHANNEL_DEVICE_LINKING to 1001
            "SYNC_COMPLETED" -> NotificationHelper.CHANNEL_SYNC_STATUS to 1002
            "PERMISSION_STATUS" -> NotificationHelper.CHANNEL_PERMISSIONS to 1003
            "SHARING_REVOKED" -> NotificationHelper.CHANNEL_PRIVACY_REVOKED to 1004
            else -> NotificationHelper.CHANNEL_DEVICE_LINKING to 1005
        }

        NotificationHelper.showNotification(
            context = applicationContext,
            channelId = channelId,
            notificationId = notifId,
            title = title,
            body = body
        )
    }
}
