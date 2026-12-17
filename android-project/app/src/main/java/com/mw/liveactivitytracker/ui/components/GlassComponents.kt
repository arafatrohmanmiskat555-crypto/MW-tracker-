package com.mw.liveactivitytracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mw.liveactivitytracker.data.model.DataFreshness
import com.mw.liveactivitytracker.ui.theme.ElectricBlue
import com.mw.liveactivitytracker.ui.theme.LocalMwColors
import com.mw.liveactivitytracker.ui.theme.PrimaryPurple
import com.mw.liveactivitytracker.ui.theme.SemanticDanger
import com.mw.liveactivitytracker.ui.theme.SemanticSuccess
import com.mw.liveactivitytracker.ui.theme.SemanticWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalMwColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ext.glassSurface,
        border = BorderStroke(1.dp, ext.glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val gradient = Brush.horizontalGradient(
        colors = listOf(PrimaryPurple, ElectricBlue)
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    brush = if (enabled) gradient else Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    ),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FreshnessStatusIndicator(
    freshness: DataFreshness,
    modifier: Modifier = Modifier
) {
    val (label, color) = when (freshness) {
        DataFreshness.LIVE -> "LIVE" to SemanticSuccess
        DataFreshness.DELAYED -> "DELAYED" to SemanticWarning
        DataFreshness.UNAVAILABLE -> "UNAVAILABLE" to SemanticDanger
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PermissionSetupCard(
    hasUsagePermission: Boolean,
    hasNotificationPermission: Boolean,
    hasBatteryExemption: Boolean,
    onGrantUsageClick: () -> Unit,
    onGrantNotificationClick: () -> Unit,
    onGrantBatteryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Text(
            text = "Required Android Permissions",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Allow all 3 permissions below so WhatsApp, YouTube, all apps, and the top Notification Bar stay live.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalMwColors.current.textMuted
        )
        Spacer(modifier = Modifier.height(12.dp))

        PermissionActionRow(
            title = "1. Usage Access (WhatsApp, YouTube, All Apps)",
            subtitle = "Required by Android to read live foreground apps",
            granted = hasUsagePermission,
            buttonLabel = "Allow Usage Access",
            onClick = onGrantUsageClick
        )
        Spacer(modifier = Modifier.height(10.dp))
        PermissionActionRow(
            title = "2. Top Notification Bar Permission",
            subtitle = "Displays live active app status in the top status bar",
            granted = hasNotificationPermission,
            buttonLabel = "Allow Notifications",
            onClick = onGrantNotificationClick
        )
        Spacer(modifier = Modifier.height(10.dp))
        PermissionActionRow(
            title = "3. Unrestricted Background Battery",
            subtitle = "Prevents Android from pausing sync when switching apps",
            granted = hasBatteryExemption,
            buttonLabel = "Allow Background Run",
            onClick = onGrantBatteryClick
        )
    }
}

@Composable
private fun PermissionActionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (granted) SemanticSuccess.copy(alpha = 0.08f) else SemanticWarning.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalMwColors.current.textMuted
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (granted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Granted",
                        tint = SemanticSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Allowed",
                        style = MaterialTheme.typography.labelMedium,
                        color = SemanticSuccess,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (!granted) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
fun UsagePermissionBanner(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = PrimaryPurple,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Usage Access Permission Required",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Android requires explicit Usage Access permission to read genuine foreground app activity via UsageStatsManager. No activity is recorded without your permission.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                GradientPrimaryButton(
                    text = "Open Usage Access Settings",
                    onClick = onGrantClick
                )
            }
        }
    }
}

@Composable
fun StaleDataWarningCard(
    lastSyncMs: Long,
    errorText: String?,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = SemanticWarning,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Synchronization Delayed",
                    style = MaterialTheme.typography.titleMedium,
                    color = SemanticWarning
                )
                Text(
                    text = errorText
                        ?: "Last sync was ${formatRelativeTime(lastSyncMs)}. Background limits or offline state may delay updates.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        GradientPrimaryButton(text = "Sync Now", onClick = onSyncClick)
    }
}

@Composable
fun OsLimitationNotice(modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = ElectricBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Android OS background limits and battery optimization govern UsageStatsManager event updates. Live foreground state is displayed only when directly observable.",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalMwColors.current.textMuted
            )
        }
    }
}

@Composable
fun AppUsageBarItem(
    appName: String,
    packageName: String,
    durationMs: Long,
    maxDurationMs: Long,
    lastUsedMs: Long
) {
    val fraction = if (maxDurationMs > 0L) {
        (durationMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0.03f, 1f)
    } else 0f

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$packageName · Last used ${formatClockTime(lastUsedMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalMwColors.current.textMuted
                )
            }
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = PrimaryPurple,
            trackColor = LocalMwColors.current.subtleSurface
        )
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0m"
    val totalMinutes = ms / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    val seconds = (ms % 60_000L) / 1000L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}

fun formatClockTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Never"
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(epochMs))
}

fun formatDateTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Never synced"
    return SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault()).format(Date(epochMs))
}

fun formatRelativeTime(epochMs: Long): String {
    if (epochMs <= 0L) return "never"
    val diffMin = (System.currentTimeMillis() - epochMs) / 60_000L
    return when {
        diffMin < 1L -> "just now"
        diffMin < 60L -> "${diffMin}m ago"
        else -> "${diffMin / 60L}h ${diffMin % 60L}m ago"
    }
}
