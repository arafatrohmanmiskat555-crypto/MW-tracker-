package com.mw.liveactivitytracker.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mw.liveactivitytracker.BuildConfig
import com.mw.liveactivitytracker.data.model.ThemeMode
import com.mw.liveactivitytracker.ui.components.GlassCard
import com.mw.liveactivitytracker.ui.components.GradientPrimaryButton
import com.mw.liveactivitytracker.ui.components.PermissionSetupCard
import com.mw.liveactivitytracker.ui.theme.LocalMwColors
import com.mw.liveactivitytracker.ui.theme.SemanticDanger
import com.mw.liveactivitytracker.ui.viewmodel.MainUiState

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onOpenProfile: () -> Unit,
    onOpenDevices: () -> Unit,
    onGrantUsagePermission: () -> Unit,
    onGrantNotificationPermission: () -> Unit,
    onGrantBatteryExemption: () -> Unit,
    onTestNotificationBar: () -> Unit,
    onToggleGlobalSharing: (Boolean) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (String) -> Unit,
    onNotificationPrefChange: (Boolean?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onClearCache: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Account, Privacy, Permissions, Theme, Language & Support",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalMwColors.current.textMuted
            )
        }

        // Account & Profile Settings
        item {
            GlassCard {
                Text("Account & Profile Settings", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${uiState.userProfile?.displayName ?: "Account"} · ${uiState.userProfile?.email.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onOpenProfile, modifier = Modifier.weight(1f)) {
                        Text("Edit Profile")
                    }
                    OutlinedButton(onClick = onOpenDevices, modifier = Modifier.weight(1f)) {
                        Text("Manage Devices")
                    }
                }
            }
        }

        // Privacy Settings
        item {
            GlassCard {
                Text("Privacy Settings", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsToggleRow(
                    title = "Pause All Activity Sharing",
                    subtitle = "Stops background uploads and marks current sharing paused",
                    checked = uiState.userProfile?.sharingPausedGlobal ?: false,
                    onCheckedChange = onToggleGlobalSharing
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear Local Offline Queue")
                }
            }
        }

        // Permission Settings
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

        item {
            GlassCard {
                Text("Live Notification Bar Control", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Display or refresh the pinned live app monitor in your phone's top status bar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                GradientPrimaryButton(
                    text = "Show Live Status in Notification Bar",
                    onClick = onTestNotificationBar
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Android App Info & Permissions (${if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS.substringAfterLast('.') else "App Info"})")
                }
            }
        }

        // Notification Settings
        item {
            GlassCard {
                Text("Notification Settings", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsToggleRow(
                    title = "Device Linked Alerts",
                    subtitle = "Notify when a device pairs or requests consent",
                    checked = uiState.settings.deviceLinkAlertsEnabled,
                    onCheckedChange = { onNotificationPrefChange(null, it, null, null, null) }
                )
                SettingsToggleRow(
                    title = "Synchronization Alerts",
                    subtitle = "Notify after background sync completion",
                    checked = uiState.settings.syncAlertsEnabled,
                    onCheckedChange = { onNotificationPrefChange(null, null, it, null, null) }
                )
                SettingsToggleRow(
                    title = "Permission Status Alerts",
                    subtitle = "Notify if Usage Access is disabled",
                    checked = uiState.settings.permissionAlertsEnabled,
                    onCheckedChange = { onNotificationPrefChange(null, null, null, it, null) }
                )
                SettingsToggleRow(
                    title = "Sharing Revoked Alerts",
                    subtitle = "Immediate alert when sharing consent is revoked",
                    checked = uiState.settings.revocationAlertsEnabled,
                    onCheckedChange = { onNotificationPrefChange(null, null, null, null, it) }
                )
            }
        }

        // Theme Settings
        item {
            GlassCard {
                Text("Theme Settings", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        }

        // Language Settings
        item {
            GlassCard {
                Text("Language Settings", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en" to "English", "bn" to "বাংলা", "es" to "Español").forEach { (tag, label) ->
                        FilterChip(
                            selected = uiState.settings.languageTag == tag,
                            onClick = { onLanguageChange(tag) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // About & Help
        item {
            GlassCard {
                Text("About Application & Support", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "MW Live Activity Tracker v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "REAL ACTIVITY. REAL DATA. LIVE INSIGHTS.",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalMwColors.current.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Help & Support: Ensure Battery Optimization is set to Unrestricted for reliable WorkManager synchronization and verify Usage Access permission is active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
            }
        }

        item {
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                Text("Secure Logout", color = SemanticDanger)
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LocalMwColors.current.textMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
