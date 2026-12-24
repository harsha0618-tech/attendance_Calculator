# Attendance Calculator

Offline Android attendance tracker built with Kotlin, Jetpack Compose Material 3, Room, and MVVM.

## Build

Open this folder in Android Studio, install Android SDK 35, and sync Gradle. Then run `gradlew.bat assembleDebug`. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

The app has no network permission and disables Android backup. Data is stored in an app-private Room database. The database is not SQLCipher-encrypted in this version; protection relies on Android private app storage. No notifications are included.

## Version 1 features

- Local profile and semesters, up to 12 subjects per semester
- Per-subject weekly class counts, default weekend holidays, date-specific holidays and weekday substitutions
- Daily conducted/attended entry, existing attendance balances, editable history
- Subject-only attendance status and prediction calculations
- Local semester archives
