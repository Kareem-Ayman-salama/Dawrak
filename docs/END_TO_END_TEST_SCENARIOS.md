# Dawrak Android — Phase 02 End-to-End Test Scenarios & Execution Evidence

**Repository:** `https://github.com/Kareem-Ayman-salama/Dawrak`  
**Baseline Commit:** `75f096d741ad99570effd6a84dc27c2d416b0049`  
**Execution Date:** 2026-12-08  

---

## 1. Execution Summary

| Test Suite | Runner / Command | Executed | Passed | Failed | Skipped | Duration |
|---|---|---|---|---|---|---|
| `BookingAndSlotValidationTest` | `gradle clean :app:assembleDebug :app:testDebugUnitTest --stacktrace` | 6 | 6 | 0 | 0 | 0.105s |
| `DawrakDemoFlowRobolectricTest` | Gradle / Robolectric SDK 36 | 3 | 3 | 0 | 0 | 13.405s |
| `DawrakRobolectricTest` | Gradle / Robolectric SDK 36 | 2 | 2 | 0 | 0 | 0.119s |
| `Phase02BugRegressionAndEdgeCaseTest` | Gradle / Robolectric SDK 36 | 14 | 14 | 0 | 0 | 1.153s |
| `Phase02EndToEndUiRobolectricTest` | Gradle / Robolectric SDK 36 (Compose UI) | 7 | 7 | 0 | 0 | 4.271s |
| `QueueCalculationEngineTest` | Gradle / JUnit 4 | 5 | 5 | 0 | 0 | 0.006s |
| `ExampleRobolectricTest` | Gradle / Robolectric SDK 36 | 1 | 1 | 0 | 0 | 0.026s |
| `ExampleUnitTest` | Gradle / JUnit 4 | 1 | 1 | 0 | 0 | 0.001s |
| **Android Subtotal** | **8 Test Classes** | **39** | **39** | **0** | **0** | **19.086s** |
| `firestore.test.js` | `firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"` | 14 | 14 | 0 | 0 | 4.778s |
| **Grand Total** | **All Automated Phase 02 Suites** | **53** | **53** | **0** | **0** | **23.864s** |

> **Environment Note:** Because this headless Linux container has no `./gradlew` daemon support via Maven Central rate limits (HTTP 429 on Robolectric SDK 36 jar download), verification ran via `JAVA_TOOL_OPTIONS="-Drobolectric.dependency.repo.url=https://maven-central.storage-download.googleapis.com/maven2" gradle clean :app:assembleDebug :app:testDebugUnitTest --stacktrace` (total build + assemble + test duration: `25s`). No production code or tests were skipped or disabled.

---

## 2. End-to-End UI & Cross-Role Scenarios (`Phase02EndToEndUiRobolectricTest.kt`)

