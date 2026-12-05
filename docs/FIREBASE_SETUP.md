# Firebase Setup & Security Rules

## Provisioned Configuration

- **Android Application ID**: `com.aistudio.dawrak.egk9q2`
- **Firestore Database**: Dedicated named database configured via `R.string.firestore_database_id` (generated from `app/google-services.json` and `app/src/main/res/values/firestore_config.xml`).
- **Authentication**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`), using `R.string.default_web_client_id`.

## Security Rules (`firestore.rules`)

Key security guarantees verified against the local Firestore emulator (`firestore.test.js`):
1. **Default-Deny Safety Net**: Unauthenticated access is denied globally.
2. **Strict PII Isolation**: Customers can only read their own `users/{uid}` and `bookings/{bookingId}`. Cross-customer reads on `bookings` are denied; customers read anonymous `queueStates` and `appointmentSlots` instead.
3. **No Marketplace Scraping**: `allow list: if false` on `salonCodes/{code}` and `users/{uid}`; `salons` listing is limited to owners/staff.
4. **Anti-Self-Promotion RBAC**: Users cannot assign themselves `role: "BARBER"` unless already authorized in `salons/{salonId}.staffUids` via a verified `staffInvites/{code}` redemption transaction (`email_verified == true` when `targetEmail` is set).
5. **Terminal Booking Immutability**: Once a booking reaches `COMPLETED`, `CANCELLED`, `SKIPPED`, or `NO_SHOW`, further updates are blocked by Firestore rules.

## Exporting to Your Own Firebase Project

If exporting this repository to a new Firebase project:
1. Register your Android app (`com.aistudio.dawrak.egk9q2` or your own `applicationId`) in Firebase Console with your debug/release SHA-1 and SHA-256 fingerprints.
2. Enable **Google** sign-in provider in Firebase Authentication.
3. Download your `google-services.json` into `app/google-services.json` (excluded from Git via `.gitignore`).
4. Deploy `firestore.rules` and `firestore.indexes.json` using the Firebase CLI:
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes
   ```
