<div align="center">
<img src="logo.png" alt="Zevix Pro logo" width="120" />

# Zevix Pro

**A video and music player for Android and Windows that plays the files already on your device.**
</div>

Two apps share this repository, each in its own folder:

- [`ZevixPro Mobile`](ZevixPro%20Mobile): the native **Android** app in Java
- [`ZevixPro PC`](ZevixPro%20PC): the **Windows** app in Flutter

## Android app

**Player**
- Plays local video with AndroidX Media3 (ExoPlayer), with a hardware or software decoder option. Supported formats depend on ExoPlayer and the phone.
- Swipe for brightness, volume and seeking, with thumbnail previews. Double-tap to skip, pinch to zoom, long-press to speed up.
- Speed control, A-B repeat, repeat modes, bookmarks, sleep timer and queue.
- Several aspect ratios, rotation, mirror and night mode, picture adjustments and screenshots.
- Audio track selection and mute.
- Subtitles: built-in or from a file, with style and timing controls.
- Picture-in-picture, background audio, screen lock, resume and play next.
- Opens videos from other apps.

**Library**
- Videos, folders, recent items, playlists, sorting, grid and list views, and hidden folders.
- Music player with songs, artists, albums and playlists.
- Equaliser with twelve presets and custom levels, shared by videos and music, bass boost, virtualiser and reverb. The number of bands depends on the phone.

**Storage and privacy**
- Trash with 30-day recovery and a daily automatic clean-up.
- Cleaner for watched videos, large files (50 MB or more) and possible duplicates. Duplicates are matched by file size only, so check before deleting.
- Private folder and app lock with PIN, pattern, fingerprint or face.

## Windows app

- Plays video with media_kit (mpv), with hardware acceleration.
- Library with File Explorer's video thumbnails, list and icon views, and live updates when files are added, renamed or deleted.
- Seek bar with preview frames on hover, and a picture-in-picture window that stays on top.
- Finds media in chosen folders or on all drives; opens videos from File Explorer. The library is remembered between starts and refreshed in the background.
- Rearrangeable player controls, custom skip time, playback speed, screenshots and sleep timer.
- Loads matching subtitle files automatically, with font, size, colour, position, background and delay settings.
- Audio track selection, aspect ratio and colour adjustments.
- Folders, music, playlists, trash and cleaner. The equaliser window saves its settings, but they don't change the sound yet.
- Keyboard shortcuts, including Space to pause, arrows to seek, I for picture-in-picture, C for subtitles and holding Shift for 2x speed.
- Installer script for Inno Setup.

## Build it

**Android** (Android Studio, JDK 17, Android 7.0 or newer)

```bash
git clone https://github.com/JoyalJose54/ZevixPro.git
cd "ZevixPro/ZevixPro Mobile"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**Windows** (Flutter with Dart 3.13 or newer)

```bash
cd "ZevixPro/ZevixPro PC"
flutter pub get
flutter run -d windows
```

To make an installer, run `flutter build windows` and compile `ZevixPro PC/installer/zevix_pro_setup.iss` with Inno Setup 6.

## Tech stack

| | Android | Windows |
| :--- | :--- | :--- |
| Language | Java 17 | Dart (Flutter) |
| Player | Media3 ExoPlayer 1.3.1 | media_kit (mpv) |
| Images and animation | Glide, Lottie | Lottie |
| Background work | WorkManager | |
| Unlock | AndroidX Biometric | |

## Security and limitations

- **The private folder hides videos but does not encrypt them.** They are moved to the app's own storage folder with a `.nomedia` file. Someone with a computer connection or a file tool may still reach them, and uninstalling the app deletes them.
- PINs and patterns are stored as SHA-256 hashes without a salt. This keeps them out of plain sight but would not stop a determined attacker who has the file.
- The app asks for access to all files so that it can move and delete videos. Backups are turned off.
- The Cast button is a placeholder and does not find devices yet.

## Permissions (Android)

| Permission | Why |
| :--- | :--- |
| All files access, media access | Find, move and delete videos and music |
| Biometric | Unlock with fingerprint or face |
| Foreground service, wake lock | Keep playing in the background |
| Audio settings | Equaliser |
| Internet | Declared by the app; playback uses local files |

## License

[MIT](LICENSE)