### Scenario E2E-01: Complete Customer UI Journey
- **Test Method:** `customer journey validates salon lookup errors, queue join, tracking, appointment, notifications, language, theme, and demo exit`
- **Status:** **PASSED**
- **Steps Verified:**
  1. Launch `DawrakApp()` on Welcome Screen (`enter_demo_mode_button`) -> enter Demo Mode -> land on `customer_home_screen`.
  2. Verify seeded ticket card (`home_active_ticket_card`) -> open Live Queue Tracking (`live_queue_tracking_screen`, `live_ticket_number = "A-015"`).
  3. Cancel seeded live ticket `A-015` via `live_tracking_cancel_button` -> confirm `"Yes, Cancel"` -> navigate back.
  4. Navigate to `My Bookings` -> `Upcoming` tab (`bookings_tab_1`) -> cancel seeded appointment `bk_demo_appt_1` (`M-004`).
  5. Navigate to `My Barbers` -> remove saved salon `BG2026` (`remove_salon_BG2026` -> confirm `"Remove Salon"`).
  6. Open `Add Salon` -> enter invalid code `"NOPE99"` -> verify `add_salon_error_banner` renders.
  7. Re-open `Add Salon` -> enter `"BG2026"` -> verify `add_salon_preview_card` -> confirm save (`confirm_add_salon_button`).
  8. Attempt duplicate addition of `"BG2026"` -> verify duplicate `add_salon_error_banner` renders.
  9. Open `Bo Gasser Barber` -> `Salon Details` -> `Join Live Queue` -> submit (`confirm_join_queue_button`) -> verify `live_ticket_number` on Live Queue Tracking.
  10. Return to `Salon Details` -> `Book Appointment` -> select tomorrow's date chip (`date_chip_<tomorrow>`) -> select `10:00 AM` slot (`slot_barber_bo_gasser_<tomorrow>_600`) -> confirm (`confirm_appointment_button`) -> land on `my_bookings_screen`.
  11. Switch to `Cancelled` history tab (`bookings_tab_3`) -> verify cancelled ticket `A-015` is listed.
  12. Navigate to `Alerts` (`notifications_screen`) -> tap `mark_all_notifications_read`.
  13. Navigate to `Profile` (`profile_screen`) -> toggle Dark/Light theme (`profile_theme_switch`) -> toggle English/Arabic language (`profile_language_toggle`).
  14. Tap `demo_exit_button` -> verify clean return to Welcome screen (`enter_demo_mode_button`).

### Scenario E2E-02: Complete Salon Owner UI Journey
- **Test Method:** `owner journey validates dashboard kpis, open-close toggle, queue actions, appointments, and management tabs`
- **Status:** **PASSED** *(with `BUG-017` modal dialog workaround documented; repository CRUD verified in E2E-05)*
- **Steps Verified:**
  1. Enter Demo Mode -> switch to `demo_role_owner` -> verify `owner_dashboard_screen`.
  2. Verify quick action buttons (`dashboard_add_walkin_button`, `dashboard_share_code_button`) and toggle `owner_salon_open_switch` closed then re-opened.
  3. Open `Queue` (`nav_owner_queue`) -> complete active service `bk_demo_11` (`action_complete_bk_demo_11`) -> start next customer `bk_demo_12` (`action_start_bk_demo_12`).
  4. Pause and resume Bo Gasser's queue (`toggle_barber_pause_barber_bo_gasser`).
  5. Verify `queue_add_walkin_button` is displayed & enabled (`BUG-017` prevents opening `AddWalkInDialog` under Robolectric idling).
  6. Open `Schedule` (`nav_owner_appointments`) -> verify `owner_appointments_screen` and `owner_add_manual_appt_button`.
  7. Open `Manage` (`nav_owner_management`) -> verify `salon_code_qr_card`, `owner_salon_code_value = "BG2026"`, and click `copy_salon_code_button`.
  8. Switch to Staff tab (`mgmt_tab_1`) -> verify `mgmt_add_barber_button` enabled and `"Bo Gasser"` displayed.
  9. Switch to Services tab (`mgmt_tab_2`) -> verify `mgmt_add_service_button` enabled and `"Haircut"` displayed.

### Scenario E2E-03: Owner Salon Setup Validation
- **Test Method:** `owner salon setup screen validates inputs and invokes creation callback`
- **Status:** **PASSED**
- **Steps Verified:** Render `OwnerSalonSetupScreen` -> enter Arabic name, English name, address, phone -> tap `create_salon_submit_button` -> verify callback receives `"Elite Barber"`, `"صالون النخبة"`, `openHour = 10`, `closeHour = 23`.

### Scenario E2E-04: Complete Barber / Staff UI Journey & Role Isolation
- **Test Method:** `barber journey validates assigned queue, service transitions, walk-in, availability, pause, and role isolation`
- **Status:** **PASSED**
- **Steps Verified:**
  1. Switch to `demo_role_barber` -> verify `barber_mode_screen`.
  2. Assert strict UI role isolation: `nav_owner_dashboard`, `nav_owner_management`, and `nav_owner_appointments` do **not** exist in the semantic tree; only `nav_barber_queue` and `nav_barber_profile` exist.
  3. Start next waiting customer (`barber_start_next_button`) -> verify `barber_complete_service_button` appears -> complete active service.
  4. Toggle `barber_availability_switch` off/on and `barber_pause_button` paused/resumed.
  5. Assert `barber_add_walkin_button` is displayed and enabled.

