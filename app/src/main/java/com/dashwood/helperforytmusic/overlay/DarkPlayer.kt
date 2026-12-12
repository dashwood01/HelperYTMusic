package com.dashwood.helperforytmusic.overlay

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.session.PlaybackState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dashwood.helperforytmusic.model.MediaCommand
import com.dashwood.helperforytmusic.model.MediaState
import com.dashwood.helperforytmusic.ui.components.TransportButtons
import kotlin.math.log10

/**
 * Pure black (OLED pixels off) with three large white buttons. Their opacity follows the ambient light sensor:
 * faint in a dark room, fully opaque in sunlight. Long-press anywhere to exit.
 */
@Composable
fun DarkPlayer(media: MediaState, haptics: Boolean, onCommand: (MediaCommand) -> Unit, onExit: () -> Unit) {
    val lux = rememberAmbientLux()
    val alpha by animateFloatAsState(lux?.let(::buttonAlpha) ?: 1f, tween(600), label = "buttonAlpha")
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures(onLongPress = { onExit() }) },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(Modifier.alpha(alpha)) {
                TransportButtons(
                    playing = media.youTubeMusic?.state == PlaybackState.STATE_PLAYING,
                    haptics = haptics, size = 96.dp, playColor = Color.White, playIconColor = Color.Black, onCommand = onCommand,
                )
            }
        }
    }
}

/** Ambient light in lux while the dark screen is shown; null when the device has no light sensor. */
@Composable
private fun rememberAmbientLux(): Float? {
    val sm = LocalContext.current.getSystemService(SensorManager::class.java)
    val sensor = remember { sm?.getDefaultSensor(Sensor.TYPE_LIGHT) } ?: return null
    var lux by remember { mutableFloatStateOf(-1f) }
    DisposableEffect(sensor) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { lux = e.values[0] }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        // Registered only while the dark screen is on screen; SENSOR_DELAY_NORMAL is the cheapest rate.
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sm.unregisterListener(listener) }
    }
    return lux.takeIf { it >= 0f }
}

/** Log scale: dark room (~0 lux) 0.25, indoor (~300 lux) ~0.7, daylight (10 000+ lux) 1.0. */
internal fun buttonAlpha(lux: Float): Float =
    (MIN_ALPHA + (1f - MIN_ALPHA) * log10(1f + lux.coerceAtLeast(0f)) / 4f).coerceIn(MIN_ALPHA, 1f)

private const val MIN_ALPHA = 0.25f
