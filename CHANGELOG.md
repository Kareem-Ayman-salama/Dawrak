# Changelog

All notable changes to **Dawrak (دورك)** are documented in this file.

## [1.0.0-mvp] - 2026-12-05

### Added
- Native Android MVVM + Jetpack Compose Material 3 MVP with Arabic RTL default, English LTR switching, Dark Charcoal & Warm Gold default theme, and Light theme.
- Welcome onboarding flow with production Google Sign-In (Jetpack Credential Manager) and strictly isolated Interactive Demo Mode pre-loaded with **Bo Gasser Barber / بوجاسر (`BG2026`)**.
- Customer flow: Add Salon via code or CameraX + ZXing QR scanner, My Barbers, Salon Details, Join Live Queue, 7-day conflict-free Appointment Booking, Live Queue Tracking with delay warnings, My Bookings, Notifications, and Profile.
- Salon Owner flow: Salon Setup Wizard (with zero-permission Android Photo Picker), KPI Dashboard, Open/Closed toggle, Per-Barber Queue Management, Walk-in Entry, Manual Appointments, Staff & Invite Code Management, Services & EGP Pricing, and Shareable Salon Code + QR card.
- Barber / Staff flow: Invite-code-authorized shop-floor queue controls scoped to the assigned barber with availability/pause toggles, Start/Complete/Skip/No-Show, and Walk-in entry.
- Deterministic `QueueCalculationEngine`, `AppointmentSlotEngine`, and `BookingStateMachine` with `Africa/Cairo` timezone support.
- Zero-trust Cloud Firestore Security Rules (`firestore.rules`) with strict PII isolation, anonymous `queueStates` and `appointmentSlots`, atomic `salonCodes` uniqueness, verified staff invite redemption, and terminal booking state locking.
- Unit tests, Robolectric tests, local Firestore Security Rules test suite (`firestore.test.js`), and GitHub Actions CI workflow.
