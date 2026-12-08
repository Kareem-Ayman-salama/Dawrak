# Dawrak Android — Phase 02 Bug Register

**Repository:** `https://github.com/Kareem-Ayman-salama/Dawrak`  
**Baseline Commit:** `75f096d741ad99570effd6a84dc27c2d416b0049`  
**Validation Branch Target:** `test/phase-02-product-validation`  
**Audit Date:** 2026-12-08  
**Scope:** Full product validation prior to Phase 03 remediation (no production source or security rules were mutated during Phase 02).

---

## Executive Severity Summary

| Severity | Count | Bug IDs |
|---|---|---|
| **Critical** | 4 | `BUG-001`, `BUG-006`, `BUG-007`, `BUG-008` |
| **High** | 9 | `BUG-002`, `BUG-003`, `BUG-004`, `BUG-005`, `BUG-010`, `BUG-011`, `BUG-015`, `BUG-016`, `BUG-017` |
| **Medium** | 5 | `BUG-009`, `BUG-012`, `BUG-013`, `BUG-014`, `BUG-018` |
| **Total** | **18** | `BUG-001` through `BUG-018` |

---

## Detailed Defect Entries

### BUG-001
- **Bug ID:** `BUG-001`
- **Title:** Concurrent overlapping appointments bypass single-key Firestore transaction lock and Demo TOCTOU check
- **Severity:** Critical
- **Affected module:** Appointment Scheduling (`FirestoreDawrakRepository`, `DemoDawrakRepository`, `AppointmentSlotEngine`)
- **Reproduction steps:**
  1. Two customers (or concurrent requests) request appointments with the same barber on `2026-06-20`: Request A books `14:00–14:30` (30 min, `slotKey = barber_bo_gasser_2026-06-20_840`), Request B books `14:15–14:35` (20 min, `slotKey = barber_bo_gasser_2026-06-20_855`).
  2. Both requests run `AppointmentSlotEngine.hasConflict(...)` against the current slot list *before* entering `db.runTransaction` (or `state.update` in Demo).
  3. Both enter `db.runTransaction`, check only `tx.get(slotRef)` for their own exact `slotKey`, find it absent, and commit both bookings and both `appointmentSlots` documents.
- **Expected behavior:** Only one overlapping appointment per barber window may succeed; the second overlapping request must be atomically rejected with `SLOT_CONFLICT`.
- **Actual behavior:** Staggered overlapping intervals produce distinct `slotKey` IDs (`_840` vs `_855`), so Firestore's single-document `tx.get(slotRef)` check succeeds for both and double-books the barber. In `DemoDawrakRepository`, `state.value` is read outside `state.update`, creating a coroutine TOCTOU window.
- **Root cause:** Conflict detection (`hasConflict`) executes outside the atomic write boundary, and the Firestore lock only guards exact start-minute document keys rather than all 15-minute quantum buckets covered by `[startMillis, endMillis)`.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/data/repository/FirestoreDawrakRepository.kt` (L1083–L1140)
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L923–L1008)
  - `app/src/main/java/com/dawrak/app/domain/queue/AppointmentSlotEngine.kt` (L89–L125)
- **Proposed solution:** Lock every fixed-grid quantum (e.g., every 15-minute bucket spanned by `[startMillis, endMillis)`) inside a single Firestore transaction—or move appointment booking into a server-side Cloud Function transaction over a per-barber-per-day lock document—and perform conflict checks strictly inside `state.update` (or a `Mutex`) in `DemoDawrakRepository`.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-001 characterization - staggered overlapping appointments generate distinct slotKeys exposing Firestore single-doc lock gap`).

---

### BUG-002
- **Bug ID:** `BUG-002`
- **Title:** Concurrent duplicate active bookings and missing appointment duplicate guard (plus dual-booking Demo seed)
- **Severity:** High
- **Affected module:** Live Queue & Appointment Booking (`FirestoreDawrakRepository`, `DemoDawrakRepository`)
- **Reproduction steps:**
  1. In Firestore mode, trigger two concurrent `joinLiveQueue` calls for the same `customerId` and `salonId`; both execute the pre-transaction `existingMyBookings` query before either commits, resulting in two active bookings for the same customer at the same salon.
  2. In Demo mode, observe seeded `DEMO_CUSTOMER_UID`: the customer starts with TWO simultaneous active bookings (`bk_demo_15` `WAITING` + `bk_demo_appt_1` `RESERVED`) at `salon_bo_gasser`. Cancelling `bk_demo_15` still blocks re-joining the live queue with `DUPLICATE_ACTIVE_BOOKING` because `bk_demo_appt_1` remains active, whereas `DemoDawrakRepository.bookAppointment` has no duplicate active booking check at all.
