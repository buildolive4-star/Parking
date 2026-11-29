const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MAIN_ADMIN_UID = "main_admin_uid";
const MAIN_ADMIN_EMAIL = "Buildolive4@gmail.com";
const CO_ADMIN_UID = "co_admin_uid";
const STAFF_UID = "staff_uid";
const STRANGER_UID = "stranger_uid";

const sha256 = (s) => crypto.createHash("sha256").update(s).digest("hex");
const CO_ADMIN_KEY = sha256("coadmin|rahul|secret123");
const STAFF_KEY = sha256("staff|emp-001|staff123");

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedCoAdminAndStaff() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("co_admins").doc("ca_1").set({
      name: "Rahul",
      credentialKey: CO_ADMIN_KEY,
      active: true,
      createdByEmail: MAIN_ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("co_admin_keys").doc(CO_ADMIN_KEY).set({
      coAdminId: "ca_1",
      name: "Rahul",
      active: true,
      createdAt: now,
    });
    await db.collection("active_coadmin_uids").doc(CO_ADMIN_UID).set({
      userId: CO_ADMIN_UID,
      coAdminId: "ca_1",
      credentialKey: CO_ADMIN_KEY,
      name: "Rahul",
      createdAt: now,
    });
    await db.collection("staff_accounts").doc("st_1").set({
      fullName: "Amit Verma",
      employeeId: "EMP-001",
      mobile: "9876500002",
      credentialKey: STAFF_KEY,
      active: true,
      createdByUid: MAIN_ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("staff_keys").doc(STAFF_KEY).set({
      staffId: "st_1",
      fullName: "Amit Verma",
      employeeId: "EMP-001",
      active: true,
      createdAt: now,
    });
    await db.collection("active_staff_uids").doc(STAFF_UID).set({
      userId: STAFF_UID,
      staffId: "st_1",
      credentialKey: STAFF_KEY,
      fullName: "Amit Verma",
      employeeId: "EMP-001",
      createdAt: now,
    });
  });
}

test("Unauthenticated and unverified spoofed users are denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("parking_entries").where("workspaceId", "==", "parkpro_main").get());
  await assertFails(unauthDb.collection("co_admins").get());

  // Email spoofing test: unverified Buildolive4@gmail.com must be rejected
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "Buildolive4@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("co_admins").get());
});

