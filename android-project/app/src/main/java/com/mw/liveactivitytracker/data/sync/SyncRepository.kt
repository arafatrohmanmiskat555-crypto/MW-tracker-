package com.mw.liveactivitytracker.data.sync

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.mw.liveactivitytracker.data.firebase.FirebaseAvailability
import com.mw.liveactivitytracker.data.local.AppDatabase
import com.mw.liveactivitytracker.data.local.PendingUsageSyncEntity
import com.mw.liveactivitytracker.data.local.PreferencesManager
import com.mw.liveactivitytracker.data.model.AppUsageSummary
import com.mw.liveactivitytracker.data.model.CurrentActivityState
import com.mw.liveactivitytracker.data.model.DataFreshness
import com.mw.liveactivitytracker.data.model.DeviceHardwareInfo
import com.mw.liveactivitytracker.data.model.RemoteDeviceLiveSnapshot
import com.mw.liveactivitytracker.data.model.UsageSessionEvent
import com.mw.liveactivitytracker.data.usage.DeviceInfoCollector
import com.mw.liveactivitytracker.data.usage.UsageTrackerEngine
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SyncOutcome(
    val syncedSessions: Int,
    val queuedOffline: Int,
    val skippedReason: String? = null
)

class SyncRepository(
    private val usageEngine: UsageTrackerEngine,
    private val databaseLocal: AppDatabase,
    private val prefs: PreferencesManager,
    private val networkMonitor: NetworkMonitor,
    private val appContext: Context? = null,
    private val auth: FirebaseAuth? = FirebaseAvailability.authOrNull(),
    private val firebaseDb: FirebaseDatabase? = FirebaseAvailability.databaseOrNull()
) {
    private val dao = databaseLocal.pendingUsageSyncDao()

    fun observeFirebaseConnection(): Flow<Boolean> = callbackFlow {
        val db = firebaseDb
        if (db == null) {
            trySend(false)
            awaitClose { }
            return@callbackFlow
        }
        val ref = db.getReference(".info/connected")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(Boolean::class.java) ?: false)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(false)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeRemoteDeviceLive(
        ownerUid: String,
        deviceId: String,
        deviceName: String
    ): Flow<RemoteDeviceLiveSnapshot?> = callbackFlow {
        val db = firebaseDb
        if (db == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val ref = db.reference.child("usageReports").child(ownerUid).child(deviceId)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val hwNode = snapshot.child("hardwareInfo")
                val hardwareInfo = DeviceHardwareInfo(
                    manufacturer = hwNode.child("manufacturer").getValue(String::class.java) ?: "",
                    model = hwNode.child("model").getValue(String::class.java) ?: "",
                    androidVersion = hwNode.child("androidVersion").getValue(String::class.java) ?: "",
                    batteryPercent = hwNode.child("batteryPercent").getValue(Int::class.java) ?: -1,
                    isCharging = hwNode.child("isCharging").getValue(Boolean::class.java) ?: false,
                    networkType = hwNode.child("networkType").getValue(String::class.java) ?: "Unknown",
                    screenOn = hwNode.child("screenOn").getValue(Boolean::class.java) ?: true
                )

                val curNode = snapshot.child("currentActivity")
                val freshness = runCatching {
                    DataFreshness.valueOf(
                        curNode.child("freshness").getValue(String::class.java) ?: "UNAVAILABLE"
                    )
                }.getOrDefault(DataFreshness.UNAVAILABLE)

                val currentActivity = CurrentActivityState(
                    packageName = curNode.child("packageName").getValue(String::class.java),
                    appName = curNode.child("appName").getValue(String::class.java),
                    detectedAtMs = curNode.child("detectedAtMs").getValue(Long::class.java) ?: 0L,
                    freshness = freshness,
                    statusReason = curNode.child("statusReason").getValue(String::class.java)
                        ?: "Waiting for device update"
                )

                val dailyNode = snapshot.child("daily").child(todayKey)
                val todayTotalMs = dailyNode.child("totalForegroundMs").getValue(Long::class.java) ?: 0L
                val dailyApps = dailyNode.child("topApps").children.mapNotNull { appSnap ->
                    AppUsageSummary(
                        packageName = appSnap.child("packageName").getValue(String::class.java) ?: return@mapNotNull null,
                        appName = appSnap.child("appName").getValue(String::class.java) ?: "",
                        totalForegroundMs = appSnap.child("totalForegroundMs").getValue(Long::class.java) ?: 0L,
                        lastTimeUsedMs = appSnap.child("lastTimeUsedMs").getValue(Long::class.java) ?: 0L
                    )
                }

                val sessions = snapshot.child("sessions").children.mapNotNull { sSnap ->
                    sSnap.getValue(UsageSessionEvent::class.java)
                }.sortedByDescending { it.endTimeMs }.take(25)

                val updatedAt = dailyNode.child("updatedAtMs").getValue(Long::class.java)
                    ?: curNode.child("serverUpdatedAtMs").getValue(Long::class.java)
                    ?: 0L

                trySend(
                    RemoteDeviceLiveSnapshot(
                        deviceId = deviceId,
                        ownerUid = ownerUid,
                        deviceName = deviceName,
                        hardwareInfo = hardwareInfo,
                        currentActivity = currentActivity,
                        todayTotalMs = todayTotalMs,
                        dailyApps = dailyApps,
                        recentSessions = sessions,
                        lastSyncAtMs = updatedAt,
                        consentGranted = true
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun performSync(): Result<SyncOutcome> {
        return runCatching {
            if (!usageEngine.hasUsageAccessPermission()) {
                return@runCatching SyncOutcome(0, 0, "Usage Access permission not granted")
            }

            val consentGranted = prefs.consentGrantedFlow.first()
            val sharingPaused = prefs.sharingPausedFlow.first()
            if (!consentGranted || sharingPaused) {
                return@runCatching SyncOutcome(0, 0, "Data sharing is paused or revoked by user")
            }

            val settings = prefs.settingsFlow.first()
            val hasWebBridge = settings.webBridgeUrl.isNotBlank() && settings.webBridgePairCode.isNotBlank()
            val uid = auth?.currentUser?.uid
            val db = firebaseDb
            if ((uid == null || db == null) && !hasWebBridge) {
                return@runCatching SyncOutcome(0, 0, "Connect Web Code or Sign in required")
            }

            val deviceId = prefs.getOrCreateDeviceId()
            val deviceName = prefs.getDeviceName()
            val hardwareInfo = appContext?.let { DeviceInfoCollector.collect(it) } ?: DeviceHardwareInfo()
            val recentSessions = usageEngine.queryRecentSessions(hoursBack = 24)
            val todaySummary = usageEngine.queryTodayUsage()
            val currentActivity = usageEngine.getCurrentForegroundActivity()
            val nowMs = System.currentTimeMillis()

            val entities = recentSessions.map { session ->
                PendingUsageSyncEntity(
                    sessionId = session.sessionId,
                    deviceId = deviceId,
                    packageName = session.packageName,
                    appName = session.appName,
                    startTimeMs = session.startTimeMs,
                    endTimeMs = session.endTimeMs,
                    durationMs = session.durationMs,
                    queuedAtMs = nowMs
                )
            }
            if (entities.isNotEmpty()) {
                dao.insertAllIgnoreDuplicates(entities)
            }

            if (!networkMonitor.isCurrentlyConnected()) {
                val pendingCount = dao.countPending()
                prefs.recordSyncResult(null, "Offline — $pendingCount sessions queued locally")
                return@runCatching SyncOutcome(0, pendingCount, "Device offline; queued locally")
            }

            var syncedCount = 0

            if (uid != null && db != null) {
                val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
                val reportUpdates = hashMapOf<String, Any?>(
                    "/usageReports/$uid/$deviceId/hardwareInfo" to mapOf(
                        "manufacturer" to hardwareInfo.manufacturer,
                        "model" to hardwareInfo.model,
                        "androidVersion" to hardwareInfo.androidVersion,
                        "batteryPercent" to hardwareInfo.batteryPercent,
                        "isCharging" to hardwareInfo.isCharging,
                        "networkType" to hardwareInfo.networkType,
                        "screenOn" to hardwareInfo.screenOn
                    ),
                    "/usageReports/$uid/$deviceId/daily/$todayKey/totalForegroundMs" to
                        todaySummary.sumOf { it.totalForegroundMs },
                    "/usageReports/$uid/$deviceId/daily/$todayKey/topApps" to
                        todaySummary.take(15).map {
                            mapOf(
                                "packageName" to it.packageName,
                                "appName" to it.appName,
                                "totalForegroundMs" to it.totalForegroundMs,
                                "lastTimeUsedMs" to it.lastTimeUsedMs
                            )
                        },
                    "/usageReports/$uid/$deviceId/daily/$todayKey/updatedAtMs" to ServerValue.TIMESTAMP,
                    "/usageReports/$uid/$deviceId/currentActivity" to mapOf(
                        "packageName" to currentActivity.packageName,
                        "appName" to currentActivity.appName,
                        "freshness" to currentActivity.freshness.name,
                        "statusReason" to currentActivity.statusReason,
                        "detectedAtMs" to currentActivity.detectedAtMs,
                        "serverUpdatedAtMs" to ServerValue.TIMESTAMP
                    ),
                    "/devices/$uid/$deviceId/lastSyncAtMs" to ServerValue.TIMESTAMP,
                    "/devices/$uid/$deviceId/online" to true
                )

                val batch = dao.getPendingBatch(limit = 100)
                for (item in batch) {
                    reportUpdates["/usageReports/$uid/$deviceId/sessions/${item.sessionId}"] = mapOf(
                        "sessionId" to item.sessionId,
                        "packageName" to item.packageName,
                        "appName" to item.appName,
                        "startTimeMs" to item.startTimeMs,
                        "endTimeMs" to item.endTimeMs,
                        "durationMs" to item.durationMs
                    )
                }

                db.reference.updateChildren(reportUpdates).await()
                if (batch.isNotEmpty()) {
                    dao.deleteByIds(batch.map { it.sessionId })
                    syncedCount = batch.size
                }
            }

            if (hasWebBridge) {
                PortalBridgeClient.pushSnapshot(
                    baseUrl = settings.webBridgeUrl,
                    pairCode = settings.webBridgePairCode,
                    deviceId = deviceId,
                    deviceName = deviceName,
                    hardwareInfo = hardwareInfo,
                    currentActivity = currentActivity,
                    dailyApps = todaySummary,
                    recentSessions = recentSessions
                ).getOrThrow()
                if (syncedCount == 0) syncedCount = recentSessions.size
            }

            prefs.recordSyncResult(nowMs, null)
            SyncOutcome(
                syncedSessions = syncedCount,
                queuedOffline = dao.countPending()
            )
        }.onFailure { err ->
            prefs.recordSyncResult(null, err.message ?: "Synchronization failed")
        }
    }
}
