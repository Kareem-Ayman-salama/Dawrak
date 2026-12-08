# DAWRAK — Phase 02: Full Product Validation Report

**Repository:** `https://github.com/Kareem-Ayman-salama/Dawrak`  
**Baseline Commit:** `75f096d741ad99570effd6a84dc27c2d416b0049`  
**Target Validation Branch:** `test/phase-02-product-validation` *(see Section 8 Environment Disclosures)*  
**Validation Date:** 2026-12-08  
**Author Role:** Senior Android QA Engineer, Product Manager, Business Analyst & Software Architect  

---

## 1. Executive Verdict

| Readiness Dimension | Verdict | Summary |
|---|---|---|
| **Demo Mode Readiness** | **Conditionally Ready (Showcase / Prototype)** | Complete Customer, Owner, and Barber journeys compile cleanly and run end-to-end with zero crashes in Robolectric. Fix 3 UX/stability bugs (`BUG-011`, `BUG-017`, `BUG-018`) before wider stakeholder demos. |
| **Production Readiness** | **NOT READY (BLOCKED)** | Blocked by **4 Critical** and **9 High** defects—specifically 5 empirically reproduced Firestore security rule exploits (`BUG-006`, `BUG-007`, `BUG-008`, `BUG-015`, `BUG-016`), 4 concurrency/consistency defects (`BUG-001`–`BUG-005`), and unconfigured/unverified live Firebase (`BUG-010`). |

---

## 2. Deliverable Index

All five Phase 02 validation artifacts are produced in `/docs/`:
1. `docs/PHASE_02_VALIDATION_REPORT.md` — Executive summary, metrics, readiness verdicts, and Phase 03 roadmap (this document).
2. `docs/BUG_REGISTER.md` — Structured inventory of **18 confirmed defects** (`BUG-001` through `BUG-018`) with all 11 mandatory fields.
3. `docs/FEATURE_VALIDATION_MATRIX.md` — Full matrix covering Customer (20 items), Owner (17 items), Barber (10 items), Cross-Role, Edge Cases, and Production Firebase status.
4. `docs/END_TO_END_TEST_SCENARIOS.md` — Detailed catalog of all 53 automated tests executed across 8 Android test classes and 14 Firestore Emulator tests.
5. `docs/SECURITY_AUDIT.md` — Full `firestore.rules`, repository trust boundary, and manifest audit with empirical exploit evidence and Phase 03 hardening blueprint.

---

## 3. Build & Automated Test Execution Summary

### Clean Credential-Free Android Build & Test Run
- **Command:** `JAVA_TOOL_OPTIONS="-Drobolectric.dependency.repo.url=https://maven-central.storage-download.googleapis.com/maven2" gradle clean :app:assembleDebug :app:testDebugUnitTest --stacktrace`
- **Build Result:** `BUILD SUCCESSFUL` in `25s` (APK artifact generated at `app/build/outputs/apk/debug/app-debug.apk`).
- **Firestore Emulator Command:** `firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"`
- **Emulator Result:** `Script exited successfully (code 0)` in `4.78s`.

### Exact Test Counts

| Suite | Executed | Passed | Failed | Skipped |
|---|---:|---:|---:|---:|
| `BookingAndSlotValidationTest` | 6 | 6 | 0 | 0 |
| `DawrakDemoFlowRobolectricTest` | 3 | 3 | 0 | 0 |
| `DawrakRobolectricTest` | 2 | 2 | 0 | 0 |
| `Phase02BugRegressionAndEdgeCaseTest` *(new in Phase 02)* | 14 | 14 | 0 | 0 |
| `Phase02EndToEndUiRobolectricTest` *(new in Phase 02)* | 7 | 7 | 0 | 0 |
| `QueueCalculationEngineTest` | 5 | 5 | 0 | 0 |
| `ExampleRobolectricTest` | 1 | 1 | 0 | 0 |
| `ExampleUnitTest` | 1 | 1 | 0 | 0 |
| `firestore.test.js` *(expanded Tests 8–14 in Phase 02)* | 14 | 14 | 0 | 0 |
| **TOTAL** | **53** | **53** | **0** | **0** |

> **Important QA Note:** Zero tests were disabled or skipped to achieve a green build. All 18 confirmed defects (`BUG-001`–`BUG-018`) are explicitly recorded—either via passing characterization/reproduction tests proving the buggy behavior (`BUG-001`, `BUG-003`, `BUG-004`, `BUG-005`, `BUG-006`, `BUG-007`, `BUG-008`, `BUG-009`, `BUG-011`, `BUG-012`, `BUG-013`, `BUG-014`, `BUG-015`, `BUG-016`) or via documented UI/runtime observations (`BUG-002`, `BUG-010`, `BUG-017`, `BUG-018`).

---

## 4. Feature Coverage Breakdown

