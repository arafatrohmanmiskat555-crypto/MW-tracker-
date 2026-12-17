package com.mw.liveactivitytracker.ui.navigation

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mw.liveactivitytracker.ui.screens.analytics.AnalyticsScreen
import com.mw.liveactivitytracker.ui.screens.auth.EmailVerificationScreen
import com.mw.liveactivitytracker.ui.screens.auth.ForgotPasswordScreen
import com.mw.liveactivitytracker.ui.screens.auth.LoginScreen
import com.mw.liveactivitytracker.ui.screens.auth.SignUpScreen
import com.mw.liveactivitytracker.ui.screens.auth.SplashScreen
import com.mw.liveactivitytracker.ui.screens.auth.UserProfileScreen
import com.mw.liveactivitytracker.ui.screens.auth.WelcomeScreen
import com.mw.liveactivitytracker.ui.screens.dashboard.HomeDashboardScreen
import com.mw.liveactivitytracker.ui.screens.devices.DeviceLinkingScreen
import com.mw.liveactivitytracker.ui.screens.settings.SettingsScreen
import com.mw.liveactivitytracker.ui.screens.tracker.LiveActivityScreen
import com.mw.liveactivitytracker.ui.viewmodel.MainUiState
import com.mw.liveactivitytracker.ui.viewmodel.MainViewModel

sealed class Route(val path: String) {
    data object Splash : Route("splash")
    data object Welcome : Route("welcome")
    data object Login : Route("login")
    data object SignUp : Route("signup")
    data object ForgotPassword : Route("forgot_password")
    data object EmailVerification : Route("email_verification")
    data object Home : Route("home")
    data object Live : Route("live")
    data object Devices : Route("devices")
    data object Analytics : Route("analytics")
    data object Settings : Route("settings")
    data object Profile : Route("profile")
}

