# Hidden Code Hunter — Setup, Backend, Blogger & Deployment Guide

## 1. Architecture Overview
- **Android App (Kotlin + Jetpack Compose + Material 3)**: Built in `app/src/main/java/com/example/` with Google Sign-In (`CredentialManager`), Cloud Firestore real-time listeners (`R.string.firestore_database_id`), Blogger v3 API / manual URL launch, in-app tracked Wait & Win `WebView` timer, Referral sharing, UPI Withdrawal Ledger, Leaderboard, and an integrated Role-Gated **Admin Command Center**.
- **Cloud Firestore Rules & Indexes**: `firestore.rules`, `firestore.indexes.json`, and `firebase-blueprint.json` enforce zero-trust isolation—regular users cannot read `challengeSecrets`, cannot modify `walletBalance`, and cannot self-verify submissions, Wait & Win sessions, or withdrawals.
- **Firebase Cloud Functions (`firebase-functions/`)**: Server-side TypeScript HTTPS functions (`submitChallengeCode`, `completeWaitAndWinSession`) using SHA-256 verification and atomic Firestore transactions against the named Enterprise database (`ai-studio-android-codehunt-90ea6ecb-995a-4887-b99c-defa921c52c7`).

## 2. Firebase Configuration & Cloud Functions Deployment
1. Install dependencies and deploy Cloud Functions (requires Firebase Blaze plan):
   ```bash
   cd firebase-functions
   npm install
   npm run build
   firebase deploy --only functions
   ```
2. Copy the deployed HTTPS base URL (e.g., `https://us-central1-gen-lang-client-0555342836.cloudfunctions.net`) into **Admin Command Center → Users & Config → Cloud Functions Base URL** inside the app.
3. Even before deploying Cloud Functions, the Admin can review and verify pending submissions, Wait & Win sessions, referrals, and withdrawals atomically inside the in-app **Admin Command Center** (authorized for `rameshreddy084036@gmail.com` or accounts listed in `adminUsers`).

## 3. Blogger Integration
1. Publish two articles on your Blogger blog and place 6 hidden code fragments in Post 1 and 6 fragments in Post 2.
2. In the app's **Admin Command Center → Challenges → Create New Challenge**, either:
   - Paste both Blogger URLs manually (`post1Url`, `post2Url`), OR
   - Enter your Blogger Blog ID and Blogger v3 API Key to auto-fetch your latest two posts directly into the challenge editor.
3. Enter the 12 secret fragments in exact order (`1..12`) and 12 custom clues/hints. The secret fragments are saved exclusively to `challengeSecrets/{challengeId}` (readable only by Admins and Cloud Functions).

## 4. Building APK & Android App Bundle (AAB)
- **Debug APK**:
  ```bash
  ./gradlew :app:assembleDebug
  ```
- **Signed Release AAB (Google Play)**:
  Configure `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables, then run:
  ```bash
  ./gradlew :app:bundleRelease
  ```
  Output path: `app/build/outputs/bundle/release/app-release.aab`

## 5. Testing Instructions
- **Security Rules Unit Tests (Local Firestore Emulator)**:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Android Unit & Compilation Checks**:
  ```bash
  ./gradlew :app:compileDebugKotlin
  ./gradlew :app:testDebugUnitTest
  ```

## 6. Google Play Store Deployment Checklist
1. Create a Google Play Console app entry for **Code Hunter** (`com.aistudio.codehunter.vhkrmq`).
2. Add your Play App Signing SHA-1 / SHA-256 certificates to Firebase Console → Project Settings → Android App so Google Sign-In works in production.
3. Upload `app-release.aab` to the **Internal testing** track first, complete the Data Safety form (Google Sign-In email/name, user-entered UPI payout details), and submit for review.
