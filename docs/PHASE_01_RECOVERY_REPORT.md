# Dawrak Android — Phase 01: Project Recovery & Delivery Report

## 1. Initial Repository Condition

At the start of Phase 01 recovery, the workspace contained the existing Kotlin + Jetpack Compose + Material 3 implementation for Dawrak (Customer, Owner, Barber workflows, Dark Charcoal `#171717` & Warm Gold `#D4A853` theme, Light theme `#F7F7F5`, Arabic RTL / English LTR strings, domain queue/slot engines, `DemoDawrakRepository`, `FirestoreDawrakRepository`, `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, and `firestore.test.js`).

However, the project could not compile or launch cleanly due to missing Kotlin classes, missing Android font/drawable/mipmap/string resources, missing Firebase structural files, and eager Firebase SDK initialization at the root composable (`DawrakApp.kt`).

Additionally, this cloud build environment does **not** have a `.git` directory, GitHub CLI (`gh`), or GitHub credentials attached (`git status` reports `fatal: not a git repository`), and has **no Android Emulator (AVD) or ADB access**. GitHub synchronization and remote CI execution have therefore **not** been executed from inside this container; Section 12 provides the exact delivery and import instructions for `Kareem-Ayman-salama/Dawrak` (`fix/android-build-recovery`).

---

## 2. Missing Files Identified

The full repository audit identified the following missing files and unresolved references:

| Category | Missing File / Resource | Unresolved References / Gaps |
| --- | --- | --- |
| Firebase Error Handling | `app/src/main/java/com/dawrak/app/data/firebase/FirestoreErrorHandler.kt` | `OperationType`, `handleFirestoreError(...)` in `FirestoreDawrakRepository.kt` |
| Firebase Runtime Gate & Config | `app/src/main/java/com/dawrak/app/data/firebase/FirebaseRuntimeGate.kt`, `app/src/main/res/values/firestore_config.xml` (`app/google-services.json` absent by design) | `R.string.firestore_database_id` in `FirestoreDawrakRepository.kt`; `R.string.default_web_client_id` in `GoogleAuthHelper.kt`; eager Firebase initialization crash in `DawrakApp.kt` |
| Firebase Structural Files | `firestore.rules`, `firestore.indexes.json`, `firebase.json` | Required by `firestore.test.js` and local emulator validation |
| Firestore Rules Test Manifest | `package.json` | Required by GitHub Actions / fresh local checkouts to install `@firebase/rules-unit-testing` and `firebase-tools` |
| Bundled Fonts & Licenses | `app/src/main/res/font/cairo.ttf`, `app/src/main/res/font/jetbrains_mono.ttf`, `docs/LICENSES_FONTS.md` | `R.font.cairo`, `R.font.jetbrains_mono` in `Type.kt` + SIL OFL 1.1 attribution |
| Drawable Artwork | `app/src/main/res/drawable/ic_dawrak_launcher_fg.jpg`, `app/src/main/res/drawable/img_dawrak_hero.jpg` | `@drawable/ic_dawrak_launcher_fg_1796479195001` in `ic_launcher_foreground.xml`; `R.drawable.img_dawrak_hero_1796479195509` in `WelcomeAuthScreen.kt` |
| Legacy Launcher Mipmaps | `app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` & `ic_launcher_round.png` | Referenced by `AndroidManifest.xml` (`@mipmap/ic_launcher`, `@mipmap/ic_launcher_round`) |

---

## 3. Files Restored or Modified

### Restored / Created Files
- `app/src/main/res/font/cairo.ttf` — Local Google Font bundled for `R.font.cairo`.
- `app/src/main/res/font/jetbrains_mono.ttf` — Local Google Font bundled for `R.font.jetbrains_mono`.
- `docs/LICENSES_FONTS.md` — SIL Open Font License (OFL) Version 1.1 license text and copyright attributions for Cairo and JetBrains Mono.
- `app/src/main/res/drawable/ic_dawrak_launcher_fg.jpg` — Restored warm gold & dark charcoal adaptive launcher foreground emblem.
- `app/src/main/res/drawable/img_dawrak_hero.jpg` — Restored dark charcoal & warm gold barber lounge welcome hero artwork.
- `app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` and `ic_launcher_round.png` — All 5 Android density legacy square & circular launcher icons.
- `app/src/main/java/com/dawrak/app/data/firebase/FirestoreErrorHandler.kt` — Restored `OperationType` enum and crash-safe `handleFirestoreError(...)` (guards `FirebaseAuth.getInstance()` inside `runCatching`).
- `app/src/main/java/com/dawrak/app/data/firebase/FirebaseRuntimeGate.kt` — Safe lazy Firebase runtime gate (`getDatabaseId`, dynamic `getWebClientId` via `resources.getIdentifier("default_web_client_id", ...)`, `isFirebaseAppInitialized`, `isLiveFirebaseConfigured`, `currentUserOrNull`, `authStateFlowOrNull`).
- `app/src/main/res/values/firestore_config.xml` — Credential-free default `<string name="firestore_database_id" translatable="false"></string>` with setup documentation.
- `firestore.rules` — Restored zero-trust Firestore security rules aligned with `FirestoreDawrakRepository.kt` and `firestore.test.js`.
- `firestore.indexes.json` — Restored composite index definitions for `bookings` and `appointmentSlots`.
- `firebase.json` — Restored credential-free Firebase configuration referencing `firestore.rules`, `firestore.indexes.json`, and local emulator port `8085`.
- `package.json` — Minimal root Node manifest pinning `@firebase/rules-unit-testing` (`^5.0.1`) and `firebase-tools` (`^15.37.0`) with `npm run test:rules` for reproducible CI and local emulator runs.
- `app/src/test/java/com/dawrak/app/DawrakDemoFlowRobolectricTest.kt` — Added Robolectric Compose UI tests covering credential-free launch, `FirebaseRuntimeGate`, graceful unconfigured Google Sign-In handling, and full Customer / Owner / Barber Demo Mode workflows & role switching.
- `docs/verification/` — Captured Phase 01 verification evidence bundle:
  - `docs/verification/android-build-log.txt`
  - `docs/verification/android-test-log.txt`
  - `docs/verification/test-results/TEST-*.xml` (6 JUnit XML suites)
  - `docs/verification/firestore-emulator-tests.txt`
  - `docs/verification/apk-checksum.txt`
- `docs/PHASE_01_RECOVERY_REPORT.md` — This Phase 01 recovery and delivery report.

### Modified Files
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — Pointed adaptive foreground item to `@drawable/ic_dawrak_launcher_fg`.
- `app/src/main/java/com/dawrak/app/navigation/DawrakApp.kt` — Removed eager `Firebase.auth` and `FirestoreDawrakRepository` instantiation from root composition; wired lazy `FirebaseRuntimeGate` so Demo Mode and unconfigured launches never touch Firebase SDKs; deferred `FirestoreDawrakRepository` and `CredentialManager` creation strictly to the authenticated live branch.
- `app/src/main/java/com/dawrak/app/ui/auth/WelcomeAuthScreen.kt` — Updated hero painter to `R.drawable.img_dawrak_hero`; added `isFirebaseConfigured` parameter, localized unconfigured Firebase notice banner (`firebase_not_configured_banner`), and graceful Google Sign-In tap handling without crashing.
- `app/src/main/java/com/dawrak/app/ui/auth/GoogleAuthHelper.kt` — Replaced direct `R.string.default_web_client_id` and unguarded `Firebase.auth` calls with `FirebaseRuntimeGate` checks and safe `runCatching` sign-out.
- `app/src/main/java/com/dawrak/app/data/repository/FirestoreDawrakRepository.kt` — Updated `constructor(context: Context)` to resolve and validate `firestore_database_id` via `FirebaseRuntimeGate.getDatabaseId(context)` before calling `FirebaseFirestore.getInstance(dbId)`.
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-en/strings.xml` — Added localized Arabic and English `firebase_not_configured_notice` strings.
- `.github/workflows/android-ci.yml` — Upgraded to trigger on `push` (`main`, `develop`, `fix/**`), `pull_request` (`main`, `develop`), and `workflow_dispatch`, running two independent credential-free jobs:
  1. `android-build-and-test`: JDK 17 (`temurin`), ephemeral local `debug.keystore` via `keytool`, `./gradlew :app:testDebugUnitTest --stacktrace`, `./gradlew :app:assembleDebug --stacktrace`, APK size & SHA-256 computation, upload of `dawrak-debug-apk` (APK + `.sha256`) and `dawrak-android-test-reports` (XML + HTML reports).
  2. `firestore-rules-tests`: JDK 17 + Node 22, `npm install --no-audit --no-fund`, `npx firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"`, upload of `dawrak-firestore-rules-report`.
- `.gitignore` — Hardened exclusions for signing keys/keystores (`*.jks`, `*.keystore`, `*.p12`, `*.pem`, `debug.keystore`, `debug.keystore.base64`, `my-upload-key.jks`), Firebase configs (`app/google-services.json`, `firebase_applet_config.xml`), service accounts, `.env*`, `local.properties`, `node_modules/`, logs (`*.log`), and build outputs (`/build/`, `/app/build/`, `.build-outputs/`).

---

## 4. Root Causes of Compilation & Runtime Failures

1. **Missing Kotlin Symbols**: `FirestoreDawrakRepository.kt` imported `OperationType` and `handleFirestoreError` from `com.dawrak.app.data.firebase`, whose source file (`FirestoreErrorHandler.kt`) was absent.
2. **Missing Resource IDs**:
   - `R.font.cairo` and `R.font.jetbrains_mono` were missing from `app/src/main/res/font/`.
   - `R.drawable.img_dawrak_hero_1796479195509`, `@drawable/ic_dawrak_launcher_fg_1796479195001`, and all legacy `mipmap-*/ic_launcher*.png` files were absent.
   - `R.string.firestore_database_id` was missing because `firestore_config.xml` / `firebase_applet_config.xml` did not exist.
   - `R.string.default_web_client_id` was referenced statically in `GoogleAuthHelper.kt`, which fails compilation whenever `app/google-services.json` is absent. Resolving it dynamically via `resources.getIdentifier(...)` inside `FirebaseRuntimeGate` both restores credential-free compilation and avoids future AAPT2 duplicate-resource conflicts once `google-services.json` is supplied.
3. **Eager Firebase Initialization Crash Risk**: `DawrakApp.kt` previously invoked `Firebase.auth.authStateFlow()`, `Firebase.auth.currentUser`, and `FirestoreDawrakRepository(context.applicationContext)` unconditionally at root composition, which throws `IllegalStateException: Default FirebaseApp is not initialized` when launching without `google-services.json` — blocking both the Welcome screen and Demo Mode.
4. **CI Portability Gaps**:
   - `app/build.gradle.kts` binds `buildTypes.debug` to `signingConfigs.debugConfig` (`debug.keystore`), which is gitignored. Generating an ephemeral `debug.keystore` with `keytool` in GitHub Actions allows credential-free CI runs to sign debug APKs without committing any keystore or altering `app/build.gradle.kts` signing configs.
   - `firestore.test.js` imports `@firebase/rules-unit-testing`, which previously had no root `package.json` declaration for GitHub Actions `ubuntu-latest`.

---

## 5. Build & Validation Commands Executed

> **Environment Note**: In this cloud container, the Gradle wrapper script (`./gradlew`) is unsupported by container policy, so Gradle tasks were executed using the pre-installed system `gradle` binary (Gradle 9.3.1). `gradle/wrapper/gradle-wrapper.jar` and `gradlew` are intact on disk, and `.github/workflows/android-ci.yml` invokes `./gradlew`.

1. **Applet Compilation Tool**: `compile_applet`
2. **Debug APK Build & Log Capture**:
   ```bash
   gradle :app:assembleDebug --stacktrace --console=plain > docs/verification/android-build-log.txt 2>&1
   ```
3. **Android Unit & Robolectric Test Suite & XML Report Capture**:
   ```bash
   gradle :app:testDebugUnitTest --stacktrace --console=plain > docs/verification/android-test-log.txt 2>&1
   cp app/build/test-results/testDebugUnitTest/TEST-*.xml docs/verification/test-results/
   ```
4. **APK Size & SHA-256 Checksum Capture**:
   ```bash
   stat -c '%s' app/build/outputs/apk/debug/app-debug.apk
   sha256sum app/build/outputs/apk/debug/app-debug.apk
   ```
5. **Local Firestore Security Rules Emulator Validation** (using demo project ID `demo-no-project`, zero live credentials):
   ```bash
   firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js" > docs/verification/firestore-emulator-tests.txt 2>&1
   ```
6. **Static & Export Hygiene Checks**:
   - Verified 0 occurrences of `signInAnonymously`, `signInWithEmailAndPassword`, `.apps.googleusercontent.com`, `FirebaseFirestore.getInstance()`, `Firebase.firestore`, or old `FirebaseRuntimeConfig` references.
   - Verified 0 secret/credential files (`google-services.json`, `*service-account*.json`, `*firebase-adminsdk*.json`, `*.jks`) present in the workspace.

---

## 6. Actual Build Results

- **`compile_applet`**: `Build succeeded - the applet is compiled`.
- **`gradle :app:assembleDebug --stacktrace --console=plain`**: `BUILD SUCCESSFUL` (exit code 0). Full log saved to `docs/verification/android-build-log.txt`.
- **Signing Config Integrity**: `app/build.gradle.kts` `signingConfigs` (`release`, `debugConfig`) and `debug.keystore.base64` were preserved unmodified per environment constraints.

---

## 7. Actual Test Results

### Android JVM & Robolectric Suite (`gradle :app:testDebugUnitTest --stacktrace`)
**Result: `BUILD SUCCESSFUL` — 18 / 18 tests passed, 0 failed, 0 errors, 0 skipped.**
Full console output saved in `docs/verification/android-test-log.txt`; raw JUnit XML reports saved in `docs/verification/test-results/`.

| Test Suite | Tests | Passed | Failed | Skipped | XML Evidence |
| --- | --- | --- | --- | --- | --- |
| `com.dawrak.app.BookingAndSlotValidationTest` | 6 | 6 | 0 | 0 | `docs/verification/test-results/TEST-com.dawrak.app.BookingAndSlotValidationTest.xml` |
| `com.dawrak.app.DawrakDemoFlowRobolectricTest` | 3 | 3 | 0 | 0 | `docs/verification/test-results/TEST-com.dawrak.app.DawrakDemoFlowRobolectricTest.xml` |
| `com.dawrak.app.DawrakRobolectricTest` | 2 | 2 | 0 | 0 | `docs/verification/test-results/TEST-com.dawrak.app.DawrakRobolectricTest.xml` |
| `com.dawrak.app.QueueCalculationEngineTest` | 5 | 5 | 0 | 0 | `docs/verification/test-results/TEST-com.dawrak.app.QueueCalculationEngineTest.xml` |
| `com.example.ExampleRobolectricTest` | 1 | 1 | 0 | 0 | `docs/verification/test-results/TEST-com.example.ExampleRobolectricTest.xml` |
| `com.example.ExampleUnitTest` | 1 | 1 | 0 | 0 | `docs/verification/test-results/TEST-com.example.ExampleUnitTest.xml` |
| **Total** | **18** | **18** | **0** | **0** | |

### Local Firestore Security Rules Emulator Suite (`node --test firestore.test.js`)
**Result: Exited with code 0 — 7 / 7 tests passed, 0 failed, 0 skipped.**
Full TAP output saved in `docs/verification/firestore-emulator-tests.txt`.

1. Unauthenticated users are denied all reads and writes — **PASS**
2. Strict PII isolation: Customer Bob cannot read Alice's booking or list all bookings — **PASS**
3. SalonCode exact lookup works, listing all codes is blocked — **PASS**
4. Customer cannot self-promote to BARBER without owner authorization — **PASS**
5. Staff invite redemption enforces `email_verified` and `targetEmail` match — **PASS**
6. Owner & Barber staff queries and barber availability toggle parity — **PASS**
7. Terminal state locking prevents mutating COMPLETED bookings and allows customer cancel on WAITING — **PASS**

---

## 8. APK Location & Checksum

- **Path**: `app/build/outputs/apk/debug/app-debug.apk`
- **File Size**: `29,251,052` bytes (`28M` / ~27.9 MiB)
- **SHA-256 Checksum**: `0ac9583f4266672f30494ec1b44bbd055321a148f0e3e75075aaf7a22616b702`
- **Recorded Checksum File**: `docs/verification/apk-checksum.txt`
- **Build Type**: Debug APK assembled completely without `app/google-services.json` or live Firebase credentials.

---

## 9. Demo Mode Verification

Verified via automated Robolectric Compose UI tests (`DawrakDemoFlowRobolectricTest.kt`) and repository tests (`DawrakRobolectricTest.kt`) executing **with zero Firebase initialization**:

- **Cold Launch Without Firebase**: `DawrakApp()` launches cleanly, `FirebaseRuntimeGate.isLiveFirebaseConfigured(context)` evaluates to `false`, and `WelcomeAuthScreen` renders without crashing.
- **Unconfigured Google Sign-In UX**: The localized configuration notice (`firebase_not_configured_banner`) is displayed; tapping **Sign in with Google** displays the localized error banner (`welcome_auth_error_banner`) cleanly with zero exceptions.
- **Customer Role Workflow**: Clicking **Try Interactive Demo Mode** opens `CustomerHomeScreen` with `demo_mode_banner` visible and navigates cleanly through `My Barbers`, `My Bookings`, `Notifications`, and `Profile`.
- **Owner Role Workflow**: Switching via `demo_role_owner` renders `OwnerDashboardScreen` and navigates cleanly through `Queue`, `Appointments`, and `Management`.
- **Barber Role Workflow**: Switching via `demo_role_barber` renders `BarberModeScreen` and navigates cleanly to `Profile`.
- **Exit Demo Mode**: Clicking `demo_exit_button` returns cleanly to `WelcomeAuthScreen`.
- **End-to-End Demo Queue Engine**: Walk-in creation, `IN_PROGRESS` -> `COMPLETED` lifecycle, live wait-time recalculation, and terminal state lock verified via `DemoDawrakRepository`.

---

## 10. Firebase Configuration Status

- **Current Mode**: **Credential-free / Disabled at runtime** (`FirebaseRuntimeGate.isLiveFirebaseConfigured(context) == false`).
- **No Fabricated Credentials**: No fake `app/google-services.json`, OAuth client IDs, API keys, or project IDs were created or committed.
- **No Production Deployments**: `firestore.rules` and `firestore.indexes.json` were restored locally and validated only against the local Firestore Emulator (`demo-no-project`), not deployed to any cloud project.
- **How to Enable Live Firebase in a Future Phase**:
  1. Place your real `app/google-services.json` in `app/` (kept out of Git via `.gitignore`).
  2. Set your named Firestore database ID in `app/src/main/res/values/firestore_config.xml` (`firestore_database_id`).
  3. Deploy `firestore.rules` and `firestore.indexes.json` to your Firebase project and enable Google Sign-In in Firebase Authentication with your SHA-1/SHA-256 fingerprints.

---

## 11. Remaining Blockers & Explicit List of Untested Functionality

The following items could **not** be executed or verified inside this cloud build container and must be independently verified outside the container:

1. **GitHub Synchronization & Remote CI Execution (Pending Maintainer Push)**: This container has no `.git` repository, remote, or GitHub credentials. Pushing to `Kareem-Ayman-salama/Dawrak` (`fix/android-build-recovery`) and observing green GitHub Actions runs (`android-build-and-test` and `firestore-rules-tests`) have **not** yet occurred and must be confirmed after push.
2. **Physical Android Device / AVD Emulator Execution**: No ADB or Android Emulator is available in this container. Visual rendering (Arabic RTL / English LTR layout polish, Dark Charcoal & Gold contrast, adaptive icon rendering on home screen, touch animations) was verified headless via Robolectric Compose UI tests only, not visually inspected on a live device/AVD.
3. **Real Google Sign-In OAuth & Credential Manager Flow**: Not tested because live Firebase and Google OAuth credentials are intentionally excluded in Phase 01.
4. **Live Multi-Device Cloud Firestore Sync**: Not tested against a live Firebase backend (only local Firestore Emulator security rules tests were executed).
5. **Physical CameraX QR Code Scanning & Android Photo Picker**: Not tested on hardware camera / real device storage.
6. **Release APK / AAB Signing**: Only `:app:assembleDebug` was built; release signing requires real upload keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).

