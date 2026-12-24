# MusicOffline

A strictly **100% offline** Android music player built with Kotlin, Jetpack Compose, Material 3, Media3, Room (KSP), and WorkManager—featuring lightweight on-device audio analysis and dynamic smart playlists.

**[Download Latest APK](https://github.com/AndheraYoddha/MusicOffline/releases/latest/download/MusicOffline-debug.apk)**

## Features

- **100% Offline Guarantee:** Requests **no `INTERNET` permission**—all library discovery, audio scoring, playback, artwork caching, and recommendations run locally on your device.
- **On-Device AI/ML Audio Analyzer:** Decodes a ~15-second middle slice per track via Android's `MediaExtractor` + `MediaCodec` to compute **BPM**, **Energy**, **Brightness**, **Dynamics**, and a readable **Mood Tag** (cached in Room; pluggable `AudioAnalyzer` interface ready for a future `.tflite` LiteRT model).
- **5 Pre-Parameter Smart Presets:** Auto-populated playlists for **Workout**, **Chill / Late Night**, **Focus / Flow**, **Upbeat / Drive**, and **Fresh Discovery**.
- **Custom Smart Playlists:** Create, edit, and delete dynamic playlists with live-preview sliders for Min/Max BPM, Energy, Brightness, and optional keyword/genre filter.
- **"Play Similar" & "Suggested For You":** Combines normalized acoustic distance with lightweight play/skip feedback (counts a play past 60% playback and an early skip within the first 25%).
- **Reliable Background Playback:** Media3 `ExoPlayer` + `MediaSessionService` with screen-off playback, lock-screen/notification controls, queue management, and dynamic album-art accent styling.

## Install on Android (3 Steps)

1. **Download the APK:** Tap **[Download Latest APK](https://github.com/AndheraYoddha/MusicOffline/releases/latest/download/MusicOffline-debug.apk)** on your Android phone.
2. **Allow installation:** Open the downloaded `MusicOffline-debug.apk` and allow installs from your browser or Files app if prompted.
3. **Grant audio permission:** Launch **MusicOffline**, allow audio access (and optional notifications for playback controls), and let the background scanner index your local MP3, FLAC, M4A, WAV, and OGG tracks.

## Tech Stack

- **UI:** Jetpack Compose + Material 3 (dark-first with dynamic `Palette` album-art accents)
- **Playback:** AndroidX Media3 (`media3-exoplayer`, `media3-session`, `media3-ui`)
- **Database:** AndroidX Room with KSP
- **Background Analysis:** AndroidX WorkManager + `MediaExtractor`/`MediaCodec` DSP
- **Requirements:** Android 10+ (`minSdk 29`, `targetSdk 35`), JDK 17 to build

## Build Locally

```bash
chmod +x gradlew
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
