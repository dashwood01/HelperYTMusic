package com.dashwood.helperforytmusic

import android.app.Application
import android.provider.Settings
import com.dashwood.helperforytmusic.data.SettingsRepository
import com.dashwood.helperforytmusic.media.MediaHub
import com.dashwood.helperforytmusic.service.OverlayService
import kotlinx.coroutines.MainScope
import android.media.session.PlaybackState
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class App : Application() {
    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        MediaHub.init(this)
        val settings = SettingsRepository.flow(this)
        scope.launch { settings.collect { MediaHub.route = it.route } }
        // Auto-start only when YouTube Music starts playing; the service stops itself when its session ends.
        // The process stays alive while the system binds our notification listener, so no polling is needed.
        scope.launch {
            MediaHub.state.map { it.youTubeMusic?.state == PlaybackState.STATE_PLAYING }
                .distinctUntilChanged()
                .collect { playing ->
                    if (playing && !OverlayService.running.value && Settings.canDrawOverlays(this@App)) OverlayService.start(this@App)
                }
        }
    }
}