- **Expected behavior:** Duplicate active booking enforcement must be atomic across concurrent requests, consistent across live queue and appointment paths, and seeded Demo state must not violate the app's own single-active-booking invariant without explicit UX explanation.
- **Actual behavior:** Concurrent live queue joins race past the pre-transaction query; `DemoDawrakRepository.bookAppointment` ignores active bookings completely; and Demo Mode's initial seed traps a customer who cancels `A-015` from re-joining until `M-004` is also cancelled.
- **Root cause:** Duplicate checks run outside `db.runTransaction` (Firestore) and outside `state.update` (Demo); `bookAppointment` omits the duplicate check entirely; seeded data initializes both `bk_demo_15` and `bk_demo_appt_1` under `DEMO_CUSTOMER_UID`.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/data/repository/FirestoreDawrakRepository.kt` (L890–L921)
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L271–L318, L831–L906, L910–L1009)
- **Proposed solution:** Introduce a deterministic per-customer-per-salon active lock document (`salons/{salonId}/activeCustomerLocks/{customerId}`) verified/written atomically inside booking transactions (or Cloud Functions), align live queue vs scheduled appointment multiplicity rules explicitly, and guard Demo mutations with a `Mutex`.
- **Regression test status:** **Characterized & Verified** — Exercised in `Phase02EndToEndUiRobolectricTest` (Steps 2 & 11 of `customer journey` and `cross-role 14-step`) and `BookingAndSlotValidationTest`.

---

### BUG-003
- **Bug ID:** `BUG-003`
- **Title:** Race condition allows multiple simultaneous `IN_PROGRESS` services on the same barber
- **Severity:** High
- **Affected module:** Booking Lifecycle & Queue Engine (`FirestoreDawrakRepository`, `DemoDawrakRepository`, `QueueCalculationEngine`)
- **Reproduction steps:**
  1. Owner and Barber simultaneously tap **Start Service** on two different `WAITING` bookings (`bk_1` and `bk_2`) assigned to the same barber.
  2. Both `FirestoreDawrakRepository.updateBookingStatus` calls query existing bookings outside a transaction, pass `BookingStateMachine.validateStatusTransition`, and execute non-transactional `.document(booking.id).update(updates)`.
  3. Feed both `IN_PROGRESS` bookings into `QueueCalculationEngine.calculateBarberQueue`.
- **Expected behavior:** At most one booking per barber may ever be `IN_PROGRESS`; the second transition must fail atomically with `BARBER_ALREADY_SERVING`.
- **Actual behavior:** Both bookings transition to `IN_PROGRESS` concurrently. Downstream, `QueueCalculationEngine` calls `.firstOrNull { it.parsedStatus() == BookingStatus.IN_PROGRESS }`, silently ignoring the second active service in ETA and active-chair displays.
- **Root cause:** `updateBookingStatus` performs status validation outside a Firestore transaction (and outside `state.update` in Demo), without locking a barber-level active-chair pointer.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/data/repository/FirestoreDawrakRepository.kt` (L1318–L1355)
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L1073–L1085)
  - `app/src/main/java/com/dawrak/app/domain/queue/QueueCalculationEngine.kt` (L77)
- **Proposed solution:** Wrap status transitions in a Firestore transaction (or Cloud Function) that atomically verifies and updates `queueStates/{barberId}.activeBookingId`, rejecting any `IN_PROGRESS` transition when `activeBookingId` is non-empty.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-003 characterization - QueueCalculationEngine silently ignores second IN_PROGRESS booking on same barber`).

---

### BUG-004
- **Bug ID:** `BUG-004`
- **Title:** Divergent queue wait-time math between `FirestoreDawrakRepository` (linear) and `QueueCalculationEngine` (gap-aware), plus hardcoded 20-minute preview wait
- **Severity:** High
- **Affected module:** Queue Calculation (`FirestoreDawrakRepository`, `DemoDawrakRepository`, `JoinLiveQueueScreen`)
- **Reproduction steps:**
  1. Barber has an active service ending in 15 min, a 45-min `RESERVED` appointment starting in 15 min (`15..60`), and a new customer joins with a 20-min Haircut.
  2. Compare `QueueCalculationEngine.calculateBarberQueue(...)` against `FirestoreDawrakRepository.joinLiveQueue` / `removeTicketFromQueueSummary`.
  3. Separately, open `JoinLiveQueueScreen` and switch between a 10-min Beard Trim and a 45-min Full Service.
- **Expected behavior:** All repository writes and UI previews must use the single authoritative gap-aware `QueueCalculationEngine`, reflecting scheduled appointments, breaks, active elapsed time, and the customer's selected service duration.
- **Actual behavior:** `FirestoreDawrakRepository` uses a naive linear addition (`prevWait + service.durationMinutes`), yielding 20 min wait instead of the gap-aware 60 min (jumping past the reserved appointment). Additionally, `JoinLiveQueueScreen` displays `selectedQueue.estimatedWaitMinutesForNewJoiner`, which is pre-computed with a hardcoded 20-minute duration regardless of selected service.
- **Root cause:** `FirestoreDawrakRepository` duplicates wait-time arithmetic manually inside `joinLiveQueue` and `removeTicketFromQueueSummary` instead of recomputing via `QueueCalculationEngine` (or server-side queue projection), and `BarberQueueState` stores only a single fixed-duration new-joiner estimate.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/data/repository/FirestoreDawrakRepository.kt` (L932–L950, L1441–L1489)
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L505)
  - `app/src/main/java/com/dawrak/app/ui/customer/SalonDetailAndBookingScreens.kt` (L439)
