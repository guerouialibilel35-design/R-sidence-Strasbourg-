const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user cannot read or write user backup data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("residents").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("residents").doc("res-a101").set({
      userId: ALICE_UID,
      apartmentNumber: "A-101",
      fullName: "Karim Benali",
      monthlyFee: 95,
      deleted: false,
      localUpdatedAt: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, update and list residents and attachments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      residenceName: "Residence Strasbourg",
      residenceAddress: "14 Avenue des Oliviers",
      defaultMonthlyFee: 90,
      currencySymbol: "€",
      deviceLabel: "Syndic",
      recordsCount: 1,
      attachmentsCount: 1,
      customCategoriesJson: '[{"key":"CUSTOM_JARDIN","label":"Jardinage","type":"DEPENSE"}]',
      savedLedgerTitlesJson: '["Facture eau","Ascenseur"]',
      savedExtraTitlesJson: '["Citerne été"]',
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      customCategoriesJson: '[]',
      savedLedgerTitlesJson: '["Nettoyage hall"]',
      savedExtraTitlesJson: '["Peinture cage A"]',
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      customCategoriesJson: "x".repeat(16001),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("residents").doc("res-a101").set({
      userId: ALICE_UID,
      apartmentNumber: "A-101",
      building: "Bloc A",
      floor: 1,
      fullName: "Karim Benali",
      tenantName: "Marc Petit",
      phone: "+33600000000",
      email: "k@example.fr",
      residentType: "PROPRIETAIRE",
      monthlyFee: 95,
      moveInDate: "2024-01-01",
      notes: "",
      colorTagHex: "#0F5C4D",
      deleted: false,
      originDevice: "SYNDIC",
      localUpdatedAt: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("residents").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("residents").doc("res-a101").update({
      tenantName: "Lucie Martin",
      localUpdatedAt: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attachments").doc("att-1").set({
      userId: ALICE_UID,
      ownerType: "RESIDENT",
      ownerSyncId: "res-a101",
      displayName: "cni_recto.jpg",
      mimeType: "image/jpeg",
      localFileName: "att-1.jpg",
      byteSize: 12000,
      contentBase64: "AAAA",
      deleted: false,
      originDevice: "SYNDIC",
      localCreatedAt: Date.now(),
      localUpdatedAt: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject unexpected extra key
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("residents").doc("res-bad").set({
      userId: ALICE_UID,
      apartmentNumber: "A-999",
      fullName: "Bad",
      monthlyFee: 90,
      deleted: false,
      localUpdatedAt: Date.now(),
      createdAt: created,
      updatedAt: created,
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("residents").doc("res-future").set({
      userId: ALICE_UID,
      apartmentNumber: "A-998",
      fullName: "Future",
      monthlyFee: 90,
      deleted: false,
      localUpdatedAt: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("residents").doc("res-b101").set({
      userId: BOB_UID,
      apartmentNumber: "B-101",
      fullName: "Bob Neighbor",
      monthlyFee: 85,
      deleted: false,
      localUpdatedAt: Date.now(),
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("residents").doc("res-b101").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("residents").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("residents").doc("res-b101").update({
      fullName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
