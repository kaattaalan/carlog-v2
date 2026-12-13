const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "driver_alice_101";
const BOB_UID = "driver_bob_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any CarLog collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("fuelLogs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("maintenance").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("preferences").doc("vehicle").get()
  );

  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fuelLogs")
      .doc("fuel_30")
      .set({
        legacyId: 30,
        odometer: 62306,
        fuelAdded: 35.3,
        pricePaid: 3617,
        loggedAtMillis: 1783021797950,
        notes: "Jio Pazhanthottam",
        fullTank: true,
        updatedAtMillis: Date.now(),
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Owner can create, list, update, and delete FuelLog matching Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("fuelLogs").doc("fuel_30");

  await assertSucceeds(
    logRef.set({
      legacyId: 30,
      odometer: 62306,
      fuelAdded: 35.3,
      pricePaid: 3617,
      loggedAtMillis: 1783021797950,
      notes: "Jio Pazhanthottam",
      fullTank: true,
      updatedAtMillis: 1783021797950,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("fuelLogs").get());

  await assertSucceeds(
    logRef.update({
      notes: "Jio Pazhanthottam Highway",
      pricePaid: 3620,
      updatedAtMillis: 1783021900000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    logRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field or @DocumentId "id" key
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fuelLogs")
      .doc("fuel_31")
      .set({
        id: "fuel_31",
        legacyId: 31,
        odometer: 62868,
        fuelAdded: 34.79,
        pricePaid: 3565.28,
        loggedAtMillis: 1783239814571,
        notes: "Jio",
        fullTank: true,
        updatedAtMillis: 1783239814571,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("fuelLogs")
      .doc("fuel_future")
      .set({
        legacyId: 99,
        odometer: 63000,
        fuelAdded: 20,
        pricePaid: 2000,
        loggedAtMillis: 1783239814571,
        notes: "",
        fullTank: true,
        updatedAtMillis: 1783239814571,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  await assertSucceeds(logRef.delete());
});

test("Owner can CRUD Expenses, MaintenanceTasks (distance & time), and VehiclePreferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Expense
  const expRef = aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_6");
  await assertSucceeds(
    expRef.set({
      legacyId: 6,
      amount: 4307,
      category: "Repair",
      notes: "Alignment",
      loggedAtMillis: 1784709425759,
      updatedAtMillis: 1784709425759,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    expRef.update({
      amount: 4500,
      updatedAtMillis: 1784709500000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Distance MaintenanceTask (optional time fields omitted)
  const distTaskRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("maintenance")
    .doc("maint_7");
  await assertSucceeds(
    distTaskRef.set({
      legacyId: 7,
      title: "Periodic Service",
      taskType: "distance",
      completed: false,
      notes: "",
      loggedAtMillis: 1783196794235,
      dueOdometer: 70000,
      repeatDistance: 10000,
      updatedAtMillis: 1783196794235,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Time MaintenanceTask (optional distance fields omitted)
  const timeTaskRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("maintenance")
    .doc("maint_8");
  await assertSucceeds(
    timeTaskRef.set({
      legacyId: 8,
      title: "Insurance",
      taskType: "time",
      completed: false,
      notes: "",
      loggedAtMillis: 1783196880190,
      startDate: "2026-11-20",
      repeatInterval: 1,
      repeatUnit: "years",
      updatedAtMillis: 1783196880190,
      createdAt: created,
      updatedAt: created,
    })
  );

  // VehiclePreferences
  const prefRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("preferences")
    .doc("vehicle");
  await assertSucceeds(
    prefRef.set({
      vehicleName: "i20",
      currencySymbol: "₹",
      distanceUnit: "km",
      fuelUnit: "liters",
      autoSyncEnabled: true,
      syncEmail: "driver@example.org",
      updatedAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    prefRef.update({
      vehicleName: "Hyundai i20",
      updatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject wrong preference doc ID
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("preferences")
      .doc("other")
      .set({
        vehicleName: "i20",
        currencySymbol: "₹",
        distanceUnit: "km",
        fuelUnit: "liters",
        autoSyncEnabled: true,
        syncEmail: "",
        updatedAtMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's records", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("fuelLogs")
      .doc("fuel_30")
      .set({
        legacyId: 30,
        odometer: 62306,
        fuelAdded: 35.3,
        pricePaid: 3617,
        loggedAtMillis: 1783021797950,
        notes: "Jio",
        fullTank: true,
        updatedAtMillis: 1783021797950,
        createdAt: created,
        updatedAt: created,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fuelLogs").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fuelLogs").doc("fuel_30").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fuelLogs").doc("fuel_30").update({
      notes: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fuelLogs").doc("fuel_30").delete()
  );
});
