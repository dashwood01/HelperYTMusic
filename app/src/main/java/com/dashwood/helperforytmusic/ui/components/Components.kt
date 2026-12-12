package com.dashwood.helperforytmusic.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dashwood.helperforytmusic.model.MediaCommand
import com.dashwood.helperforytmusic.ui.theme.Mono
import com.dashwood.helperforytmusic.ui.theme.Muted

@Composable
fun SectionCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
fun StatusDot(color: Color, size: Dp = 10.dp) {
    val c by animateColorAsState(color, label = "dot")
    Box(Modifier.size(size).background(c, CircleShape))
}

/** Label on the left, technical value (mono) on the right, optional status color. */
@Composable
fun InfoRow(label: String, value: String, dot: Color? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        dot?.let { StatusDot(it, 8.dp) }
        Text(value, fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.invoke()
    }
}

@Composable
fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = Muted)

/** Previous / play-pause / next, shared by the main screen and the floating panel. */
@Composable
fun TransportButtons(
    playing: Boolean, haptics: Boolean, size: Dp,
    playColor: Color = MaterialTheme.colorScheme.primary,
    playIconColor: Color = contentColorFor(playColor),
    onCommand: (MediaCommand) -> Unit,
) {
    val view = LocalView.current
    fun tap(c: MediaCommand) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onCommand(c)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size * 0.15f)) {
        IconButton(onClick = { tap(MediaCommand.PREVIOUS) }, modifier = Modifier.size(size)) {
            Icon(Icons.Rounded.SkipPrevious, "Previous track", Modifier.size(size * 0.6f))
        }
        FilledIconButton(
            onClick = { tap(MediaCommand.PLAY_PAUSE) }, modifier = Modifier.size(size * 1.2f),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = playColor, contentColor = playIconColor),
        ) {
            AnimatedContent(playing, transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "pp") { p ->
                Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (p) "Pause" else "Play", Modifier.size(size * 0.65f))
            }
        }
        IconButton(onClick = { tap(MediaCommand.NEXT) }, modifier = Modifier.size(size)) {
            Icon(Icons.Rounded.SkipNext, "Next track", Modifier.size(size * 0.6f))
        }
    }
}
