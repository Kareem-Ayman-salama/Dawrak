# Dawrak Android — Phase 02 Feature Validation Matrix

**Repository:** `https://github.com/Kareem-Ayman-salama/Dawrak`  
**Baseline Commit:** `75f096d741ad99570effd6a84dc27c2d416b0049`  
**Audit Date:** 2026-12-08  

## Status Legend
- **Verified (Demo / Automated):** End-to-end behavior verified via passing automated JUnit/Robolectric UI or Firestore Emulator tests with no functional blocker in Demo Mode.
- **Partially Verified (Defect Found):** Core workflow executes, but one or more confirmed defects (`BUG-xxx`) affect accuracy, concurrency, UX, or security.
- **Broken / High Risk:** Contains a Critical or High defect that blocks production readiness or causes UI/security failure.
- **Unverified (Pending Live Firebase / Physical Device):** Requires live Firebase project credentials or a physical/streaming Android emulator unavailable in this headless container.

---

## 1. Customer Journey Validation Matrix (20 Items)

| # | Feature / Flow | Demo Mode Status | Production Firebase Status | Automated Test Evidence | Linked Bugs |
|---|---|---|---|---|---|
| C-01 | Welcome screen & branding | Verified (Demo / Automated) | Unverified (Visual Device Check Pending) | `DawrakDemoFlowRobolectricTest`, `Phase02EndToEndUiRobolectricTest` | `BUG-018` (`xxhdpi` hero OOM risk) |
| C-02 | Enter Demo Mode | Verified (Demo / Automated) | N/A (Demo-only) | `Phase02EndToEndUiRobolectricTest` (`customer journey`) | `BUG-009` |
| C-03 | Add salon using `BG2026` | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`customer journey`, `cross-role 14-step`) | `BUG-010` |
| C-04 | Invalid salon code error handling | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`NOPE99` -> `add_salon_error_banner`) | — |
| C-05 | Duplicate salon code rejection | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (second `BG2026` -> `add_salon_error_banner`) | — |
| C-06 | Remove saved salon | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`remove_salon_BG2026` + confirm) | — |
| C-07 | View salon information (hours, barbers, services, slots) | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`salon_details_screen`) | — |
| C-08 | Select barber | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` | — |
| C-09 | Select service | Partially Verified (Defect Found) | Broken / High Risk | `Phase02BugRegressionAndEdgeCaseTest` (`BUG-012`) | `BUG-004`, `BUG-012` |
| C-10 | Join live queue | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest`, `Phase02BugRegressionAndEdgeCaseTest` | `BUG-002`, `BUG-004`, `BUG-006` |
| C-11 | Track ticket number | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`live_ticket_number`) | — |
| C-12 | Track customers ahead | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`cross-role 14-step`) | `BUG-004`, `BUG-018` (terminal copy) |
| C-13 | Track estimated waiting time & start time | Partially Verified (Defect Found) | Broken / High Risk | `Phase02BugRegressionAndEdgeCaseTest` (`BUG-005`, `BUG-011`) | `BUG-004`, `BUG-005`, `BUG-011` |
| C-14 | Book an appointment | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest`, `Phase02BugRegressionAndEdgeCaseTest` | `BUG-001`, `BUG-002`, `BUG-007`, `BUG-013` |
| C-15 | Cancel a booking | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`A-015`, `M-004`, live cancel) | `BUG-007`, `BUG-018` (terminal copy) |
| C-16 | View booking history (Active/Upcoming/Completed/Cancelled) | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`bookings_tab_1`, `bookings_tab_3`) | — |
| C-17 | View notifications & mark all read | Verified (Demo / Automated) | Broken / High Risk (Security) | `Phase02EndToEndUiRobolectricTest`, `firestore.test.js` Test 13 | `BUG-015` |
| C-18 | Change language (Arabic RTL <-> English LTR) | Partially Verified (Defect Found) | Unverified (Visual Device Check Pending) | `Phase02EndToEndUiRobolectricTest` (`profile_language_toggle`, RTL/LTR tests) | `BUG-018` (hardcoded fallback strings) |
| C-19 | Change theme (Dark Charcoal <-> Light) | Verified (Demo / Automated) | Unverified (Visual Device Check Pending) | `Phase02EndToEndUiRobolectricTest` (`profile_theme_switch`) | — |
| C-20 | Exit Demo Mode cleanly to Welcome screen | Verified (Demo / Automated) | N/A (Demo-only) | `Phase02EndToEndUiRobolectricTest` (`demo_exit_button`) | — |

---

## 2. Salon Owner Journey Validation Matrix (17 Items)

| # | Feature / Flow | Demo Mode Status | Production Firebase Status | Automated Test Evidence | Linked Bugs |
|---|---|---|---|---|---|
| O-01 | Switch to Owner role in Demo Mode | Verified (Demo / Automated) | N/A | `Phase02EndToEndUiRobolectricTest` (`demo_role_owner`) | — |
| O-02 | Owner Salon Setup flow (form validation & creation) | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`owner salon setup screen`) | `BUG-010` |
| O-03 | Dashboard KPI display | Partially Verified (Defect Found) | Partially Verified (Defect Found) | `Phase02EndToEndUiRobolectricTest` (`owner_dashboard_screen`) | `BUG-018` (all-date count, avgWait, revenue) |
| O-04 | Open / Close salon toggle | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest`, `Phase02BugRegressionAndEdgeCaseTest` | — |
| O-05 | Live Queue screen per-barber list | Verified (Demo / Automated) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`owner_queue_screen`) | `BUG-004`, `BUG-006` |
| O-06 | Complete active service (`IN_PROGRESS -> COMPLETED`) | Verified (Demo / Automated) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`action_complete_bk_demo_11`) | `BUG-003`, `BUG-016` |
| O-07 | Start next customer (`WAITING -> IN_PROGRESS`) | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`action_start_bk_demo_12`) | `BUG-003` |
| O-08 | Mark arrived / Call / Skip / No-Show actions | Verified (Domain & Repo) | Broken / High Risk | `BookingAndSlotValidationTest`, `Phase02BugRegressionAndEdgeCaseTest` | `BUG-016` |
| O-09 | Pause / Resume barber queue | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest`, `Phase02BugRegressionAndEdgeCaseTest` | — |
| O-10 | Add Walk-in Customer (UI Dialog + Repo) | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (button enabled + repo `addWalkIn`) | `BUG-017` (dialog idling loop) |
| O-11 | Appointments schedule screen | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`owner_appointments_screen`) | — |
| O-12 | Add Manual Appointment (UI Dialog + Repo) | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`owner_add_manual_appt_button`) | `BUG-001`, `BUG-012`, `BUG-017` |
| O-13 | Salon Code & QR display + Copy Code | Verified (Demo / Automated) | Unverified (Visual/Share Intent Pending) | `Phase02EndToEndUiRobolectricTest` (`salon_code_qr_card`, `BG2026`) | — |
| O-14 | Share Salon Code / Share QR Image (Android Intent) | Unverified (Requires Device Intent Check) | Unverified (Requires Device) | Code audit of `QrCodeUtils.kt` & `file_paths.xml` | — |
| O-15 | Manage Staff: Add Barber & Generate Invite Code | Partially Verified (Defect Found) | Broken / High Risk (Security) | `Phase02EndToEndUiRobolectricTest` (UI CTA + repo `addBarber`), `firestore.test.js` Test 10–11 | `BUG-008`, `BUG-014`, `BUG-017`, `BUG-018` |
| O-16 | Manage Staff: Toggle barber availability | Verified (Demo & Rules) | Unverified (Pending Live Firebase) | `firestore.test.js` Test 6, `Phase02BugRegressionAndEdgeCaseTest` | — |
| O-17 | Manage Services: Add / Edit / Toggle active | Partially Verified (Defect Found) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (UI CTA + repo `saveService`) | `BUG-017`, `BUG-018` (edit title & active reset) |

---

## 3. Barber / Staff Journey Validation Matrix (10 Items)

| # | Feature / Flow | Demo Mode Status | Production Firebase Status | Automated Test Evidence | Linked Bugs |
|---|---|---|---|---|---|
| B-01 | Switch to Barber role in Demo Mode | Verified (Demo / Automated) | N/A | `Phase02EndToEndUiRobolectricTest` (`demo_role_barber`) | — |
| B-02 | Staff Invite Code redemption & role linking | Partially Verified (Defect Found) | Broken / High Risk (Security) | `Phase02BugRegressionAndEdgeCaseTest` (`BUG-014`), `firestore.test.js` Test 5 & 11 | `BUG-008`, `BUG-014` |
| B-03 | Role isolation (Owner dashboard/management tabs hidden) | Verified (Demo / Automated) | Broken / High Risk (Rules Bypass) | `Phase02EndToEndUiRobolectricTest` (`barber journey`), `firestore.test.js` Test 14 | `BUG-008`, `BUG-016` |
| B-04 | View assigned barber's queue only | Partially Verified (Defect Found) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`barber_mode_screen`) | `BUG-018` (fallback to `firstOrNull()`) |
| B-05 | Start next waiting customer (`barber_start_next_button`) | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`barber journey`) | `BUG-003` |
| B-06 | Complete active service (`barber_complete_service_button`) | Verified (Demo / Automated) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (`barber journey`) | `BUG-016` |
| B-07 | Toggle own availability switch | Verified (Demo & Rules) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest`, `firestore.test.js` Test 6 | — |
| B-08 | Pause / Resume own queue | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`barber_pause_button`) | — |
| B-09 | Barber Add Walk-in (`barber_add_walkin_button`) | Partially Verified (Defect Found) | Broken / High Risk | `Phase02EndToEndUiRobolectricTest` (button enabled; dialog hits `BUG-017`) | `BUG-017` |
| B-10 | Barber Profile tab (language, theme, exit) | Verified (Demo / Automated) | Unverified (Pending Live Firebase) | `Phase02EndToEndUiRobolectricTest` (`nav_barber_profile`) | — |

