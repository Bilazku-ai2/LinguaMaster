# LinguaMaster — Firebase App Check Guide (Personal GitHub Actions APK Install)

This document details how Firebase App Check is configured for **LinguaMaster** when distributed as a personal-use APK installed directly from **GitHub Actions** artifacts (outside Google Play Store).

---

## 1. Security Architecture & Design Decisions

1. **Debug Provider for Personal Sideloaded Builds (`BuildConfig.DEBUG`)**
   - Personal APK builds use the `:app:assembleDebug` variant (`BuildConfig.DEBUG == true`).
   - `AppCheckInitializer.kt` (`configureAppCheck(this, intent)`) installs Firebase's `DebugAppCheckProviderFactory` before Compose UI, ViewModels, or Firebase AI Logic requests initialize.
   - **No Play Integrity dependency:** `com.google.firebase:firebase-appcheck-playintegrity` is intentionally **not** included so personal APK installations never require Google Play Store distribution.
   - **Release Fallback:** Release builds (`BuildConfig.DEBUG == false`) retain `RecaptchaAppCheckProviderFactory` using `@string/recaptcha_site_key` in `firebase_applet_config.xml`.

2. **App Check Enforcement Stays Active Globally**
   - Firebase App Check enforcement is **never** disabled globally or bypassed in code.
   - Only registered personal debug tokens (or valid reCAPTCHA attestations in release builds) are authorized by Firebase backend enforcement.

3. **Zero Hardcoded or Committed Debug Tokens**
   - Debug secrets are **never** stored in Kotlin files, XML resources, `.env`, `.env.example`, Gradle configs, or GitHub Actions workflows.
   - `app/build.gradle.kts` explicitly ignores `FIREBASE_APPCHECK_DEBUG_TOKEN` in the Secrets plugin configuration (`ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")`).
   - For personal installs on your Android phone, `DebugAppCheckProviderFactory` automatically generates and stores a random UUID debug secret privately inside app `SharedPreferences` (`MODE_PRIVATE`) on first run.
   - For automated harnesses or `adb` launches, passing `--es FIREBASE_APPCHECK_DEBUG_TOKEN "<uuid>"` persists the token synchronously using `.commit()` before installing the provider factory.

4. **Initialization Ordering Before Firebase AI Logic**
   - `MainActivity.onCreate()` calls `configureAppCheck(this, intent)` immediately after `super.onCreate(savedInstanceState)` and **before** `setContent {}`, `ViewModelProvider`, or any Firebase calls.
   - In `LinguaAiService.kt`, all `GenerativeModel` instances (AI Contextual Translator, Online Word Assist, and AI Grammar Inspector) are created lazily (`by lazy { createJsonModel(...) }`) and invoke `ensureAppCheckConfigured(context)` as defense-in-depth prior to `Firebase.ai.generativeModel(...)`.
   - Offline dictionary search, curated word senses, bundled packs, favorites, history, grammar rule pre-check, flashcards, and SM-2 study continue working cleanly even offline or if App Check rejects unverified requests.

---

## 2. Obtaining Your Personal Device Debug Token (Phone-Only or Logcat)

After downloading and installing `app-debug.apk` from GitHub Actions onto your Android phone:

### Option A: Directly Inside LinguaMaster on Your Phone (No PC or ADB Needed)

1. Open **LinguaMaster** and navigate to **Settings → Privacy & Security → Firebase App Check Setup**.
2. Tap **Refresh / Retrieve Token** so `DebugAppCheckProviderFactory` ensures its real device secret is generated/persisted in `StorageHelper` and checks live registration with Firebase.
3. Read the confidentiality warning, tap **I Understand Warning — Reveal Token** (or directly tap **Copy Debug Token** to copy only the raw secret to your Android clipboard with `EXTRA_IS_SENSITIVE` enabled).
4. Note: Because the public Firebase App Check SDK has no official getter method (`getAppCheckToken()` returns a short-lived signed JWT, not the Debug Secret), LinguaMaster reads the persisted UUID directly from `DebugAppCheckProvider`'s `MODE_PRIVATE` `SharedPreferences` (`com.google.firebase.appcheck.debug.store.<persistenceKey>`) **in debug builds only**. Release builds strictly disable Debug Provider access and never expose any token.

