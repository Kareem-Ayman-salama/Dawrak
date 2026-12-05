# User Workflows

## 1. Onboarding & Role Selection
- Launch -> Branded Welcome Screen (Arabic RTL, Dark Charcoal & Warm Gold default, instant Language & Theme toggles).
- Choose **Sign in with Google** (real Firebase Auth + Cloud Firestore) or **Try Demo Mode** (isolated local Bo Gasser Barber `BG2026` simulation).
- New signed-in users select **Customer**, **Salon Owner**, or **Barber / Staff** (requires Owner-issued Staff Invite Code).

## 2. Customer Workflow
1. **Add Salon**: Enter Salon Code (e.g., `BG2026`) or scan Salon QR via CameraX -> preview salon -> confirm add to **حلاقيني (My Barbers)**.
2. **Inspect Salon**: View open/closed status, working hours, each barber's live waiting count & wait estimate, services with EGP pricing, and anonymous occupied slots.
3. **Join Live Queue**: Choose barber -> choose service -> review live wait & Cairo start time -> confirm -> lands on **Live Queue Tracking** screen (`دورك دلوقتي` / `قدامك X أشخاص`).
4. **Book Appointment**: Pick date (next 7 days) -> choose barber -> choose service -> pick conflict-free time slot -> confirm.
5. **Track & Manage**: Monitor real-time queue progress, delay banners, cancel non-terminal bookings with confirmation, and check in-app notifications.

## 3. Salon Owner Workflow
1. **Create Salon**: Enter Arabic & English salon names, address, phone, working hours, optional salon photo via Android Photo Picker -> receives atomic unique Salon Code & QR.
2. **Dashboard**: Toggle Salon Open/Closed, inspect 8 live KPIs (bookings, waiting, active, available barbers, completed, cancelled, avg wait, estimated EGP revenue).
3. **Queue & Walk-Ins**: Filter by barber tab, pause/resume individual queues, add walk-ins, mark arrived, call, start service (1-at-a-time guard), complete, skip, no-show, or cancel.
4. **Appointments**: View by date/barber, create manual appointments, check in / start / complete / cancel.
5. **Management & QR**: Add barbers and generate one-time Staff Invite Codes, edit services/prices/durations, copy/share Salon Code and QR PNG.

## 4. Barber / Staff Workflow
1. Redeem Owner-provided Staff Invite Code during onboarding.
2. Operate simplified shop-floor screen scoped to own queue: toggle Available / Paused, finish Current Customer (`Complete Service`), start Next Customer (`Start Service`, `Skip`, `No-Show`), add Walk-ins, and check in Today's Appointments.
