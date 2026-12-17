package com.mw.liveactivitytracker.data.sync

import com.mw.liveactivitytracker.data.model.AppUsageSummary
import com.mw.liveactivitytracker.data.model.CurrentActivityState
import com.mw.liveactivitytracker.data.model.DeviceHardwareInfo
import com.mw.liveactivitytracker.data.model.UsageSessionEvent
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object PortalBridgeClient {

    fun pushSnapshot(
        baseUrl: String,
        pairCode: String,
        deviceId: String,
        deviceName: String,
        hardwareInfo: DeviceHardwareInfo,
        currentActivity: CurrentActivityState,
        dailyApps: List<AppUsageSummary>,
        recentSessions: List<UsageSessionEvent>
    ): Result<Unit> = runCatching {
        if (baseUrl.isBlank() || pairCode.isBlank()) return@runCatching
        val endpoint = URL("${baseUrl.trimEnd('/')}/api/telemetry/push")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8000
            readTimeout = 8000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }

        val payload = JSONObject().apply {
            put("code", pairCode.trim().uppercase())
            put("deviceId", deviceId)
            put("deviceName", deviceName)
            put("sourceType", "ANDROID_NATIVE")
            put("todayTotalMs", dailyApps.sumOf { it.totalForegroundMs })
            put("deviceDetails", JSONObject().apply {
                put("manufacturer", hardwareInfo.manufacturer)
                put("model", hardwareInfo.model)
                put("os", hardwareInfo.androidVersion)
                put("batteryPercent", hardwareInfo.batteryPercent)
                put("isCharging", hardwareInfo.isCharging)
                put("networkType", hardwareInfo.networkType)
                put("screenOn", hardwareInfo.screenOn)
            })
            put("currentActivity", JSONObject().apply {
                put("packageName", currentActivity.packageName)
                put("appName", currentActivity.appName)
                put("freshness", currentActivity.freshness.name)
                put("statusReason", currentActivity.statusReason)
                put("detectedAtMs", currentActivity.detectedAtMs)
            })
            put("dailyApps", JSONArray().apply {
                dailyApps.take(20).forEach { app ->
                    put(JSONObject().apply {
                        put("packageName", app.packageName)
                        put("appName", app.appName)
                        put("totalForegroundMs", app.totalForegroundMs)
                        put("lastTimeUsedMs", app.lastTimeUsedMs)
                    })
                }
            })
            put("recentSessions", JSONArray().apply {
                recentSessions.take(30).forEach { s ->
                    put(JSONObject().apply {
                        put("sessionId", s.sessionId)
                        put("packageName", s.packageName)
                        put("appName", s.appName)
                        put("startTimeMs", s.startTimeMs)
                        put("endTimeMs", s.endTimeMs)
                        put("durationMs", s.durationMs)
                    })
                }
            })
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(payload.toString())
        }
        val code = conn.responseCode
        conn.disconnect()
        if (code !in 200..299) {
            error("Portal bridge returned HTTP $code")
        }
    }
}
