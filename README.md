# Personal IPTV

A personal IPTV player for Android TV and the web. The Android app uses an M3U/M3U8 playlist URL or file supplied by the user; the web app starts with a configurable playlist URL. No channel media is bundled.

## Web version

The web version loads Israeli channels by default in an expandable Israel folder, with channel categories inside. Its Israel preset includes 9TV, Kan 11, Channel 13, Channel 14, The Shopping Channel, Makan 33, Kan Educational, and Knesset when an HTTPS-compatible stream is available. It also includes `Blonde`, `Anal`, and `Bigass` under the PIN-protected `ADULTOS (+18)` category, plus `Music 24`, `NEWS 12`, `YNET NEWS`, `WALLA NEWS`, `SHOPPING 21`, and `Reshet 13` under their Israel categories and a `Cartoon` stream under `Cartoon`. A Hebrew-language playlist, the Nexonic verified playlist, the Free-TV playlist, and the Popular Movies playlist are also available as separate choices. The web and Android players match Israeli channels to the XMLTV guide from [IPTV-EPG.org](https://iptv-epg.org/files/epg-il.xml) by channel ID and show current and upcoming programs when a matching ID is available. The guide feed is downloaded during web deployment because the provider does not allow browser cross-origin requests; Android loads it directly when an Israeli channel is selected. Visitors can replace the web playlist with a URL or local M3U file. The Android app starts without a bundled playlist and lets each user load their own URL or local M3U file. Playback availability depends on the selected source and browser CORS/region restrictions.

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