- **Proposed solution:** Centralize queue projection in a single authoritative Cloud Function (or transaction-backed recomputation using `QueueCalculationEngine`) on every booking/barber change, and compute the preview wait time in `JoinLiveQueueScreen` dynamically using the selected service's `durationMinutes`.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-004 characterization - gap-aware engine diverges from Firestore linear joinLiveQueue heuristic`).

---

### BUG-005
- **Bug ID:** `BUG-005`
- **Title:** Waiting times, remaining minutes, and overrun (`delayed`) flags become stale as wall-clock time passes
- **Severity:** High
- **Affected module:** Real-Time Tracking UI & Session ViewModel (`DawrakSessionViewModel`, `LiveQueueTrackingScreen`, `CustomerHomeScreen`)
- **Reproduction steps:**
  1. Start a 20-minute service at `T0`. Stored `BarberQueueState` records `activeRemainingMinutes = 20` and `delayed = false`.
  2. Allow 45 minutes of wall-clock time to elapse with no Firestore/repository writes.
  3. Observe `CustomerHomeScreen` and `LiveQueueTrackingScreen`.
- **Expected behavior:** Remaining chair time, customer ETAs, and the overrun delay warning banner should tick and refresh automatically every 30–60 seconds based on live wall-clock time (`CairoTimeUtils.nowMillis()`).
- **Actual behavior:** Stored `BarberQueueState` remains frozen at its last write values (`activeRemainingMinutes > 0`, `delayed = false`). Furthermore, `CustomerHomeScreen` displays `booking.estimatedStartMillis` directly from the `Booking` document, which is never refreshed when upstream tickets complete or cancel.
- **Root cause:** No periodic ticker (`Flow` / `LaunchedEffect` 30s loop) recomputes live elapsed deltas against `activeStartedAtMillis` in the ViewModel or tracking composables, and `CustomerHomeScreen` reads the static `Booking.estimatedStartMillis` field instead of `BarberQueueState.tickets`.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/ui/viewmodel/DawrakSessionViewModel.kt` (L1–L350 — no periodic clock ticker)
  - `app/src/main/java/com/dawrak/app/ui/customer/CustomerHomeScreen.kt` (L348)
  - `app/src/main/java/com/dawrak/app/ui/customer/LiveQueueTrackingScreen.kt` (L78–L90)
- **Proposed solution:** Emit a 30-second clock tick in `DawrakSessionViewModel` to derive live elapsed remaining time and overrun (`delayed`) locally from `activeStartedAtMillis` + `activeDurationMinutes`, and bind `CustomerHomeScreen`'s expected start time to the live `BarberQueueState.tickets` entry.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-005 characterization - stored BarberQueueState becomes stale as wall-clock advances without repository writes`).

---

### BUG-006
- **Bug ID:** `BUG-006`
- **Title:** Any authenticated user can overwrite, pause, or wipe any salon's `queueStates/{barberId}`
- **Severity:** Critical
- **Affected module:** Firestore Security Rules (`firestore.rules`)
- **Reproduction steps:**
  1. Authenticate as an unrelated customer `evil_uid` who is neither owner nor staff of `salon_1`.
  2. Call `setDoc(doc(db, 'salons/salon_1/queueStates/barber_1'), { salonId: 'salon_1', barberId: 'barber_1', waitingCount: 0, paused: true, tickets: [] })`.
- **Expected behavior:** Only authorized salon staff (or trusted backend Cloud Functions) should be permitted to overwrite `queueStates`; unaffiliated users must receive `PERMISSION_DENIED`.
- **Actual behavior:** Firestore Rules allow the write unconditionally because the rule checks only `isSignedIn() && request.resource.data.salonId == salonId`.
- **Root cause:** Client-side queue summary updates by customers during `joinLiveQueue`/`cancel` led to an overly permissive `allow create, update` rule on `queueStates`.
- **Source file & line references:**
  - `firestore.rules` (L172–L176)
- **Proposed solution:** Restrict `salons/{salonId}/queueStates/{barberId}` client writes to `allow write: if false` and compute/write queue projections exclusively from Firebase Cloud Functions triggered by booking/barber mutations (or at minimum restrict client writes to salon staff with strict field validation).
- **Regression test status:** **Empirically Reproduced & Passing in Firestore Emulator** — `firestore.test.js` Test 8 (`8. [queueStates] Negative guards + BUG-006 reproduction (unaffiliated user can overwrite queueStates)`).

---

