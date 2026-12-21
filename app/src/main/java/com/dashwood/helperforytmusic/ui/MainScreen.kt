package com.dashwood.helperforytmusic.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.PlaybackState
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dashwood.helperforytmusic.BuildConfig
import com.dashwood.helperforytmusic.media.MediaHub
import com.dashwood.helperforytmusic.model.AppSettings
import com.dashwood.helperforytmusic.model.CommandStatus
import com.dashwood.helperforytmusic.model.MediaState
import com.dashwood.helperforytmusic.model.Route
import com.dashwood.helperforytmusic.model.SessionInfo
import com.dashwood.helperforytmusic.service.MediaListenerService
import com.dashwood.helperforytmusic.ui.components.Hint
import com.dashwood.helperforytmusic.ui.components.InfoRow
import com.dashwood.helperforytmusic.ui.components.SectionCard
import com.dashwood.helperforytmusic.ui.components.StatusDot
import com.dashwood.helperforytmusic.ui.components.TransportButtons
import com.dashwood.helperforytmusic.ui.theme.Mono
import com.dashwood.helperforytmusic.ui.theme.Muted
import com.dashwood.helperforytmusic.ui.theme.Ok
import com.dashwood.helperforytmusic.ui.theme.Orange
import com.dashwood.helperforytmusic.ui.theme.Warn
import java.text.DateFormat
import java.util.Date

@Composable
fun MainScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val media by vm.media.collectAsStateWithLifecycle()
    val running by vm.serviceRunning.collectAsStateWithLifecycle()
    val perms by vm.permissions.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else ctx.open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Box(contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header(running)

            SectionCard("Status") {
                Hint(if (running) "Running: YouTube Music is active" else
                    "Starts by itself when YouTube Music starts playing; stops after 2 minutes without playback")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PermissionRow("Overlay permission", perms.overlay) { ctx.openOverlaySettings() }
                PermissionRow("Notification access (sessions)", perms.listener) { ctx.openListenerSettings() }
                PermissionRow("Notifications / lock screen", perms.notifications) { askNotifications() }
                PermissionRow("Modify settings (dim screen)", perms.brightness) {
                    ctx.open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:${ctx.packageName}".toUri()))
                }
                InfoRow("Media session", sessionStatus(media),
                    dot = if (media.youTubeMusic != null) Ok else if (media.listenerAccess) Orange else Warn)
                InfoRow("Detected app", media.target?.label ?: "—")
                AnimatedVisibility(!perms.listener) {
                    Hint("Android only lets a normal app see other apps' media sessions (MediaSessionManager) after you enable " +
                        "it as a notification listener. Only app names of notifications are used (icons on the dark screen); contents are never read. If the switch is greyed out " +
                        "(Android 13+ restricted settings), open App info → ⋮ → Allow restricted settings first.")
                }
                AnimatedVisibility(perms.listener && media.youTubeMusic == null) {
                    Hint("YouTube Music currently exposes no active media session. Commands will be sent as media keys " +
                        "(the Bluetooth route) and cannot be verified.")
                }
            }

            PlaybackCard(media, settings, vm)
            SettingsCard(settings, vm::update)
            DiagnosticsCard(media)
            Spacer(Modifier.size(8.dp))
        }
      }
    }
}

