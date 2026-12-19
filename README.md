# Personal IPTV

A personal IPTV player for Android TV. It uses only an M3U/M3U8 playlist URL or file supplied by the user; no channel lists or media are bundled.

## Features

- Load an M3U or M3U8 playlist by HTTP/HTTPS URL.
- Select a local M3U/M3U8 playlist file from device storage.
- Browse channels by their `group-title` metadata and choose channels with a TV remote.
- Play the selected HTTP(S) stream with the embedded Media3 player.
- Remember the playlist URL locally on the device.
- Start with the Arabic-language IPTV playlist from iptv-org unless a previously saved playlist URL is available.

## Build

Open the project in Android Studio and sync Gradle, or build with Gradle 8.9 and JDK 17:

```shell
gradle :app:testDebugUnitTest :app:assembleDebug
```

Install `app/build/outputs/apk/debug/app-debug.apk` on an Android TV device or emulator.
