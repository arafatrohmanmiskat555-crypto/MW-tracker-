# Build & Signing Guide (APK & Signed AAB)

## Prerequisites
- Android Studio Ladybug (2024.2+) or newer
- JDK 17
- Android SDK Platform 35 (Android 15) & Build-Tools 35.0.0
- Valid `app/google-services.json` from your Firebase project

## 1. Create a Release Keystore (First Time Only)
Run inside `android-project/`:
```bash
keytool -genkey -v \
  -keystore app/release-keystore.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias mw_tracker_release
```
Copy `keystore.properties.example` to `keystore.properties` and enter your real keystore credentials. Keep `release-keystore.jks` and `keystore.properties` strictly offline/private.

## 2. Build Release APK (For Official Website Sideload Distribution)
```bash
./gradlew clean assembleRelease
```
Output path:
`app/build/outputs/apk/release/app-release.apk`

Generate SHA-256 checksum for verification:
```bash
shasum -a 256 app/build/outputs/apk/release/app-release.apk
```

## 3. Build Signed Android App Bundle (AAB for Google Play Store)
```bash
./gradlew clean bundleRelease
```
Output path:
`app/build/outputs/bundle/release/app-release.aab`

Verify bundle signature:
```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
```
