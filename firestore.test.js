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
