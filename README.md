# Silence Unsaved Calls (Android 10+)

An ultra-lightweight native Android app that automatically silences incoming calls from numbers not saved in your device contacts—without blocking or rejecting them.

## Features
- Uses Android's official `CallScreeningService` (`setSilenceCall(true)`), so no hacky volume muting or default-dialer replacement is required.
- Saved contacts ring normally; unsaved numbers ring silently (no sound or vibration) and still appear in your call log.
- Optional toggle to silence private / withheld numbers.
- Local recent screened calls log.

## Requirements
- Android 10 (API 29) or higher.
- **2 Setup Steps inside the app:**
  1. Grant **Contacts** permission (checked locally via `ContactsContract.PhoneLookup`).
  2. Set **Silence Unsaved** as your **Call Screening** app when prompted.

## Build via GitHub Actions (No Android Studio needed)
Push this folder to a GitHub repository. The included workflow `.github/workflows/build-apk.yml` runs unit tests and builds `app-debug.apk` automatically in the **Actions** tab.

## Local CLI Build
```bash
./gradlew testDebugUnitTest assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`
