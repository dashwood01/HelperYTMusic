package com.dashwood.helperforytmusic.service

import android.service.notification.NotificationListenerService
import com.dashwood.helperforytmusic.media.MediaHub

/**
 * Exists only so the user can authorize this app for MediaSessionManager.getActiveSessions().
 * Notification contents are never read or stored.
 */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() { MediaHub.connect() }
    override fun onListenerDisconnected() { MediaHub.disconnect("Notification listener disconnected") }
}