@Composable
private fun Header(running: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("HelperForYTMusic", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp)
            Text("v${BuildConfig.VERSION_NAME}", fontFamily = Mono, fontSize = 12.sp, color = Muted)
        }
        Row(
            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusDot(if (running) Ok else Muted)
            Text(if (running) "Running" else "Stopped", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onGrant: () -> Unit) =
    InfoRow(label, if (granted) "Granted" else "Missing", dot = if (granted) Ok else Warn,
        trailing = if (granted) null else ({ TextButton(onClick = onGrant) { Text("Grant") } }))

@Composable
private fun PlaybackCard(media: MediaState, settings: AppSettings, vm: MainViewModel) {
    val yt = media.youTubeMusic
    SectionCard("Playback controls", Modifier.animateContentSize()) {
        Text(yt?.title ?: "Nothing reported", style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(yt?.artist ?: if (yt == null) "YouTube Music session not visible" else "Unknown artist", color = Muted, maxLines = 1)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TransportButtons(yt?.state == PlaybackState.STATE_PLAYING, settings.haptics, 56.dp, onCommand = vm::send)
        }
        media.lastCommand?.let {
            InfoRow("Result", it.status.name.lowercase().replace('_', ' '), dot = statusColor(it.status))
        }
    }
}

@Composable
private fun SettingsCard(s: AppSettings, update: (AppSettings) -> Unit) = SectionCard("Settings") {
    ToggleRow("Dark screen while playing", "Black full screen, status and navigation bars hidden. Long-press to exit", s.darkScreen) { update(s.copy(darkScreen = it)) }
    ToggleRow("Lowest brightness on dark screen", "Saves a little battery, but buttons are hard to see in sunlight", s.dimBrightness) { update(s.copy(dimBrightness = it)) }
    ToggleRow("Buttons in notification", "Previous / play-pause / next in the notification. Off = song title only", s.notificationButtons) { update(s.copy(notificationButtons = it)) }
    ToggleRow("Controls on lock screen", "Public notification with previous / play-pause / next", s.lockScreen) { update(s.copy(lockScreen = it)) }
    ToggleRow("Haptic feedback", null, s.haptics) { update(s.copy(haptics = it)) }
    Text("Command route", fontWeight = FontWeight.Medium)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        Route.entries.forEachIndexed { i, r ->
            SegmentedButton(selected = s.route == r, onClick = { update(s.copy(route = r)) },
                shape = SegmentedButtonDefaults.itemShape(i, Route.entries.size)) { Text(r.label) }
        }
    }
    Hint(when (s.route) {
        Route.AUTO -> "Session TransportControls first; if no state change is reported, retries once as a media key."
        Route.SESSION -> "Only MediaController.TransportControls on the detected session."
        Route.MEDIA_KEY -> "AudioManager media key events: the same route Bluetooth AVRCP / car stereo buttons use."
    })
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            subtitle?.let { Hint(it) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }

@Composable
private fun DiagnosticsCard(media: MediaState) = SectionCard("Diagnostics") {
    val yt = media.youTubeMusic
    InfoRow("Session access", if (media.listenerAccess) "listener connected" else "no access", dot = if (media.listenerAccess) Ok else Warn)
    InfoRow("Playback state", media.target?.let { "${MediaHub.stateName(it.state)} (${it.state})" } ?: "unknown")
    InfoRow("YouTube Music controllable", controllable(yt), dot = if (yt != null) Ok else Warn)
    Text("Detected sessions", fontWeight = FontWeight.Medium)
    if (media.sessions.isEmpty()) Hint(if (media.listenerAccess) "No active media sessions" else "Hidden: notification access required")
    media.sessions.forEach { s ->
        Text("• ${s.packageName}\n  ${MediaHub.stateName(s.state)} · ${s.title ?: "no metadata"} · actions=0x${s.actions.toString(16)}",
            fontFamily = Mono, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text("Last media command", fontWeight = FontWeight.Medium)
    media.lastCommand?.let {
        Text("${DateFormat.getTimeInstance().format(Date(it.timeMillis))}  ${it.command} via ${it.via.label}\n${it.status}: ${it.detail}",
            fontFamily = Mono, fontSize = 11.sp, color = statusColor(it.status))
    } ?: Hint("None yet")
}

private fun sessionStatus(m: MediaState) = when {
    !m.listenerAccess -> "Not visible"
    m.youTubeMusic != null -> "YouTube Music active"
    m.sessions.isNotEmpty() -> "${m.sessions.size} other session(s)"
    else -> "No sessions"
}

private fun controllable(s: SessionInfo?): String {
    if (s == null) return "No – no session"
    val a = s.actions
    val names = listOf(
        PlaybackState.ACTION_SKIP_TO_PREVIOUS to "prev", PlaybackState.ACTION_PLAY to "play",
        PlaybackState.ACTION_PAUSE to "pause", PlaybackState.ACTION_SKIP_TO_NEXT to "next",
    ).filter { a and it.first != 0L }.map { it.second }
    return if (names.isEmpty()) "Session, no actions" else "Yes: ${names.joinToString("/")}"
}

private fun statusColor(s: CommandStatus) = when (s) {
    CommandStatus.CONFIRMED -> Ok
    CommandStatus.PENDING -> Orange
    CommandStatus.NO_RESPONSE -> Warn
    CommandStatus.UNVERIFIABLE -> Muted
}

private fun Context.open(intent: Intent, fallback: Intent? = null) {
    try { startActivity(intent) } catch (_: ActivityNotFoundException) { fallback?.let { runCatching { startActivity(it) } } }
}

private fun Context.openOverlaySettings() =
    open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))

private fun Context.openListenerSettings() {
    val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    if (Build.VERSION.SDK_INT >= 30) open(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(this, MediaListenerService::class.java).flattenToString(),
        ), list,
    ) else open(list)
}
