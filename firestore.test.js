const fs = require("node:fs");
const test = require("node:test");
const assert = require("node:assert");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-dawrak-69bac662-3cec-44f3-b047-fc28c3bd5854";

let testEnv;

test.before(async () => {
  const rules = fs.readFileSync("firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules,
    },
  });
});

test.after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

function getDb(context) {
  return context.firestore(DATABASE_ID);
}

async function seedSalonAndUsers() {
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = getDb(ctx);
    await db.doc("salons/salon_bg").set({
      salonCode: "BG2026",
      nameEn: "Bo Gasser Barber",
      nameAr: "بوجاسر",
      address: "Maadi, Cairo",
      contactPhone: "01005552026",
      ownerId: "owner_uid",
      staffUids: ["owner_uid", "barber_uid"],
      open: true,
      disabled: false,
      openHour: 10,
      openMinute: 0,
      closeHour: 23,
      closeMinute: 0,
      workingDays: [1, 2, 3, 4, 5, 6, 7],
      barberCount: 2,
      ticketSequence: 5,
      imageUri: "",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc("salonCodes/BG2026").set({
      salonId: "salon_bg",
      ownerId: "owner_uid",
      active: true,
      createdAt: now,
    });
    await db.doc("salons/salon_bg/barbers/barber_1").set({
      salonId: "salon_bg",
      ownerId: "owner_uid",
      name: "Ahmed",
      nameAr: "أحمد",
      staffUid: "barber_uid",
      active: true,
      available: true,
      paused: false,
      openHour: 10,
      openMinute: 0,
      closeHour: 23,
      closeMinute: 0,
      hasBreak: false,
      assignedServiceIds: ["svc_1"],
      avatarInitials: "AH",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc("salons/salon_bg/barbers/barber_unlinked").set({
      salonId: "salon_bg",
      ownerId: "owner_uid",
      name: "Mohamed",
      nameAr: "محمد",
      staffUid: "",
      active: true,
      available: true,
      paused: false,
      openHour: 10,
      openMinute: 0,
      closeHour: 23,
      closeMinute: 0,
      hasBreak: false,
      assignedServiceIds: ["svc_1"],
      avatarInitials: "MO",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc("salons/salon_bg/queueStates/barber_1").set({
      salonId: "salon_bg",
      ownerId: "owner_uid",
      paused: false,
      delayed: false,
      activeBookingId: "",
      activeTicketNumber: "",
      activeStartMillis: 0,
      activeDurationMinutes: 0,
      activeRemainingMinutes: 0,
      waitingCount: 1,
      estimatedWaitMinutesForNewJoiner: 20,
      expectedStartMillisForNewJoiner: Date.now() + 1200000,
      tickets: [],
      lastUpdatedMillis: Date.now(),
      updatedAt: now,
    });
    await db.doc("salons/salon_bg/appointmentSlots/barber_1_2026-06-20_900").set({
      salonId: "salon_bg",
      barberId: "barber_1",
      dateKey: "2026-06-20",
      startMillis: Date.now() + 3600000,
      endMillis: Date.now() + 5400000,
      bookingId: "bk_alice",
      active: true,
      createdAt: now,
    });
    await db.doc("bookings/bk_alice").set({
      ticketNumber: "A-005",
      salonId: "salon_bg",
      salonNameEn: "Bo Gasser Barber",
      salonNameAr: "بوجاسر",
      barberId: "barber_1",
      barberName: "أحمد",
      customerId: "alice_uid",
      customerDisplayName: "Alice Secret Name",
      salonOwnerId: "owner_uid",
      salonStaffUids: ["owner_uid", "barber_uid"],
      serviceId: "svc_1",
      serviceNameEn: "Haircut",
      serviceNameAr: "حلاقة شعر",
      bookingType: "LIVE_QUEUE",
      bookingSource: "APP",
      status: "WAITING",
      queueOrder: 5,
      serviceDurationSnapshot: 20,
      servicePriceSnapshot: 100,
      scheduledStartMillis: 0,
      estimatedStartMillis: Date.now() + 600000,
      checkInMillis: 0,
      actualStartMillis: 0,
      actualEndMillis: 0,
      notes: "",
      slotKey: "",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc("bookings/bk_done").set({
      ticketNumber: "A-004",
      salonId: "salon_bg",
      salonNameEn: "Bo Gasser Barber",
      salonNameAr: "بوجاسر",
      barberId: "barber_1",
      barberName: "أحمد",
      customerId: "alice_uid",
      customerDisplayName: "Alice Secret Name",
      salonOwnerId: "owner_uid",
      salonStaffUids: ["owner_uid", "barber_uid"],
      serviceId: "svc_1",
      serviceNameEn: "Haircut",
      serviceNameAr: "حلاقة شعر",
      bookingType: "LIVE_QUEUE",
      bookingSource: "APP",
      status: "COMPLETED",
      queueOrder: 4,
      serviceDurationSnapshot: 20,
      servicePriceSnapshot: 100,
      scheduledStartMillis: 0,
      estimatedStartMillis: 0,
      checkInMillis: 0,
      actualStartMillis: 0,
      actualEndMillis: Date.now() - 60000,
      notes: "",
      slotKey: "",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc("staffInvites/INV-TEST1").set({
      salonId: "salon_bg",
      salonNameEn: "Bo Gasser Barber",
      salonNameAr: "بوجاسر",
      barberId: "barber_unlinked",
      barberName: "محمد",
      ownerId: "owner_uid",
      targetEmail: "mohamed@example.com",
      redeemed: false,
      redeemedByUid: "",
      createdAt: now,
    });
  });
}

test("1. Unauthenticated users are denied all reads and writes", async () => {
  await seedSalonAndUsers();
  const anonDb = getDb(testEnv.unauthenticatedContext());
  await assertFails(anonDb.doc("salons/salon_bg").get());
  await assertFails(anonDb.doc("salonCodes/BG2026").get());
  await assertFails(anonDb.doc("bookings/bk_alice").get());
  await assertFails(anonDb.doc("salons/salon_bg/queueStates/barber_1").get());
});

test("2. Strict PII isolation: Customer Bob cannot read Alice's booking or list all bookings", async () => {
  await seedSalonAndUsers();
  const aliceDb = getDb(testEnv.authenticatedContext("alice_uid"));
  const bobDb = getDb(testEnv.authenticatedContext("bob_uid"));

  // Alice can read own booking and query own bookings
  await assertSucceeds(aliceDb.doc("bookings/bk_alice").get());
  await assertSucceeds(aliceDb.collection("bookings").where("customerId", "==", "alice_uid").get());

  // Bob CANNOT read Alice's booking or list bookings broadly
  await assertFails(bobDb.doc("bookings/bk_alice").get());
  await assertFails(bobDb.collection("bookings").where("salonId", "==", "salon_bg").get());

  // Bob CAN read anonymous queueStates and appointmentSlots (no PII)
  await assertSucceeds(bobDb.collection("salons/salon_bg/queueStates").where("salonId", "==", "salon_bg").get());
  await assertSucceeds(bobDb.collection("salons/salon_bg/appointmentSlots").where("salonId", "==", "salon_bg").get());
});

test("3. SalonCode exact lookup works, listing all codes is blocked (no marketplace scraping)", async () => {
  await seedSalonAndUsers();
  const bobDb = getDb(testEnv.authenticatedContext("bob_uid"));

  await assertSucceeds(bobDb.doc("salonCodes/BG2026").get());
  await assertFails(bobDb.collection("salonCodes").get());
  await assertFails(bobDb.collection("salons").get());
});

test("4. Customer cannot self-promote to BARBER without owner authorization", async () => {
  await seedSalonAndUsers();
  const bobDb = getDb(testEnv.authenticatedContext("bob_uid"));
  const now = new Date();

  await assertFails(
    bobDb.doc("users/bob_uid").set({
      userId: "bob_uid",
      displayName: "Bob",
      email: "bob@example.com",
      phone: "",
      role: "BARBER",
      preferredLanguage: "ar",
      managedSalonId: "salon_bg",
      linkedBarberId: "barber_1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer profile succeeds
  await assertSucceeds(
    bobDb.doc("users/bob_uid").set({
      userId: "bob_uid",
      displayName: "Bob",
      email: "bob@example.com",
      phone: "",
      role: "CUSTOMER",
      preferredLanguage: "ar",
      managedSalonId: "",
      linkedBarberId: "",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("5. Staff invite redemption enforces email_verified and targetEmail match", async () => {
  await seedSalonAndUsers();
  const spoofDb = getDb(
    testEnv.authenticatedContext("spoof_uid", {
      email: "mohamed@example.com",
      email_verified: false,
    })
  );
  const verifiedDb = getDb(
    testEnv.authenticatedContext("mohamed_uid", {
      email: "mohamed@example.com",
      email_verified: true,
    })
  );

  // Unverified email cannot redeem targeted invite
  await assertFails(
    spoofDb.doc("staffInvites/INV-TEST1").update({
      redeemed: true,
      redeemedByUid: "spoof_uid",
    })
  );

  // Verified email redeems invite cleanly
  await assertSucceeds(
    verifiedDb.doc("staffInvites/INV-TEST1").update({
      redeemed: true,
      redeemedByUid: "mohamed_uid",
    })
  );
});

test("6. Owner & Barber staff queries and barber availability toggle parity", async () => {
  await seedSalonAndUsers();
  const ownerDb = getDb(testEnv.authenticatedContext("owner_uid"));
  const barberDb = getDb(testEnv.authenticatedContext("barber_uid"));

  // Mirrors FirestoreDawrakRepository.observeSalonBookings for owner and barber
  await assertSucceeds(
    ownerDb.collection("bookings")
      .where("salonId", "==", "salon_bg")
      .where("salonOwnerId", "==", "owner_uid")
      .get()
  );
  await assertSucceeds(
    barberDb.collection("bookings")
      .where("salonId", "==", "salon_bg")
      .where("salonStaffUids", "array-contains", "barber_uid")
      .get()
  );

  // Barber toggling own available + paused (matching updated Kotlin code) succeeds
  await assertSucceeds(
    barberDb.doc("salons/salon_bg/barbers/barber_1").update({
      available: false,
      paused: true,
      updatedAt: new Date(),
    })
  );

  // Barber attempting to edit active or name is denied
  await assertFails(
    barberDb.doc("salons/salon_bg/barbers/barber_1").update({
      active: false,
      available: false,
      paused: true,
      updatedAt: new Date(),
    })
  );
});

test("7. Terminal state locking prevents mutating COMPLETED bookings and allows customer cancel on WAITING", async () => {
  await seedSalonAndUsers();
  const aliceDb = getDb(testEnv.authenticatedContext("alice_uid"));
  const ownerDb = getDb(testEnv.authenticatedContext("owner_uid"));

  // Cannot mutate COMPLETED booking even as owner
  await assertFails(
    ownerDb.doc("bookings/bk_done").update({
      status: "WAITING",
      updatedAt: new Date(),
    })
  );

  // Alice can cancel her own WAITING booking
  await assertSucceeds(
    aliceDb.doc("bookings/bk_alice").update({
      status: "CANCELLED",
      updatedAt: new Date(),
    })
  );
});

// ==================== PHASE 02 NEGATIVE AUTHORIZATION & SECURITY AUDIT SUITE ====================

test("8. [queueStates] Negative guards + BUG-006 reproduction (unaffiliated user can overwrite queueStates)", async () => {
  await seedSalonAndUsers();
  const anonDb = getDb(testEnv.unauthenticatedContext());
  const bobDb = getDb(testEnv.authenticatedContext("bob_uid"));

  // Enforced negative guards:
  await assertFails(
    anonDb.doc("salons/salon_bg/queueStates/barber_1").set({ salonId: "salon_bg", paused: true })
  );
  await assertFails(
    bobDb.doc("salons/salon_bg/queueStates/barber_1").delete()
  );
  await assertFails(
    bobDb.doc("salons/salon_bg/queueStates/barber_1").update({ salonId: "other_salon" })
  );

  // [AUDIT REPRO BUG-006] Unaffiliated customer Bob CAN currently corrupt/wipe salon_bg queueStates!
  // firestore.rules L174 only checks: isSignedIn() && request.resource.data.salonId == salonId
  await assertSucceeds(
    bobDb.doc("salons/salon_bg/queueStates/barber_1").update({
      salonId: "salon_bg",
      paused: true,
      waitingCount: 0,
      estimatedWaitMinutesForNewJoiner: 0,
      tickets: [],
      updatedAt: new Date(),
    })
  );
});

test("9. [appointmentSlots] Negative guards + BUG-007 reproduction (unauthorized slot cancellation & calendar stuffing)", async () => {
  await seedSalonAndUsers();
  const bobDb = getDb(testEnv.authenticatedContext("bob_uid"));

  // Enforced negative guards:
  await assertFails(
    bobDb.doc("salons/salon_bg/appointmentSlots/barber_1_2026-06-20_900").delete()
  );
  await assertFails(
    bobDb.doc("salons/salon_bg/appointmentSlots/barber_1_2026-06-20_900").update({
      bookingId: "hijacked_booking",
    })
  );
  await assertFails(
    bobDb.doc("salons/salon_bg/appointmentSlots/barber_1_2026-06-20_960").set({
      salonId: "salon_bg",
      barberId: "barber_1",
      dateKey: "2026-06-20",
      startMillis: Date.now() + 7200000,
      endMillis: Date.now() + 9000000,
      bookingId: "fake_inactive",
      active: false,
      createdAt: new Date(),
    })
  );

  // [AUDIT REPRO BUG-007a] Unaffiliated Bob CAN deactivate Alice's active appointment slot!
  // firestore.rules L186-188 lacks booking ownership verification.
  await assertSucceeds(
    bobDb.doc("salons/salon_bg/appointmentSlots/barber_1_2026-06-20_900").update({
      active: false,
    })
  );

  // [AUDIT REPRO BUG-007b] Unaffiliated Bob CAN stuff fake active slots blocking barber_1's calendar without a booking!
  await assertSucceeds(
    bobDb.doc("salons/salon_bg/appointmentSlots/barber_1_2026-06-20_1020").set({
      salonId: "salon_bg",
      barberId: "barber_1",
      dateKey: "2026-06-20",
      startMillis: Date.now() + 10800000,
      endMillis: Date.now() + 12600000,
      bookingId: "nonexistent_dos_booking",
      active: true,
      createdAt: new Date(),
    })
  );
});

test("10. [staffInvites] Negative authorization guards for invite creation, listing, wrong email, and replay", async () => {
  await seedSalonAndUsers();
  const bobDb = getDb(
    testEnv.authenticatedContext("bob_uid", {
      email: "bob@example.com",
      email_verified: true,
    })
  );
  const mohamedDb = getDb(
    testEnv.authenticatedContext("mohamed_uid", {
      email: "mohamed@example.com",
      email_verified: true,
    })
  );

  // Non-owner cannot list, create, or delete staff invites
  await assertFails(bobDb.collection("staffInvites").get());
  await assertFails(
    bobDb.doc("staffInvites/INV-FAKE").set({
      salonId: "salon_bg",
      barberId: "barber_unlinked",
      ownerId: "bob_uid",
      targetEmail: "bob@example.com",
      redeemed: false,
      redeemedByUid: "",
    })
  );
  await assertFails(bobDb.doc("staffInvites/INV-TEST1").delete());

  // Wrong verified email cannot redeem targeted invite
  await assertFails(
    bobDb.doc("staffInvites/INV-TEST1").update({
      redeemed: true,
      redeemedByUid: "bob_uid",
    })
  );

  // Valid target email redeems once; second redemption attempt fails
  await assertSucceeds(
    mohamedDb.doc("staffInvites/INV-TEST1").update({
      redeemed: true,
      redeemedByUid: "mohamed_uid",
    })
  );
  await assertFails(
    mohamedDb.doc("staffInvites/INV-TEST1").update({
      redeemed: true,
      redeemedByUid: "mohamed_uid",
    })
  );
});

test("11. [staffInvites & salons] BUG-008 reproduction (unlinked barber hijack + salon staffUids escalation)", async () => {
  await seedSalonAndUsers();
  const evilDb = getDb(
    testEnv.authenticatedContext("evil_uid", {
      email: "evil@attacker.com",
      email_verified: true,
    })
  );

  // [AUDIT REPRO BUG-008a] Attacker hijacks unlinked barber_unlinked WITHOUT any invite code!
  // firestore.rules L158-162 only checks resource.data.staffUid == '' && request.resource.data.staffUid == uid().
  await assertSucceeds(
    evilDb.doc("salons/salon_bg/barbers/barber_unlinked").update({
      staffUid: "evil_uid",
      updatedAt: new Date(),
    })
  );

  // [AUDIT REPRO BUG-008b] Attacker adds self to salons/salon_bg.staffUids using INV-TEST1
  // (targeted at mohamed@example.com!) because firestore.rules L138-143 never verifies invite.redeemedByUid == uid()
  // or that existing staffUids are preserved!
  await assertSucceeds(
    evilDb.doc("salons/salon_bg").update({
      staffUids: ["owner_uid", "barber_uid", "evil_uid"],
      lastRedeemedInviteCode: "INV-TEST1",
      updatedAt: new Date(),
    })
  );

  // Having hijacked staffUids, attacker can now legally promote their own user profile to BARBER of salon_bg!
  await assertSucceeds(
    evilDb.doc("users/evil_uid").set({
      userId: "evil_uid",
      displayName: "Evil Barber",
      email: "evil@attacker.com",
      phone: "",
      role: "BARBER",
      preferredLanguage: "en",
      managedSalonId: "salon_bg",
      linkedBarberId: "barber_unlinked",
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );
});

test("12. [bookings] Negative authorization guards for cross-customer updates, self-escalation, field tampering, and deletes", async () => {
  await seedSalonAndUsers();
  const aliceDb = getDb(testEnv.authenticatedContext("alice_uid"));
  const bobDb = getDb(testEnv.authenticatedContext("bob_uid"));
  const ownerDb = getDb(testEnv.authenticatedContext("owner_uid"));

  // Bob cannot cancel Alice's booking
  await assertFails(
    bobDb.doc("bookings/bk_alice").update({
      status: "CANCELLED",
      updatedAt: new Date(),
    })
  );

  // Alice cannot promote her own booking to IN_PROGRESS or COMPLETED
  await assertFails(
    aliceDb.doc("bookings/bk_alice").update({
      status: "IN_PROGRESS",
      updatedAt: new Date(),
    })
  );
  await assertFails(
    aliceDb.doc("bookings/bk_alice").update({
      status: "COMPLETED",
      updatedAt: new Date(),
    })
  );

  // Alice cannot tamper with price snapshot or queueOrder while cancelling
  await assertFails(
    aliceDb.doc("bookings/bk_alice").update({
      status: "CANCELLED",
      servicePriceSnapshot: 0,
      updatedAt: new Date(),
    })
  );

  // Owner cannot rewrite immutable customerId or salonId on an existing booking
  await assertFails(
    ownerDb.doc("bookings/bk_alice").update({
      customerId: "bob_uid",
      updatedAt: new Date(),
    })
  );
  await assertFails(
    ownerDb.doc("bookings/bk_alice").update({
      salonId: "other_salon",
      updatedAt: new Date(),
    })
  );

  // Deletes on bookings are universally denied
  await assertFails(aliceDb.doc("bookings/bk_alice").delete());
  await assertFails(ownerDb.doc("bookings/bk_alice").delete());
});

test("13. [notifications] BUG-015 reproduction (any salon owner can inject notifications into unrelated users)", async () => {
  await seedSalonAndUsers();
  const evilDb = getDb(testEnv.authenticatedContext("evil_uid"));

  // Attacker creates their own legitimate salon "salon_evil"
  await assertSucceeds(
    evilDb.doc("salons/salon_evil").set({
      salonCode: "EVIL99",
      nameEn: "Evil Salon",
      nameAr: "صالون",
      ownerId: "evil_uid",
      staffUids: ["evil_uid"],
      open: true,
      disabled: false,
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );

  // [AUDIT REPRO BUG-015] Attacker injects phishing/spam notification into Alice's private inbox
  // because firestore.rules L69-74 only checks isSalonStaff(request.resource.data.salonId)
  await assertSucceeds(
    evilDb.doc("users/alice_uid/notifications/spam_1").set({
      userId: "alice_uid",
      salonId: "salon_evil",
      titleEn: "Phishing Alert",
      bodyEn: "Click here",
      read: false,
      createdAt: new Date(),
    })
  );
});

test("14. [bookings] BUG-016 reproduction (barber can modify servicePriceSnapshot & bypass workflow state edges)", async () => {
  await seedSalonAndUsers();
  const barberDb = getDb(testEnv.authenticatedContext("barber_uid"));

  // [AUDIT REPRO BUG-016] firestore.rules L224-228 permits salonStaff to modify arbitrary booking fields
  // (e.g., tampering with servicePriceSnapshot and jumping directly from WAITING -> COMPLETED)
  await assertSucceeds(
    barberDb.doc("bookings/bk_alice").update({
      status: "COMPLETED",
      servicePriceSnapshot: 9999,
      updatedAt: new Date(),
    })
  );
});

