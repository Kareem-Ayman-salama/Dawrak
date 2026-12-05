# Queue & Appointment Scheduling Algorithm

## 1. Live Queue Estimation (`QueueCalculationEngine`)

Each barber maintains an independent live queue evaluated in `Africa/Cairo` timezone:

1. **Active Service Remaining Time**:
   - If a booking is `IN_PROGRESS`, `expectedEnd = actualStartMillis + serviceDurationSnapshot * 60_000`.
   - If `nowMillis <= expectedEnd`: `activeRemainingMinutes = ceil((expectedEnd - nowMillis) / 60_000)`, `delayed = false`.
   - If `nowMillis > expectedEnd`: `activeRemainingMinutes = 0`, `delayed = true` (displays delay warning banner in Live Queue Tracking). Wait estimates are **never negative**.
2. **Immovable Blocked Intervals**:
   - Future `RESERVED` appointments for the barber (`[scheduledStartMillis, scheduledStartMillis + duration)`).
   - Barber's configured break windows for the day (`[breakStart, breakEnd)`).
3. **FIFO Gap-Aware Placement**:
   - Waiting items (`WAITING`, `CHECKED_IN`, `CALLED`) — including both App bookings and Walk-ins — are sorted strictly by `queueOrder`.
   - For each waiting customer, `findEarliestGap(cursor, duration, blockedIntervals)` finds the earliest window `>= cursor` that fits their full `serviceDurationSnapshot` without overlapping any fixed appointment or break.
   - `estimatedWaitMinutes = max(0, ceil((startMillis - nowMillis) / 60_000))`.
   - `customersAhead = index + (1 if activeBooking != null else 0)`.
4. **New Joiner Estimate**:
   - After placing all queued items, `estimatedWaitMinutesForNewJoiner` and `expectedStartMillisForNewJoiner` are computed for the next joining customer.

## 2. Conflict-Free Appointment Slots (`AppointmentSlotEngine`)

- Generates 15-minute step candidate start times between `max(salon.open, barber.open)` and `min(salon.close, barber.close)` for any of the next 7 Cairo dates.
- Excludes non-working days, past slots (with 5-minute buffer), slots overlapping barber breaks, and slots overlapping any active `AppointmentSlot` document.
- Booking an appointment atomically claims `salons/{salonId}/appointmentSlots/{slotKey}` inside a Firestore transaction so concurrent double-bookings fail safely.

## 3. Booking State Machine (`BookingStateMachine`)

- Enforces legal transitions across 9 statuses (`RESERVED`, `WAITING`, `CHECKED_IN`, `CALLED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`, `SKIPPED`, `NO_SHOW`).
- Locks terminal states (`COMPLETED`, `CANCELLED`, `SKIPPED`, `NO_SHOW`) both in domain logic and in `firestore.rules`.
- Prevents a barber from moving a second booking to `IN_PROGRESS` while another booking is already `IN_PROGRESS` for the same barber.
