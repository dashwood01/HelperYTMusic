# HelperForYTMusic: YouTube Music dark screen and notification controls for Android

<!-- Search summary (also used by GitHub/Google snippets) -->
**HelperForYTMusic** is a free, open-source Android app that adds a black OLED "dark screen" with big
previous / play-pause / next buttons on top of YouTube Music, shows which apps (WhatsApp, Telegram, Instagram...)
have new notifications right on the black screen, and adds icon playback controls in the notification and on
the lock screen. Ideal for driving, cycling, running or listening in direct sunlight, and to save battery on AMOLED
screens. No ads, no tracking, no internet permission.

A small Android helper for **YouTube Music**. When music starts playing it covers the screen with a pure-black
"dark screen" that has only three big buttons: **previous**, **play/pause** and **next**. The status bar and the
navigation bar are hidden, so the whole screen is black (OLED pixels off) and the buttons are bright white, easy to
see even in direct sunlight.

YouTube Music stays in the foreground underneath the dark screen, so playback continues while the screen shows
nothing but the controls.

> Not affiliated with, endorsed by, or connected to Google or YouTube. "YouTube Music" is a trademark of Google LLC.

## Features

- **Starts by itself, only when YouTube Music is playing.** No floating buttons, no manual start. The helper wakes up
  when YouTube Music begins playing and shuts down when YouTube Music's media session ends.
- **Battery saver**: if YouTube Music stays paused for **2 minutes**, the helper shuts down (dark screen and
  notification disappear). It starts again by itself as soon as you press play. The timer keeps counting while the
  phone sleeps, so the helper also shuts down when the screen is off.
- **Light-sensor button opacity**: the dark-screen buttons follow the ambient light sensor: faint in a dark room,
  fully opaque white in sunlight. The sensor is only read while the dark screen is shown.
- **Dark screen**: pure black, status and navigation bars hidden (swipe from the edge to show them briefly),
  three large high-contrast buttons, screen kept awake only while music is playing. **Long-press anywhere to exit.**
- **See your notifications on the dark screen**: below the buttons, each app that has notifications (WhatsApp,
  Telegram, Instagram, Gmail...) shows the same icon, in the same color, that it shows in the status bar and
  notification shade, so you know a message arrived without leaving the black screen. Only the icon is shown;
  message contents are never read. Players, downloads and other ongoing notifications
  are left out.
- **Notification and lock-screen controls with icons**: previous / play-pause / next / close as icon buttons with a
  label under each (expanded), and compact icon buttons when collapsed. Works the same on every Android version,
  including Android 13+ where plain notification actions are text-only.
- **Optional lowest brightness** on the dark screen (off by default, because it makes the buttons hard to see in sunlight).
- **Command routes**: *Auto* (default), *Session* or *Media key*. Each command shows whether YouTube Music confirmed it.
- Haptic feedback, diagnostics screen, no internet permission, no ads, no tracking.

## Requirements

- Android 8.0 (API 26) or newer
- YouTube Music (`com.google.android.apps.youtube.music`) installed

## Install

1. Download `HelperForYTMusic-vX.Y.Z.apk` from the [Releases](../../releases) page.
2. Open it on your phone and allow installing from this source.
3. Open **HelperForYTMusic** once and grant the permissions below with the **Grant** buttons.
4. Play something in YouTube Music: the dark screen appears.

If the *Notification access* switch is greyed out (Android 13+ "restricted settings" for sideloaded apps):
**App info → ⋮ → Allow restricted settings**, then grant it again.

## How to use

1. Open YouTube Music and play a song. Within a second the dark screen covers the display.
2. Use the three buttons: **⏮ previous**, **⏯ play / pause**, **⏭ next**.
3. **Long-press anywhere** on the black area to close the dark screen and get back to YouTube Music.
   It comes back the next time playback starts.
4. Swipe from the top or bottom edge to see the status / navigation bar for a moment; they hide again by themselves.
5. Pressing **Home** or **Power** works as usual. While music plays the screen stays awake; when paused it can turn off normally.
6. Pause for 2 minutes and the helper shuts itself down to save battery; press play again and it returns.

You can also control playback from the notification and the lock screen.

## Settings

| Setting | Default | What it does |
|---|---|---|
| Dark screen while playing | On | Show the black full-screen controls when YouTube Music starts playing. Off = notification controls only |
| Lowest brightness on dark screen | Off | Drops system brightness to minimum while the dark screen is shown and restores it afterwards. Needs *Modify system settings*. Makes buttons hard to see in sunlight |
| Buttons in notification | On | Show previous / play-pause / next (and close) buttons in the notification. Off = song title and artist only |
| Controls on lock screen | On | Show the previous / play-pause / next notification on the lock screen |
| Haptic feedback | On | Short vibration on each button press |
| Command route | Auto | *Auto*: session first, one media-key retry if YouTube Music doesn't react. *Session*: session only. *Media key*: Bluetooth-style media keys only |

The **Diagnostics** card on the main screen shows the detected media sessions, the playback state and the result of the last command.

## Permissions