---

## 4. Cross-Role, Edge-Case & Non-Functional Matrix

| Category | Scope Validated | Status | Evidence | Linked Bugs |
|---|---|---|---|---|
| **14-Step Cross-Role Integration** | Customer adds `BG2026` -> joins queue -> Owner adds walk-in -> completes active -> Barber starts & completes next -> Customer queue & wait decrease -> Future appointment shifts live queue -> Cancel recalculates | **Verified (Demo Repo)** | `Phase02EndToEndUiRobolectricTest` (`cross-role 14-step`) | `BUG-001`–`BUG-005` apply to Firestore / concurrent execution |
| **17 Edge Cases** | Closed salon, unavailable/paused barber, overrun, cancel, no-show, negative wait clamp, breaks, outside hours, multi-barber isolation, offline banner, process restart, staggered overlap, dual `IN_PROGRESS` | **Verified / Characterized** | `Phase02BugRegressionAndEdgeCaseTest` (14/14 passing) | `BUG-001`, `BUG-003`, `BUG-004`, `BUG-005`, `BUG-009`, `BUG-011`–`BUG-014` |
| **Localization & RTL/LTR** | `values-ar` & `values-en` strings, `LayoutDirection.Rtl` (Arabic) & `LayoutDirection.Ltr` (English) | **Partially Verified (Defect Found)** | `DawrakRobolectricTest`, `Phase02EndToEndUiRobolectricTest` | `BUG-018` (4 hardcoded fallback strings) |
| **Firestore Security Rules** | 14 positive, negative, and exploit reproduction tests in local Firestore Emulator | **Broken / High Risk (5 Exploits Confirmed)** | `firestore.test.js` (14/14 passing) | `BUG-006`, `BUG-007`, `BUG-008`, `BUG-015`, `BUG-016` |
| **QR Camera Scanner (CameraX)** | Runtime `CAMERA` permission request & manual fallback | **Unverified (Hardware Required)** | Static code inspection of `QrScannerDialog.kt` & `AndroidManifest.xml` | Requires physical device / emulator camera test |
| **Physical Emulator Visual Polish** | Typography (Cairo / JetBrains Mono), dark/light contrast, RTL alignment, animations on live screen | **Unverified (Pending Physical/Streaming Emulator)** | Headless container has no ADB / Android Emulator | `BUG-018` (`xxhdpi` hero asset scaling) |