test("Main Admin (Buildolive4@gmail.com) can create and delete Co-Admins; Co-Admin cannot", async () => {
  const mainDb = testEnv.authenticatedContext(MAIN_ADMIN_UID, {
    email: MAIN_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    mainDb.collection("co_admins").doc("ca_1").set({
      name: "Rahul",
      credentialKey: CO_ADMIN_KEY,
      active: true,
      createdByEmail: MAIN_ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mainDb.collection("co_admin_keys").doc(CO_ADMIN_KEY).set({
      coAdminId: "ca_1",
      name: "Rahul",
      active: true,
      createdAt: now,
    })
  );

  // Co-Admin verifies key and activates session
  const coDb = testEnv.authenticatedContext(CO_ADMIN_UID, {
    email: "coadmin@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(coDb.collection("co_admin_keys").doc(CO_ADMIN_KEY).get());
  // Listing co_admin_keys must fail
  await assertFails(coDb.collection("co_admin_keys").get());

  await assertSucceeds(
    coDb.collection("active_coadmin_uids").doc(CO_ADMIN_UID).set({
      userId: CO_ADMIN_UID,
      coAdminId: "ca_1",
      credentialKey: CO_ADMIN_KEY,
      name: "Rahul",
      createdAt: now,
    })
  );

  // Co-Admin CANNOT create, read, or delete Co-Admins
  await assertFails(coDb.collection("co_admins").get());
  await assertFails(
    coDb.collection("co_admins").doc("ca_2").set({
      name: "Rogue",
      credentialKey: sha256("coadmin|rogue|123"),
      active: true,
      createdByEmail: "coadmin@gmail.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(coDb.collection("co_admins").doc("ca_1").delete());

  // Stranger cannot forge active_coadmin_uids with fake key
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, {
    email: "stranger@gmail.com",
    email_verified: true,
  }).firestore();
  await assertFails(
    strangerDb.collection("active_coadmin_uids").doc(STRANGER_UID).set({
      userId: STRANGER_UID,
      coAdminId: "ca_1",
      credentialKey: sha256("wrong"),
      name: "Hacker",
      createdAt: now,
    })
  );
});

test("Co-Admin loses all admin permissions immediately when Main Admin deletes co_admin_keys", async () => {
  await seedCoAdminAndStaff();
  const mainDb = testEnv.authenticatedContext(MAIN_ADMIN_UID, {
    email: MAIN_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const coDb = testEnv.authenticatedContext(CO_ADMIN_UID, {
    email: "coadmin@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Co-Admin can create/edit/delete zones & entries while active
  await assertSucceeds(
    coDb.collection("parking_zones").doc("z_1").set({
      workspaceId: "parkpro_main",
      name: "Zone A",
      description: "Ground Floor",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Main Admin revokes Co-Admin
  await assertSucceeds(mainDb.collection("co_admin_keys").doc(CO_ADMIN_KEY).delete());
  await assertSucceeds(mainDb.collection("co_admins").doc("ca_1").delete());

  // Co-Admin is immediately blocked from reading/writing/deleting
  await assertFails(coDb.collection("parking_zones").where("workspaceId", "==", "parkpro_main").get());
  await assertFails(coDb.collection("parking_zones").doc("z_1").delete());
});

test("Staff can create/checkout parking entries and sync to Admin, but cannot delete or manage pricing", async () => {
  await seedCoAdminAndStaff();
  const staffDb = testEnv.authenticatedContext(STAFF_UID, {
    email: "staff@gmail.com",
    email_verified: true,
  }).firestore();
  const coDb = testEnv.authenticatedContext(CO_ADMIN_UID, {
    email: "coadmin@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Staff creates entry
  await assertSucceeds(
    staffDb.collection("parking_entries").doc("ent_1").set({
      workspaceId: "parkpro_main",
      ticketNo: "PKG-2026-000001",
      driverId: "drv_1",
      driverName: "Vikram",
      driverMobile: "9820112233",
      vehicleNumber: "MH12AB4590",
      vehicleType: "Four Wheeler",
      parkingType: "Hourly Parking",
      slotId: "",
      slotCode: "Open",
      zoneName: "General",
      entryTimestampMillis: Date.now() - 3600000,
      status: "Parked",
      staffId: "st_1",
      staffName: "Amit Verma",
      createdByUid: STAFF_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Staff can checkout entry
  await assertSucceeds(
    staffDb.collection("parking_entries").doc("ent_1").update({
      exitTimestampMillis: Date.now(),
      status: "CheckedOut",
      billAmount: 40,
      paidAmount: 40,
      paymentMethod: "UPI",
      paymentStatus: "Paid",
      receiptNo: "RCP-2026-000001",
      billableHours: 1,
      totalMinutes: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Staff CANNOT delete entry or create pricing plans
  await assertFails(staffDb.collection("parking_entries").doc("ent_1").delete());
  await assertFails(
    staffDb.collection("pricing_plans").doc("p_1").set({
      workspaceId: "parkpro_main",
      name: "Hack Plan",
      vehicleType: "Four Wheeler",
      firstHourRate: 0,
      additionalHourRate: 0,
      dailyRate: 0,
      monthlyRate: 0,
      graceMinutes: 10,
      overnightCharge: 0,
      maxDailyCharge: 0,
      roundUpHour: true,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Co-Admin CAN read Staff entry and edit/delete it
  await assertSucceeds(coDb.collection("parking_entries").where("workspaceId", "==", "parkpro_main").get());
  await assertSucceeds(coDb.collection("parking_entries").doc("ent_1").delete());
});
