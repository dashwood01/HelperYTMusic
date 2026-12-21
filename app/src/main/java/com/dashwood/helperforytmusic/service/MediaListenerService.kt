package com.dashwood.helperforytmusic.service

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
            .map { it.packageName }
            .distinct()
    }

    companion object {
        private val _notifyingApps = MutableStateFlow(emptyList<String>())
        /** Package names, most recent last, one entry per app. */
        val notifyingApps: StateFlow<List<String>> = _notifyingApps.asStateFlow()
    }
}
