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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied read and write on favorites and vocabProgress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("favorites").doc("en_right").set({
      userId: ALICE_UID,
      entryId: "en_right",
      headword: "right",
      primaryTranslation: "Tama",
      language: "en",
      folderTag: "General",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner: create, list, partial update, and delete favorite succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("en_right").set({
      userId: ALICE_UID,
      entryId: "en_right",
      headword: "right",
      primaryTranslation: "Tama",
      language: "en",
      folderTag: "General",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("en_right").update({
      folderTag: "Core Verbs & Roots",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("tl_tama").set({
      userId: ALICE_UID,
      entryId: "tl_tama",
      headword: "tama",
      primaryTranslation: "Correct",
      language: "tl",
      folderTag: "General",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("en_right").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("en_right").delete()
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's synced data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("vocabProgress").doc("en_right").set({
      userId: ALICE_UID,
      entryId: "en_right",
      masteryLevel: 3,
      correctCount: 3,
      incorrectCount: 0,
      needsReview: false,
      lastReviewedAtMs: Date.now() - 2000,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 2000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vocabProgress").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vocabProgress").doc("en_right").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vocabProgress").doc("en_right").update({
      masteryLevel: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner: valid vocabProgress create & bounds check", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vocabProgress").doc("tl_malasakit").set({
      userId: ALICE_UID,
      entryId: "tl_malasakit",
      masteryLevel: 2,
      correctCount: 2,
      incorrectCount: 1,
      needsReview: true,
      lastReviewedAtMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject out-of-range masteryLevel
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vocabProgress").doc("en_hope").set({
      userId: ALICE_UID,
      entryId: "en_hope",
      masteryLevel: 99,
      correctCount: 1,
      incorrectCount: 0,
      needsReview: false,
      lastReviewedAtMs: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    })
  );
});
