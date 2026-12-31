# Personal IPTV

A personal IPTV player for Android TV and the web. The Android app uses an M3U/M3U8 playlist URL or file supplied by the user; the web app starts with a configurable playlist URL. No channel media is bundled.

## Web version

The web version opens with the iptv-org movies category only. The deployment downloads the `categories/movies.m3u` playlist so it is available from the same GitHub Pages origin. Visitors can still replace the web playlist with a URL or local M3U file. The Android app starts without a bundled playlist and lets each user load their own URL or local M3U file. Playback availability depends on the selected source and browser CORS/region restrictions.

## Features

- Load an M3U or M3U8 playlist by HTTP/HTTPS URL.
- Select a local M3U/M3U8 playlist file from device storage.
- Browse channels by their `group-title` metadata and choose channels with a TV remote.
- Play the selected HTTP(S) stream with the embedded Media3 player.
- Remember the playlist URL locally on the device.
- Start the web app with its configured playlist; the Android app starts without a playlist and requires one to be added.

## Build

Open the project in Android Studio and sync Gradle, or build with Gradle 8.9 and JDK 17:

```shell
gradle :app:testDebugUnitTest :app:assembleDebug
```

Install `app/build/outputs/apk/debug/app-debug.apk` on an Android TV device or emulator.
