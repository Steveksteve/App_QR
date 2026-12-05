package com.qrsafepro.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.qrsafepro.app.BuildConfig
import com.qrsafepro.app.QrSafeApp
import com.qrsafepro.app.data.prefs.SettingsStore
import com.qrsafepro.app.work.RecheckScheduler
import kotlinx.coroutines.flow.StateFlow

class SettingsViewModel(
    private val settings: SettingsStore,
    private val scheduler: RecheckScheduler,
) : ViewModel() {

    val alertsEnabled: StateFlow<Boolean> = settings.alertsEnabled

    val safeBrowsingConfigured: Boolean = BuildConfig.SAFE_BROWSING_API_KEY.isNotBlank()

    val versionName: String = BuildConfig.VERSION_NAME

    fun setAlertsEnabled(enabled: Boolean) {
        settings.setAlertsEnabled(enabled)
        if (enabled) scheduler.enable() else scheduler.disable()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as QrSafeApp).container
                SettingsViewModel(container.settings, container.recheckScheduler)
            }
        }
    }
}
