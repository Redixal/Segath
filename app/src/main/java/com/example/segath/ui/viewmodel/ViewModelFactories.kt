package com.example.segath.ui.viewmodel

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.segath.SegathApp
import com.example.segath.data.AppContainer

private fun CreationExtras.container(): AppContainer =
    (this[APPLICATION_KEY] as SegathApp).container

object SegathViewModelFactory {

    val session = viewModelFactory {
        initializer { container().let { SessionViewModel(it.auth, it.prefs) } }
    }

    val auth = viewModelFactory {
        initializer { AuthViewModel(container().auth) }
    }

    val monitor = viewModelFactory {
        initializer {
            container().let {
                MonitorViewModel(it.auth, it.devices, it.alerts, it.settings, it.notifier) {
                    System.currentTimeMillis()
                }
            }
        }
    }

    val alerts = viewModelFactory {
        initializer { container().let { AlertsViewModel(it.auth, it.alerts) } }
    }

    val profile = viewModelFactory {
        initializer { container().let { ProfileViewModel(it.auth, it.devices, it.settings) } }
    }
}
