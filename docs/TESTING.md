# Testing Guide

## 1. JVM Unit & Robolectric Tests

Run all Kotlin unit tests and Robolectric tests:

```bash
gradle :app:testDebugUnitTest
```

Test suites included:
- `QueueCalculationEngineTest`: Empty queue, cumulative active + waiting durations (10+20+30+20 = 80m), service overrun (`delayed = true`, non-negative wait), fixed reserved appointment gap-fitting, and barber break shifting.
- `BookingAndSlotValidationTest`: Salon code normalization/format validation, all terminal booking state locks, single-customer-per-barber concurrency guard, duplicate booking prevention, closed salon & paused barber guards, appointment slot past/overlap/break rejection, and RBAC checks.
- `DawrakRobolectricTest`: Bilingual Arabic/English resource verification and end-to-end `DemoDawrakRepository` walk-in -> live recalculation -> start -> complete -> terminal lock lifecycle.
- `ExampleRobolectricTest`: Application string verification (`Dawrak`).

## 2. Local Firestore Security Rules Tests

Requires Firebase CLI Firestore emulator running on `127.0.0.1:8085`:

```bash
firebase emulators:start --only firestore --project demo-no-project
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

Covers:
1. Unauthenticated denial across all collections.
2. Cross-customer PII isolation on `bookings` + anonymous `queueStates` / `appointmentSlots` readability.
3. Exact `salonCodes` lookup vs blocked marketplace listing.
4. Customer anti-self-promotion to `BARBER`.
5. `staffInvites` email verification & spoof prevention.
6. Owner/Barber query parity (`observeSalonBookings`) and Barber-role `available`/`paused` field allowlist.
7. Terminal booking immutability and customer cancellation of `WAITING` tickets.