### BUG-007
- **Bug ID:** `BUG-007`
- **Title:** Any authenticated user can cancel another customer's `appointmentSlots` or stuff fake slots (Calendar DoS)
- **Severity:** Critical
- **Affected module:** Firestore Security Rules (`firestore.rules`)
- **Reproduction steps:**
  1. Customer Alice reserves `salons/salon_1/appointmentSlots/slot_alice_1000` (`active: true`).
  2. Unrelated authenticated user Bob updates `slot_alice_1000` to `{ active: false }` — **succeeds**.
  3. Bob creates arbitrary `slot_dos_1100` (`active: true`) with a fabricated `bookingId` — **succeeds**.
- **Expected behavior:** Only the booking owner (verified against `bookings/{bookingId}.customerId == uid()`) or salon staff should deactivate a slot, and slot creation must require an authentic matching booking.
- **Actual behavior:** `appointmentSlots` allows any signed-in user to create any `active == true` slot and update any slot to `active == false` without checking ownership or booking existence.
- **Root cause:** `appointmentSlots` documents do not store `customerId` and the rules omit cross-document verification against `bookings/{bookingId}`.
- **Source file & line references:**
  - `firestore.rules` (L178–L191)
- **Proposed solution:** Move `appointmentSlots` writes behind a server-side Cloud Function transaction (setting `allow write: if false` for clients), or embed `customerId` (immutable) and enforce `resource.data.customerId == uid() || isSalonStaff(salonId)` plus `getAfter(/databases/$(database)/documents/bookings/$(bookingId))` verification.
- **Regression test status:** **Empirically Reproduced & Passing in Firestore Emulator** — `firestore.test.js` Test 9 (`9. [appointmentSlots] Negative guards + BUG-007 reproduction (unauthorized slot cancellation & calendar stuffing)`).

---

### BUG-008
- **Bug ID:** `BUG-008`
- **Title:** Staff invite & salon authorization bypass enables unlinked barber hijack and full `staffUids` takeover
- **Severity:** Critical
- **Affected module:** Firestore Security Rules (`firestore.rules`)
- **Reproduction steps:**
  1. **Vector A (Unlinked Barber Hijack):** An uninvited attacker updates `salons/salon_1/barbers/barber_unlinked` (`staffUid == ''`) to set `staffUid = attacker_uid`, without possessing any invite code — **succeeds**.
  2. **Vector B (`staffUids` Escalation):** An attacker who obtains any invite code string for `salon_1` (even targeting another email or already redeemed) updates `salons/salon_1` to set `staffUids = [attacker_uid]` (wiping existing staff) via `pendingInviteCode` — **succeeds**, and then promotes their own `users/{attacker_uid}` profile to `role = 'BARBER'`.
- **Expected behavior:** Only an invite's verified `targetEmail` recipient redeeming an unredeemed invite may be appended to `staffUids` and linked to the specific `invite.barberId`, without removing existing staff.
- **Actual behavior:** `barbers` update rule (L158–L162) never checks an invite document; `salons` update rule (L138–L143) only checks `exists(staffInvites/{code})` and `invite.salonId == salonId`, never validating `redeemedByUid == uid()`, `targetEmail`, or subset preservation of `staffUids`.
- **Source file & line references:**
  - `firestore.rules` (L138–L143, L158–L162)
- **Proposed solution:** Implement staff invite redemption exclusively via a callable Cloud Function using Firebase Admin SDK, and remove client-side self-addition rules from `salons`, `barbers`, and `users` role elevation.
- **Regression test status:** **Empirically Reproduced & Passing in Firestore Emulator** — `firestore.test.js` Test 11 (`11. [staffInvites & salons] BUG-008 reproduction (unlinked barber hijack + salon staffUids escalation)`).

---

### BUG-009
- **Bug ID:** `BUG-009`
- **Title:** Demo Mode repository state is strictly in-memory and resets on process restart
- **Severity:** Medium
- **Affected module:** Demo Mode Architecture (`DawrakApp`, `DemoDawrakRepository`)
- **Reproduction steps:**
  1. Enter Demo Mode, toggle salon closed, cancel `A-015`, add a new barber and service.
  2. Force-close and relaunch the app (or instantiate a fresh `DemoDawrakRepository()`).
- **Expected behavior:** Either clearly communicate to users that Demo Mode resets on app restart, or serialize Demo state locally if cross-restart Demo persistence is desired.
- **Actual behavior:** `PreferencesManager` persists `demoModeEnabled`, `demoRole`, `language`, and `darkTheme`, while `DawrakApp` calls `remember { DemoDawrakRepository() }`, discarding all queue, salon, booking, barber, and service changes on process death.
- **Root cause:** `DemoDawrakRepository` stores state solely in an in-memory `MutableStateFlow<DemoState>` with no local backing store.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/navigation/DawrakApp.kt` (L156)
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L49–L64)
- **Proposed solution:** Keep Demo Mode intentionally ephemeral for clean repeatable demonstrations, add an explicit "Reset Demo Data" control + subtle subtitle note in the Demo banner, or optionally persist JSON snapshots to DataStore if multi-session Demo continuity is requested in Phase 03.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-009 characterization - DemoDawrakRepository loses mutations across process restart while PreferencesManager persists`).

