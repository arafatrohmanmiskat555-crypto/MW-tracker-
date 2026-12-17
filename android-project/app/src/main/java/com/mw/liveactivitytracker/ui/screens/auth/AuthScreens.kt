package com.mw.liveactivitytracker.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mw.liveactivitytracker.ui.components.GlassCard
import com.mw.liveactivitytracker.ui.components.GradientPrimaryButton
import com.mw.liveactivitytracker.ui.theme.ElectricBlue
import com.mw.liveactivitytracker.ui.theme.LocalMwColors
import com.mw.liveactivitytracker.ui.theme.PrimaryPurple
import com.mw.liveactivitytracker.ui.theme.SemanticDanger
import com.mw.liveactivitytracker.ui.theme.SemanticSuccess
import com.mw.liveactivitytracker.ui.viewmodel.MainUiState

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        PrimaryPurple.copy(alpha = 0.16f),
                        ElectricBlue.copy(alpha = 0.12f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        Brush.linearGradient(listOf(PrimaryPurple, ElectricBlue)),
                        RoundedCornerShape(20.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MW",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "MW LIVE ACTIVITY TRACKER",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "REAL ACTIVITY. REAL DATA. LIVE INSIGHTS.",
                style = MaterialTheme.typography.labelMedium,
                color = LocalMwColors.current.textMuted
            )
            Spacer(modifier = Modifier.height(24.dp))
            CircularProgressIndicator(
                color = PrimaryPurple,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onLoginClick: () -> Unit,
    onSignUpClick: () -> Unit,
    onQuickConnectClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(28.dp))
        Column {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        Brush.linearGradient(listOf(PrimaryPurple, ElectricBlue)),
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("MW", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Transparent Android Activity Insights",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "REAL ACTIVITY. REAL DATA. LIVE INSIGHTS.",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricBlue
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Measure genuine app usage on your authorized Android devices with UsageStatsManager, mutual device linking consent, and instant sharing control.",
                style = MaterialTheme.typography.bodyLarge,
                color = LocalMwColors.current.textMuted
            )
            Spacer(modifier = Modifier.height(24.dp))
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = PrimaryPurple)
                    Spacer(modifier = Modifier.size(12.dp))
                    Column {
                        Text(
                            text = "Consent-First Architecture",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "No hidden tracking. Every device owner explicitly authorizes or revokes sharing at any time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalMwColors.current.textMuted
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GradientPrimaryButton(
                text = "Quick Connect with 6-Digit Code",
                onClick = onQuickConnectClick
            )
            OutlinedButton(
                onClick = onSignUpClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Create Account (Firebase)")
            }
            TextButton(
                onClick = onLoginClick,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Sign In to Existing Account")
            }
        }
    }
}

@Composable
fun SignUpScreen(
    uiState: MainUiState,
    onSignUp: (String, String, String) -> Unit,
    onBack: () -> Unit,
    onSwitchToLogin: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text("Create Your Account", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Email verification is required before synchronizing device activity.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalMwColors.current.textMuted
        )
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (6+ characters)") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = "Toggle password"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        uiState.authError?.let { err ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(err, color = SemanticDanger, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(modifier = Modifier.height(24.dp))
        GradientPrimaryButton(
            text = if (uiState.authBusy) "Creating Account..." else "Sign Up",
            enabled = !uiState.authBusy,
            onClick = { onSignUp(name, email, password) }
        )
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onSwitchToLogin, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Already have an account? Sign In")
        }
    }
}

@Composable
fun LoginScreen(
    uiState: MainUiState,
    onSignIn: (String, String) -> Unit,
    onForgotPassword: () -> Unit,
    onBack: () -> Unit,
    onSwitchToSignUp: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text("Welcome Back", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Sign in with your verified MW Live Activity Tracker account.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalMwColors.current.textMuted
        )
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = "Toggle password"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onForgotPassword) {
                Text("Forgot Password?")
            }
        }

        uiState.authError?.let { err ->
            Text(err, color = SemanticDanger, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))
        GradientPrimaryButton(
            text = if (uiState.authBusy) "Signing In..." else "Login",
            enabled = !uiState.authBusy,
            onClick = { onSignIn(email, password) }
        )
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onSwitchToSignUp, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Need an account? Sign Up")
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    uiState: MainUiState,
    onResetPassword: (String) -> Unit,
    onBack: () -> Unit
) {
    var email by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text("Reset Password", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Enter the email associated with your account to receive a password reset link.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalMwColors.current.textMuted
        )
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        uiState.authError?.let {
            Spacer(modifier = Modifier.height(10.dp))
            Text(it, color = SemanticDanger, style = MaterialTheme.typography.bodyMedium)
        }
        uiState.authMessage?.let {
            Spacer(modifier = Modifier.height(10.dp))
            Text(it, color = SemanticSuccess, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(modifier = Modifier.height(24.dp))
        GradientPrimaryButton(
            text = if (uiState.authBusy) "Sending..." else "Send Reset Link",
            enabled = !uiState.authBusy,
            onClick = { onResetPassword(email) }
        )
    }
}

@Composable
fun EmailVerificationScreen(
    uiState: MainUiState,
    onCheckVerified: () -> Unit,
    onResendEmail: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.MarkEmailRead,
            contentDescription = null,
            tint = PrimaryPurple,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Verify Your Email",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "We sent a verification link to your inbox. Please verify your email address before accessing device sync.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalMwColors.current.textMuted,
            textAlign = TextAlign.Center
        )
        uiState.authMessage?.let {
            Spacer(modifier = Modifier.height(12.dp))
            Text(it, color = SemanticSuccess, style = MaterialTheme.typography.bodyMedium)
        }
        uiState.authError?.let {
            Spacer(modifier = Modifier.height(12.dp))
            Text(it, color = SemanticDanger, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(modifier = Modifier.height(24.dp))
        GradientPrimaryButton(
            text = if (uiState.authBusy) "Checking..." else "I Have Verified My Email",
            enabled = !uiState.authBusy,
            onClick = onCheckVerified
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onResendEmail,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Resend Verification Email")
        }
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onLogout) {
            Text("Sign Out")
        }
    }
}

@Composable
fun UserProfileScreen(
    uiState: MainUiState,
    onUpdateName: (String) -> Unit,
    onTogglePauseGlobal: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
    val profile = uiState.userProfile
    var nameInput by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName ?: "")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("User Profile", style = MaterialTheme.typography.headlineMedium)
        }

        GlassCard {
            Text("Account Identity", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Email: ${profile?.email.orEmpty()}",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalMwColors.current.textMuted
            )
            Text(
                text = if (uiState.isEmailVerified) "Verification: Verified" else "Verification: Pending",
                style = MaterialTheme.typography.bodyMedium,
                color = if (uiState.isEmailVerified) SemanticSuccess else SemanticDanger
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            GradientPrimaryButton(
                text = "Save Profile",
                onClick = { onUpdateName(nameInput) }
            )
        }

        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pause All Sharing", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Immediately stops usage uploads across this account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalMwColors.current.textMuted
                    )
                }
                Switch(
                    checked = profile?.sharingPausedGlobal ?: false,
                    onCheckedChange = onTogglePauseGlobal
                )
            }
        }

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Secure Logout", color = SemanticDanger)
        }
    }
}