| Permission | Why |
|---|---|
| Display over other apps (`SYSTEM_ALERT_WINDOW`) | Draws the dark screen above YouTube Music and lets the helper start in the background |
| Notification access (listener) | The only supported way for a normal app to see YouTube Music's media session (`MediaSessionManager.getActiveSessions`), and to know which apps have notifications so their icons appear on the dark screen. Only package names are used; notification contents are never read. |
| Notifications (`POST_NOTIFICATIONS`, Android 13+) | Notification and lock-screen buttons |
| Modify system settings (`WRITE_SETTINGS`) | Only used if you turn on *Lowest brightness on dark screen*; the old brightness is restored afterwards |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps the helper alive while YouTube Music is in front |

## How it works

- `MediaListenerService` (notification listener) gives access to active media sessions; `MediaHub` watches
  YouTube Music's session. The listener also publishes the package names of apps with dismissable notifications,
  with each one's notification small icon and color, which `DarkPlayer` draws under the buttons. A launcher-intent
  `<queries>` entry lets Android 11+ load other apps' icons.
- `App` starts `OverlayService` while YouTube Music is *playing* and re-checks on every session update, so a start the
  system refused is retried on the next track or state change. *Close* in the notification keeps it closed until
  playback stops. The service stops itself when the session disappears, reports *stopped*, or has not been playing
  for 2 minutes (an `AlarmManager` timer, so it also fires after the phone has been asleep).
- The notification uses its own layouts (`notification_small.xml`, `notification_big.xml`) with
  `DecoratedCustomViewStyle`, so the buttons always show icons.
- `OverlayService` shows the dark screen (`DarkPlayer`) as a full-screen focusable overlay window and hides the
  system bars in immersive mode. It never creates its own `MediaSession`, so YouTube Music's own session and
  media-button priority are untouched.
- Commands go through `MediaController.TransportControls` on YouTube Music's session; in *Auto* mode, if no state
  change is reported within 2.5 s, one media-key retry is sent through `AudioManager.dispatchMediaKeyEvent`
  (the same path Bluetooth / car-stereo buttons use).

## Troubleshooting

| Problem | Fix |
|---|---|
| Dark screen never appears | Grant all permissions in the app (green dots). Check *Dark screen while playing* is on. Make sure YouTube Music is actually playing |
| "Notification access" switch is greyed out | App info → ⋮ → **Allow restricted settings**, then grant again (Android 13+) |
| Helper doesn't shut down after YouTube Music is closed | It stops when YouTube Music's session ends, or 2 minutes after playback stops. Update to 1.1.0+: older versions could stay running while the phone slept. Make sure the old *Background YouTube Music Glitch* app is uninstalled |
| Helper doesn't come back after the 2-minute idle shutdown | Some Android 15+ phones block background starts. Open the app once or play from inside YouTube Music. `adb logcat -s OverlayService` shows "Not allowed to start…" when this happens |
| Status / navigation bar still visible | Some Android versions/skins don't let overlays hide the system bars. Everything else still works |
| Buttons look too dim | They follow the light sensor; cover/uncover the sensor to test. Turn off *Lowest brightness on dark screen* |
| Battery optimisation kills the helper | Settings → Apps → HelperForYTMusic → Battery → **Unrestricted** |
| `INSTALL_PARSE_FAILED_NO_CERTIFICATES` | You installed an unsigned APK. Use the APK from Releases or `app-release.apk` (signed), not `*-unsigned.apk` |

## Privacy

No internet permission, no analytics, no ads. The app only reads YouTube Music's media session (title, artist,
playback state) to show the controls, and the package names of apps with notifications to show their icons on the
dark screen. Notification contents (titles, messages) are never read or stored. Nothing leaves the phone.

## Build from source

```bash
git clone git@github.com:dashwood01/HelperYTMusic.git
cd HelperYTMusic
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release build: `./gradlew assembleRelease` writes `app/build/outputs/apk/release/app-release.apk`.
To sign it with your own key, create a keystore and a `keystore.properties` next to `settings.gradle.kts`
(both are git-ignored); without that file the release APK is signed with the local debug key.

```bash
keytool -genkeypair -keystore release.jks -alias helperforytmusic -keyalg RSA -keysize 4096 -validity 10000
printf 'storeFile=release.jks\nstorePassword=YOUR_PASSWORD\nkeyAlias=helperforytmusic\nkeyPassword=YOUR_PASSWORD\n' > keystore.properties
```

Useful during testing:

```bash
P=com.dashwood.helperforytmusic
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell cmd notification allow_listener $P/$P.service.MediaListenerService
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb logcat -s MediaHub OverlayService
```

## Keywords

YouTube Music dark screen, YouTube Music black screen, notification icons on black screen, WhatsApp Telegram
notifications while driving, OLED black screen music controls, YouTube Music notification
controls, lock screen music controls, YouTube Music helper Android, big buttons music player overlay, driving mode
music controls, sunlight readable controls, battery saving AMOLED, open source Android APK.

## License

[MIT](LICENSE): free to use, modify and share.
