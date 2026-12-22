# FLASH SHARE

FLASH SHARE is an Android local-network file sharing app.

## Features
- Discover nearby FLASH SHARE devices on the same Wi-Fi network using Android Network Service Discovery (NSD).
- Pair by QR code or connect by discovered device.
- Pick and send files, including APK files.
- Receive files into the app's Downloads folder.
- Transfer history and basic interrupted-transfer reporting.
- Android APK builds through GitHub Actions.

## Build
Open this project in Android Studio (JDK 17, Android Gradle Plugin 8.7.3) or run:

```bash
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Notes
Both devices must be on the same local Wi-Fi network. This initial version uses NSD discovery and TCP sockets; it does not require an internet connection. Android may ask for nearby-device / local-network permissions depending on OS version.