---

### BUG-010
- **Bug ID:** `BUG-010`
- **Title:** Production Firebase integration, Google Sign-In, and composite indexes are unconfigured and unverified
- **Severity:** High (Operational Blocker for Production)
- **Affected module:** Firebase Configuration & Live Auth/Sync (`FirebaseRuntimeGate`, `GoogleAuthHelper`, `FirestoreDawrakRepository`, `firestore_config.xml`)
- **Reproduction steps:**
  1. Inspect `app/` for `google-services.json` (absent) and `app/src/main/res/values/firestore_config.xml` (`firestore_database_id` is empty).
  2. Launch the app and tap **Sign in with Google**.
- **Expected behavior:** In a production build, Firebase is provisioned with valid `google-services.json`, configured `firestore_database_id`, deployed composite indexes, and verified end-to-end Google Sign-In + multi-device real-time sync.
- **Actual behavior:** `FirebaseRuntimeGate.isLiveFirebaseConfigured(context)` safely evaluates to `false`, blocking live Google Sign-In with a user-friendly notice. Live Firestore queries, composite indexes (`firestore.indexes.json`), Credential Manager Google Sign-In, and cross-device sync have not been exercised against a live Firebase project.
- **Root cause:** Phase 01 intentionally kept the repository credential-free; Phase 02 explicitly forbids enabling production Firebase or deploying rules prior to remediation.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/data/firebase/FirebaseRuntimeGate.kt` (L1–L70)
  - `app/src/main/res/values/firestore_config.xml` (L1–L10)
  - `app/src/main/java/com/dawrak/app/data/firebase/GoogleAuthHelper.kt` (L1–L90)
  - `firestore.indexes.json`
- **Proposed solution:** After fixing Critical/High security and concurrency defects (`BUG-001`–`BUG-008`, `BUG-015`, `BUG-016`), provision a staging Firebase project in Phase 03, verify Google Sign-In with SHA-1/SHA-256 fingerprints, deploy hardened rules + composite indexes, and run a two-device live sync smoke test.
- **Regression test status:** **Verified Gate Behavior** — `DawrakDemoFlowRobolectricTest` confirms credential-free cold start & graceful fallback; live Firebase verification remains **Pending Phase 03**.

---

### BUG-011
- **Bug ID:** `BUG-011`
- **Title:** Seeded Demo customer ticket `A-015` initializes `estimatedStartMillis = 0L`, rendering `02:00 AM` / `02:00 ص` on Home screen
- **Severity:** High
- **Affected module:** Demo Seed Data & Customer Home (`DemoDawrakRepository`, `CustomerHomeScreen`)
- **Reproduction steps:**
  1. Launch app, enter Demo Mode (Customer role).
  2. Inspect the active ticket card (`A-015`) on `CustomerHomeScreen` (`Expected start time`).
- **Expected behavior:** Expected start time should display the live computed estimated start timestamp (e.g., `now + ~20 min`).
- **Actual behavior:** `bk_demo_15` leaves `estimatedStartMillis` at its default `0L`. `CustomerHomeScreen` formats `0L` in `Africa/Cairo` (UTC+2), rendering `02:00 AM` / `02:00 ص` regardless of current time.
- **Root cause:** Seed data omits `estimatedStartMillis` on `bk_demo_15` and `CustomerHomeScreen` formats `booking.estimatedStartMillis` directly without falling back to `queueState.tickets` or `scheduledStartMillis`.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L271–L292)
  - `app/src/main/java/com/dawrak/app/ui/customer/CustomerHomeScreen.kt` (L348)
- **Proposed solution:** Populate `estimatedStartMillis` on seeded Demo bookings from `computeSalonQueueStates` during initialization, and bind `CustomerHomeScreen` to live `BarberQueueState.tickets` with a safe `> 0L` guard.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-011 characterization - seeded customer ticket A-015 has estimatedStartMillis equal to epoch 0`).

---

### BUG-012
- **Bug ID:** `BUG-012`
- **Title:** Barber–service eligibility (`assignedServiceIds` / `eligibleBarberIds`) is ignored in UI and repositories
- **Severity:** Medium
- **Affected module:** Booking UI & Repositories (`SalonDetailAndBookingScreens`, `OwnerAppointmentsAndManagementScreens`, `DemoDawrakRepository`, `FirestoreDawrakRepository`)
- **Reproduction steps:**
  1. Inspect seeded Demo barber `barber_mohamed` (`assignedServiceIds` does not include `svc_full`, and `svc_full.eligibleBarberIds` excludes `barber_mohamed`).
  2. Select Mohamed and `svc_full` ("Full Service") in Live Queue or Appointment Booking, or call `joinLiveQueue`.
