# TimeHop Phase 3 Release Signing & Play Store Guide

## 1. Generate an Upload Keystore (one-time)
Run in PowerShell or Android Studio (**Build → Generate Signed App Bundle / APK**):

```powershell
mkdir keystore -Force
keytool -genkey -v `
  -keystore keystore\timehop-release.jks `
  -keyalg RSA -keysize 2048 -validity 10000 `
  -alias timehop
```

## 2. Configure Local Signing (`keystore.properties`)
Copy `keystore.properties.example` to `keystore.properties` at the repository root and fill in your passwords:

```properties
storeFile=keystore/timehop-release.jks
storePassword=<your-store-password>
keyAlias=timehop
keyPassword=<your-key-password>
```

> `keystore.properties`, `*.jks`, and `*.keystore` are excluded via `.gitignore`. Never commit secrets.

## 3. Add Release SHA-1 / SHA-256 to Firebase
When signing release builds with your upload key or Play App Signing key:
1. Run `keytool -list -v -keystore keystore\timehop-release.jks -alias timehop`
2. Add the SHA-1 and SHA-256 fingerprints in **Firebase Console → Project Settings → Your Android App** (required for Google Sign-In & App Links).
3. Download the refreshed `google-services.json` if needed.

## 4. Publish Security Rules
Publish both rule files in **Firebase Console**:
- `firestore.rules` → **Firestore Database → Rules → Publish**
- `storage.rules` → **Storage → Rules → Publish** (when Storage/Blaze is enabled)

## 5. Build Play-Ready Release AAB
```powershell
.\gradlew.bat :app:bundleRelease
```
Output AAB: `app/build/outputs/bundle/release/app-release.aab` (with R8 minification, Crashlytics mapping upload, and compiled Baseline Profile in `assets/dexopt/baseline.prof`).