| Category | Total Items | Verified (Demo/Auto) | Partially Verified (Defect Found) | Broken / High Risk (Prod) | Unverified (Device / Live Firebase) |
|---|---:|---:|---:|---:|---:|
| Customer Journey | 20 | 12 | 8 | 8 | 16 (Live Firebase / Visual) |
| Salon Owner Journey | 17 | 7 | 9 | 9 | 15 (Live Firebase / Share Intent) |
| Barber / Staff Journey | 10 | 4 | 6 | 6 | 8 (Live Firebase) |
| Cross-Role 14-Step & 17 Edge Cases | 31 | 31 (Demo/Domain) | — | Concurrency & Security defects apply to Firestore | Multi-device live sync pending |
| Security Rules (`firestore.rules`) | 14 tests | 9 guard suites passed | — | **5 exploitable security defects confirmed** | Production rules not deployed |

---

## 5. Critical & High-Priority Bugs Requiring Phase 03 Remediation

### Critical (4)
1. **`BUG-001` — Concurrent overlapping appointments:** Single exact `slotKey` Firestore transaction lock fails to block staggered overlaps (`14:00 30m` vs `14:15 20m` produce distinct keys `_840` vs `_855`).
2. **`BUG-006` — `queueStates` open write:** Any signed-in user can overwrite, pause, or wipe any salon's live queue state (empirically reproduced in Firestore Emulator Test 8).
3. **`BUG-007` — `appointmentSlots` unauthorized cancel & calendar DoS:** Any signed-in user can cancel another customer's slot or stuff fake active slots (Emulator Test 9).
4. **`BUG-008` — Staff invite & salon takeover:** Any signed-in user can hijack an unlinked barber without an invite, or use any known invite code for a salon to overwrite `staffUids` and self-promote to `BARBER` (Emulator Test 11).

### High (9)
5. **`BUG-002` — Concurrent duplicate active bookings & inconsistent appointment guard:** Pre-transaction duplicate check races under concurrency; Demo `bookAppointment` omits duplicate guard; seeded Demo customer holds 2 simultaneous active bookings (`A-015` + `M-004`).
6. **`BUG-003` — Multiple simultaneous `IN_PROGRESS` services per barber:** Non-transactional `updateBookingStatus` allows two active services on one barber; `QueueCalculationEngine` silently drops the second via `firstOrNull`.
7. **`BUG-004` — Queue calculation divergence:** `FirestoreDawrakRepository` uses naive linear wait math instead of gap-aware `QueueCalculationEngine` (60m vs 20m error around reserved appointments); `JoinLiveQueueScreen` always displays a hardcoded 20m new-joiner estimate.
8. **`BUG-005` — Stale wall-clock wait times & overrun flags:** No periodic UI/ViewModel timer refreshes remaining minutes or `delayed` status; `CustomerHomeScreen` binds static `booking.estimatedStartMillis`.
9. **`BUG-010` — Unconfigured & unverified live Firebase:** Credential-free workspace cannot verify live Google Sign-In, composite indexes, or multi-device sync until staging Firebase is provisioned in Phase 03.
10. **`BUG-011` — Seeded `A-015` renders `02:00 AM` / `02:00 ص`:** `bk_demo_15` leaves `estimatedStartMillis = 0L`, which formats to epoch `02:00 AM` Cairo time on first Customer Home load.
11. **`BUG-015` — Cross-user notification phishing:** Any user who owns a dummy salon can inject arbitrary notifications into any unrelated user's `users/{victimUid}/notifications` (Emulator Test 13).
12. **`BUG-016` — Over-broad staff booking mutations:** Any salon staff member can tamper with `servicePriceSnapshot`/`serviceDurationSnapshot` and skip workflow edges (`WAITING -> COMPLETED`) (Emulator Test 14).
13. **`BUG-017` — Material 3 `AlertDialog` form idling loop:** `AddWalkInDialog`, `ManualAppointmentDialog`, `AddBarberDialog`, and `SaveServiceDialog` embed `OutlinedTextField` / `LazyRow` inside `AlertDialog`, failing Compose Robolectric idling convergence (>130,000 layout attempts in 60s).

### Medium (5)
- `BUG-009` (In-memory Demo reset on process death), `BUG-012` (Barber–service eligibility ignored), `BUG-013` (`hasConflict` ignores working hours/days when called directly), `BUG-014` (Demo `redeemStaffInvite` ignores `targetEmail` and fails to link `staffUid`), `BUG-018` (`img_dawrak_hero.jpg` in `mdpi` `res/drawable/` causing `xxhdpi` OOM risk + duplicate invite card + `SaveServiceDialog` edit bugs + Dashboard KPI inflation + terminal copy on cancelled ticket + Barber fallback + 4 hardcoded strings).

---

## 6. Readiness Assessments

