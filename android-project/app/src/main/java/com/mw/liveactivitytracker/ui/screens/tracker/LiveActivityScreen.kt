package com.mw.liveactivitytracker.ui.screens.tracker

import androidx.compose.foundation.background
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mw.liveactivitytracker.ui.components.AppUsageBarItem
import com.mw.liveactivitytracker.ui.components.FreshnessStatusIndicator
import com.mw.liveactivitytracker.ui.components.GlassCard
import com.mw.liveactivitytracker.ui.components.GradientPrimaryButton
import com.mw.liveactivitytracker.ui.components.OsLimitationNotice
import com.mw.liveactivitytracker.ui.components.UsagePermissionBanner
import com.mw.liveactivitytracker.ui.components.formatClockTime
import com.mw.liveactivitytracker.ui.components.formatDuration
import com.mw.liveactivitytracker.ui.theme.LocalMwColors
import com.mw.liveactivitytracker.ui.viewmodel.MainUiState

@Composable
fun LiveActivityScreen(
    uiState: MainUiState,
    onGrantUsagePermission: () -> Unit,
    onSyncNow: () -> Unit
) {
    var showWeekly by remember { mutableStateOf(false) }
    val activeList = if (showWeekly) uiState.weeklyUsage else uiState.todayUsage

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Live Activity Tracking", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Powered by Android UsageStatsManager & UsageEvents",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalMwColors.current.textMuted
            )
        }

        if (!uiState.hasUsagePermission) {
            item { UsagePermissionBanner(onGrantClick = onGrantUsagePermission) }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Current Foreground Activity", style = MaterialTheme.typography.titleLarge)
                    FreshnessStatusIndicator(freshness = uiState.currentActivity.freshness)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.currentActivity.appName ?: "Unavailable",
                    style = MaterialTheme.typography.headlineMedium
                )
                uiState.currentActivity.packageName?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = LocalMwColors.current.textMuted)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${uiState.currentActivity.statusReason} · Observed ${formatClockTime(uiState.currentActivity.detectedAtMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                GradientPrimaryButton(
                    text = if (uiState.isSyncing) "Synchronizing..." else "Refresh & Sync Now",
                    enabled = !uiState.isSyncing,
                    onClick = onSyncNow
                )
            }
        }

        item { OsLimitationNotice() }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !showWeekly,
                    onClick = { showWeekly = false },
                    label = { Text("Today (${uiState.todayUsage.size})") }
                )
                FilterChip(
                    selected = showWeekly,
                    onClick = { showWeekly = true },
                    label = { Text("Weekly (${uiState.weeklyUsage.size})") }
                )
            }
        }

        if (activeList.isNotEmpty()) {
            val maxDur = activeList.first().totalForegroundMs
            items(activeList, key = { it.packageName }) { app ->
                GlassCard {
                    AppUsageBarItem(
                        appName = app.appName,
                        packageName = app.packageName,
                        durationMs = app.totalForegroundMs,
                        maxDurationMs = maxDur,
                        lastUsedMs = app.lastTimeUsedMs
                    )
                }
            }
        }

        item {
            Text("Recent Usage Sessions (24h)", style = MaterialTheme.typography.titleLarge)
        }

        if (uiState.recentSessions.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "No completed foreground sessions detected in the past 24 hours.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalMwColors.current.textMuted
                    )
                }
            }
        } else {
            items(uiState.recentSessions.take(20), key = { it.sessionId }) { session ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.appName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${formatClockTime(session.startTimeMs)} – ${formatClockTime(session.endTimeMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = LocalMwColors.current.textMuted
                            )
                        }
                        Text(
                            text = formatDuration(session.durationMs),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
