package com.example.segath

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.segath.data.GoogleSignInHelper
import com.example.segath.ui.screen.ForgotPasswordScreen
import com.example.segath.ui.screen.LoginScreen
import com.example.segath.ui.screen.MainScreen
import com.example.segath.ui.screen.OnboardingScreen
import com.example.segath.ui.screen.RegisterScreen
import com.example.segath.ui.screen.Screen
import com.example.segath.ui.screen.SplashScreen
import com.example.segath.ui.theme.SegathTheme
import com.example.segath.ui.viewmodel.AuthViewModel
import com.example.segath.ui.viewmodel.SegathViewModelFactory
import com.example.segath.ui.viewmodel.SessionViewModel
import com.example.segath.util.NotificationHelper
import kotlinx.coroutines.launch

private enum class AuthDestination { LOGIN, REGISTER, FORGOT_PASSWORD }

class MainActivity : ComponentActivity() {

    private var showPermissionDeniedDialog by mutableStateOf(false)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            showPermissionDeniedDialog = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.createNotificationChannel(this)
        enableEdgeToEdge()

        val openAlerts = intent?.getStringExtra("NAVIGATE_TO") == "alerts"

        setContent {
            val sessionViewModel: SessionViewModel = viewModel(factory = SegathViewModelFactory.session)
            val authViewModel: AuthViewModel = viewModel(factory = SegathViewModelFactory.auth)

            val darkMode by sessionViewModel.darkMode.collectAsStateWithLifecycle()
            val sessionReady by sessionViewModel.sessionReady.collectAsStateWithLifecycle()
            val onboardingSeen by sessionViewModel.onboardingSeen.collectAsStateWithLifecycle()
            val user by sessionViewModel.user.collectAsStateWithLifecycle()
            val authState by authViewModel.state.collectAsStateWithLifecycle()

            var destination by rememberSaveable { mutableStateOf(AuthDestination.LOGIN) }
            val scope = rememberCoroutineScope()

            // Cada pantalla de acceso empieza sin mensajes de la anterior.
            LaunchedEffect(destination) { authViewModel.clearAll() }

            SegathTheme(darkTheme = darkMode) {
                PermissionDeniedDialog(
                    visible = showPermissionDeniedDialog,
                    onDismiss = { showPermissionDeniedDialog = false }
                )

                val currentUser = user
                when {
                    !sessionReady -> SplashScreen()

                    currentUser != null -> {
                        LaunchedEffect(currentUser.uid) { checkAndRequestNotificationPermission() }
                        MainScreen(
                            user = currentUser,
                            isDarkMode = darkMode,
                            onDarkModeChanged = sessionViewModel::setDarkMode,
                            initialScreen = if (openAlerts) Screen.Alerts else Screen.Monitor,
                            onLogout = {
                                sessionViewModel.signOut()
                                destination = AuthDestination.LOGIN
                            }
                        )
                    }

                    !onboardingSeen -> OnboardingScreen(onFinishOnboarding = sessionViewModel::finishOnboarding)

                    else -> when (destination) {
                        AuthDestination.LOGIN -> LoginScreen(
                            state = authState,
                            onSignIn = authViewModel::signIn,
                            onGoogle = {
                                scope.launch {
                                    GoogleSignInHelper.getIdToken(this@MainActivity)
                                        .onSuccess { authViewModel.signInWithGoogle(it) }
                                        .onFailure {
                                            authViewModel.showError(
                                                it.message ?: "No se pudo iniciar sesión con Google"
                                            )
                                        }
                                }
                            },
                            onNavigateToRegister = { destination = AuthDestination.REGISTER },
                            onNavigateToForgotPassword = { destination = AuthDestination.FORGOT_PASSWORD }
                        )

                        AuthDestination.REGISTER -> RegisterScreen(
                            state = authState,
                            onRegister = authViewModel::register,
                            onNavigateToLogin = { destination = AuthDestination.LOGIN }
                        )

                        AuthDestination.FORGOT_PASSWORD -> ForgotPasswordScreen(
                            state = authState,
                            onSend = authViewModel::sendReset,
                            onBackToLogin = { destination = AuthDestination.LOGIN }
                        )
                    }
                }
            }
        }
    }

    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun PermissionDeniedDialog(visible: Boolean, onDismiss: () -> Unit) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notificaciones desactivadas") },
        text = {
            Text(
                "Sin este permiso no recibirás avisos de gas ni de temperatura alta en la bandeja del teléfono. " +
                    "Las alertas seguirán apareciendo dentro de la app.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Entendido") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
