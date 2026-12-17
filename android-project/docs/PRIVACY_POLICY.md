# Privacy Policy — MW Live Activity Tracker

**Effective Date:** December 16, 2026  
**Application Name:** MW Live Activity Tracker  
**Package ID:** `com.mw.liveactivitytracker`  
**Tagline:** REAL ACTIVITY. REAL DATA. LIVE INSIGHTS.

## 1. Overview & Explicit Consent Commitment
MW Live Activity Tracker is built strictly around transparent, user-authorized device activity monitoring. The application **never** collects hidden telemetry, **never** operates without explicit system permissions, and **never** shares data without mutual device-owner authorization.

## 2. Data We Collect & Why
1. **Account Information (Firebase Authentication):**
   - Full name, email address, and Firebase UID used strictly to authenticate your account, verify email ownership, and associate your authorized Android devices.
2. **Application Usage Statistics (`UsageStatsManager`):**
   - Foreground application package names, human-readable app labels, session start/end timestamps, and usage durations.
   - **Opt-In Requirement:** This data is accessed ONLY after you manually grant the Android `PACKAGE_USAGE_STATS` ("Usage Access") permission in Android System Settings.
3. **Linked Device Metadata:**
   - Device display name, hardware manufacturer/model, Android OS version, synchronization timestamps, and Firebase Cloud Messaging (FCM) registration token for delivery of linking, sync, permission, and revocation notifications.

## 3. Data We Do NOT Collect
- We do **not** read screen contents, keystrokes, messages, passwords, contacts, photos, microphone, camera, or precise GPS location.
- We do **not** sell or broker user usage data to third-party advertisers.

## 4. Mutual Consent & Revocation Controls
- Linking devices requires a temporary 6-character pairing code and explicit confirmation by the target device owner.
- Any device owner can **Pause All Sharing** globally or **Revoke Sharing Permission** for an individual device at any time from the Devices or Settings screen.
- Revoking consent immediately blocks subsequent synchronization in both the Android client and Firebase Realtime Database Security Rules.

## 5. Offline Storage & Data Deletion
- Unsynced sessions are buffered locally in an encrypted-at-rest Android Room database solely to survive temporary network loss and prevent duplicate uploads.
- Users may clear the local queue in Settings, unlink any device (which deletes its synced reports), or request full account deletion.

## 6. Contact
For privacy inquiries or account deletion support, configure your official support email address here before publishing to Google Play.