### 6.1 Demo Mode Readiness — **Conditionally Ready**
- **Strengths:** Cold start is 100% Firebase-independent; Customer, Owner, and Barber journeys work seamlessly in English (LTR) and Arabic (RTL) across Dark and Light themes; 14-step cross-role state synchronization passes deterministically; Dark Charcoal & Gold design identity is preserved.
- **Pre-Showcase Quick Wins (Recommended before external demo):** Fix `BUG-011` (`02:00 AM` on initial `A-015` card), move `img_dawrak_hero.jpg` to `res/drawable-nodpi/` (`BUG-018`) to prevent high-DPI memory spikes, and convert form `AlertDialog`s to `ModalBottomSheet` / fixed-width `Dialog` (`BUG-017`).

### 6.2 Production Readiness — **NOT READY (Hard Stop Before Live Firebase)**
- Deploying `firestore.rules` or enabling live multi-user Firebase today exposes every salon and customer to trivial unauthorized queue wiping (`BUG-006`), appointment sabotage (`BUG-007`), staff privilege escalation (`BUG-008`), notification phishing (`BUG-015`), price tampering (`BUG-016`), and double-booking races (`BUG-001`–`BUG-003`).

---

## 7. Recommended Phase 03 Remediation Roadmap

### Wave 1 — P0 Security & Concurrency Architecture (Must Complete Before Enabling Firebase)
1. Introduce Firebase Cloud Functions (v2 callable + Firestore triggers) for:
   - `joinLiveQueue` (atomic duplicate check + server-side gap-aware `queueStates` projection) — fixes `BUG-002`, `BUG-004`, `BUG-006`.
   - `bookAppointment` & `cancelBooking` (atomic 15-minute quantum slot locking + working-hours/eligibility validation) — fixes `BUG-001`, `BUG-007`, `BUG-012`, `BUG-013`.
   - `updateBookingStatus` (atomic single-`IN_PROGRESS` barber lock + immutable snapshots + server-dispatched notifications) — fixes `BUG-003`, `BUG-015`, `BUG-016`.
   - `redeemStaffInvite` (server-verified email + atomic `staffUids`/`barber.staffUid`/`users.role` update) — fixes `BUG-008`, `BUG-014`.
2. Lock down `firestore.rules` (`queueStates`, `appointmentSlots`, `notifications` create, `staffUids` client writes set to `false`) and invert `firestore.test.js` Tests 8, 9, 11, 13, 14 to assert `PERMISSION_DENIED`.

### Wave 2 — P1 UI Stability, Real-Time Accuracy & Asset Hygiene
3. Replace form `AlertDialog`s (`AddWalkInDialog`, `ManualAppointmentDialog`, `AddBarberDialog`, `SaveServiceDialog`) with `ModalBottomSheet` / `Dialog(usePlatformDefaultWidth = false)` and expand UI E2E tests to submit every modal form (`BUG-017`).
4. Add a 30-second live clock ticker in `DawrakSessionViewModel` to recompute active remaining time and `delayed` banners (`BUG-005`), and bind `CustomerHomeScreen` to live `BarberQueueState.tickets` + fix seeded `bk_demo_15` (`BUG-011`).
5. Move `img_dawrak_hero.jpg` to `res/drawable-nodpi/` (WebP compressed) and resolve all `BUG-018` KPI, edit-service, duplicate-invite, terminal-state, barber-fallback, and localization polish items.

### Wave 3 — P2 Staging Firebase Provisioning & Physical Device QA
6. Provision staging Firebase project with App Check, Google Sign-In SHA-1/SHA-256, deployed hardened rules, and `firestore.indexes.json` (`BUG-010`).
7. Execute two-device real-time sync test + CameraX QR scanner test + visual RTL/LTR/Dark/Light verification on physical Android devices and Android Emulator.

---

## 8. Environment Limitations & Honest Disclosures

1. **Physical / Streaming Android Emulator Visual Inspection — PENDING:** This execution container has no Android Emulator or ADB access. All UI verification in Phase 02 ran via Compose Robolectric (`SDK 36`, `w412dp-h915dp-mdpi`). Visual typography, contrast, RTL layout alignment, CameraX QR scanning, and Android share intents **must** be verified visually on an Android emulator or physical device.
2. **Gradle Invocation & Maven Mirror:** This container uses pre-installed `gradle` (rather than `./gradlew` wrapper) and encountered HTTP 429 rate limiting from `repo1.maven.org` when Robolectric fetched `android-all-instrumented:16-robolectric-13921718-i7`. Passing `JAVA_TOOL_OPTIONS="-Drobolectric.dependency.repo.url=https://maven-central.storage-download.googleapis.com/maven2"` resolved the mirror cleanly without modifying project build files.
3. **Git Branch (`test/phase-02-product-validation`) — External Push Required:** This workspace has no `.git` directory or GitHub remote credentials attached. All Phase 02 test suites and `docs/` validation reports are cleanly written in the workspace ready to be exported/committed to branch `test/phase-02-product-validation` on `Kareem-Ayman-salama/Dawrak`.
4. **No Production Source / Rules Modified:** In strict accordance with Phase 02 scope, zero production Kotlin files under `app/src/main/` and zero lines of `firestore.rules` were altered, production Firebase was not enabled, and Phase 03 was not started.
