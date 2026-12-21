# Build Instructions

## Requirements
- Android Studio (latest stable)
- JDK 11+ (Gradle toolchain configured)
- Android SDK 37 (`minSdk 24`, `targetSdk 37`)

## Build Debug APK
```bash
./gradlew :app:assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk` (exported copy: `APK/NaijaWhotUnleashed.apk`).

## Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```

## Build Signed Release APK
Provide signing environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
```bash
./gradlew :app:assembleRelease
```