- **Expected behavior:** Services incompatible with the selected barber should be filtered out (or disabled) in the UI and rejected by the repository.
- **Actual behavior:** All active services are selectable for every barber, and both `DemoDawrakRepository` and `FirestoreDawrakRepository` accept the booking without checking eligibility.
- **Root cause:** Eligibility fields exist on `Barber` and `BarberService` data models but are never checked during UI rendering or repository validation.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/ui/customer/SalonDetailAndBookingScreens.kt` (L424, L640)
  - `app/src/main/java/com/dawrak/app/ui/owner/OwnerAppointmentsAndManagementScreens.kt` (L347)
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L831–L906)
  - `app/src/main/java/com/dawrak/app/data/repository/FirestoreDawrakRepository.kt` (L880–L950)
- **Proposed solution:** Filter selectable services by barber eligibility (`barber.assignedServiceIds.isEmpty() || service.id in barber.assignedServiceIds`) in all booking UIs and validate the same invariant in the repository/Cloud Function.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-012 characterization - barber-service eligibility is not enforced in DemoDawrakRepository joinLiveQueue`).

---

### BUG-013
- **Bug ID:** `BUG-013`
- **Title:** `AppointmentSlotEngine.hasConflict` does not enforce working hours, working days, or salon/barber active flags
- **Severity:** Medium
- **Affected module:** Appointment Domain Engine (`AppointmentSlotEngine`, `DemoDawrakRepository`, `FirestoreDawrakRepository`)
- **Reproduction steps:**
  1. Call `AppointmentSlotEngine.hasConflict(...)` directly with a 03:00 AM timestamp for a salon open `10:00–23:00` (or on a non-working weekday).
- **Expected behavior:** Conflict validation should reject timestamps outside `[openHour, closeHour]`, outside `salon.workingDays`, or overlapping barber breaks—not merely rely on UI slot list filtering.
- **Actual behavior:** `hasConflict` only checks overlap against `existingActiveSlots` and returns `false` for 03:00 AM, allowing out-of-hours bookings if invoked outside `generateAvailableSlots`.
- **Root cause:** Working-hours and working-day validation lives exclusively inside `generateAvailableSlots` rather than a shared validation helper called by `bookAppointment`.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/domain/queue/AppointmentSlotEngine.kt` (L97–L125)
- **Proposed solution:** Add a `validateSlotWindow(salon, barber, dateKey, startMillis, durationMinutes, existingSlots)` function enforcing working days, working hours, breaks, active/open flags, and overlap, and invoke it in both repositories / Cloud Functions.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-013 characterization - AppointmentSlotEngine hasConflict ignores working hours when called directly`).

---

### BUG-014
- **Bug ID:** `BUG-014`
- **Title:** `DemoDawrakRepository.redeemStaffInvite` ignores `targetEmail` validation and never links `barber.staffUid`
- **Severity:** Medium
- **Affected module:** Staff Invite Redemption (`DemoDawrakRepository`)
- **Reproduction steps:**
  1. Owner creates an invite targeting `authorized@dawrak.app` for barber `barber_x`.
  2. Call `DemoDawrakRepository.redeemStaffInvite(code, uid = "wrong_uid", email = "other@dawrak.app", displayName = "Wrong")`.
