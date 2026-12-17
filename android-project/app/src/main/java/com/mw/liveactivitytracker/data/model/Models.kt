package com.mw.liveactivitytracker.data.model

enum class DataFreshness {
    LIVE,
    DELAYED,
    UNAVAILABLE
}

enum class DeviceSyncStatus {
    ONLINE,
    OFFLINE,
    STALE,
    REVOKED
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class DeviceHardwareInfo(
    val manufacturer: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val networkType: String = "Unknown",
    val screenOn: Boolean = true
)

data class AppUsageSummary(
    val packageName: String = "",
    val appName: String = "",
    val totalForegroundMs: Long = 0L,
    val lastTimeUsedMs: Long = 0L,
    val launchCount: Int = 0
)

data class UsageSessionEvent(
    val sessionId: String = "",
    val packageName: String = "",
    val appName: String = "",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val durationMs: Long = 0L
)

data class CurrentActivityState(
    val packageName: String? = null,
    val appName: String? = null,
    val detectedAtMs: Long = 0L,
    val freshness: DataFreshness = DataFreshness.UNAVAILABLE,
    val statusReason: String = "Usage access not checked yet"
)

data class LinkedDevice(
    val deviceId: String = "",
    val ownerUid: String = "",
    val deviceName: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val consentGranted: Boolean = false,
    val revokedAtMs: Long? = null,
    val lastSyncAtMs: Long = 0L,
    val online: Boolean = false,
    val fcmTokenUpdatedAtMs: Long = 0L,
    val isPeerDevice: Boolean = false
) {
    fun resolveStatus(nowMs: Long, staleThresholdMs: Long = 15 * 60 * 1000L): DeviceSyncStatus {
        if (!consentGranted || revokedAtMs != null) return DeviceSyncStatus.REVOKED
        if (lastSyncAtMs <= 0L) return DeviceSyncStatus.OFFLINE
        val age = nowMs - lastSyncAtMs
        return when {
            online && age <= staleThresholdMs -> DeviceSyncStatus.ONLINE
            age > staleThresholdMs -> DeviceSyncStatus.STALE
            else -> DeviceSyncStatus.OFFLINE
        }
    }
}

data class RemoteDeviceLiveSnapshot(
    val deviceId: String = "",
    val ownerUid: String = "",
    val deviceName: String = "",
    val hardwareInfo: DeviceHardwareInfo = DeviceHardwareInfo(),
    val currentActivity: CurrentActivityState = CurrentActivityState(),
    val todayTotalMs: Long = 0L,
    val dailyApps: List<AppUsageSummary> = emptyList(),
    val recentSessions: List<UsageSessionEvent> = emptyList(),
    val lastSyncAtMs: Long = 0L,
    val consentGranted: Boolean = false
)

data class PairingCodeRecord(
    val code: String = "",
    val initiatorUid: String = "",
    val initiatorEmail: String = "",
    val initiatorDeviceId: String = "",
    val initiatorDeviceName: String = "",
    val createdAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val status: String = "PENDING",
    val acceptedByUid: String? = null,
    val acceptedByDeviceId: String? = null,
    val acceptedByDeviceName: String? = null
)

data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val emailVerified: Boolean = false,
    val sharingPausedGlobal: Boolean = false,
    val createdAtMs: Long = 0L
)

data class DailyUsageBucket(
    val dayLabel: String,
    val dateEpochMs: Long,
    val totalForegroundMs: Long
)

data class AppSettingsState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val languageTag: String = "en",
    val notificationsEnabled: Boolean = true,
    val deviceLinkAlertsEnabled: Boolean = true,
    val syncAlertsEnabled: Boolean = false,
    val permissionAlertsEnabled: Boolean = true,
    val revocationAlertsEnabled: Boolean = true,
    val syncIntervalMinutes: Int = 15,
    val lastSuccessfulSyncMs: Long = 0L,
    val lastSyncError: String? = null,
    val webBridgeUrl: String = "",
    val webBridgePairCode: String = "",
    val liveForegroundServiceActive: Boolean = false
)
