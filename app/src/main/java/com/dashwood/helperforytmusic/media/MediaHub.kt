package com.dashwood.helperforytmusic.media

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import com.dashwood.helperforytmusic.model.CommandRecord
import com.dashwood.helperforytmusic.model.CommandStatus
import com.dashwood.helperforytmusic.model.MediaCommand
import com.dashwood.helperforytmusic.model.MediaState
import com.dashwood.helperforytmusic.model.Route
import com.dashwood.helperforytmusic.model.SessionInfo
import com.dashwood.helperforytmusic.service.MediaListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Observes other apps' media sessions (read-only, via notification-listener authorization) and sends
 * commands to them. It never creates a MediaSession of its own, so YouTube Music's session is never
 * replaced or out-prioritised for media-button routing. Everything runs on the main thread, callback-driven.
 */
object MediaHub {
    private const val TAG = "MediaHub"
    private const val VERIFY_TIMEOUT_MS = 2_500L

    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(MediaState())
    val state: StateFlow<MediaState> = _state.asStateFlow()

    /** Updated from settings by [com.dashwood.helperforytmusic.App]. */
    @Volatile var route: Route = Route.AUTO

    private var listening = false
    private val controllers = mutableListOf<MediaController>()
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() = refresh()
    }
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { setControllers(it.orEmpty()) }

    private class Pending(val cmd: MediaCommand, val via: Route, val pkg: String, val before: SessionInfo, val wasPlaying: Boolean)
    private var pending: Pending? = null
    private val timeout = Runnable { onVerifyTimeout() }

    fun init(context: Context) { app = context.applicationContext; connect() }

    private val listenerComponent get() = ComponentName(app, MediaListenerService::class.java)

    fun hasListenerAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(app).contains(app.packageName)

    /** Idempotent; called on app start, listener connect and activity resume. */
    fun connect() { main.post { connectNow() } }

    private fun connectNow() {
        if (!hasListenerAccess()) { disconnectNow("Notification access not granted: cannot see media sessions"); return }
        val msm = app.getSystemService(MediaSessionManager::class.java)
        try {
            if (!listening) {
                msm.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, main)
                listening = true
                Log.i(TAG, "Listening for active media sessions")
            }
            setControllers(msm.getActiveSessions(listenerComponent))
        } catch (e: SecurityException) {
            disconnectNow("Session access refused: ${e.message}")
        }
    }

    fun disconnect(reason: String) { main.post { disconnectNow(reason) } }

    private fun disconnectNow(reason: String) {
        Log.w(TAG, reason)
        if (listening) runCatching {
            app.getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsListener)
        }
        listening = false
        setControllers(emptyList())
    }

    private fun refresh() = connect()

    private fun setControllers(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers.clear()
        controllers += list
        controllers.forEach { it.registerCallback(callback, main) }
        Log.i(TAG, "Active sessions: ${list.joinToString { it.packageName }.ifEmpty { "none" }}")
        if (list.none { it.packageName == MediaState.YOUTUBE_MUSIC }) {
            Log.i(TAG, "YouTube Music exposes no active media session right now")
        }
        publish()
    }

    private fun MediaController.info(): SessionInfo {
        val pb = playbackState
        val md = metadata
        val label = runCatching {
            app.packageManager.run { getApplicationLabel(getApplicationInfo(packageName, 0)).toString() }
        }.getOrDefault(packageName)
        return SessionInfo(
            packageName = packageName, label = label,
            state = pb?.state ?: PlaybackState.STATE_NONE,
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE),
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            mediaId = md?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),
            position = pb?.position ?: 0,
            queueItemId = pb?.activeQueueItemId ?: -1,
            actions = pb?.actions ?: 0,
        )
    }

    private fun targetController(): MediaController? =
        controllers.firstOrNull { it.packageName == MediaState.YOUTUBE_MUSIC } ?: controllers.firstOrNull()

    private fun publish() {
        val sessions = controllers.map { it.info() }
        val target = sessions.firstOrNull { it.packageName == MediaState.YOUTUBE_MUSIC } ?: sessions.firstOrNull()
        _state.update { it.copy(listenerAccess = listening, sessions = sessions, target = target) }
        checkPending(sessions)
    }

    fun send(cmd: MediaCommand) { main.post { send(cmd, route, isRetry = false) } }

    private fun send(cmd: MediaCommand, requested: Route, isRetry: Boolean) {
        val controller = targetController()
        val before = controller?.info()
        val wasPlaying = before?.state == PlaybackState.STATE_PLAYING
        val via = when (requested) {
            Route.AUTO -> if (controller != null) Route.SESSION else Route.MEDIA_KEY
            Route.SESSION -> if (controller != null) Route.SESSION else {
                record(CommandRecord(cmd, Route.SESSION, CommandStatus.NO_RESPONSE, "No media session visible to control"))
                return
            }
            Route.MEDIA_KEY -> Route.MEDIA_KEY
        }

        if (via == Route.SESSION) controller!!.transportControls.run {
            when (cmd) {
                MediaCommand.PREVIOUS -> skipToPrevious()
                MediaCommand.NEXT -> skipToNext()
                MediaCommand.PLAY_PAUSE -> if (wasPlaying) pause() else play()
            }
        } else dispatchMediaKey(cmd)

        main.removeCallbacks(timeout)
        if (before == null) {
            pending = null
            record(CommandRecord(cmd, via, CommandStatus.UNVERIFIABLE, "Media key dispatched; " +
                if (listening) "no active session to confirm it" else "sessions hidden (grant notification access)"))
            return
        }
        pending = Pending(cmd, via, before.packageName, before, wasPlaying)
        record(CommandRecord(cmd, via, CommandStatus.PENDING,
            "${if (isRetry) "Retry " else ""}sent to ${before.label}, waiting for state change"))
        main.postDelayed(timeout, VERIFY_TIMEOUT_MS)
    }

    /** Same entry point the system uses for Bluetooth AVRCP / headset keys: routed to the media-button session. */
    private fun dispatchMediaKey(cmd: MediaCommand) {
        val code = when (cmd) {
            MediaCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            MediaCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommand.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val am = app.getSystemService(AudioManager::class.java)
        val t = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0))
    }

    private fun checkPending(sessions: List<SessionInfo>) {
        val p = pending ?: return
        val now = sessions.firstOrNull { it.packageName == p.pkg } ?: return
        if (CommandVerifier.isConfirmed(p.cmd, p.wasPlaying, p.before, now)) {
            main.removeCallbacks(timeout)
            pending = null
            record(CommandRecord(p.cmd, p.via, CommandStatus.CONFIRMED,
                "${now.label} reported ${stateName(now.state)}${now.title?.let { ": $it" } ?: ""}"))
        }
    }

    private fun onVerifyTimeout() {
        val p = pending ?: return
        pending = null
        // Auto: the session ignored TransportControls; try the Bluetooth-style media key path once.
        if (route == Route.AUTO && p.via == Route.SESSION) {
            Log.i(TAG, "${p.cmd} via session got no response; retrying as media key")
            send(p.cmd, Route.MEDIA_KEY, isRetry = true)
            return
        }
        record(CommandRecord(p.cmd, p.via, CommandStatus.NO_RESPONSE,
            "No state change reported within ${VERIFY_TIMEOUT_MS / 1000.0}s"))
    }

    private fun record(r: CommandRecord) {
        Log.i(TAG, "${r.command} via ${r.via}: ${r.status} – ${r.detail}")
        _state.update { it.copy(lastCommand = r) }
    }

    fun stateName(state: Int): String = when (state) {
        PlaybackState.STATE_PLAYING -> "Playing"
        PlaybackState.STATE_PAUSED -> "Paused"
        PlaybackState.STATE_STOPPED -> "Stopped"
        PlaybackState.STATE_BUFFERING -> "Buffering"
        PlaybackState.STATE_CONNECTING -> "Connecting"
        PlaybackState.STATE_ERROR -> "Error"
        PlaybackState.STATE_SKIPPING_TO_NEXT -> "Skipping next"
        PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> "Skipping previous"
        PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> "Skipping"
        PlaybackState.STATE_FAST_FORWARDING -> "Fast-forwarding"
        PlaybackState.STATE_REWINDING -> "Rewinding"
        else -> "None"
    }
}
