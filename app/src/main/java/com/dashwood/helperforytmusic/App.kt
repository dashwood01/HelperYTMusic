package com.dashwood.helperforytmusic

import android.app.Application
import android.provider.Settings
import com.dashwood.helperforytmusic.data.SettingsRepository
import com.dashwood.helperforytmusic.media.MediaHub
import com.dashwood.helperforytmusic.service.OverlayService
import kotlinx.coroutines.MainScope
import android.media.session.PlaybackState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class App : Application() {
    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        MediaHub.init(this)
        val settings = SettingsRepository.flow(this)
        scope.launch { settings.collect { MediaHub.route = it.route } }
        // Auto-start while YouTube Music plays; the service stops itself when its session ends or idles.
        // Re-checked on every session update and service stop (not only on the play edge), so a start the
        // system refused, or an idle stop, is retried on the next track / state change.
        // The process stays alive while the system binds our notification listener, so no polling is needed.
        scope.launch {
            combine(MediaHub.state, OverlayService.running) { m, running -> (m.youTubeMusic?.state == PlaybackState.STATE_PLAYING) to running }
                .collect { (playing, running) ->
                    if (!playing) OverlayService.dismissed = false
                    else if (!running && !OverlayService.dismissed && Settings.canDrawOverlays(this@App)) OverlayService.start(this@App)
                }
        }
    }
}
