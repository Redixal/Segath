package com.example.segath.ui.screen

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.segath.domain.AuthUser
import com.example.segath.ui.theme.LocalStatusPalette
import com.example.segath.ui.viewmodel.AlertsViewModel
import com.example.segath.ui.viewmodel.MonitorViewModel
import com.example.segath.ui.viewmodel.ProfileViewModel
import com.example.segath.ui.viewmodel.SegathViewModelFactory

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Monitor : Screen("monitor", "Monitoreo", Icons.Default.Home)
    data object Alerts : Screen("alerts", "Alertas", Icons.Default.Notifications)
    data object Profile : Screen("profile", "Perfil", Icons.Default.Person)
}

private val screens = listOf(Screen.Monitor, Screen.Alerts, Screen.Profile)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    user: AuthUser,
    isDarkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
    initialScreen: Screen = Screen.Monitor,
    onLogout: () -> Unit
) {
    val monitorViewModel: MonitorViewModel = viewModel(factory = SegathViewModelFactory.monitor)
    val alertsViewModel: AlertsViewModel = viewModel(factory = SegathViewModelFactory.alerts)
    val profileViewModel: ProfileViewModel = viewModel(factory = SegathViewModelFactory.profile)

    val monitorState by monitorViewModel.state.collectAsStateWithLifecycle()
    val alerts by alertsViewModel.alerts.collectAsStateWithLifecycle()
    val unreadCount by alertsViewModel.unreadCount.collectAsStateWithLifecycle()
    val settings by profileViewModel.settings.collectAsStateWithLifecycle()
    val deviceId by profileViewModel.deviceId.collectAsStateWithLifecycle()

    var currentRoute by rememberSaveable { mutableStateOf(initialScreen.route) }
    val currentScreen = screens.first { it.route == currentRoute }

    // Al abrir la pestaña de alertas (o llegar una nueva estando en ella) se marcan como leídas.
    LaunchedEffect(currentRoute, unreadCount) {
        if (currentScreen == Screen.Alerts && unreadCount > 0) alertsViewModel.markAllRead()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Segath · ${currentScreen.title}", color = MaterialTheme.colorScheme.onSurface) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                screens.forEach { screen ->
                    NavigationBarItem(
                        icon = {
                            if (screen == Screen.Alerts && unreadCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = LocalStatusPalette.current.critical) {
                                            Text(unreadCount.toString())
                                        }
                                    }
                                ) { Icon(screen.icon, contentDescription = screen.title) }
                            } else {
                                Icon(screen.icon, contentDescription = screen.title)
                            }
                        },
                        label = { Text(screen.title) },
                        selected = currentScreen == screen,
                        onClick = { currentRoute = screen.route }
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            when (currentScreen) {
                Screen.Monitor -> MonitorScreen(
                    state = monitorState,
                    celsius = settings.celsius,
                    onLink = monitorViewModel::link
                )

                Screen.Alerts -> AlertsScreen(alerts = alerts, onClear = alertsViewModel::clear)

                Screen.Profile -> ProfileScreen(
                    user = user,
                    settings = settings,
                    deviceId = deviceId,
                    onSettingsChange = profileViewModel::update,
                    isDarkMode = isDarkMode,
                    onDarkModeChanged = onDarkModeChanged,
                    onUnlink = profileViewModel::unlink,
                    onLogout = onLogout
                )
            }
        }
    }
}