---

## 12. GitHub Delivery & Safe Branch Import Guide (`fix/android-build-recovery`)

> **Important**: Never overwrite `main` and never force-push existing history. Always branch cleanly from existing commit `c75b019`.

### Option A — AI Studio Built-In GitHub Push
1. Open the **Settings / Export** menu in Google AI Studio and select **Push to GitHub**.
2. Choose target repository: `Kareem-Ayman-salama/Dawrak`.
3. Choose or create target branch: `fix/android-build-recovery` (do **not** select `main`).
4. Use commit message:
   ```text
   fix: recover Android build and Firebase-independent demo mode
   ```
5. Verify on GitHub that no credentials, keystores (`debug.keystore`, `debug.keystore.base64`), or `build/` directories were included, and confirm both GitHub Actions jobs (`Android Build & Unit/Robolectric Tests` and `Firestore Emulator Security Rules Tests`) pass.

### Option B — ZIP Export & Local Git Import onto `fix/android-build-recovery`
1. Download the project ZIP from Google AI Studio's **Export as ZIP** menu (e.g., `dawrak-phase01.zip`).
2. Clone the existing repository locally and branch safely from commit `c75b019`:
   ```bash
   git clone https://github.com/Kareem-Ayman-salama/Dawrak.git
   cd Dawrak
   git checkout -b fix/android-build-recovery c75b019
   ```
