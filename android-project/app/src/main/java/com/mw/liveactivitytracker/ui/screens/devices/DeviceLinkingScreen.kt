package com.mw.liveactivitytracker.ui.screens.devices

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mw.liveactivitytracker.data.model.DeviceSyncStatus
import com.mw.liveactivitytracker.data.model.LinkedDevice
import com.mw.liveactivitytracker.ui.components.GlassCard
import com.mw.liveactivitytracker.ui.components.GradientPrimaryButton
import com.mw.liveactivitytracker.ui.components.formatDateTime
import com.mw.liveactivitytracker.ui.theme.LocalMwColors
import com.mw.liveactivitytracker.ui.theme.PrimaryPurple
import com.mw.liveactivitytracker.ui.theme.SemanticDanger
import com.mw.liveactivitytracker.ui.theme.SemanticSuccess
import com.mw.liveactivitytracker.ui.theme.SemanticWarning
import com.mw.liveactivitytracker.ui.viewmodel.MainUiState

@Composable
fun DeviceLinkingScreen(
    uiState: MainUiState,
    onGenerateCode: () -> Unit,
    onLookupCode: (String) -> Unit,
    onConfirmMutualConsent: (String) -> Unit,
    onDismissLookup: () -> Unit,
    onRenameDevice: (String, String) -> Unit,
    onToggleConsent: (LinkedDevice, Boolean) -> Unit,
    onUnlinkDevice: (String) -> Unit,
    onSaveWebBridge: (String, String) -> Unit
) {
    var pairingInput by remember { mutableStateOf("") }
    var bridgeUrlInput by remember(uiState.settings.webBridgeUrl) {
        mutableStateOf(uiState.settings.webBridgeUrl)
    }
    var bridgeCodeInput by remember(uiState.settings.webBridgePairCode) {
        mutableStateOf(uiState.settings.webBridgePairCode)
    }
    var renameTarget by remember { mutableStateOf<LinkedDevice?>(null) }
    var renameText by remember { mutableStateOf("") }
    var unlinkTarget by remember { mutableStateOf<LinkedDevice?>(null) }

    val now = System.currentTimeMillis()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Device Linking & Consent", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Every device owner must explicitly authorize sharing and can revoke access at any time.",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalMwColors.current.textMuted
            )
        }

        item {
            GlassCard {
                Text("Generate Pairing Code", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Share this 6-character temporary code with your secondary Android device to request mutual-consent linking.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
                uiState.activePairingCode?.let { code ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = code.code.chunked(1).joinToString(" "),
                        style = MaterialTheme.typography.displaySmall,
                        color = PrimaryPurple,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Expires at ${formatDateTime(code.expiresAtMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalMwColors.current.textMuted
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                GradientPrimaryButton(
                    text = "Generate Secure Code",
                    onClick = onGenerateCode
                )
            }
        }

        item {
            GlassCard {
                Text("Join with Pairing Code", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pairingInput,
                    onValueChange = { pairingInput = it.uppercase().take(6) },
                    label = { Text("6-Character Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { onLookupCode(pairingInput) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Verify Code & Review Consent")
                }
            }
        }

        item {
            GlassCard {
                Text("Connect to Web Viewer (PWA)", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter the published Web App URL and 6-digit code to view this phone's live activity on any browser or installed shortcut.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalMwColors.current.textMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = bridgeUrlInput,
                    onValueChange = { bridgeUrlInput = it },
                    label = { Text("Web App URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = bridgeCodeInput,
                    onValueChange = { bridgeCodeInput = it.uppercase().take(6) },
                    label = { Text("6-Character Web Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                GradientPrimaryButton(
                    text = "Save & Connect to Web",
                    onClick = { onSaveWebBridge(bridgeUrlInput, bridgeCodeInput) }
                )
            }
        }

        item {
            Text("Linked Devices (${uiState.linkedDevices.size})", style = MaterialTheme.typography.titleLarge)
        }

        items(uiState.linkedDevices, key = { it.deviceId }) { device ->
            val status = device.resolveStatus(now)
            val statusColor = when (status) {
                DeviceSyncStatus.ONLINE -> SemanticSuccess
                DeviceSyncStatus.STALE -> SemanticWarning
                DeviceSyncStatus.OFFLINE, DeviceSyncStatus.REVOKED -> SemanticDanger
            }
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (device.deviceId == uiState.currentDeviceId) {
                                "${device.deviceName} (This Device)"
                            } else device.deviceName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${device.model} · ${device.androidVersion}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalMwColors.current.textMuted
                        )
                        Text(
                            text = "Status: ${status.name} · Last sync: ${formatDateTime(device.lastSyncAtMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor
                        )
                    }
                    Row {
                        IconButton(onClick = {
                            renameTarget = device
                            renameText = device.deviceName
                        }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Rename device")
                        }
                        IconButton(onClick = { unlinkTarget = device }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Unlink device", tint = SemanticDanger)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (device.consentGranted) "Sharing Authorized" else "Sharing Revoked",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = device.consentGranted,
                        onCheckedChange = { onToggleConsent(device, it) }
                    )
                }
            }
        }
    }

    uiState.lookedUpPairingCode?.let { record ->
        AlertDialog(
            onDismissRequest = onDismissLookup,
            title = { Text("Authorize Device Linking?") },
            text = {
                Text(
                    "Device \"${record.initiatorDeviceName}\" (${record.initiatorEmail}) is requesting to link with this Android device. By confirming, you explicitly authorize sharing genuine app usage statistics from this device. You can revoke permission at any time."
                )
            },
            confirmButton = {
                TextButton(onClick = { onConfirmMutualConsent(record.code) }) {
                    Text("Authorize & Link")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissLookup) {
                    Text("Decline")
                }
            }
        )
    }

    renameTarget?.let { device ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Device") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Device Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameDevice(device.deviceId, renameText)
                    renameTarget = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    unlinkTarget?.let { device ->
        AlertDialog(
            onDismissRequest = { unlinkTarget = null },
            title = { Text("Unlink Device") },
            text = { Text("Remove ${device.deviceName} and delete its synced usage reports from your account?") },
            confirmButton = {
                TextButton(onClick = {
                    onUnlinkDevice(device.deviceId)
                    unlinkTarget = null
                }) {
                    Text("Unlink", color = SemanticDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { unlinkTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