- **Expected behavior:** Redemption must reject mismatched emails (`EMAIL_MISMATCH`) and, on valid redemption, populate `barber.staffUid = uid` and append `uid` to `salon.staffUids`.
- **Actual behavior:** Redemption succeeds for a mismatched email, marks the invite redeemed, updates `salon.staffUids`, but leaves `barber.staffUid == ""`.
- **Root cause:** `DemoDawrakRepository.redeemStaffInvite` omits the case-insensitive `targetEmail` check and does not update the `barbersBySalon` entry.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/data/repository/DemoDawrakRepository.kt` (L518–L552)
- **Proposed solution:** Enforce `invite.targetEmail.isBlank() || invite.targetEmail.equals(email.trim(), ignoreCase = true)` and update the matching `Barber` in `barbersBySalon` with `staffUid = uid`.
- **Regression test status:** **Characterized & Passing** — `Phase02BugRegressionAndEdgeCaseTest` (`BUG-014 characterization - DemoDawrakRepository redeemStaffInvite ignores targetEmail and leaves barber staffUid unlinked`).

---

### BUG-015
- **Bug ID:** `BUG-015`
- **Title:** Cross-user notification injection / phishing vector via any attacker-owned salon
- **Severity:** High (Security)
- **Affected module:** Firestore Security Rules (`firestore.rules`)
- **Reproduction steps:**
  1. Attacker registers their own legitimate salon (`salon_evil`, `ownerId = attacker_uid`).
  2. Attacker writes a notification document into any arbitrary victim's subcollection `users/{victimUid}/notifications/{id}` with `salonId: 'salon_evil'` and deceptive phishing `titleAr`/`bodyEn`.
- **Expected behavior:** Only staff of a salon where the victim has an active booking/relationship—or ideally exclusively server-side Cloud Functions—may create notifications in `users/{victimUid}/notifications`.
- **Actual behavior:** Write succeeds because `firestore.rules` L69–L74 only checks `isSalonStaff(request.resource.data.salonId)`, with no check that `victimUid` has any relationship to `salon_evil`.
- **Root cause:** Client-initiated notification writes lack relationship verification between `userId` and `salonId`.
- **Source file & line references:**
  - `firestore.rules` (L69–L74)
- **Proposed solution:** Set `allow create: if false` on `users/{userId}/notifications` for clients and dispatch all notifications from Firebase Cloud Functions (paired with FCM push delivery) triggered by booking state transitions.
- **Regression test status:** **Empirically Reproduced & Passing in Firestore Emulator** — `firestore.test.js` Test 13 (`13. [notifications] BUG-015 reproduction (any salon owner can inject notifications into unrelated users)`).

---

### BUG-016
- **Bug ID:** `BUG-016`
- **Title:** Over-broad salon staff booking updates allow price/duration tampering and state-machine bypass
- **Severity:** High (Security)
- **Affected module:** Firestore Security Rules (`firestore.rules`)
- **Reproduction steps:**
  1. Authenticate as a salon barber (`barber_uid` in `salonStaffUids`).
  2. Update a `WAITING` booking to set `servicePriceSnapshot = 99999`, `serviceDurationSnapshot = 1`, and jump `status` directly from `WAITING` to `COMPLETED` (skipping `IN_PROGRESS`), even on a booking assigned to a different barber.
- **Expected behavior:** Snapshot fields (`servicePriceSnapshot`, `serviceDurationSnapshot`, `customerDisplayName`, `customerId`, `salonId`, `type`) must be immutable after creation, and status transitions must adhere to `BookingStateMachine` edges.
- **Actual behavior:** `firestore.rules` L224–L228 permits any `isSalonStaff` member to modify any field other than `id`/`salonId`/`customerId` as long as the previous status was non-terminal.
- **Root cause:** Staff booking update rule omits `affectedKeys().hasOnly(...)` immutability constraints and status transition matrix enforcement.
- **Source file & line references:**
  - `firestore.rules` (L224–L228)
- **Proposed solution:** Lock immutable snapshot fields via `affectedKeys().hasOnly(['status', 'startedAtMillis', 'completedAtMillis', 'cancelledAtMillis', 'updatedAtMillis', 'notes'])` and enforce valid state transitions in rules and/or Cloud Functions.
- **Regression test status:** **Empirically Reproduced & Passing in Firestore Emulator** — `firestore.test.js` Test 14 (`14. [bookings] BUG-016 reproduction (barber can modify servicePriceSnapshot & bypass workflow state edges)`).

---

### BUG-017
- **Bug ID:** `BUG-017`
- **Title:** Material 3 `AlertDialog` forms containing `OutlinedTextField` / `LazyRow` fail Compose idling convergence (>130,000 layout attempts in 60s)
- **Severity:** High (UI Stability / Testability)
- **Affected module:** Owner & Barber Modal Dialogs (`AddWalkInDialog`, `ManualAppointmentDialog`, `AddBarberDialog`, `SaveServiceDialog`)
- **Reproduction steps:**
  1. In Compose Robolectric (`SDK 36`), tap `queue_add_walkin_button`, `barber_add_walkin_button`, `mgmt_add_barber_button`, or `mgmt_add_service_button`.
  2. Wait for Compose idle (`composeRule.waitForIdle()`).
- **Expected behavior:** Dialog opens cleanly and settles to idle in <1 second without infinite measure/recomposition loops.
- **Actual behavior:** Compose fails with `androidx.test.espresso.AppNotIdleException: Compose did not get idle after 132064..140361 attempts in 60 SECONDS. Please check your measure/layout lambdas, they may be causing an infinite composition loop.` By contrast, `ConfirmActionDialog` (no `OutlinedTextField`/`LazyRow`) settles immediately.
- **Root cause:** Embedding unbounded `LazyRow` and `Modifier.fillMaxWidth()` `OutlinedTextField` components inside Material 3 `AlertDialog` (which measures intrinsic dialog bounds) causes continuous measure/invalidation cycles under Compose M3 / Robolectric SDK 36.
- **Source file & line references:**
  - `app/src/main/java/com/dawrak/app/ui/owner/OwnerQueueAndWalkInScreen.kt` (L402–L473 — `AddWalkInDialog`)
  - `app/src/main/java/com/dawrak/app/ui/owner/OwnerAppointmentsAndManagementScreens.kt` (L325–L395 `ManualAppointmentDialog`, L758–L798 `AddBarberDialog`, L801–L871 `SaveServiceDialog`)
- **Proposed solution:** Replace `AlertDialog` forms with `ModalBottomSheet` or a custom `Dialog(properties = DialogProperties(usePlatformDefaultWidth = false))` hosting a fixed-width `Surface` (`fillMaxWidth(0.92f)`) and replace `LazyRow` inside dialogs with `FlowRow` or `Row(horizontalScroll(...))`.
- **Regression test status:** **Observed & Documented** — Triggered during `Phase02EndToEndUiRobolectricTest`; UI trigger buttons asserted enabled while underlying repository mutations (`addWalkIn`, `addBarber`, `saveService`, `bookAppointment`) are verified end-to-end in `cross-role 14-step`.

---

### BUG-018
- **Bug ID:** `BUG-018`
- **Title:** Bundled UI/Asset/KPI Polish Defects: Hero drawable upscaling OOM risk, duplicate invite card, service edit bugs, KPI inflation, terminal message mismatch, hardcoded strings
- **Severity:** Medium
- **Affected module:** Resources, Owner Dashboard/Management, Live Tracking, Barber Mode, i18n
- **Reproduction steps:**
  1. **Asset OOM Risk:** Run Compose UI test with `qualifiers = "w412dp-h915dp-xxhdpi"` loading Welcome Screen (`img_dawrak_hero.jpg`).
  2. **Duplicate Invite Card:** In Owner Management -> Staff tab, create a new barber invite; observe the invite appears twice (`latestInvite` + `staffInvites`).
  3. **SaveServiceDialog Edit Bugs:** Tap an existing inactive service to edit; observe dialog title says `"Add New Service"` and saving unconditionally resets `active = true`.
  4. **Owner Dashboard KPI Inflation:** Inspect `OwnerDashboardScreen` KPI cards; `Today's Bookings` counts bookings from all dates, `Est. Wait` averages paused/offline barbers as 0, and `Est. Revenue` includes `WAITING` while excluding `RESERVED`.
  5. **Live Tracking Terminal Message:** Cancel a booking while on `LiveQueueTrackingScreen`; observe hero message switches to `"No one ahead of you"` on a `CANCELLED` booking.
  6. **Barber Mode Fallback:** Open `BarberModeScreen` with an unlinked/blank `linkedBarberId`; observe it silently falls back to `detail.barbers.firstOrNull()`.
  7. **Hardcoded Non-Localized Strings:** Inspect English mode fallbacks and walk-in duration suffix.