### Scenario E2E-05: 14-Step Cross-Role End-to-End Integration Scenario
- **Test Method:** `cross-role 14-step end-to-end scenario synchronizes customer, owner, barber, and appointment scheduling`
- **Status:** **PASSED**
- **Steps Verified:**
  1. Customer removes & re-adds salon via code `BG2026`.
  2–3. Customer joins Bo Gasser's live queue -> records initial `customersAhead > 0` and `estimatedWaitMinutes > 0`.
  4–5. Owner adds a walk-in customer (`Walk-in Tarek`, `BookingType.WALK_IN`) placed behind the customer.
  6. Owner completes active service (`bk_demo_11`).
  7–8. Barber starts and completes the next waiting service (`bk_demo_12`).
  9–10. Customer re-reads queue state -> verifies `customersAhead == initialAhead - 2` and `estimatedWaitMinutes < initialWait`.
  11. Verify duplicate live queue join is rejected while active booking exists; book a future appointment for tomorrow (`BookingStatus.RESERVED`).
  12. Run `QueueCalculationEngine.calculateBarberQueue` with `simNow = chosenSlot.startMillis - 10 min` -> verify live ticket (20m) cannot fit in the 10m gap and shifts to `>= chosenSlot.endMillis`.
  13–14. Cancel live booking -> verify `waitingCount` decrements by 1 and ticket is removed from `BarberQueueState.tickets`.
  - **Owner CRUD Addendum:** Verifies `repo.addBarber(...)` generates `INV-xxxx` and registers barber `"Mostafa"`, and `repo.saveService(...)` persists `"Hair Mask"`.

### Scenarios E2E-06 & E2E-07: RTL & LTR Composition Direction
- **Test Methods:**
  - `rtl and ltr composition layout directions match Arabic and English language selection` -> asserts `LayoutDirection.Rtl` under `AppLanguage.ARABIC`.
  - `english locale sets explicit LTR layout direction` -> asserts `LayoutDirection.Ltr` under `AppLanguage.ENGLISH`.
- **Status:** **PASSED**

---

## 3. Regression & Edge-Case Scenarios (`Phase02BugRegressionAndEdgeCaseTest.kt`)

