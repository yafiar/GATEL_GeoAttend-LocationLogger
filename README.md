# GATEL — field attendance (Android)

Kotlin + Jetpack Compose, built from the GATEL Figma frames. Min Android 8.0.

**Status:** this source has not yet been compiled against the Android SDK or run on a device.

## Build
- Android Studio: open this folder, let Gradle sync, press Run on a real phone.
- Command line (Android SDK 35, JDK 17): `./gradlew assembleDebug`
- GitHub: push this folder as a repository; the "Build APK" action uploads the APK.

## How a record is verified
Flagged if any of: acceleration std-dev above 0.05 g, more than 50 m from the site,
GPS accuracy worse than 50 m, or a mock location. Thresholds are in `Model.kt`; tune them on real devices.

## Try it away from the site
Sites tab → "Use my location as a test site". Remove that section before real use.

## Not included
- No server: records stay on the phone and show "Pending Sync".
- No real sign-in; the worker and site are sample data (`Model.kt`).
- Rear and front photos are taken one after the other, not simultaneously.
- Records are not tamper-proof (device clock is trusted).
- Figma image/icon files and the Inter font are not bundled (Material icons, system font).
