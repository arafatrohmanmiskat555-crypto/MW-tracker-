package com.mw.liveactivitytracker.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mw.liveactivitytracker.data.model.LinkedDevice
import com.mw.liveactivitytracker.ui.components.AppUsageBarItem
import com.mw.liveactivitytracker.ui.components.FreshnessStatusIndicator
import com.mw.liveactivitytracker.ui.components.GlassCard
import com.mw.liveactivitytracker.ui.components.PermissionSetupCard
import com.mw.liveactivitytracker.ui.components.formatClockTime
import com.mw.liveactivitytracker.ui.components.formatDateTime
import com.mw.liveactivitytracker.ui.components.formatDuration
import com.mw.liveactivitytracker.ui.theme.ElectricBlue
import com.mw.liveactivitytracker.ui.theme.LocalMwColors
import com.mw.liveactivitytracker.ui.theme.PrimaryPurple
import com.mw.liveactivitytracker.ui.viewmodel.MainUiState

@Composable
fun HomeDashboardScreen(
    uiState: MainUiState,
    onSelectDevice: (LinkedDevice) -> Unit,
    onRefreshAndSync: () -> Unit,
    onGrantUsagePermission: () -> Unit,
    onGrantNotificationPermission: () -> Unit,
    onGrantBatteryExemption: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val isViewingRemote = uiState.selectedDeviceId.isNotBlank() &&
        uiState.selectedDeviceId != uiState.currentDeviceId &&
        uiState.remoteSnapshot != null

    val hw = if (isViewingRemote) uiState.remoteSnapshot!!.hardwareInfo else uiState.localHardwareInfo
    val currentActivity = if (isViewingRemote) uiState.remoteSnapshot!!.currentActivity else uiState.currentActivity
    val dailyApps = if (isViewingRemote) uiState.remoteSnapshot!!.dailyApps else uiState.todayUsage
    val recentSessions = if (isViewingRemote) uiState.remoteSnapshot!!.recentSessions else uiState.recentSessions
    val lastSyncMs = if (isViewingRemote) uiState.remoteSnapshot!!.lastSyncAtMs else uiState.settings.lastSuccessfulSyncMs
    val todayTotalMs = dailyApps.sumOf { it.totalForegroundMs }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Phone Monitor", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Last update: ${formatDateTime(lastSyncMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalMwColors.current.textMuted
                    )
                }
                Row {
                    IconButton(onClick = onRefreshAndSync) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Sync now")
                    }
                    IconButton(onClick = onOpenProfile) {
                        Icon(Icons.Outlined.Person, contentDescription = "Profile")
                    }
                }
            }
        }

        if (uiState.linkedDevices.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.linkedDevices.forEach { device ->
                        val label = if (device.deviceId == uiState.currentDeviceId) {
                            "${device.deviceName} (This Phone)"
                        } else {
                            device.deviceName
                        }
                        FilterChip(
                            selected = device.deviceId == uiState.selectedDeviceId,
                            onClick = { onSelectDevice(device) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        if (!isViewingRemote && !uiState.allRequiredPermissionsGranted) {
            item {
                PermissionSetupCard(
                    hasUsagePermission = uiState.hasUsagePermission,
                    hasNotificationPermission = uiState.hasNotificationPermission,
                    hasBatteryExemption = uiState.hasBatteryExemption,
                    onGrantUsageClick = onGrantUsagePermission,
                    onGrantNotificationClick = onGrantNotificationPermission,
                    onGrantBatteryClick = onGrantBatteryExemption
                )
            }
        }

        // Phone Hardware & Live Details
        item {
            GlassCard {
                Text("Connected Phone Details", style = MaterialTheme.typography.titleMedium, color = LocalMwColors.current.textMuted)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${hw.manufacturer} ${hw.model}".trim().ifBlank { "Android Phone" },
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(4.dp))
                val batteryLabel = if (hw.batteryPercent >= 0) {
                    "${hw.batteryPercent}%${if (hw.isCharging) " (Charging)" else ""}"
                } else "--"
                Text(
                    text = "${hw.androidVersion.ifBlank { "Android" }} · Battery $batteryLabel · ${hw.networkType} · Screen ${if (hw.screenOn) "On" else "Off"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
            }
        }

        // Currently Active App
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Currently Using", style = MaterialTheme.typography.titleMedium, color = LocalMwColors.current.textMuted)
                    FreshnessStatusIndicator(freshness = currentActivity.freshness)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = currentActivity.appName ?: "No Active App Detected",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${currentActivity.statusReason} · ${formatClockTime(currentActivity.detectedAtMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
            }
        }

        // Today Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(modifier = Modifier.weight(1f)) {
                    Text("Today's Total", style = MaterialTheme.typography.labelMedium, color = LocalMwColors.current.textMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(formatDuration(todayTotalMs), style = MaterialTheme.typography.headlineMedium, color = ElectricBlue)
                }
                GlassCard(modifier = Modifier.weight(1f)) {
                    Text("Most Used", style = MaterialTheme.typography.labelMedium, color = LocalMwColors.current.textMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = dailyApps.firstOrNull()?.appName ?: "--",
                        style = MaterialTheme.typography.titleLarge,
                        color = PrimaryPurple
                    )
                }
            }
        }

        item { Text("Daily Apps Used", style = MaterialTheme.typography.titleLarge) }

        if (dailyApps.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "No daily app usage reported yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalMwColors.current.textMuted
                    )
                }
            }
        } else {
            val topMax = dailyApps.first().totalForegroundMs
            items(dailyApps.take(10), key = { it.packageName }) { app ->
                GlassCard {
                    AppUsageBarItem(
                        appName = app.appName,
                        packageName = app.packageName,
                        durationMs = app.totalForegroundMs,
                        maxDurationMs = topMax,
                        lastUsedMs = app.lastTimeUsedMs
                    )
                }
            }
        }

        item { Text("Recent App History", style = MaterialTheme.typography.titleLarge) }

        if (recentSessions.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "No recent app sessions available.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalMwColors.current.textMuted
                    )
                }
            }
        } else {
            items(recentSessions.take(15), key = { it.sessionId }) { session ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.appName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Last used ${formatClockTime(session.endTimeMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = LocalMwColors.current.textMuted
                            )
                        }
                        Text(
                            text = formatDuration(session.durationMs),
                            style = MaterialTheme.typography.titleMedium,
                            color = PrimaryPurple
                        )
                    }
                }
            }
        }
    }
}
