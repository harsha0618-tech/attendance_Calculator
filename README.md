# Attendance Calculator

An offline Android app for tracking class attendance by subject and semester. Students can record conducted and attended classes, review subject totals, and see attendance threshold estimates. The app stores data locally on each device.

## Features

- Student profile and semester management with local semester archives
- Up to 12 subjects per semester, with optional subject codes
- Weekly Monday-to-Friday timetable counts
- Daily attendance entry, with conducted classes limited by that day's timetable
- Attendance percentage, status, and threshold predictions per subject
- Date selection for current and previous dates, with a holiday action
- Saturday working-day option that applies a selected weekday timetable
- Optional 10 PM reminder on days with scheduled classes and incomplete attendance
- Reminder actions to open attendance entry or mark the day as a holiday
- Local Room database storage without account or network access

## Technology

- Kotlin
- Jetpack Compose and Material 3
- AndroidX ViewModel and Kotlin coroutines/Flow
- Room
- Gradle Wrapper

## Requirements

- Android Studio with Android SDK 35 installed
- JDK 17 for Gradle
- Android device running Android 8.0 (API 26) or later, or a compatible emulator

## Build and run

1. Clone the repository and open its root folder in Android Studio.
2. Set the Gradle JDK to JDK 17 in **Settings → Build, Execution, Deployment → Build Tools → Gradle**.
3. Sync the project.
4. Select an emulator or connected Android device and click **Run**.

On Windows, build and run the unit tests from PowerShell or Command Prompt:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Attendance reminders

The app asks for notification permission on Android versions that require it. When permission is granted, it schedules a local reminder for 10 PM. A reminder is shown only when the selected day's timetable has classes and at least one scheduled subject is missing or has incomplete attendance. Holidays and dates without scheduled classes are skipped. Saturdays are included when configured as working days.

The reminder uses Android local alarms and notifications. It does not require a paid service or a server. Battery optimization or device-specific background restrictions may affect delivery time.

## Privacy and data

Attendance data is stored in the app's private Room database on the device. The app requests no network permission and does not sync data between devices. Android backup is disabled. Uninstalling the app or clearing its storage removes its local data, so users should keep separate records for anything they cannot afford to lose.

The app does not currently provide data export, cloud sync, or encrypted database storage.

## Project layout

```text
app/src/main/java/com/local/attendance/
  data/       Room entities, DAO, and repository
  domain/     Attendance calculations
  ui/         ViewModel and reminder receivers
  MainActivity.kt
app/src/test/ Unit tests for attendance calculations
gradle/       Gradle Wrapper configuration
.github/      GitHub Actions build workflow
```

## CI

GitHub Actions runs the unit tests and builds a debug APK on pushes and pull requests. The workflow is in `.github/workflows/android.yml`.

## Current scope

This is a local attendance tracker intended for personal use and testing. It has no account system, shared classroom roster, cloud backup, or release signing configuration.
