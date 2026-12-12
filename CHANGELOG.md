# Changelog

All notable changes to this project are documented in this file.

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
