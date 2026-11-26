package com.example.segath.data

import android.content.Context
import com.example.segath.util.NotificationHelper

class SystemAlertNotifier(private val context: Context) : AlertNotifier {
    override fun notify(title: String, message: String) {
        NotificationHelper.showSystemAlertNotification(context, title, message)
    }
}

/** Punto único donde se construyen los repositorios; los ViewModels lo reciben desde SegathApp. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val auth: AuthRepository = FirebaseAuthRepository()
    val devices: DeviceRepository = FirebaseDeviceRepository()
    val settings: SettingsRepository = FirebaseSettingsRepository()
    val alerts: AlertRepository = FirebaseAlertRepository()
    val notifier: AlertNotifier = SystemAlertNotifier(appContext)
    val prefs: LocalPrefs = LocalPrefs(appContext)
}