| # | Test Method | Coverage | Outcome |
|---|---|---|---|
| 1 | `edge case 1-4 - closed salon, unavailable barber, and paused barber block live queue and slot generation` | Edge cases 1–4 (`SALON_CLOSED`, `BARBER_UNAVAILABLE`, paused queue) | PASSED |
| 2 | `edge case 5-7 & 12 - overrun, cancel, no-show, and negative wait clamping` | Edge cases 5–7, 12 (service overrun sets `delayed=true`, cancel/no-show transitions, wait >= 0) | PASSED |
| 3 | `edge case 10-11 - appointment slot generator excludes breaks and outside working hours` | Edge cases 10–11 (barber break windows + hours outside `openHour..closeHour`) | PASSED |
| 4 | `edge case 13 - multiple barbers maintain completely independent queues` | Edge case 13 (joining Ahmed does not mutate Mohamed's queue) | PASSED |
| 5 | `edge case 14 - offline banner renders cleanly and demo repository operates without network` | Edge case 14 (`OfflineStaleBanner` UI + local Demo repo) | PASSED |
| 6 | `BUG-001 characterization - staggered overlapping appointments generate distinct slotKeys exposing Firestore single-doc lock gap` | `BUG-001` (14:00 30m vs 14:15 20m produce distinct slot keys `_840` vs `_855`) | PASSED |
| 7 | `BUG-003 characterization - QueueCalculationEngine silently ignores second IN_PROGRESS booking on same barber` | `BUG-003` (`firstOrNull` drops second active service) | PASSED |
| 8 | `BUG-004 characterization - gap-aware engine diverges from Firestore linear joinLiveQueue heuristic` | `BUG-004` (60m gap-aware vs 20m linear discrepancy) | PASSED |
| 9 | `BUG-005 characterization - stored BarberQueueState becomes stale as wall-clock advances without repository writes` | `BUG-005` (45m elapsed with no writes leaves `delayed=false`) | PASSED |
| 10 | `BUG-009 characterization - DemoDawrakRepository loses mutations across process restart while PreferencesManager persists` | `BUG-009` (in-memory reset vs DataStore persistence) | PASSED |
| 11 | `BUG-011 characterization - seeded customer ticket A-015 has estimatedStartMillis equal to epoch 0` | `BUG-011` (`estimatedStartMillis == 0L` -> `02:00 AM` bug) | PASSED |
| 12 | `BUG-012 characterization - barber-service eligibility is not enforced in DemoDawrakRepository joinLiveQueue` | `BUG-012` (ineligible barber + service accepted) | PASSED |
| 13 | `BUG-013 characterization - AppointmentSlotEngine hasConflict ignores working hours when called directly` | `BUG-013` (03:00 AM slot returns `hasConflict = false`) | PASSED |
| 14 | `BUG-014 characterization - DemoDawrakRepository redeemStaffInvite ignores targetEmail and leaves barber staffUid unlinked` | `BUG-014` (wrong email accepted + `staffUid` remains blank) | PASSED |

---

## 4. Firestore Security Rules Emulator Scenarios (`firestore.test.js`)

| # | Test Name | Purpose | Outcome |
|---|---|---|---|
| 1 | `1. Unauthenticated users are denied all reads and writes` | Baseline zero-trust unauth guard | PASSED |
| 2 | `2. Strict PII isolation: Customer Bob cannot read Alice's booking or list all bookings` | Customer PII isolation | PASSED |
| 3 | `3. SalonCode exact lookup works, listing all codes is blocked (no marketplace scraping)` | Anti-scraping private code lookup | PASSED |
| 4 | `4. Customer cannot self-promote to BARBER without owner authorization` | Role escalation guard | PASSED |
| 5 | `5. Staff invite redemption enforces email_verified and targetEmail match` | Positive/negative invite email verification | PASSED |
| 6 | `6. Owner & Barber staff queries and barber availability toggle parity` | Authorized staff read/write parity | PASSED |
| 7 | `7. Terminal state locking prevents mutating COMPLETED bookings and allows customer cancel on WAITING` | Terminal booking immutability | PASSED |
| 8 | `8. [queueStates] Negative guards + BUG-006 reproduction (unaffiliated user can overwrite queueStates)` | Negative delete/mismatch guards + **BUG-006 exploit proof** | PASSED |
| 9 | `9. [appointmentSlots] Negative guards + BUG-007 reproduction (unauthorized slot cancellation & calendar stuffing)` | Negative delete/unauth guards + **BUG-007 exploit proof** | PASSED |
| 10 | `10. [staffInvites] Negative authorization guards for invite creation, listing, wrong email, and replay` | Negative invite creation/list/replay guards | PASSED |
| 11 | `11. [staffInvites & salons] BUG-008 reproduction (unlinked barber hijack + salon staffUids escalation)` | **BUG-008 dual-vector exploit proof** | PASSED |
| 12 | `12. [bookings] Negative authorization guards for cross-customer updates, self-escalation, field tampering, and deletes` | Negative booking guards across 8 attack vectors | PASSED |
| 13 | `13. [notifications] BUG-015 reproduction (any salon owner can inject notifications into unrelated users)` | **BUG-015 cross-user notification phishing proof** | PASSED |
| 14 | `14. [bookings] BUG-016 reproduction (barber can modify servicePriceSnapshot & bypass workflow state edges)` | **BUG-016 price tampering & state-skip proof** | PASSED |
