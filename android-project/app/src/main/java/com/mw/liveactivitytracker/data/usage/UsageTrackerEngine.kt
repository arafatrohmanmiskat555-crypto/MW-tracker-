package com.mw.liveactivitytracker.data.usage

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mw.liveactivitytracker.data.model.AppUsageSummary
import com.mw.liveactivitytracker.data.model.CurrentActivityState
import com.mw.liveactivitytracker.data.model.DailyUsageBucket
import com.mw.liveactivitytracker.data.model.DataFreshness
import com.mw.liveactivitytracker.data.model.UsageSessionEvent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Genuine Android UsageStatsManager reader + Permission checker.
 * Supports Android 8–15 (API 26–35) with proper 4-hour event lookback,
 * multi-activity tracking inside apps like WhatsApp/YouTube, and real screen-state checks.
 */
class UsageTrackerEngine(private val context: Context) {

    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private val packageManager: PackageManager = context.packageManager

    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationPermission(): Boolean {
        val osEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            osEnabled && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            osEnabled
        }
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return true
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun buildUsageAccessSettingsIntent(): Intent {
        val specific = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (specific.resolveActivity(packageManager) != null) {
            return specific
        }
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildNotificationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @SuppressLint("BatteryLife")
    fun buildBatteryOptimizationIntent(): Intent {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (direct.resolveActivity(packageManager) != null) {
            return direct
        }
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Queries UsageEvents across the last 4 hours so long-running sessions (e.g. watching YouTube
     * or chatting in WhatsApp for 30+ minutes) remain accurately detected as LIVE.
     */
    fun getCurrentForegroundActivity(): CurrentActivityState {
        val now = System.currentTimeMillis()
        if (!hasUsageAccessPermission()) {
            return CurrentActivityState(
                detectedAtMs = now,
                freshness = DataFreshness.UNAVAILABLE,
                statusReason = "Usage Access permission is not granted"
            )
        }
        val manager = usageStatsManager ?: return CurrentActivityState(
            detectedAtMs = now,
            freshness = DataFreshness.UNAVAILABLE,
            statusReason = "UsageStatsManager unavailable on this device"
        )

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isScreenOn = powerManager?.isInteractive ?: true

        val windowStart = now - 4 * 60 * 60 * 1000L
        val events = manager.queryEvents(windowStart, now)
        val event = UsageEvents.Event()

        val activeActivities = mutableMapOf<String, Int>()
        var currentActivePkg: String? = null
        var currentActiveTime = 0L
        var lastKnownPkg: String? = null
        var lastKnownTime = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (isSystemNoisePackage(pkg)) continue

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    activeActivities[pkg] = (activeActivities[pkg] ?: 0) + 1
                    currentActivePkg = pkg
                    currentActiveTime = event.timeStamp
                    lastKnownPkg = pkg
                    lastKnownTime = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val remaining = (activeActivities[pkg] ?: 0) - 1
                    if (remaining <= 0) {
                        activeActivities.remove(pkg)
                        if (currentActivePkg == pkg) {
                            currentActivePkg = activeActivities.keys.lastOrNull()
                        }
                    } else {
                        activeActivities[pkg] = remaining
                    }
                }
            }
        }

        val resolvedPkg = currentActivePkg ?: lastKnownPkg
        val resolvedLabel = resolvedPkg?.let { resolveAppLabel(it) }

