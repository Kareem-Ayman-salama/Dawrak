# Dawrak Android — Phase 02 Security Audit

**Repository:** `https://github.com/Kareem-Ayman-salama/Dawrak`  
**Baseline Commit:** `75f096d741ad99570effd6a84dc27c2d416b0049`  
**Audit Scope:** `firestore.rules`, `FirestoreDawrakRepository.kt`, `FirebaseRuntimeGate.kt`, `GoogleAuthHelper.kt`, `AndroidManifest.xml`, and local Firestore Rules Emulator (`firestore.test.js`).  
**Audit Date:** 2026-12-08  
**Deployment Status:** **NOT DEPLOYED.** Production Firebase remains intentionally disabled and rules were evaluated strictly against the local Firebase Firestore Emulator (`--project demo-no-project`).

---

## 1. Security Posture Executive Verdict

**VERDICT: NOT PRODUCTION-READY (FAIL — 3 CRITICAL, 2 HIGH EXPLOITABLE RULE FLAWS)**

While Dawrak establishes several solid foundational security controls—including strict unauthenticated deny-all, private `salonCodes` anti-scraping (`allow list: if false`), customer booking PII isolation, and terminal booking locking—**five concrete, empirically reproduced authorization vulnerabilities** exist in `firestore.rules` today. All five were reproduced deterministically against the local Firestore Emulator in `firestore.test.js` (Tests 8, 9, 11, 13, 14).

Because every exploit can be executed by **any ordinary signed-in Google user**, **Dawrak MUST NOT enable production Firebase or deploy the current `firestore.rules`** until Phase 03 remediation is completed.

---

## 2. Verified Positive Controls (Working Correctly)

Verified via `firestore.test.js` Tests 1–7, 10, and 12:
1. **Unauthenticated Deny-All (Test 1):** Unauthenticated callers cannot read or write any collection (`users`, `salons`, `salonCodes`, `bookings`, `staffInvites`).
2. **Customer PII Isolation (Test 2):** Customer Bob cannot `get` Alice's booking or `list` the `bookings` collection without a `customerId == uid()` filter.
3. **Private Salon Code Anti-Scraping (Test 3):** `salonCodes` permits single-document `get` by code (e.g., `BG2026`), while `list` is blocked (`allow list: if false`), preventing directory scraping.
4. **Customer Self-Promotion Guard on `users` (Test 4):** Without first exploiting `BUG-008`, a customer cannot directly mutate `users/{uid}.role` to `BARBER`.
5. **Invite Document Email & Replay Protection (Tests 5 & 10):** On `staffInvites/{code}` itself, creation is restricted to salon owners, `list` is blocked for non-owners, redemption requires `email_verified == true` and `targetEmail` match, and already-redeemed invites cannot be replayed.
6. **Customer Booking Update Guardrails (Tests 7 & 12):** Customers cannot cancel another customer's booking, cannot transition their own booking to `IN_PROGRESS`/`COMPLETED`, cannot mutate `servicePriceSnapshot`/`barberId`/`salonId`, cannot mutate terminal (`COMPLETED`/`CANCELLED`) bookings, and cannot delete bookings.
7. **Credential-Free Client Safety (`FirebaseRuntimeGate.kt`):** App fails closed into Demo Mode when `google-services.json` or `firestore_database_id` is missing; zero hardcoded API keys, service account JSONs, or private secrets exist in source code.

---

## 3. Confirmed Security Vulnerabilities (Empirically Reproduced)

| ID | Severity | Collection / Path | Rule Lines | Exploit Summary | Emulator Proof |
|---|---|---|---|---|---|
| **`BUG-006`** | **Critical** | `salons/{salonId}/queueStates/{barberId}` | `firestore.rules` L172–L176 | Any authenticated user can overwrite, pause, or wipe any salon's live queue summary and tickets array. | `firestore.test.js` Test 8 |
| **`BUG-007`** | **Critical** | `salons/{salonId}/appointmentSlots/{slotKey}` | `firestore.rules` L178–L191 | Any authenticated user can cancel (`active = false`) any customer's confirmed appointment slot AND stuff unlimited fake active slots (Calendar DoS). | `firestore.test.js` Test 9 |
| **`BUG-008`** | **Critical** | `salons/{salonId}` & `salons/{salonId}/barbers/{barberId}` | `firestore.rules` L138–L143, L158–L162 | **(A)** Any authenticated user can hijack any unlinked barber (`staffUid == ''`) without an invite code. **(B)** Any user knowing any invite code for `salonId` (even for another email or already redeemed) can overwrite `salons/{salonId}.staffUids` to include themselves (and evict legitimate barbers), then elevate their own `users/{uid}.role` to `BARBER`. | `firestore.test.js` Test 11 |
| **`BUG-015`** | **High** | `users/{userId}/notifications/{notifId}` | `firestore.rules` L69–L74 | Any user who creates their own free salon (`salon_evil`) satisfies `isSalonStaff('salon_evil')` and can write arbitrary phishing/spam notifications into ANY other user's notification feed (`users/{victimUid}/notifications`). | `firestore.test.js` Test 13 |
| **`BUG-016`** | **High** | `bookings/{bookingId}` | `firestore.rules` L224–L228 | Any salon staff member can tamper with `servicePriceSnapshot`, `serviceDurationSnapshot`, and `customerDisplayName`, skip `BookingStateMachine` edges (`WAITING -> COMPLETED`), and mutate bookings belonging to other barbers in the same salon. | `firestore.test.js` Test 14 |

