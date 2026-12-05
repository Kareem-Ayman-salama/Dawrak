# Cloud Firestore Database Schema & Privacy Design

Dawrak uses a dedicated named Firestore database configured via `R.string.firestore_database_id`.

## Collections

| Path | Purpose | PII Isolation / Access |
|---|---|---|
| `/users/{uid}` | User profile (`displayName`, `email`, `phone`, `role`, `preferredLanguage`, `managedSalonId`, `linkedBarberId`) | Strictly owner-only (`request.auth.uid == uid`). `allow list: if false`. |
| `/users/{uid}/savedSalons/{salonId}` | Customer's personal "My Barbers" list | Strictly owner-only. |
| `/users/{uid}/notifications/{notificationId}` | In-app notifications | Read/update/delete by owner; create by owner or authorized salon staff. |
| `/salonCodes/{code}` | Exact lookup index (`salonId`, `ownerId`, `active`) | `allow get` for signed-in users; `allow list: if false` prevents marketplace scraping; atomic `!exists()` create guarantees uniqueness. |
| `/staffInvites/{inviteCode}` | One-time barber authorization invites | `allow get` by code; `allow list` only for `ownerId`; redemption verifies `email_verified == true` and `targetEmail` match when specified. |
| `/salons/{salonId}` | Salon profile, working hours, `open`, `disabled`, `ticketSequence`, `staffUids` | `allow get` for signed-in users; `allow list` restricted to owner/staff. |
| `/salons/{salonId}/barbers/{barberId}` | Barber profile, hours, breaks, `available`, `paused`, `staffUid` | Readable by signed-in users; full edits by owner; `available`/`paused` toggles by assigned barber. |
| `/salons/{salonId}/services/{serviceId}` | Services with Arabic/English names, duration, EGP price | Readable by signed-in users; writable only by owner. |
| `/salons/{salonId}/queueStates/{barberId}` | **Anonymous** live queue summary (`waitingCount`, `activeRemainingMinutes`, `delayed`, anonymous `tickets[]`) | Readable by signed-in customers with **zero customer PII** (no names, emails, phones, or UIDs). |
| `/salons/{salonId}/appointmentSlots/{slotKey}` | **Anonymous** occupied appointment lock documents | Prevents double-booking and hides customer identity on salon schedules. |
| `/bookings/{bookingId}` | Full booking records (`customerDisplayName`, `status`, timestamps, snapshots) | Strictly readable only by the booking's `customerId`, `salonOwnerId`, or `salonStaffUids`. Terminal states (`COMPLETED`, `CANCELLED`, `SKIPPED`, `NO_SHOW`) are immutably locked. |
| `/salons/{salonId}/auditLogs/{logId}` | Append-only staff action audit trail | Readable/creatable by salon owner and staff; `update`/`delete` denied. |
