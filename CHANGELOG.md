# Changelog

All notable changes to this project are documented in this file.

---

## [1.1.0] - 2026-12-21

### Features

- Dark screen shows the **notification icon of each app that has notifications** (WhatsApp, Telegram,
  Instagram...) under the buttons: the same icon and color the app shows in the status bar and notification shade. Only package names are used; notification contents are never read. Ongoing notifications (players,
  downloads, services) are left out
- New setting **Buttons in notification**: show or hide previous / play-pause / next / close in the notification
  (off = song title and artist only)
- Notification and lock-screen controls now show **icons**: expanded view has previous / play-pause / next / close
  icon buttons with a label under each, collapsed view has compact previous / play-pause / next icons. Android 13+
  showed text-only buttons before, because a MediaStyle notification without a media session falls back to the
  plain template

### Fixes

- Helper sometimes did not shut down: the 2-minute idle timer used uptime, which stops while the phone sleeps, so
  with the screen off it never fired. It is now an `AlarmManager` (elapsed-realtime) timer
- Helper sometimes did not start automatically: auto-start only reacted to the moment playback began, so a start
  the system refused was never retried. It now re-checks on every YouTube Music session update and after the
  service stops
- *Close* in the notification keeps the helper closed until YouTube Music stops playing, instead of relying on
  timing

---

## [1.0.0]

### Features

- Dark screen for YouTube Music: pure black full-screen overlay with previous / play-pause / next, status and navigation bars hidden; long-press to exit
- Dark-screen button opacity follows the ambient light sensor (faint in the dark, fully opaque in sunlight)
- Starts automatically only when YouTube Music starts playing; shuts down after 2 minutes without playback and when YouTube Music's session ends
- Notification and lock-screen playback controls with command confirmation (session, media key or auto route)
- Optional lowest system brightness while the dark screen is shown (off by default)

### Improvements

- Renamed the app to HelperForYTMusic (package `com.dashwood.helperforytmusic`)
- Removed the floating control panel
- Release build signed via `keystore.properties`, falling back to the debug key
