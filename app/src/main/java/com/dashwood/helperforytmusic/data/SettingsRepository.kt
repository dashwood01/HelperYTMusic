package com.dashwood.helperforytmusic.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dashwood.helperforytmusic.model.AppSettings
import com.dashwood.helperforytmusic.model.Route
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

object SettingsRepository {
    private val LOCK = booleanPreferencesKey("lock_screen")
    private val HAPTICS = booleanPreferencesKey("haptics")
    private val DARK = booleanPreferencesKey("dark_screen")
    private val DIM = booleanPreferencesKey("dim_brightness")
    private val NOTIF_BUTTONS = booleanPreferencesKey("notification_buttons")
    private val ROUTE = stringPreferencesKey("route")

    fun flow(context: Context): Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            lockScreen = p[LOCK] ?: d.lockScreen,
            haptics = p[HAPTICS] ?: d.haptics,
            darkScreen = p[DARK] ?: d.darkScreen,
            dimBrightness = p[DIM] ?: d.dimBrightness,
            notificationButtons = p[NOTIF_BUTTONS] ?: d.notificationButtons,
            route = p[ROUTE]?.let { runCatching { Route.valueOf(it) }.getOrNull() } ?: d.route,
        )
    }

    suspend fun update(context: Context, s: AppSettings) {
        context.dataStore.edit { p ->
            p[LOCK] = s.lockScreen; p[HAPTICS] = s.haptics; p[ROUTE] = s.route.name
            p[DARK] = s.darkScreen; p[DIM] = s.dimBrightness; p[NOTIF_BUTTONS] = s.notificationButtons
        }
    }
}
