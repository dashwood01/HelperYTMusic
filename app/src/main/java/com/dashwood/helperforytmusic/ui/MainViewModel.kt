package com.dashwood.helperforytmusic.ui

import android.app.Application
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dashwood.helperforytmusic.data.SettingsRepository
import com.dashwood.helperforytmusic.media.MediaHub
import com.dashwood.helperforytmusic.model.AppSettings
import com.dashwood.helperforytmusic.model.MediaCommand
import com.dashwood.helperforytmusic.service.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Permissions(
    val overlay: Boolean = false, val listener: Boolean = false,
    val notifications: Boolean = false, val brightness: Boolean = false,
)

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    val settings = SettingsRepository.flow(app).stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val media = MediaHub.state
    val serviceRunning = OverlayService.running
    private val _permissions = MutableStateFlow(Permissions())
    val permissions = _permissions.asStateFlow()

    fun refresh() {
        val p = Permissions(
            overlay = Settings.canDrawOverlays(app),
            listener = MediaHub.hasListenerAccess(),
            notifications = NotificationManagerCompat.from(app).areNotificationsEnabled(),
            brightness = Settings.System.canWrite(app),
        )
        _permissions.value = p
        MediaHub.connect()
    }

    fun update(s: AppSettings) { viewModelScope.launch { SettingsRepository.update(app, s) } }
    fun send(cmd: MediaCommand) = MediaHub.send(cmd)
}
