# Google Play Store Release Guide — MW Live Activity Tracker

> **Important Compliance Notice:** Do not claim that MW Live Activity Tracker is published or available on Google Play until Google Play Console review completes and the production release status shows **Available on Google Play**.

## 1. Target API & Technical Compliance
- `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`
- R8 code shrinking (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`) enabled in `app/build.gradle.kts`
- Signed `.aab` generated via `./gradlew bundleRelease`

## 2. Store Listing Copy
- **App Name:** MW Live Activity Tracker
- **Short Description (<= 80 chars):** Transparent multi-device Android app usage insights with mutual consent.
- **Tagline:** REAL ACTIVITY. REAL DATA. LIVE INSIGHTS.
- **Full Description:**
  MW Live Activity Tracker provides genuine Android app usage visibility across your authorized devices. Built natively with Kotlin and Jetpack Compose, it uses Android's official UsageStatsManager API to measure real foreground usage durations, daily/weekly/monthly trends, and multi-device synchronization status—only after explicit permission and mutual device linking consent.

## 3. App Icon & Screenshots Checklist
- High-res App Icon: `512 x 512 px` PNG (32-bit, no alpha)
- Feature Graphic: `1024 x 500 px` PNG/JPEG
- Phone Screenshots: Minimum 2–8 screenshots (`9:16` portrait) covering Home Dashboard, Live Activity Tracking, Device Linking Consent, Analytics Reports, and Settings.

## 4. Play Console App Content & Permission Declarations
1. **Usage Access (`PACKAGE_USAGE_STATS`):**
   - Declare why the core functionality requires Usage Access (measuring user-authorized app usage duration across linked devices).
   - Provide a screen-recording video demonstrating the in-app disclosure modal and System Settings flow.
2. **Data Safety Form:**
   - **Data Collected:** Name, Email address, User ID, App interactions / App activity (only with explicit permission), Device IDs.
   - **Encryption in Transit:** Yes (HTTPS / TLS via Firebase SDK).
   - **User Data Deletion:** Yes (Unlink device deletes reports; account deletion instructions in Privacy Policy).
   - **Data Shared with Third Parties:** No.
3. **Privacy Policy URL:**
   - Host `PRIVACY_POLICY.md` at a public HTTPS URL (e.g., `https://your-domain.com/privacy-policy`) and enter it in Play Console.

## 5. Pre-Release Testing Instructions (Internal / Closed Testing)
1. Upload `app-release.aab` to the **Internal testing** track.
2. Test on at least 3 physical Android devices (Android 8, 12, 14/15) across:
   - Sign Up + Email Verification + Password Reset
   - Usage Access denied vs. granted states (confirm no fake data when denied)
   - Mutual-consent pairing code generation & acceptance
   - Offline usage capture + automatic Room queue flush when internet returns
   - Revoking sharing permission and verifying Firebase rules reject further writes