        return when {
            !isScreenOn && resolvedPkg != null -> {
                CurrentActivityState(
                    packageName = resolvedPkg,
                    appName = resolvedLabel,
                    detectedAtMs = lastKnownTime,
                    freshness = DataFreshness.DELAYED,
                    statusReason = "Screen is off · Last used app: $resolvedLabel"
                )
            }
            currentActivePkg != null -> {
                CurrentActivityState(
                    packageName = currentActivePkg,
                    appName = resolveAppLabel(currentActivePkg),
                    detectedAtMs = currentActiveTime,
                    freshness = DataFreshness.LIVE,
                    statusReason = "Active foreground app detected via UsageEvents"
                )
            }
            lastKnownPkg != null -> {
                CurrentActivityState(
                    packageName = lastKnownPkg,
                    appName = resolvedLabel,
                    detectedAtMs = lastKnownTime,
                    freshness = DataFreshness.DELAYED,
                    statusReason = "Launcher/Home or idle · Last app: $resolvedLabel"
                )
            }
            else -> {
                CurrentActivityState(
                    detectedAtMs = now,
                    freshness = DataFreshness.UNAVAILABLE,
                    statusReason = "No foreground app events recorded by Android OS yet"
                )
            }
        }
    }

    fun queryTodayUsage(): List<AppUsageSummary> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return queryAggregatedUsage(
            interval = UsageStatsManager.INTERVAL_DAILY,
            startMs = cal.timeInMillis,
            endMs = System.currentTimeMillis()
        )
    }

    fun queryWeeklyUsage(): List<AppUsageSummary> {
        val endMs = System.currentTimeMillis()
        val startMs = endMs - 7L * 24L * 60L * 60L * 1000L
        return queryAggregatedUsage(
            interval = UsageStatsManager.INTERVAL_WEEKLY,
            startMs = startMs,
            endMs = endMs
        )
    }

    fun queryMonthlyUsage(): List<AppUsageSummary> {
        val endMs = System.currentTimeMillis()
        val startMs = endMs - 30L * 24L * 60L * 60L * 1000L
        return queryAggregatedUsage(
            interval = UsageStatsManager.INTERVAL_MONTHLY,
            startMs = startMs,
            endMs = endMs
        )
    }

    fun queryDailyBuckets(days: Int = 7): List<DailyUsageBucket> {
        if (!hasUsageAccessPermission() || usageStatsManager == null) return emptyList()
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val buckets = mutableListOf<DailyUsageBucket>()

        for (offset in (days - 1) downTo 0) {
            val startCal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startMs = startCal.timeInMillis
            val endMs = if (offset == 0) {
                System.currentTimeMillis()
            } else {
                startMs + 24L * 60L * 60L * 1000L - 1L
            }

            val dayTotal = queryAggregatedUsage(
                interval = UsageStatsManager.INTERVAL_DAILY,
                startMs = startMs,
                endMs = endMs
            ).sumOf { it.totalForegroundMs }

            buckets.add(
                DailyUsageBucket(
                    dayLabel = dayFormat.format(Date(startMs)),
                    dateEpochMs = startMs,
                    totalForegroundMs = dayTotal
                )
            )
        }
        return buckets
    }

    fun queryRecentSessions(hoursBack: Int = 24): List<UsageSessionEvent> {
        if (!hasUsageAccessPermission()) return emptyList()
        val manager = usageStatsManager ?: return emptyList()

        val endMs = System.currentTimeMillis()
        val startMs = endMs - hoursBack * 60L * 60L * 1000L
        val events = manager.queryEvents(startMs, endMs)
        val event = UsageEvents.Event()

        val openSessions = mutableMapOf<String, Long>()
        val completed = mutableListOf<UsageSessionEvent>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (isSystemNoisePackage(pkg)) continue

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!openSessions.containsKey(pkg)) {
                        openSessions[pkg] = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED -> {
                    val start = openSessions.remove(pkg)
                    if (start != null && event.timeStamp > start) {
                        val duration = event.timeStamp - start
                        if (duration >= 1000L) {
                            completed.add(
                                UsageSessionEvent(
                                    sessionId = "${pkg.replace('.', '_')}_$start",
                                    packageName = pkg,
                                    appName = resolveAppLabel(pkg),
                                    startTimeMs = start,
                                    endTimeMs = event.timeStamp,
                                    durationMs = duration
                                )
                            )
                        }
                    }
                }
            }
        }
        return completed.sortedByDescending { it.endTimeMs }
    }

    private fun queryAggregatedUsage(
        interval: Int,
        startMs: Long,
        endMs: Long
    ): List<AppUsageSummary> {
        if (!hasUsageAccessPermission()) return emptyList()
        val manager = usageStatsManager ?: return emptyList()

        val rawStats = manager.queryUsageStats(interval, startMs, endMs) ?: return emptyList()
        val merged = mutableMapOf<String, AppUsageSummary>()

        for (stat in rawStats) {
            val fgMs = stat.totalTimeInForeground
            if (fgMs <= 0L) continue
            val pkg = stat.packageName
            if (!isUserFacingPackage(pkg)) continue

            val existing = merged[pkg]
            if (existing == null) {
                merged[pkg] = AppUsageSummary(
                    packageName = pkg,
                    appName = resolveAppLabel(pkg),
                    totalForegroundMs = fgMs,
                    lastTimeUsedMs = stat.lastTimeUsed,
                    launchCount = 1
                )
            } else {
                merged[pkg] = existing.copy(
                    totalForegroundMs = existing.totalForegroundMs + fgMs,
                    lastTimeUsedMs = maxOf(existing.lastTimeUsedMs, stat.lastTimeUsed),
                    launchCount = existing.launchCount + 1
                )
            }
        }

        return merged.values.sortedByDescending { it.totalForegroundMs }
    }

    private fun isSystemNoisePackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("launcher", ignoreCase = true) ||
            pkg == "com.google.android.inputmethod.latin"
    }

    private fun isUserFacingPackage(packageName: String): Boolean {
        if (isSystemNoisePackage(packageName)) return false
        if (packageManager.getLaunchIntentForPackage(packageName) != null) return true
        return try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0 ||
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun resolveAppLabel(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
