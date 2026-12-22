# Media Downloader

No server needed: the app calls dotplays.com directly (see Api.kt).

## Build
Push to GitHub and download `debug-apk` from the Actions run, or open in Android Studio.

## Limits
dotplays is a third-party site. If it changes or blocks requests, the app stops working until Api.kt is updated.
YouTube is unsupported. Only download content you own or have permission to save.

## Not built yet
Pause/resume, signed release/AAB. Replace the short privacy and terms text in Settings.kt before publishing.
