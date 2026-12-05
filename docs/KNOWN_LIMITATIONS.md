# Known Limitations & Production Roadmap

This MVP implements a complete, working native Android app with real Google Sign-In, real Cloud Firestore synchronization, and zero-trust security rules. The following production items are intentionally scoped out of the client-only MVP and transparently documented here:

1. **Background Push Notifications (FCM Server Triggers)**:
   - In-app notifications (`users/{uid}/notifications`) are persisted in Firestore and displayed live inside the app with unread badges.
   - Delivering background OS push notifications when the app is terminated requires deploying Firebase Cloud Functions with the Admin SDK (`messaging().send(...)`) triggered on Firestore booking writes.
2. **Email/Password Authentication**:
   - Production authentication currently uses **Google Sign-In via Jetpack Credential Manager** exclusively. If Email/Password sign-in is needed in addition to Google Sign-In, enable the Email/Password provider in Firebase Console and add an authenticated email/password form in `WelcomeAuthScreen`.
3. **Server-Side Queue Projection Hardening**:
   - In this serverless Android MVP, `salons/{salonId}/queueStates/{barberId}` is updated atomically inside Firestore transactions when a customer joins or cancels, and recalculated by salon staff when statuses change.
   - For high-scale multi-branch deployments, moving `queueStates` recalculation and `ticketSequence` generation into Cloud Functions eliminates client write access on `queueStates` altogether.
4. **Salon Cover Photo Cloud Storage**:
   - Owner salon photo selection uses the zero-permission Android Photo Picker (`PickVisualMedia`). Persisting the chosen image across multiple customer devices requires uploading the selected image to Firebase Cloud Storage and storing the download URL in `salons/{salonId}.imageUri`.
5. **Physical Device Camera Verification**:
   - Live CameraX + ZXing QR scanning is fully implemented with runtime permission handling and manual code fallback; QR camera focus/lighting performance should be verified on physical Android hardware.
