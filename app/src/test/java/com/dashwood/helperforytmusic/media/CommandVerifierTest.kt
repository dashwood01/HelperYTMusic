package com.dashwood.helperforytmusic.media

import android.media.session.PlaybackState
import com.dashwood.helperforytmusic.model.MediaCommand
import com.dashwood.helperforytmusic.model.SessionInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandVerifierTest {
    private val base = SessionInfo("p", "P", PlaybackState.STATE_PLAYING, "Song A", "X", "a", 60_000, 1, 0)

    @Test fun playPauseNeedsMatchingState() {
        assertTrue(CommandVerifier.isConfirmed(MediaCommand.PLAY_PAUSE, true, base, base.copy(state = PlaybackState.STATE_PAUSED)))
        assertFalse(CommandVerifier.isConfirmed(MediaCommand.PLAY_PAUSE, true, base, base))
        val paused = base.copy(state = PlaybackState.STATE_PAUSED)
        assertTrue(CommandVerifier.isConfirmed(MediaCommand.PLAY_PAUSE, false, paused, base))
        assertFalse(CommandVerifier.isConfirmed(MediaCommand.PLAY_PAUSE, false, paused, paused.copy(state = PlaybackState.STATE_BUFFERING)))
    }

    @Test fun skipNeedsTrackChange() {
        assertFalse(CommandVerifier.isConfirmed(MediaCommand.NEXT, true, base, base.copy(position = 61_000)))
        assertTrue(CommandVerifier.isConfirmed(MediaCommand.NEXT, true, base, base.copy(title = "Song B", mediaId = "b")))
        assertTrue(CommandVerifier.isConfirmed(MediaCommand.NEXT, true, base, base.copy(queueItemId = 2)))
        assertTrue(CommandVerifier.isConfirmed(MediaCommand.PREVIOUS, true, base, base.copy(position = 0)))
        assertFalse(CommandVerifier.isConfirmed(MediaCommand.NEXT, true, base, base.copy(position = 0)))
    }
}