- **Expected behavior:** Hero artwork is stored in `res/drawable-nodpi/` to prevent density upscaling; invite cards are deduplicated; edit service preserves `active` state and shows an edit title; KPIs strictly filter by today's `dateKey` and active barbers; cancelled/completed tickets show terminal status copy; unlinked barbers see an explicit unlinked state; all strings use `strings.xml`.
- **Actual behavior:** `img_dawrak_hero.jpg` in `res/drawable/` (default `mdpi`) upscales 9x on `xxhdpi` / 16x on `xxxhdpi` causing `java.lang.OutOfMemoryError: Java heap space` on Robolectric `xxhdpi`; all 6 UI/KPI/i18n defects above reproduce deterministically on inspection and execution.
- **Root cause:** Missing `drawable-nodpi` qualifier and minor UI state / string-resource omissions across screens.
- **Source file & line references:**
  - `app/src/main/res/drawable/img_dawrak_hero.jpg` (should move to `res/drawable-nodpi/` or be downsized WebP)
  - `app/src/main/java/com/dawrak/app/ui/owner/OwnerAppointmentsAndManagementScreens.kt` (L503–L507 & L540–L544 duplicate invite; L814 & L859 `SaveServiceDialog`)
  - `app/src/main/java/com/dawrak/app/ui/owner/OwnerDashboardScreen.kt` (L70–L77 KPI calculations)
  - `app/src/main/java/com/dawrak/app/ui/customer/LiveQueueTrackingScreen.kt` (L92–L97 terminal headline)
  - `app/src/main/java/com/dawrak/app/ui/barber/BarberModeScreen.kt` (L76 fallback to first barber)
  - Hardcoded strings: `CustomerHomeScreen.kt` L97 (`"عميل دورك"`), `MyBookingsAndNotificationsScreens.kt` L385 (`"Dawrak User"`), `OwnerQueueAndWalkInScreen.kt` L440 (`"${s.durationMinutes}m"`), `DemoDawrakRepository.kt` L1037 & `FirestoreDawrakRepository.kt` L172 (`"عميل صالون"`).
- **Proposed solution:** Move `img_dawrak_hero.jpg` to `res/drawable-nodpi/` (and compress to WebP <= 200KB), deduplicate `staffInvites` against `latestInvite`, fix `SaveServiceDialog` title and `active = existing?.active ?: true`, filter Dashboard KPIs by `CairoTimeUtils.todayDateKey()`, handle terminal states in `LiveQueueTrackingScreen`, show an explicit unlinked-barber notice in `BarberModeScreen`, and migrate all hardcoded strings into `values-ar`/`values-en` `strings.xml`.
- **Regression test status:** **Observed & Documented** — OOM observed under `xxhdpi` qualifier during Phase 02 Robolectric testing; remaining items verified via full source code audit and UI test inspection.