---

## 4. Client & Authentication Security Review

### 4.1 `GoogleAuthHelper.kt` & `FirebaseRuntimeGate.kt`
- Uses Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) — compliant with modern Google Identity Services and prohibits unprovisioned anonymous authentication (`signInAnonymously()` is absent).
- **Finding:** `FirebaseRuntimeGate.isLiveFirebaseConfigured(context)` checks Firebase resource strings and `firestore_database_id`. In Phase 03, when live Firebase is provisioned, verify that `request.auth.token.email_verified == true` is consistently enforced across all privileged operations and that debug/release SHA-1 & SHA-256 certificates are registered in Firebase Console.

### 4.2 `FirestoreDawrakRepository.kt` (Client-Trust Anti-Pattern)
- Currently relies on the untrusted mobile client to perform multi-document workflows:
  1. Checking active bookings & slot overlaps *outside* transactions (`BUG-001`, `BUG-002`, `BUG-003`).
  2. Manually rewriting shared `queueStates/{barberId}` (`BUG-006`) and `appointmentSlots/{slotKey}` (`BUG-007`).
  3. Directly mutating `salons/{salonId}.staffUids` and `barbers/{barberId}.staffUid` during invite redemption (`BUG-008`).
  4. Writing directly to another user's `users/{targetUid}/notifications` (`BUG-015`).
- **Architectural Root Cause:** Attempting to support complex multi-tenant mutations directly from mobile clients forces `firestore.rules` to widen write permissions beyond least privilege.

### 4.3 `AndroidManifest.xml` & Play Policy Permissions
- Permissions declared: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `POST_NOTIFICATIONS`.
- No prohibited broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`); photo picking uses Android Photo Picker (`PickVisualMedia`).
- `FileProvider` (`res/xml/file_paths.xml`) is scoped to cache directory for QR bitmap sharing (`exported="false"`, `grantUriPermissions="true"`).
- **Clean:** No dynamic code loading, no cleartext traffic override, no exported unprotected components.

---

## 5. Recommended Phase 03 Security Hardening Blueprint

### Priority 1 (P0 — Mandatory Before Any Live Firebase Deployment)
Move all multi-document and cross-user mutations into **Firebase Cloud Functions (v2 HTTPS Callable / Firestore Triggers)** using the Admin SDK, and lock client rules to strict read-only / narrow self-writes:

1. **`queueStates/{barberId}` (`BUG-006`, `BUG-004`):**
   - Set `allow write: if false;` for clients.
   - Recompute and write `queueStates/{barberId}` exclusively inside a server-side Cloud Function using the single authoritative gap-aware queue algorithm whenever `bookings` or `barbers` change.
2. **`appointmentSlots/{slotKey}` (`BUG-007`, `BUG-001`):**
   - Set `allow write: if false;` for clients.
   - Implement `bookAppointment` and `cancelBooking` callable Cloud Functions using atomic transactions over all 15-minute quantum slot documents (or a per-barber-per-day lock document).
3. **`staffInvites`, `salons.staffUids`, `barbers.staffUid`, `users.role` (`BUG-008`, `BUG-014`):**
   - Remove client-side invite redemption writes to `salons`, `barbers`, and `users.role`.
   - Implement `redeemStaffInvite` callable Cloud Function that verifies `context.auth.token.email_verified == true`, exact `targetEmail` match (case-insensitive), `redeemed == false`, and atomically updates `staffInvites/{code}`, `salons/{salonId}.staffUids` (`arrayUnion`), `barbers/{barberId}.staffUid`, and `users/{uid}.role = 'BARBER'`.
4. **`users/{userId}/notifications` (`BUG-015`):**
   - Set `allow create: if false;` for clients (keep `allow read, update` restricted to owner marking `read = true` only).
   - Generate notifications exclusively from server-side Cloud Functions triggered by booking lifecycle events.
5. **`bookings/{bookingId}` (`BUG-016`, `BUG-002`, `BUG-003`):**
   - Lock immutable snapshot fields (`id`, `salonId`, `customerId`, `barberId`, `serviceId`, `servicePriceSnapshot`, `serviceDurationSnapshot`, `customerDisplayName`, `type`, `dateKey`, `ticketNumber`, `queueOrder`) on all updates.
   - Enforce allowed status transition edges in rules and validate single active `IN_PROGRESS` per barber + single active booking per customer atomically inside Cloud Function transactions.

### Priority 2 (P1 — Pre-Production Operational Controls)
- Enable **Firebase App Check** (Play Integrity in release, Debug provider in local dev) to prevent scripted abuse against callable functions and `salonCodes` lookups.
- Deploy `firestore.indexes.json` and run an automated staging test suite verifying every composite query in `FirestoreDawrakRepository.kt` returns zero `FAILED_PRECONDITION` index errors.
- Expand `firestore.test.js` after Phase 03 rules hardening so every current exploit reproduction test (`BUG-006`, `BUG-007`, `BUG-008`, `BUG-015`, `BUG-016`) is inverted to assert `assertFails(...)` (`PERMISSION_DENIED`).
