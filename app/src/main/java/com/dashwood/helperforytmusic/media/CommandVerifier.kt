package com.dashwood.helperforytmusic.media

import android.media.session.PlaybackState
import com.dashwood.helperforytmusic.model.MediaCommand
import com.dashwood.helperforytmusic.model.SessionInfo

/** Decides from real session reports whether a command took effect. Pure, so it is unit-tested. */
object CommandVerifier {
    fun isConfirmed(cmd: MediaCommand, wasPlaying: Boolean, before: SessionInfo, after: SessionInfo): Boolean =
        when (cmd) {
            MediaCommand.PLAY_PAUSE ->
                if (wasPlaying) after.state == PlaybackState.STATE_PAUSED || after.state == PlaybackState.STATE_STOPPED
                else after.state == PlaybackState.STATE_PLAYING
            MediaCommand.NEXT, MediaCommand.PREVIOUS ->
                after.mediaId != before.mediaId || after.title != before.title ||
                    after.queueItemId != before.queueItemId ||
                    after.state == PlaybackState.STATE_SKIPPING_TO_NEXT ||
                    after.state == PlaybackState.STATE_SKIPPING_TO_PREVIOUS ||
                    // "Previous" usually restarts the current track first.
                    (cmd == MediaCommand.PREVIOUS && before.position > 5_000 && after.position < 3_000)
        }
}
