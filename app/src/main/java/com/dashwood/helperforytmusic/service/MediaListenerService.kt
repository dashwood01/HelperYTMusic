package com.dashwood.helperforytmusic.service

import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.dashwood.helperforytmusic.media.MediaHub
import com.dashwood.helperforytmusic.model.MediaState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Authorizes this app for MediaSessionManager.getActiveSessions() and tells the dark screen which apps have
 * notifications. Only package names are kept; notification contents are never read or stored.
 */
/** The status-bar icon an app shows in its notification (e.g. WhatsApp's logo) and its accent color. */
class NotifyingApp(val packageName: String, val smallIcon: Icon?, val color: Int)

class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() { MediaHub.connect(); publishApps() }
    override fun onListenerDisconnected() {
        MediaHub.disconnect("Notification listener disconnected")
        _notifyingApps.value = emptyList()
    }
    override fun onNotificationPosted(sbn: StatusBarNotification?) = publishApps()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publishApps()

    /** Apps with a dismissable notification (messages etc.); ongoing ones are players, downloads, services. */
    private fun publishApps() {
        _notifyingApps.value = runCatching { activeNotifications }.getOrNull().orEmpty()
            .filter { !it.isOngoing && it.packageName != packageName && it.packageName != MediaState.YOUTUBE_MUSIC }
            .sortedBy { it.postTime }
            .associateBy { it.packageName } // newest notification per app wins
            .values.map { NotifyingApp(it.packageName, it.notification.smallIcon, it.notification.color) }
    }

    companion object {
        private val _notifyingApps = MutableStateFlow(emptyList<NotifyingApp>())
        /** One entry per app, most recent last. */
        val notifyingApps: StateFlow<List<NotifyingApp>> = _notifyingApps.asStateFlow()
    }
}
