# Firebase Setup Guide — MW Live Activity Tracker

This application requires a real Firebase project configured manually by the developer. Never invent or commit placeholder credentials into production builds.

## Step 1: Create Firebase Project & Register Android App
1. Open the [Firebase Console](https://console.firebase.google.com/) and create a project (e.g., `mw-live-activity-tracker`).
2. Add an Android app with package name:
   `com.mw.liveactivitytracker`
3. Download `google-services.json` and place it at:
   `android-project/app/google-services.json`
   (Reference `app/google-services.json.template` for the expected structure.)

## Step 2: Enable Firebase Authentication
1. Navigate to **Build → Authentication → Sign-in method**.
2. Enable **Email/Password**.
3. Under **Templates**, customize the Email Verification and Password Reset templates with the brand name **MW LIVE ACTIVITY TRACKER**.

## Step 3: Provision Firebase Realtime Database & Deploy Security Rules
1. Navigate to **Build → Realtime Database → Create Database**.
2. Start in **Locked Mode** and select your preferred region.
3. Open the **Rules** tab and paste the contents of `firebase/database.rules.json`, or deploy via Firebase CLI:
   ```bash
   firebase deploy --only database
   ```
4. Verify rules in the Firebase Rules Playground:
   - Unauthenticated read/write to `/usageReports` MUST fail.
   - Authenticated user reading another UID without `/sharedAccess/{owner}/{viewer}/granted == true` MUST fail.
   - Writing `/usageReports/{uid}/{deviceId}` when `consentGranted == false` or `sharingPausedGlobal == true` MUST fail.

## Step 4: Configure Firebase Cloud Messaging (FCM)
1. Ensure Cloud Messaging API (V1) is enabled in Google Cloud Console for your Firebase project.
2. When testing notifications (`DEVICE_LINKED`, `SYNC_COMPLETED`, `PERMISSION_STATUS`, `SHARING_REVOKED`), send data payloads with `eventType`, `title`, and `body` keys via your backend or Firebase Cloud Functions triggered by RTDB writes.
