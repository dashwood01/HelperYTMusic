package com.dashwood.helperforytmusic.service

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.RemoteViews
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dashwood.helperforytmusic.MainActivity
import com.dashwood.helperforytmusic.R
import com.dashwood.helperforytmusic.data.SettingsRepository
import com.dashwood.helperforytmusic.media.MediaHub
import com.dashwood.helperforytmusic.model.AppSettings
import com.dashwood.helperforytmusic.model.MediaCommand
import com.dashwood.helperforytmusic.model.MediaState
import com.dashwood.helperforytmusic.overlay.DarkPlayer
import com.dashwood.helperforytmusic.receiver.MediaActionReceiver
import com.dashwood.helperforytmusic.ui.theme.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Foreground service that runs only while YouTube Music has a session: owns the dark screen and the
 * notification / lock-screen controls.
 * It does not create a MediaSession: the notification is a plain MediaStyle layout without a session
 * token, so YouTube Music's own session and media-button priority are untouched.
 */
class OverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private val main = Handler(Looper.getMainLooper())
    private lateinit var settings: StateFlow<AppSettings>
    private var overlay: ComposeView? = null
    private val fullScreen = MutableStateFlow(false)
    // Focusable (no FLAG_NOT_FOCUSABLE): only the focused window may hide the status and navigation bars.
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.OPAQUE,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
    }

    // Overlay permission can be revoked while we run: tear down instead of crashing on the next window update.
    private val opsListener = AppOpsManager.OnOpChangedListener { _, pkg ->
        if (pkg == packageName) main.postDelayed({
            if (!Settings.canDrawOverlays(this)) { Log.w(TAG, "Overlay permission revoked; hiding dark screen"); fullScreen.value = false }
        }, 300)
    }

    private val idleAlarm = AlarmManager.OnAlarmListener {
        Log.i(TAG, "YouTube Music idle for ${IDLE_MS / 60_000} min; stopping")
        stopSelf()
    }

    override fun onCreate() {
        savedState.performRestore(null)
        super.onCreate()
        setMinBrightness(false) // restore if a previous run was killed while dimmed
        settings = SettingsRepository.flow(this).stateIn(lifecycleScope, SharingStarted.Eagerly, AppSettings())
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Playback controls", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Previous / play-pause / next for YouTube Music, also on the lock screen"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        getSystemService(AppOpsManager::class.java)
            .startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, opsListener)
        // Dark screen: enter when YouTube Music starts playing. The whole service ends with YouTube Music's session.
        lifecycleScope.launch {
            var wasActive = false
            MediaHub.state.map { it.youTubeMusic?.state }.distinctUntilChanged().collect { st ->
                if (st == null || st == PlaybackState.STATE_STOPPED) { Log.i(TAG, "YouTube Music stopped; stopping"); stopSelf(); return@collect }
                val active = st in ACTIVE_STATES
                if (active && !wasActive && settings.value.darkScreen) fullScreen.value = true
                wasActive = active
                applyWindowMode()
            }
        }
        // Battery: shut down after YouTube Music has been paused for IDLE_MS; App restarts us on the next play.
        // An alarm, not delay(): coroutine delays count uptime, which stops while the phone sleeps, so a paused
        // session with the screen off never timed out.
        lifecycleScope.launch {
            MediaHub.state.map { it.youTubeMusic?.state in ACTIVE_STATES }.distinctUntilChanged().collect { active ->
                val am = getSystemService(AlarmManager::class.java)
                am.cancel(idleAlarm)
                if (!active) am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + IDLE_MS, "$packageName:idle", idleAlarm, main)
            }
        }
        lifecycleScope.launch { fullScreen.collect { applyWindowMode() } }
        lifecycleScope.launch { settings.map { it.dimBrightness }.distinctUntilChanged().collect { applyWindowMode() } }
        lifecycleScope.launch {
            combine(MediaHub.state, settings) { m, s -> m to s }.distinctUntilChanged().collect { (m, s) ->
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(m, s))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) { dismissed = true; stopSelf(); return START_NOT_STICKY }
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(MediaHub.state.value, settings.value),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        _running.value = true
        applyWindowMode()
        return START_NOT_STICKY
    }

    /** Shows the dark screen while [fullScreen] is set, removes the window otherwise. */
    private fun applyWindowMode() {
        val full = fullScreen.value
        setMinBrightness(full && settings.value.dimBrightness)
        if (!full || !Settings.canDrawOverlays(this)) { removeOverlay(); return }
        val playing = MediaHub.state.value.youTubeMusic?.state in ACTIVE_STATES
        val keepOn = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        params.flags = if (playing) params.flags or keepOn else params.flags and keepOn.inv()
        val wm = getSystemService(WindowManager::class.java)
        overlay?.let { runCatching { wm.updateViewLayout(it, params) }; return }
        val view = ComposeView(this)
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        view.setContent {
            val media by MediaHub.state.collectAsState()
            val s by settings.collectAsState()
            val apps by MediaListenerService.notifyingApps.collectAsState()
            AppTheme { DarkPlayer(media, apps, s.haptics, MediaHub::send, onExit = { fullScreen.value = false }) }
        }
        try {
            wm.addView(view, params)
            overlay = view
            hideSystemBars(view)
            Log.i(TAG, "Dark screen shown")
        } catch (e: RuntimeException) { // BadTokenException / SecurityException if permission just vanished
            Log.e(TAG, "Cannot add overlay window", e)
            fullScreen.value = false
        }
    }

    private fun removeOverlay() {
        overlay?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        overlay = null
    }

    /** Immersive: status and navigation bars hidden; a swipe from the edge shows them briefly. */
    @Suppress("DEPRECATION")
    private fun hideSystemBars(view: View) {
        if (Build.VERSION.SDK_INT >= 30) view.post {
            view.windowInsetsController?.apply {
                hide(WindowInsets.Type.systemBars())
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else view.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    /**
     * Android ignores screenBrightness on overlay windows, so the system brightness itself is lowered (needs
     * "Modify system settings") and restored afterwards. The original value is persisted so a killed process
     * still restores it on the next start.
     */
    private fun setMinBrightness(on: Boolean) {
        if (!Settings.System.canWrite(this)) return
        val cr = contentResolver
        val saved = getSharedPreferences("brightness", MODE_PRIVATE)
        try {
            if (on && !saved.contains("value")) {
                saved.edit().putInt("mode", Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0))
                    .putInt("value", Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)).commit()
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, 1)
            } else if (!on && saved.contains("value")) {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, saved.getInt("mode", 0))
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, saved.getInt("value", 128))
                saved.edit().clear().commit()
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot change brightness: ${e.message}")
        }
    }

    private fun buildNotification(m: MediaState, s: AppSettings): Notification {
        val yt = m.youTubeMusic
        val playing = yt?.state == PlaybackState.STATE_PLAYING
        val title = yt?.title ?: when {
            !m.listenerAccess -> "Notification access not granted"
            yt == null -> "YouTube Music session not detected"
            else -> "YouTube Music"
        }
        val text = yt?.let { listOfNotNull(it.artist, MediaHub.stateName(it.state)).joinToString(" • ") }
            ?: "Buttons send media keys (Bluetooth route); result can't be verified"
        fun command(cmd: MediaCommand) = PendingIntent.getBroadcast(
            this, cmd.ordinal,
            Intent(this, MediaActionReceiver::class.java).putExtra(MediaActionReceiver.EXTRA_COMMAND, cmd.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val close = PendingIntent.getService(this, 9, Intent(this, OverlayService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val playIcon = if (playing) R.drawable.ic_pause else R.drawable.ic_play
        // Own layouts instead of actions: without a session token Android 13+ drops MediaStyle and shows
        // actions as text-only buttons, so the icons are drawn here.
        fun views(layout: Int) = RemoteViews(packageName, layout).apply {
            setTextViewText(R.id.title, title)
            setTextViewText(R.id.text, text)
            setOnClickPendingIntent(R.id.btn_prev, command(MediaCommand.PREVIOUS))
            setOnClickPendingIntent(R.id.btn_play, command(MediaCommand.PLAY_PAUSE))
            setOnClickPendingIntent(R.id.btn_next, command(MediaCommand.NEXT))
        }
        val small = views(R.layout.notification_small).apply {
            setImageViewResource(R.id.btn_play, playIcon)
            setContentDescription(R.id.btn_play, if (playing) "Pause" else "Play")
        }
        val big = views(R.layout.notification_big).apply {
            setImageViewResource(R.id.icon_play, playIcon)
            setTextViewText(R.id.label_play, if (playing) "Pause" else "Play")
            setOnClickPendingIntent(R.id.btn_close, close)
        }
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_controls)
            .setColor(0xFFFF8A00.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(if (s.lockScreen) Notification.VISIBILITY_PUBLIC else Notification.VISIBILITY_SECRET)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        if (!s.notificationButtons) return builder.build()
        return builder
            .setCustomContentView(small)
            .setCustomBigContentView(big)
            // No MediaStyle / setMediaSession(): we must not present a fake session to the system media carousel.
            .setStyle(Notification.DecoratedCustomViewStyle())
            .build()
    }

    override fun onDestroy() {
        setMinBrightness(false)
        getSystemService(AlarmManager::class.java).cancel(idleAlarm)
        getSystemService(AppOpsManager::class.java).stopWatchingMode(opsListener)
        removeOverlay()
        _running.value = false
        Log.i(TAG, "Service stopped")
        super.onDestroy()
    }

    companion object {
        private const val TAG = "OverlayService"
        private const val CHANNEL = "controls"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "stop"
        private const val IDLE_MS = 2 * 60_000L
        private val ACTIVE_STATES = setOf(
            PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING,
            PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS, PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
        )
        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()
        /** Closed from the notification: App does not auto-start again until YouTube Music stops playing. */
        @Volatile var dismissed = false

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
            } catch (e: IllegalStateException) { // ForegroundServiceStartNotAllowedException from the background
                Log.w(TAG, "Not allowed to start the panel right now: ${e.message}")
            }
        }

    }
}
