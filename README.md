# Dawrak | دورك

> **"اعرف دورك قبل ما تنزل من البيت"**  
> Real-time barber queue management and appointment booking Android application built for the Egyptian market.

## Overview

**Dawrak** is a private code-only barber queue and appointment app — **not** a public marketplace. Every registered salon receives a unique non-sequential **Salon Code** (for example `BG2026`) and a scannable **QR Code**. Customers receive the code directly from their barber, add the salon to **حلاقيني (My Barbers)**, monitor live queues in real time, join a barber's queue, or reserve a conflict-free appointment slot.

## Key Features

- **Private Code-Only Salon Model**: Manual salon code entry and live CameraX + ZXing QR scanning (`DAWRAK:CODE` or raw code). No public salon listing or marketplace scraping.
- **Role-Based Experience**:
  - **Customer**: Saved barbers list, salon details, live barber wait estimates, join live queue, conflict-free 7-day appointment booking, real-time ticket tracking (`دورك دلوقتي` / `قدامك X أشخاص`), delay warnings, bookings history, and in-app notifications.
  - **Salon Owner**: Salon setup wizard with zero-permission Android Photo Picker, live KPI dashboard (today's bookings, waiting, active services, available barbers, completed, cancelled, average wait, estimated EGP revenue), open/closed toggle, per-barber live queue management, walk-in entry, manual appointments, staff & invite code management, services & EGP pricing, and shareable Salon Code + QR card.
  - **Barber / Staff**: Authorized via Owner-generated Staff Invite Code (`staffInvites/{code}`). Oversized shop-floor interface scoped to the barber's own queue with Start/Complete/Skip/No-Show, Walk-in entry, and availability/pause toggles.
- **Interactive Demo Mode (Strictly Isolated)**: Accessible from the welcome screen with pre-loaded data for **Bo Gasser Barber / بوجاسر (`BG2026`)**, 3 barbers, active/waiting/walk-in/appointment/completed bookings, and instant role switching (Customer / Owner / Barber) with zero Firebase writes.
- **Egypt-First Localization & Visual Design**:
  - Arabic RTL default with instant English LTR toggle persisted in DataStore.
  - Egyptian Pound (`EGP` / `ج.م`) currency and `Africa/Cairo` timezone.
  - Dark Charcoal (`#171717`) & Warm Gold (`#D4A853`) barber lounge theme + full Light theme (`#F7F7F5`), bundled `Cairo` and `JetBrains Mono` typography.

## Tech Stack

- **Kotlin** + **Jetpack Compose** + **Material Design 3**
- **Single Activity MVVM** + **Type-Safe Navigation Compose** (`kotlinx.serialization`)
- **Coroutines & StateFlow** + **DataStore Preferences**
- **Firebase Authentication** (Google Sign-In via Jetpack Credential Manager)
- **Cloud Firestore** (real-time snapshot listeners, atomic transactions, zero-trust security rules)
- **CameraX** + **ZXing Core** (QR generation & live scanning) + **Coil**

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Firestore Database Schema & Privacy](docs/DATABASE_SCHEMA.md)
- [Queue & Appointment Algorithm](docs/QUEUE_ALGORITHM.md)
- [User Workflows](docs/USER_WORKFLOWS.md)
- [Firebase Setup & Rules](docs/FIREBASE_SETUP.md)
- [Testing Guide](docs/TESTING.md)
- [Known Limitations & Production Roadmap](docs/KNOWN_LIMITATIONS.md)
- [Changelog](CHANGELOG.md)

## Local Build & Verification

```bash
# Compile Debug APK
gradle :app:assembleDebug

# Run Unit & Robolectric Tests
gradle :app:testDebugUnitTest

# Run Firestore Security Rules Tests (with Firebase Emulator on port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
