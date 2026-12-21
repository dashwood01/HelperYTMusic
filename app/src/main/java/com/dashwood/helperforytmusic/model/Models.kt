package com.dashwood.helperforytmusic.model

enum class MediaCommand { PREVIOUS, PLAY_PAUSE, NEXT }

/** How a command reaches the player. */
enum class Route(val label: String) {
    AUTO("Auto"),
    /** MediaController.TransportControls on the detected session. */
    SESSION("Session"),
    /** AudioManager.dispatchMediaKeyEvent: the same path Bluetooth AVRCP / car stereo keys take. */
    MEDIA_KEY("Media key"),
}

enum class CommandStatus { PENDING, CONFIRMED, NO_RESPONSE, UNVERIFIABLE }

data class CommandRecord(
    val command: MediaCommand,
    val via: Route,
    val status: CommandStatus,
    val detail: String,
    val timeMillis: Long = System.currentTimeMillis(),
)

/** What a session actually reports; never synthesized. */
data class SessionInfo(
    val packageName: String,
    val label: String,
    val state: Int,
    val title: String?,
    val artist: String?,
    val mediaId: String?,
    val position: Long,
    val queueItemId: Long,
    val actions: Long,
)

data class MediaState(
    val listenerAccess: Boolean = false,
    val sessions: List<SessionInfo> = emptyList(),
    /** YouTube Music's session if present, else the top-priority session. */
    val target: SessionInfo? = null,
    val lastCommand: CommandRecord? = null,
) {
    val youTubeMusic: SessionInfo? get() = sessions.firstOrNull { it.packageName == YOUTUBE_MUSIC }

    companion object {
        const val YOUTUBE_MUSIC = "com.google.android.apps.youtube.music"
    }
}

data class AppSettings(
    val lockScreen: Boolean = true,
    val haptics: Boolean = true,
    /** Full-screen black controls (system bars hidden) while YouTube Music plays. */
    val darkScreen: Boolean = true,
    /** Also drop system brightness to minimum on the dark screen (hard to read in sunlight). */
    val dimBrightness: Boolean = false,
    /** Previous / play-pause / next buttons in the notification; off = title and artist only. */
    val notificationButtons: Boolean = true,
    val route: Route = Route.AUTO,
)
