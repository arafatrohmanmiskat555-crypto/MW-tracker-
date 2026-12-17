package com.mw.liveactivitytracker.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mw.liveactivitytracker.data.fcm.NotificationHelper
import com.mw.liveactivitytracker.data.firebase.AuthRepository
import com.mw.liveactivitytracker.data.firebase.DeviceLinkingRepository
import com.mw.liveactivitytracker.data.local.AppDatabase
import com.mw.liveactivitytracker.data.local.PreferencesManager
import com.mw.liveactivitytracker.data.model.AppSettingsState
import com.mw.liveactivitytracker.data.model.AppUsageSummary
import com.mw.liveactivitytracker.data.model.CurrentActivityState
import com.mw.liveactivitytracker.data.model.DailyUsageBucket
import com.mw.liveactivitytracker.data.model.DeviceHardwareInfo
import com.mw.liveactivitytracker.data.model.LinkedDevice
import com.mw.liveactivitytracker.data.model.PairingCodeRecord
import com.mw.liveactivitytracker.data.model.RemoteDeviceLiveSnapshot
import com.mw.liveactivitytracker.data.model.ThemeMode
import com.mw.liveactivitytracker.data.model.UsageSessionEvent
import com.mw.liveactivitytracker.data.model.UserProfile
import com.mw.liveactivitytracker.data.sync.LiveMonitorForegroundService
import com.mw.liveactivitytracker.data.sync.NetworkMonitor
import com.mw.liveactivitytracker.data.sync.SyncRepository
import com.mw.liveactivitytracker.data.sync.UsageSyncWorker
import com.mw.liveactivitytracker.data.usage.DeviceInfoCollector
import com.mw.liveactivitytracker.data.usage.UsageTrackerEngine
import com.mw.liveactivitytracker.ui.components.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val isAuthInitialized: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isEmailVerified: Boolean = false,
    val userProfile: UserProfile? = null,
    val authBusy: Boolean = false,
    val authMessage: String? = null,
    val authError: String? = null,

    val hasUsagePermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val hasBatteryExemption: Boolean = false,
    val isQuickCodeMode: Boolean = false,
    val isNetworkOnline: Boolean = true,
    val isFirebaseConnected: Boolean = false,
    val localHardwareInfo: DeviceHardwareInfo = DeviceHardwareInfo(),
    val currentActivity: CurrentActivityState = CurrentActivityState(),
    val todayUsage: List<AppUsageSummary> = emptyList(),
    val weeklyUsage: List<AppUsageSummary> = emptyList(),
    val monthlyUsage: List<AppUsageSummary> = emptyList(),
    val weeklyBuckets: List<DailyUsageBucket> = emptyList(),
    val recentSessions: List<UsageSessionEvent> = emptyList(),
    val linkedDevices: List<LinkedDevice> = emptyList(),
    val currentDeviceId: String = "",
    val selectedDeviceId: String = "",
    val remoteSnapshot: RemoteDeviceLiveSnapshot? = null,
    val activePairingCode: PairingCodeRecord? = null,
    val lookedUpPairingCode: PairingCodeRecord? = null,
    val isSyncing: Boolean = false,
    val liveNotificationBarEnabled: Boolean = true,
    val statusBannerMessage: String? = null,
    val settings: AppSettingsState = AppSettingsState()
) {
    val allRequiredPermissionsGranted: Boolean
        get() = hasUsagePermission && hasNotificationPermission && hasBatteryExemption
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesManager(application)
    private val usageEngine = UsageTrackerEngine(application)
    private val appDb = AppDatabase.getInstance(application)
    private val networkMonitor = NetworkMonitor(application)
    private val authRepo = AuthRepository()
    private val deviceRepo = DeviceLinkingRepository(prefs)
    private val syncRepo = SyncRepository(usageEngine, appDb, prefs, networkMonitor, application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var remoteObserverJob: Job? = null

    init {
        observeAuth()
        observeSettings()
        observeConnectivity()
        refreshUsageStats()
    }

    private fun observeAuth() {
        viewModelScope.launch {
            authRepo.authStateFlow.collect { user ->
                if (user == null) {
                    remoteObserverJob?.cancel()
                    LiveMonitorForegroundService.stop(getApplication())
                    NotificationHelper.cancelRemoteLiveNotification(getApplication())
                    _uiState.update {
                        it.copy(
                            isAuthInitialized = true,
                            isLoggedIn = false,
                            isEmailVerified = false,
                            userProfile = null,
                            linkedDevices = emptyList(),
                            remoteSnapshot = null
                        )
                    }
                } else {
                    val deviceId = prefs.getOrCreateDeviceId()
                    _uiState.update {
                        it.copy(
                            isAuthInitialized = true,
                            isLoggedIn = true,
                            isEmailVerified = user.isEmailVerified,
                            currentDeviceId = deviceId,
                            selectedDeviceId = it.selectedDeviceId.ifBlank { deviceId }
                        )
                    }
                    loadProfileAndDevices()
                }
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            prefs.settingsFlow.collect { settings ->
                val hasWebBridge = settings.webBridgeUrl.isNotBlank() && settings.webBridgePairCode.isNotBlank()
                _uiState.update {
                    it.copy(
                        settings = settings,
                        isQuickCodeMode = it.isQuickCodeMode || hasWebBridge
                    )
                }
            }
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            networkMonitor.isConnectedFlow.collect { connected ->
                val wasOffline = !_uiState.value.isNetworkOnline
                _uiState.update { it.copy(isNetworkOnline = connected) }
                if (connected && wasOffline && _uiState.value.isLoggedIn) {
                    triggerSyncNow()
                }
            }
        }
        viewModelScope.launch {
            syncRepo.observeFirebaseConnection().collect { fbConnected ->
                _uiState.update { it.copy(isFirebaseConnected = fbConnected) }
            }
        }
    }

    private fun loadProfileAndDevices() {
        viewModelScope.launch {
            authRepo.loadUserProfile().onSuccess { profile ->
                prefs.setSharingPausedGlobal(profile.sharingPausedGlobal)
                _uiState.update { it.copy(userProfile = profile) }
            }
        }
        viewModelScope.launch {
            deviceRepo.observeAllLinkedDevices().collect { devices ->
                _uiState.update { state ->
                    val activeSel = state.selectedDeviceId.ifBlank { state.currentDeviceId }
                    state.copy(linkedDevices = devices, selectedDeviceId = activeSel)
                }
                val currentDev = devices.firstOrNull { it.deviceId == _uiState.value.currentDeviceId }
                if (currentDev?.consentGranted == true && usageEngine.hasUsageAccessPermission()) {
                    LiveMonitorForegroundService.start(getApplication())
                }
            }
        }
    }

    fun selectMonitoredDevice(device: LinkedDevice) {
        _uiState.update { it.copy(selectedDeviceId = device.deviceId) }
        remoteObserverJob?.cancel()
        if (device.deviceId == _uiState.value.currentDeviceId) {
            NotificationHelper.cancelRemoteLiveNotification(getApplication())
            _uiState.update { it.copy(remoteSnapshot = null) }
            refreshUsageStats()
            return
        }
        remoteObserverJob = viewModelScope.launch {
            syncRepo.observeRemoteDeviceLive(
                ownerUid = device.ownerUid,
                deviceId = device.deviceId,
                deviceName = device.deviceName
            ).collect { snapshot ->
                _uiState.update { it.copy(remoteSnapshot = snapshot) }
                if (snapshot != null && _uiState.value.liveNotificationBarEnabled) {
                    val activeApp = snapshot.currentActivity.appName ?: "Idle / No active app"
                    val battery = if (snapshot.hardwareInfo.batteryPercent >= 0) {
                        "Battery ${snapshot.hardwareInfo.batteryPercent}%"
                    } else "Battery --"
                    NotificationHelper.updateRemoteLiveNotification(
                        context = getApplication(),
                        deviceName = snapshot.deviceName,
                        activeApp = activeApp,
                        todayDuration = formatDuration(snapshot.todayTotalMs),
                        batteryText = battery
                    )
                }
            }
        }
    }

    fun toggleLiveNotificationBar(enabled: Boolean) {
        _uiState.update { it.copy(liveNotificationBarEnabled = enabled) }
        if (!enabled) {
            NotificationHelper.cancelRemoteLiveNotification(getApplication())
        }
    }

    fun refreshUsageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val hw = DeviceInfoCollector.collect(getApplication())
            val hasPerm = usageEngine.hasUsageAccessPermission()
            val hasNotifPerm = usageEngine.hasNotificationPermission()
            val hasBatExemption = usageEngine.isBatteryOptimizationIgnored()

            if (!hasPerm) {
                _uiState.update {
                    it.copy(
                        hasUsagePermission = false,
                        hasNotificationPermission = hasNotifPerm,
                        hasBatteryExemption = hasBatExemption,
                        localHardwareInfo = hw,
                        currentActivity = CurrentActivityState(
                            statusReason = "Usage Access permission required"
                        ),
                        todayUsage = emptyList(),
                        weeklyUsage = emptyList(),
                        monthlyUsage = emptyList(),
                        weeklyBuckets = emptyList(),
                        recentSessions = emptyList()
                    )
                }
                return@launch
            }

            val current = usageEngine.getCurrentForegroundActivity()
            val today = usageEngine.queryTodayUsage()
            val weekly = usageEngine.queryWeeklyUsage()
            val monthly = usageEngine.queryMonthlyUsage()
            val buckets = usageEngine.queryDailyBuckets(7)
            val sessions = usageEngine.queryRecentSessions(24)

            val settings = _uiState.value.settings
            val hasBridge = settings.webBridgeUrl.isNotBlank() && settings.webBridgePairCode.isNotBlank()
            if (hasBridge) {
                runCatching { LiveMonitorForegroundService.start(getApplication()) }
            }

            _uiState.update {
                it.copy(
                    hasUsagePermission = true,
                    hasNotificationPermission = hasNotifPerm,
                    hasBatteryExemption = hasBatExemption,
                    localHardwareInfo = hw,
                    currentActivity = current,
                    todayUsage = today,
                    weeklyUsage = weekly,
                    monthlyUsage = monthly,
                    weeklyBuckets = buckets,
                    recentSessions = sessions
                )
            }
        }
    }

    fun getUsageAccessSettingsIntent(): Intent = usageEngine.buildUsageAccessSettingsIntent()

    fun getNotificationSettingsIntent(): Intent = usageEngine.buildNotificationSettingsIntent()

    fun getBatteryOptimizationIntent(): Intent = usageEngine.buildBatteryOptimizationIntent()

    fun enterQuickCodeConnectMode() {
        _uiState.update { it.copy(isQuickCodeMode = true) }
    }

    fun testLiveNotificationBar() {
        if (!usageEngine.hasNotificationPermission()) {
            _uiState.update {
                it.copy(statusBannerMessage = "Please allow Notifications permission first")
            }
            return
        }
        val appNow = _uiState.value.currentActivity.appName ?: "MW Live Tracker Ready"
        val total = formatDuration(_uiState.value.todayUsage.sumOf { it.totalForegroundMs })
        NotificationHelper.showNotification(
            context = getApplication(),
            channelId = NotificationHelper.CHANNEL_LIVE_MONITOR,
            notificationId = 4003,
            title = "Live Monitor Active · $appNow",
            body = "Today: $total · Top notification bar is active"
        )
        runCatching { LiveMonitorForegroundService.start(getApplication()) }
        _uiState.update { it.copy(statusBannerMessage = "Live Notification Bar activated!") }
    }

    fun signUp(displayName: String, email: String, password: String) {
        if (displayName.isBlank() || email.isBlank() || password.length < 6) {
            _uiState.update {
                it.copy(authError = "Provide name, valid email, and at least 6 characters password.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null, authMessage = null) }
            authRepo.signUp(displayName, email, password)
                .onSuccess {
                    deviceRepo.registerCurrentDevice(consentGranted = false)
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            authMessage = "Verification email sent to $email"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authBusy = false, authError = err.message) }
                }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(authError = "Email and password are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null, authMessage = null) }
            authRepo.signIn(email, password)
                .onSuccess { user ->
                    val currentConsent = _uiState.value.linkedDevices
                        .firstOrNull { it.deviceId == _uiState.value.currentDeviceId }
                        ?.consentGranted ?: false
                    deviceRepo.registerCurrentDevice(consentGranted = currentConsent)
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            isEmailVerified = user.isEmailVerified
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authBusy = false, authError = err.message) }
                }
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _uiState.update { it.copy(authError = "Enter your account email address.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null, authMessage = null) }
            authRepo.sendPasswordReset(email)
                .onSuccess {
                    _uiState.update {
                        it.copy(authBusy = false, authMessage = "Password reset link sent to $email")
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authBusy = false, authError = err.message) }
                }
        }
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null, authMessage = null) }
            authRepo.resendEmailVerification()
                .onSuccess {
                    _uiState.update {
                        it.copy(authBusy = false, authMessage = "Verification email re-sent.")
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authBusy = false, authError = err.message) }
                }
        }
    }

    fun checkEmailVerification() {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            authRepo.refreshUserVerificationStatus()
                .onSuccess { verified ->
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            isEmailVerified = verified,
                            authMessage = if (verified) "Email verified" else "Email still awaiting verification"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authBusy = false, authError = err.message) }
                }
        }
    }

    fun clearAuthAlerts() {
        _uiState.update { it.copy(authError = null, authMessage = null) }
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            authRepo.updateDisplayName(newName)
                .onSuccess {
                    loadProfileAndDevices()
                    _uiState.update { it.copy(statusBannerMessage = "Profile updated") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBannerMessage = err.message) }
                }
        }
    }

    fun toggleGlobalSharingPaused(paused: Boolean) {
        viewModelScope.launch {
            authRepo.setGlobalSharingPaused(paused).onSuccess {
                prefs.setSharingPausedGlobal(paused)
                loadProfileAndDevices()
                if (paused) {
                    LiveMonitorForegroundService.stop(getApplication())
                    if (_uiState.value.settings.revocationAlertsEnabled) {
                        NotificationHelper.showNotification(
                            getApplication(),
                            NotificationHelper.CHANNEL_PRIVACY_REVOKED,
                            2001,
                            "Activity Sharing Paused",
                            "All usage synchronization has been paused across your account."
                        )
                    }
                } else if (usageEngine.hasUsageAccessPermission()) {
                    LiveMonitorForegroundService.start(getApplication())
                }
            }
        }
    }

    fun saveWebBridgeConfig(url: String, pairCode: String) {
        viewModelScope.launch {
            prefs.setWebBridgeConfig(url, pairCode)
            prefs.setConsentGranted(true)
            if (usageEngine.hasUsageAccessPermission()) {
                runCatching { LiveMonitorForegroundService.start(getApplication()) }
            }
            _uiState.update {
                it.copy(
                    isQuickCodeMode = true,
                    statusBannerMessage = if (usageEngine.hasUsageAccessPermission()) {
                        "Live Web Viewer connected!"
                    } else {
                        "Code saved! Allow Usage Access to start tracking apps."
                    }
                )
            }
            triggerSyncNow()
        }
    }

    fun generatePairingCode() {
        viewModelScope.launch {
            deviceRepo.generatePairingCode()
                .onSuccess { record ->
                    _uiState.update { it.copy(activePairingCode = record) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBannerMessage = err.message) }
                }
        }
    }

    fun lookupPairingCode(code: String) {
        viewModelScope.launch {
            deviceRepo.lookupPairingCode(code)
                .onSuccess { record ->
                    _uiState.update { it.copy(lookedUpPairingCode = record) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBannerMessage = err.message) }
                }
        }
    }

    fun confirmMutualConsentPairing(code: String) {
        viewModelScope.launch {
            deviceRepo.acceptPairingWithMutualConsent(code)
                .onSuccess {
                    LiveMonitorForegroundService.start(getApplication())
                    _uiState.update {
                        it.copy(
                            lookedUpPairingCode = null,
                            statusBannerMessage = "Device linked with mutual consent"
                        )
                    }
                    if (_uiState.value.settings.deviceLinkAlertsEnabled) {
                        NotificationHelper.showNotification(
                            getApplication(),
                            NotificationHelper.CHANNEL_DEVICE_LINKING,
                            2002,
                            "Device Linked",
                            "Authorized device pairing completed successfully."
                        )
                    }
                    triggerSyncNow()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBannerMessage = err.message) }
                }
        }
    }

    fun dismissPairingLookup() {
        _uiState.update { it.copy(lookedUpPairingCode = null) }
    }

    fun renameDevice(deviceId: String, newName: String) {
        viewModelScope.launch {
            deviceRepo.renameDevice(deviceId, newName)
                .onSuccess { _uiState.update { it.copy(statusBannerMessage = "Device renamed") } }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = err.message) } }
        }
    }

    fun toggleDeviceConsent(device: LinkedDevice, enableConsent: Boolean) {
        viewModelScope.launch {
            val res = if (enableConsent) {
                deviceRepo.restoreDeviceSharing(device.deviceId)
            } else {
                deviceRepo.revokeDeviceSharing(device.deviceId)
            }
            res.onSuccess {
                if (device.deviceId == _uiState.value.currentDeviceId) {
                    if (enableConsent) {
                        LiveMonitorForegroundService.start(getApplication())
                    } else {
                        LiveMonitorForegroundService.stop(getApplication())
                    }
                }
                if (!enableConsent && _uiState.value.settings.revocationAlertsEnabled) {
                    NotificationHelper.showNotification(
                        getApplication(),
                        NotificationHelper.CHANNEL_PRIVACY_REVOKED,
                        2003,
                        "Sharing Permission Revoked",
                        "Sharing stopped for ${device.deviceName}."
                    )
                }
            }
        }
    }

    fun unlinkDevice(deviceId: String) {
        viewModelScope.launch {
            deviceRepo.unlinkDevice(deviceId)
                .onSuccess { _uiState.update { it.copy(statusBannerMessage = "Device unlinked") } }
                .onFailure { err -> _uiState.update { it.copy(statusBannerMessage = err.message) } }
        }
    }

    fun triggerSyncNow() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isSyncing = true) }
            refreshUsageStats()
            syncRepo.performSync()
                .onSuccess { outcome ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            statusBannerMessage = outcome.skippedReason
                                ?: "Synced ${outcome.syncedSessions} usage sessions"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSyncing = false, statusBannerMessage = err.message)
                    }
                }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setLanguage(tag: String) {
        viewModelScope.launch {
            prefs.setLanguageTag(tag)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    fun updateNotificationPrefs(
        master: Boolean? = null,
        deviceLink: Boolean? = null,
        sync: Boolean? = null,
        permission: Boolean? = null,
        revocation: Boolean? = null
    ) {
        viewModelScope.launch {
            prefs.updateNotificationPreferences(master, deviceLink, sync, permission, revocation)
        }
    }

    fun clearLocalOfflineCache() {
        viewModelScope.launch(Dispatchers.IO) {
            appDb.pendingUsageSyncDao().clearAll()
            _uiState.update { it.copy(statusBannerMessage = "Local offline sync cache cleared") }
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun secureLogout() {
        viewModelScope.launch(Dispatchers.IO) {
            LiveMonitorForegroundService.stop(getApplication())
            NotificationHelper.cancelRemoteLiveNotification(getApplication())
            appDb.pendingUsageSyncDao().clearAll()
            prefs.clearSessionData()
            authRepo.signOut()
            _uiState.update { it.copy(isQuickCodeMode = false) }
            UsageSyncWorker.schedulePeriodicSync(getApplication(), 15L)
        }
    }
}