### Option B: Fallback via ADB / Android Studio Logcat

1. Enable **Developer Options** and **USB Debugging** (or **Wireless Debugging**) on your Android phone, then connect it to your computer.
2. Filter for the Firebase SDK debug provider tag:
   ```bash
   adb logcat -c
   adb logcat -s DebugAppCheckProvider
   ```
   *(In Android Studio Logcat: `package:com.aistudio.linguamaster.phkwqz tag:DebugAppCheckProvider`)*
3. Trigger an online AI request inside **Translator** or **Dictionary → Ask AI Language Assistant**.
4. Copy the UUID displayed after `Firebase App Check debug token: ...` and keep it private.

> **Note:** This debug token stays valid across normal app restarts because it is persisted in `MODE_PRIVATE` SharedPreferences. It only resets if you **Clear App Data** or uninstall/reinstall the app.

---

## 3. Registering the Debug Token in Firebase Console

1. Open [Firebase Console](https://console.firebase.google.com/) and select project **`gen-lang-client-0969845568`**.
2. In the left navigation bar, go to **Build → App Check** (or search **App Check**).
3. Click the **Apps** tab and locate the Android app **`com.aistudio.linguamaster.phkwqz`**.
4. Click the **three-dot overflow menu (`⋮`)** next to `com.aistudio.linguamaster.phkwqz` and select **Manage debug tokens**.
5. Click **Add debug token**.
6. Give it a recognizable name (e.g., `Personal Phone Debug APK`) and paste the **UUID** captured from Android Logcat.
7. Click **Save** / **Done**.
8. Under **App Check → APIs**, confirm **Firebase AI Logic** / **Gemini Developer API** remains **Enforced** (do **not** disable enforcement or require Play Integrity for debug builds).

---

## 4. Verifying a Real Gemini AI Request with App Check Enabled

1. Force-stop and reopen **LinguaMaster** on your Android phone (or trigger a new AI request after ~30 seconds for Firebase Console propagation).
2. Open **Translator** (`AI Contextual Translator`), enter `"Could you please explain this calmly?"`, and tap **Translate with Context Analysis**.
   - **Expected result:** A real Gemini structured response (`Natural Translation`, `Grammar Notes`, `6-Stage Accuracy Verification Log`) appears with zero HTTP 403 errors.
3. Open **Dictionary**, search an uncommon word not in the offline lexicon (internet on), and tap **Ask AI Language Assistant (Online)**.
   - **Expected result:** Numbered AI dictionary senses populate cleanly.
4. Enable **Airplane Mode** and verify offline dictionary lookup, favorites, flashcards, and offline grammar rule checking still operate normally.

---

## 5. GitHub Actions APK Artifact Build Notes

A workflow is provided at `.github/workflows/build-debug-apk.yml` that runs `:app:testDebugUnitTest` and `:app:assembleDebug`, uploading `app-debug.apk` as an artifact.

- **Signing consistency for Google Sign-In (Firestore Cloud Sync):**
  - `app/build.gradle.kts` signs debug APKs with `${rootDir}/debug.keystore` (`SHA-1: 64:F3:B3:8B:CA:F4:9A:04:83:20:07:35:FB:3C:AB:7A:A4:8F:A3:6D`).
  - Because `debug.keystore` is excluded from git via `.gitignore`, encode your `debug.keystore` as base64 and save it in GitHub Repository Settings → **Secrets and variables → Actions** as `DEBUG_KEYSTORE_BASE64`:
    ```bash
    base64 -w 0 debug.keystore
    ```
  - Without `DEBUG_KEYSTORE_BASE64`, the workflow generates a temporary debug keystore in CI so APK assembly and App Check Debug Provider still work, though Google Sign-In requires the CI keystore SHA-1/SHA-256 to match Firebase.
- **Never add `FIREBASE_APPCHECK_DEBUG_TOKEN` as a build constant or commit it to Git.** Each personal installation uses its runtime-generated debug secret registered privately in Firebase Console.
