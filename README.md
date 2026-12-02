# EasyNotes92B for Android

A personal life-notes app for Android, the little sibling of [EasyNotes92](https://github.com/MohamedG92/EasyNotes92).
Built with Kotlin and Jetpack Compose, in a dark purple theme.

## Features

**Notes**
- A separate **Title** field above each note
- Headings, auto-numbered lists (1. 2. 3. continue on Enter and renumber themselves), bullets and checkboxes
- A bar above the keyboard: heading · numbered list · bullets · checkbox · today's date · hide keyboard
- Keyboard shortcuts with a physical keyboard: `Ctrl+1` heading, `Ctrl+L` numbered list, `Ctrl+Shift+L` bullets, `Ctrl+K` checkbox, `Ctrl+D` date
- Search, **Select** to delete several notes at once, long-press to delete one

**Birthdays**
- Add people with their photo and birthday (birth year optional, to show "turns 21")
- Numbered list sorted by who's next, with a countdown
- **Paste a list** to add many people at once, one per line: `name : day/month` (optionally `/year`)
- 🔔 Notification at **10:00 the day before**
- ⏰ Alarm at **22:00 the night before** (two hours before midnight): it rings like a clock alarm and shows over the lock screen

**Files**
- `.txt` files (for example GoodNotes exports) shown with colors: headings, numbers, bullets, dates
- PDF reader with pinch to zoom
- Word `.docx` reader
- Share, select and delete

Everything stays on the phone. The app has no account, no server and no internet permission.

## Install

1. On your Android phone, open **[Releases → latest](../../releases/latest)** and download **EasyNotes92B.apk**.
2. Open the file. If Android asks, allow **Install unknown apps** for your browser or file manager.
3. Open EasyNotes92B and allow **Notifications**. On Android 14 and newer, tap the banner in the Birthdays tab
   so the 22:00 alarm can show on the lock screen.

Installed APKs don't expire. To update, download the new APK and open it: your notes, birthdays and files are kept.

Requires Android 8.0 or newer.

## Build

Every push to `main` is built by GitHub Actions (`.github/workflows/build.yml`) and published as
`EasyNotes92B.apk` under **Releases → latest**. To build locally, open the project in Android Studio,
or run `gradle assembleRelease` with JDK 17 and the Android SDK.

