package com.mw.liveactivitytracker.data.local

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mw.liveactivitytracker.data.model.AppSettingsState
import com.mw.liveactivitytracker.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mw_tracker_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val CONSENT_GRANTED = booleanPreferencesKey("consent_granted")
        val SHARING_PAUSED_GLOBAL = booleanPreferencesKey("sharing_paused_global")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DEVICE_LINK_ALERTS = booleanPreferencesKey("device_link_alerts")
        val SYNC_ALERTS = booleanPreferencesKey("sync_alerts")
        val PERMISSION_ALERTS = booleanPreferencesKey("permission_alerts")
        val REVOCATION_ALERTS = booleanPreferencesKey("revocation_alerts")
        val SYNC_INTERVAL_MIN = intPreferencesKey("sync_interval_min")
        val LAST_SUCCESSFUL_SYNC_MS = longPreferencesKey("last_successful_sync_ms")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
        val WEB_BRIDGE_URL = stringPreferencesKey("web_bridge_url")
        val WEB_BRIDGE_PAIR_CODE = stringPreferencesKey("web_bridge_pair_code")
    }

    val settingsFlow: Flow<AppSettingsState> = context.dataStore.data.map { prefs ->
        AppSettingsState(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            languageTag = prefs[Keys.LANGUAGE_TAG] ?: "en",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            deviceLinkAlertsEnabled = prefs[Keys.DEVICE_LINK_ALERTS] ?: true,
            syncAlertsEnabled = prefs[Keys.SYNC_ALERTS] ?: false,
            permissionAlertsEnabled = prefs[Keys.PERMISSION_ALERTS] ?: true,
            revocationAlertsEnabled = prefs[Keys.REVOCATION_ALERTS] ?: true,
            syncIntervalMinutes = prefs[Keys.SYNC_INTERVAL_MIN] ?: 15,
            lastSuccessfulSyncMs = prefs[Keys.LAST_SUCCESSFUL_SYNC_MS] ?: 0L,
            lastSyncError = prefs[Keys.LAST_SYNC_ERROR],
            webBridgeUrl = prefs[Keys.WEB_BRIDGE_URL] ?: "",
            webBridgePairCode = prefs[Keys.WEB_BRIDGE_PAIR_CODE] ?: ""
        )
    }

    val consentGrantedFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.CONSENT_GRANTED] ?: false }
    val sharingPausedFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHARING_PAUSED_GLOBAL] ?: false }
    val deviceNameFlow: Flow<String> = context.dataStore.data.map {
        it[Keys.DEVICE_NAME] ?: "${Build.MANUFACTURER} ${Build.MODEL}".trim()
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.dataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.dataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun getDeviceName(): String = deviceNameFlow.first()

    suspend fun setDeviceName(name: String) {
        context.dataStore.edit { it[Keys.DEVICE_NAME] = name.trim() }
    }

    suspend fun setConsentGranted(granted: Boolean) {
        context.dataStore.edit { it[Keys.CONSENT_GRANTED] = granted }
    }

    suspend fun setSharingPausedGlobal(paused: Boolean) {
        context.dataStore.edit { it[Keys.SHARING_PAUSED_GLOBAL] = paused }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguageTag(tag: String) {
        context.dataStore.edit { it[Keys.LANGUAGE_TAG] = tag }
    }

    suspend fun setWebBridgeConfig(url: String, pairCode: String) {
        context.dataStore.edit {
            it[Keys.WEB_BRIDGE_URL] = url.trim().trimEnd('/')
            it[Keys.WEB_BRIDGE_PAIR_CODE] = pairCode.trim().uppercase()
        }
    }

    suspend fun updateNotificationPreferences(
        masterEnabled: Boolean? = null,
        deviceLink: Boolean? = null,
        sync: Boolean? = null,
        permission: Boolean? = null,
        revocation: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            masterEnabled?.let { prefs[Keys.NOTIFICATIONS_ENABLED] = it }
            deviceLink?.let { prefs[Keys.DEVICE_LINK_ALERTS] = it }
            sync?.let { prefs[Keys.SYNC_ALERTS] = it }
            permission?.let { prefs[Keys.PERMISSION_ALERTS] = it }
            revocation?.let { prefs[Keys.REVOCATION_ALERTS] = it }
        }
    }

    suspend fun recordSyncResult(successTimestampMs: Long?, errorMessage: String?) {
        context.dataStore.edit { prefs ->
            if (successTimestampMs != null) {
                prefs[Keys.LAST_SUCCESSFUL_SYNC_MS] = successTimestampMs
                prefs.remove(Keys.LAST_SYNC_ERROR)
            } else if (errorMessage != null) {
                prefs[Keys.LAST_SYNC_ERROR] = errorMessage
            }
        }
    }

    suspend fun clearSessionData() {
        context.dataStore.edit { prefs ->
            prefs[Keys.CONSENT_GRANTED] = false
            prefs.remove(Keys.LAST_SUCCESSFUL_SYNC_MS)
            prefs.remove(Keys.LAST_SYNC_ERROR)
        }
    }
}
