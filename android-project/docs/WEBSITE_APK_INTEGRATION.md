# Website APK Download Integration Instructions

This repository includes a built-in Official Website & APK Download System served by Express + React (`server.ts` and `src/`).

## How to Publish Your Compiled Signed APK on the Website
1. Build your signed release APK locally in Android Studio or CLI:
   ```bash
   cd android-project
   ./gradlew assembleRelease
   ```
2. Copy the compiled APK to the web server's public downloads directory:
   ```bash
   cp android-project/app/build/outputs/apk/release/app-release.apk \
      public/downloads/mw-live-activity-tracker-v1.0.0.apk
   ```
3. Restart the web server. The server endpoint `GET /api/release-status` automatically detects the real `.apk` file, computes its exact byte size and SHA-256 checksum, and switches the website status from **Source Bundle Ready (APK Pending Local Build)** to **Official APK Available for HTTPS Download**.
4. Direct APK downloads are served by `GET /api/download-apk` with:
   - `Content-Type: application/vnd.android.package-archive`
   - `Content-Disposition: attachment; filename="mw-live-activity-tracker-v1.0.0.apk"`
   - `X-Content-Type-Options: nosniff`
5. Always deploy the web portal behind HTTPS (TLS 1.2+) so Android browsers verify origin integrity during download.
