package com.mw.liveactivitytracker.ui.screens.analytics

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.mw.liveactivitytracker.data.model.DailyUsageBucket
import com.mw.liveactivitytracker.ui.components.AppUsageBarItem
import com.mw.liveactivitytracker.ui.components.GlassCard
import com.mw.liveactivitytracker.ui.components.UsagePermissionBanner
import com.mw.liveactivitytracker.ui.components.formatDuration
import com.mw.liveactivitytracker.ui.theme.ElectricBlue
import com.mw.liveactivitytracker.ui.theme.LocalMwColors
import com.mw.liveactivitytracker.ui.theme.PrimaryPurple
import com.mw.liveactivitytracker.ui.viewmodel.MainUiState

enum class ReportPeriod { DAILY, WEEKLY, MONTHLY }

@Composable
fun AnalyticsScreen(
    uiState: MainUiState,
    onGrantUsagePermission: () -> Unit
) {
    var period by remember { mutableStateOf(ReportPeriod.DAILY) }

    val reportApps = when (period) {
        ReportPeriod.DAILY -> uiState.todayUsage
        ReportPeriod.WEEKLY -> uiState.weeklyUsage
        ReportPeriod.MONTHLY -> uiState.monthlyUsage
    }
    val totalMs = reportApps.sumOf { it.totalForegroundMs }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Usage Analytics", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Verified reports calculated from UsageStatsManager",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalMwColors.current.textMuted
            )
        }

        if (!uiState.hasUsagePermission) {
            item { UsagePermissionBanner(onGrantClick = onGrantUsagePermission) }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = period == ReportPeriod.DAILY,
                    onClick = { period = ReportPeriod.DAILY },
                    label = { Text("Daily") }
                )
                FilterChip(
                    selected = period == ReportPeriod.WEEKLY,
                    onClick = { period = ReportPeriod.WEEKLY },
                    label = { Text("Weekly") }
                )
                FilterChip(
                    selected = period == ReportPeriod.MONTHLY,
                    onClick = { period = ReportPeriod.MONTHLY },
                    label = { Text("Monthly") }
                )
            }
        }

        item {
            GlassCard {
                Text("Total Screen Usage (${period.name.lowercase().replaceFirstChar { it.uppercase() }})", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (uiState.hasUsagePermission) formatDuration(totalMs) else "--",
                    style = MaterialTheme.typography.displaySmall,
                    color = PrimaryPurple
                )
                Spacer(modifier = Modifier.height(14.dp))
                WeeklyUsageBarChart(buckets = uiState.weeklyBuckets)
            }
        }

        item {
            Text("App-Wise Breakdown (${reportApps.size})", style = MaterialTheme.typography.titleLarge)
        }

        if (reportApps.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "No usage data available for the selected reporting window.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalMwColors.current.textMuted
                    )
                }
            }
        } else {
            val topMax = reportApps.first().totalForegroundMs
            items(reportApps, key = { it.packageName }) { app ->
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
    }
}

@Composable
private fun WeeklyUsageBarChart(buckets: List<DailyUsageBucket>) {
    if (buckets.isEmpty()) {
        Text(
            text = "7-day chart appears once Usage Access permission is granted.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalMwColors.current.textMuted
        )
        return
    }
    val maxVal = buckets.maxOf { it.totalForegroundMs }.coerceAtLeast(1L)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val barWidth = size.width / (buckets.size * 2f)
            val spacing = size.width / buckets.size
            buckets.forEachIndexed { idx, bucket ->
                val ratio = (bucket.totalForegroundMs.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                val barHeight = size.height * ratio
                val left = idx * spacing + (spacing - barWidth) / 2f
                val top = size.height - barHeight
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(ElectricBlue, PrimaryPurple)),
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            buckets.forEach { bucket ->
                Text(
                    text = bucket.dayLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalMwColors.current.textMuted
                )
            }
        }
    }
}
