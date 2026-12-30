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

function validCallLog(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    guestName: "Kavya Mehta",
    phoneNumber: "+91 98204 51920",
    summary: "Confirmed +2 • Jain Veg",
    highlightDetail: "Confirmed +2 • Pure Veg / Jain menu",
    durationLabel: "0:42",
    status: "CONFIRMED",
    transcriptQuote: "Yes, we will attend!",
    dietaryNote: "Jain Vegetarian",
    languageCode: "en",
    partySize: 2,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write guest call logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("callLogs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("callLogs")
      .doc("kavya")
      .set(validCallLog(ALICE_UID))
  );
});

test("Owner can create, list, update, and delete own call logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("callLogs");

  await assertSucceeds(col.doc("kavya").set(validCallLog(ALICE_UID)));
  await assertSucceeds(col.get());
  await assertSucceeds(
    col.doc("kavya").update({
      summary: "Confirmed +3 • Jain Veg",
      partySize: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(col.doc("kavya").delete());
});

test("Cross-user reads and writes are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("callLogs")
      .doc("bob_guest")
      .set(validCallLog(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("callLogs")
      .doc("bob_guest")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("callLogs")
      .doc("bob_guest")
      .update({
        summary: "Hijacked",
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Rejects extra @DocumentId field, future timestamps, and immutable createdAt change", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("callLogs");

  await assertFails(
    col.doc("extra").set(validCallLog(ALICE_UID, { id: "extra" }))
  );
  await assertFails(
    col
      .doc("future")
      .set(validCallLog(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(col.doc("immutable").set(validCallLog(ALICE_UID)));
  await assertFails(
    col.doc("immutable").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