@Composable
fun MwAppRoot(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onRequestNotificationPermission: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBannerMessage) {
        uiState.statusBannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(uiState.isAuthInitialized, uiState.isLoggedIn, uiState.isEmailVerified, uiState.isQuickCodeMode) {
        if (!uiState.isAuthInitialized) return@LaunchedEffect
        val target = when {
            uiState.isQuickCodeMode -> Route.Home.path
            !uiState.isLoggedIn -> Route.Welcome.path
            !uiState.isEmailVerified -> Route.EmailVerification.path
            else -> Route.Home.path
        }
        navController.navigate(target) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in listOf(
        Route.Home.path,
        Route.Live.path,
        Route.Devices.path,
        Route.Analytics.path,
        Route.Settings.path
    )

    val openUsageSettings: () -> Unit = {
        val intent: Intent = viewModel.getUsageAccessSettingsIntent()
        runCatching { context.startActivity(intent) }
    }

    val openBatterySettings: () -> Unit = {
        val intent: Intent = viewModel.getBatteryOptimizationIntent()
        runCatching { context.startActivity(intent) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Route.Home.path,
                        onClick = { navController.navigate(Route.Home.path) { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = "Home") },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Route.Live.path,
                        onClick = { navController.navigate(Route.Live.path) { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.TrackChanges, contentDescription = "Live") },
                        label = { Text("Live") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Route.Devices.path,
                        onClick = { navController.navigate(Route.Devices.path) { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Devices, contentDescription = "Devices") },
                        label = { Text("Devices") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Route.Analytics.path,
                        onClick = { navController.navigate(Route.Analytics.path) { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Analytics, contentDescription = "Analytics") },
                        label = { Text("Analytics") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Route.Settings.path,
                        onClick = { navController.navigate(Route.Settings.path) { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(navController = navController, startDestination = Route.Splash.path) {
                composable(Route.Splash.path) { SplashScreen() }
                composable(Route.Welcome.path) {
                    WelcomeScreen(
                        onLoginClick = {
                            viewModel.clearAuthAlerts()
                            navController.navigate(Route.Login.path)
                        },
                        onSignUpClick = {
                            viewModel.clearAuthAlerts()
                            navController.navigate(Route.SignUp.path)
                        },
                        onQuickConnectClick = {
                            viewModel.enterQuickCodeConnectMode()
                            navController.navigate(Route.Devices.path)
                        }
                    )
                }
                composable(Route.SignUp.path) {
                    SignUpScreen(
                        uiState = uiState,
                        onSignUp = viewModel::signUp,
                        onBack = { navController.popBackStack() },
                        onSwitchToLogin = {
                            viewModel.clearAuthAlerts()
                            navController.navigate(Route.Login.path)
                        }
                    )
                }
                composable(Route.Login.path) {
                    LoginScreen(
                        uiState = uiState,
                        onSignIn = viewModel::signIn,
                        onForgotPassword = {
                            viewModel.clearAuthAlerts()
                            navController.navigate(Route.ForgotPassword.path)
                        },
                        onBack = { navController.popBackStack() },
                        onSwitchToSignUp = {
                            viewModel.clearAuthAlerts()
                            navController.navigate(Route.SignUp.path)
                        }
                    )
                }
                composable(Route.ForgotPassword.path) {
                    ForgotPasswordScreen(
                        uiState = uiState,
                        onResetPassword = viewModel::sendPasswordReset,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Route.EmailVerification.path) {
                    EmailVerificationScreen(
                        uiState = uiState,
                        onCheckVerified = viewModel::checkEmailVerification,
                        onResendEmail = viewModel::resendVerificationEmail,
                        onLogout = viewModel::secureLogout
                    )
                }
                composable(Route.Home.path) {
                    HomeDashboardScreen(
                        uiState = uiState,
                        onSelectDevice = viewModel::selectMonitoredDevice,
                        onRefreshAndSync = viewModel::triggerSyncNow,
                        onGrantUsagePermission = openUsageSettings,
                        onGrantNotificationPermission = onRequestNotificationPermission,
                        onGrantBatteryExemption = openBatterySettings,
                        onOpenProfile = { navController.navigate(Route.Profile.path) }
                    )
                }
                composable(Route.Live.path) {
                    LiveActivityScreen(
                        uiState = uiState,
                        onGrantUsagePermission = openUsageSettings,
                        onSyncNow = viewModel::triggerSyncNow
                    )
                }
                composable(Route.Devices.path) {
                    DeviceLinkingScreen(
                        uiState = uiState,
                        onGenerateCode = viewModel::generatePairingCode,
                        onLookupCode = viewModel::lookupPairingCode,
                        onConfirmMutualConsent = viewModel::confirmMutualConsentPairing,
                        onDismissLookup = viewModel::dismissPairingLookup,
                        onRenameDevice = viewModel::renameDevice,
                        onToggleConsent = viewModel::toggleDeviceConsent,
                        onUnlinkDevice = viewModel::unlinkDevice,
                        onSaveWebBridge = viewModel::saveWebBridgeConfig
                    )
                }
                composable(Route.Analytics.path) {
                    AnalyticsScreen(
                        uiState = uiState,
                        onGrantUsagePermission = openUsageSettings
                    )
                }
                composable(Route.Settings.path) {
                    SettingsScreen(
                        uiState = uiState,
                        onOpenProfile = { navController.navigate(Route.Profile.path) },
                        onOpenDevices = { navController.navigate(Route.Devices.path) },
                        onGrantUsagePermission = openUsageSettings,
                        onGrantNotificationPermission = onRequestNotificationPermission,
                        onGrantBatteryExemption = openBatterySettings,
                        onTestNotificationBar = viewModel::testLiveNotificationBar,
                        onToggleGlobalSharing = viewModel::toggleGlobalSharingPaused,
                        onThemeChange = viewModel::setThemeMode,
                        onLanguageChange = viewModel::setLanguage,
                        onNotificationPrefChange = viewModel::updateNotificationPrefs,
                        onClearCache = viewModel::clearLocalOfflineCache,
                        onLogout = viewModel::secureLogout
                    )
                }
                composable(Route.Profile.path) {
                    UserProfileScreen(
                        uiState = uiState,
                        onUpdateName = viewModel::updateDisplayName,
                        onTogglePauseGlobal = viewModel::toggleGlobalSharingPaused,
                        onLogout = viewModel::secureLogout,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
