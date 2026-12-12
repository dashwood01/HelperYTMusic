package com.dashwood.helperforytmusic.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dashwood.helperforytmusic.media.MediaHub
import com.dashwood.helperforytmusic.model.MediaCommand

/** Notification / lock-screen buttons. */
class MediaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val cmd = intent.getStringExtra(EXTRA_COMMAND)?.let { runCatching { MediaCommand.valueOf(it) }.getOrNull() } ?: return
        MediaHub.send(cmd)
    }

    companion object { const val EXTRA_COMMAND = "command" }
}
