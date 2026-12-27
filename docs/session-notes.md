# Session Notes — 2026-12-08

Summary of our conversation and Firebase verification status for **TimePassApp (TimeHop)** so you can pick up right where we left off.

---

## 1. Firebase Setup Check Results

### What is working
- **Gradle & Dependencies:** `build.gradle.kts`, `app/build.gradle.kts`, and `gradle/libs.versions.toml` are configured with:
  - `com.google.gms.google-services` (`4.6.0`)
  - `firebase-bom` (`35.2.0`)
  - `firebase-auth`, `firebase-firestore`, `firebase-storage`
- **Manifest:** `app/src/main/AndroidManifest.xml` declares `android.permission.INTERNET`.
- **Build & Unit Tests:** `:app:assembleDebug` and `:app:testDebugUnitTest` succeeded (`BUILD SUCCESSFUL`). *(Note: `ExampleUnitTest.kt` currently only has the placeholder test.)*
- **`app/google-services.json`:** Matches package `sk.sksv.timepassapp`, project ID `instaapp-2d349`, and storage bucket `instaapp-2d349.firebasestorage.app`.
- **Debug Keystore Fingerprints:** `C:\Users\Lenovo\.android\debug.keystore` matches the SHA-1 and SHA-256 listed in `docs/TimeHop.md`:
  - **SHA-1:** `BD:D9:C5:DD:18:5B:F8:E7:6A:AB:BD:E4:2E:49:B4:0E:4C:A6:23:D5`
  - **SHA-256:** `16:A5:B6:81:95:35:A1:0B:14:0E:32:5C:2E:4B:B1:CB:6B:09:77:D2:6D:F3:5E:DB:4A:8C:A6:7D:1E:BD:D8:09`
- **Live Device Check (`S70A5LAWBA896`, with internet connected):**
  - **App:** Connected (`Project instaapp-2d349`)
  - **Auth:** Ready (`Authentication SDK is loaded`)
  - **Storage:** Connected (`Bucket responded` — reached `instaapp-2d349.firebasestorage.app` and received expected HTTP `404 Not Found` for `_timehop_connection`)

---

## 2. Open Issues to Fix Before Continuing

### 1. Firestore returning `Permission denied on the service.`
- **Symptom:** The app UI displayed `Firestore: Connected — Database responded`, **but** `logcat` showed the backend request actually failed:
  ```text
  Status{code=PERMISSION_DENIED, description=Permission denied on the service., cause=null}
  ```
- **Why the UI showed Connected:** `app/src/main/java/sk/sksv/timepassapp/FirebaseConnection.kt` calls `.get()` without `Source.SERVER`, so Firestore fell back to its empty local offline cache instead of reporting the server error.
- **What to check in Firebase / Google Cloud Console (`instaapp-2d349`):**
  1. Open **Firebase Console → Build → Firestore Database** and ensure a **(default)** database is created (test mode, location `asia-south1`).
  2. Open **Google Cloud Console → APIs & Services** for `instaapp-2d349` and verify **Cloud Firestore API (`firestore.googleapis.com`)** is enabled and not blocked by API key restrictions on the key in `app/google-services.json`.
- **Optional code improvement:** Update `FirebaseConnection.kt` to use `.get(Source.SERVER)` so the connection check verifies a real server response.

### 2. Missing `oauth_client` in `app/google-services.json` (needed for Task 3: Google Sign-In)
- `app/google-services.json` currently has `"oauth_client": []`, so `default_web_client_id` is not generated yet.
- This does **not** block Task 1 (App shell) or Task 2 (Email accounts), provided **Email/Password** is enabled in Firebase Authentication.
- Before **Task 3 (Google sign-in)**:
  1. Ensure both debug SHA-1 and SHA-256 fingerprints are added to the Android app in Firebase Console.
  2. Enable **Google** under **Authentication → Sign-in method** and save.
  3. Re-download `google-services.json` and replace `app/google-services.json`.

---

## 3. Next Steps When You Return
1. Fix the Firestore database / API permission issue in Firebase Console for `instaapp-2d349`.
2. Re-run the Firebase connection check (optionally after switching `FirebaseConnection.kt` to `Source.SERVER`).
3. Confirm Firebase setup is ready, then begin **Task 1 (App shell)** from `docs/TimeHop.md`.

---

## 4. Antigravity Speech-to-Text Reference (from earlier in this chat)
- **Antigravity App (Desktop):** Click the **microphone button** in the message box or press **`Ctrl + M`** for Voice Dictation (editable text), or click **Start Voice mode** for hands-free conversation (`Alt + M` to mute mic on Windows).
- **Antigravity CLI (`agy`):** Press **`F5`** or run `/voice dictate` (`/record`) for dictation; **`F6`** or `/voice live` for Voice mode.
- **Windows-wide fallback (Android Studio / any editor):** Press **`Win + H`** for Windows Voice Typing.
