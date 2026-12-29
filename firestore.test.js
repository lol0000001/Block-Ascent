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

function validProfile(uid, now) {
  return {
    userId: uid,
    displayName: "SkyBlaster",
    friendCode: "ABC123",
    avatarColorHex: "#FF6B6B",
    highestLevel: 1,
    totalScore: 0,
    bestSurvivalScore: 0,
    bestCombo: 0,
    bossesDefeated: 0,
    blocksCleared: 0,
    linesCleared: 0,
    totalStars: 0,
    achievementIds: [],
    friendCodes: [],
    soundEnabled: true,
    hapticsEnabled: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validLeaderboard(uid, board, score, now) {
  return {
    userId: uid,
    displayName: "SkyBlaster",
    friendCode: "ABC123",
    avatarColorHex: "#FF6B6B",
    board,
    score,
    highestLevel: 12,
    bossesDefeated: 1,
    createdAt: now,
    updatedAt: now,
  };
}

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("leaderboards").where("board", "==", "ASCENT").get()
  );
});

test("Owner can create and partially update profile; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      highestLevel: 11,
      bossesDefeated: 1,
      totalScore: 2450,
      achievementIds: ["first_clear", "boss_slayer"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalScore: 3000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  // Reject ghost field shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject cross-user access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ totalScore: 999999 })
  );
});

test("Owner manages levelRecords subcollection; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("levelRecords")
      .doc("10")
      .set({
        userId: ALICE_UID,
        level: 10,
        stars: 3,
        bestScore: 1850,
        clearedCount: 1,
        mode: "BOSS",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("levelRecords").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("levelRecords").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("levelRecords")
      .doc("11")
      .set({
        userId: ALICE_UID,
        level: 11,
        stars: 5, // Invalid stars > 3
        bestScore: 100,
        clearedCount: 1,
        mode: "STANDARD",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Leaderboards allow filtered board queries and enforce owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("leaderboards")
      .doc(`${ALICE_UID}_ASCENT`)
      .set(validLeaderboard(ALICE_UID, "ASCENT", 5400, now))
  );
  // Spoofed doc ID rejected
  await assertFails(
    aliceDb
      .collection("leaderboards")
      .doc(`${BOB_UID}_ASCENT`)
      .set(validLeaderboard(ALICE_UID, "ASCENT", 9999, now))
  );
  // Bob can query board == ASCENT
  await assertSucceeds(
    bobDb.collection("leaderboards").where("board", "==", "ASCENT").get()
  );
  // Unfiltered list rejected
  await assertFails(bobDb.collection("leaderboards").get());
  // Bob cannot overwrite Alice's score
  await assertFails(
    bobDb
      .collection("leaderboards")
      .doc(`${ALICE_UID}_ASCENT`)
      .update({ score: 0, updatedAt: new Date(Date.now() - 1000) })
  );
});
