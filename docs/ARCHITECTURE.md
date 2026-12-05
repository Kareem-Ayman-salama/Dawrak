# Dawrak Architecture

## Architectural Pattern

Dawrak follows **Single Activity Architecture** (`com.example.MainActivity`) with **MVVM**, **Repository abstraction**, and **Jetpack Compose** UI:

```
UI Layer (Jetpack Compose)
 ├── auth/          WelcomeAuthScreen, RoleOnboardingScreen, GoogleAuthHelper
 ├── customer/      Home, MyBarbers, AddSalon, SalonDetails, JoinQueue, BookAppointment, LiveTracking, Bookings, Notifications, Profile
 ├── owner/         SalonSetup, Dashboard, QueueAndWalkIn, Appointments, Management & QR
 ├── barber/        BarberModeScreen
 ├── components/    DawrakCommonComponents, QrScannerDialog
 └── navigation/    DawrakApp (Auth gating, Demo isolation, Adaptive NavBar/NavRail)
        │
        ▼
State Layer
 └── DawrakSessionViewModel (StateFlow / SharingStarted.WhileSubscribed, per-UID lifecycle scoping)
        │
        ▼
Domain Layer (Pure Kotlin — 100% JVM unit-testable)
 ├── QueueCalculationEngine   (Gap-aware FIFO + active overrun + appointments + breaks)
 ├── AppointmentSlotEngine    (Working hours, breaks, conflict-free 15-min slots)
 └── BookingStateMachine      (9-state transition rules, single-chair guard, RBAC, salon code validation)
        │
        ▼
Data Layer
 ├── DawrakRepository (Interface)
 ├── FirestoreDawrakRepository (Production Firebase Auth + named Cloud Firestore DB)
 └── DemoDawrakRepository      (Strictly isolated in-memory local simulator)
```

## Session & Demo Mode Isolation

- **Live Mode**: Gated behind `Firebase.auth.authStateFlow()`. `DawrakApp` wraps the authenticated session in `key("live_${user.uid}")` and `viewModel(key = "live_${user.uid}")`, ensuring sign-out immediately cancels all Firestore snapshot listeners and clears cached state.
- **Demo Mode**: Uses an isolated in-memory `DemoDawrakRepository` singleton keyed per demo role (`Customer`, `Owner`, `Barber`), never touching Firebase or weakening Firestore security rules.

## Adaptive Layout & Localization

- Uses `BoxWithConstraints` to switch between bottom `NavigationBar` (`< 600.dp`) and side `NavigationRail` (`>= 600.dp`).
- `ProvideDawrakLocale` provides instant Arabic RTL / English LTR switching via `LocalLayoutDirection` and `LocalDawrakResources` without replacing `LocalContext`, preserving `Activity` context for Credential Manager Google Sign-In.