3. Extract the ZIP into a temporary directory and sync only clean source/config files into the repository (preserving `.git/` and excluding generated/secret files):
   ```bash
   mkdir -p /tmp/dawrak-export
   unzip -q /path/to/dawrak-phase01.zip -d /tmp/dawrak-export

   rsync -av --delete \
     --exclude='.git/' \
     --exclude='.aistudio/' \
     --exclude='.gradle/' \
     --exclude='build/' \
     --exclude='app/build/' \
     --exclude='node_modules/' \
     --exclude='debug.keystore' \
     --exclude='debug.keystore.base64' \
     --exclude='*.jks' \
     --exclude='*.keystore' \
     --exclude='.env' \
     --exclude='local.properties' \
     --exclude='app/google-services.json' \
     --exclude='app/src/main/res/values/firebase_applet_config.xml' \
     --exclude='*.log' \
     /tmp/dawrak-export/ ./
   ```
4. Verify `git status` contains zero secrets, keystores, or build outputs:
   ```bash
   git status
   ```
5. Commit and push to `fix/android-build-recovery` (without `--force`):
   ```bash
   git add -A
   git commit -m "fix: recover Android build and Firebase-independent demo mode"
   git push -u origin fix/android-build-recovery
   ```
6. Open GitHub Actions for `Kareem-Ayman-salama/Dawrak` and confirm the automatic `push` run (or trigger **Run workflow** via `workflow_dispatch` on `fix/android-build-recovery`) succeeds on both jobs and uploads:
   - `dawrak-debug-apk` (`app-debug.apk` + `app-debug.apk.sha256`)
   - `dawrak-android-test-reports` (JUnit XML + HTML reports)
   - `dawrak-firestore-rules-report` (`firestore-rules-test-output.txt`)
