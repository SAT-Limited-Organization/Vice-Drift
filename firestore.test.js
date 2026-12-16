const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_racer_01";
const BOB_UID = "bob_racer_02";
const CHARLIE_UID = "charlie_racer_03";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("leaderboard").where("trackId", "==", "downtown_grid").get());
  await assertFails(unauthDb.collection("race_rooms").where("status", "==", "waiting").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      driverName: "Ghost",
      selectedCarId: "banshee_gt",
      primaryPaintHex: "#FF3B30",
      wins: 0,
      racesCompleted: 0,
      totalDriftScore: 0,
      bestLapMs: 0,
      credits: 250,
      loginStreak: 0,
      longestStreak: 0,
      lastRewardClaimEpochDay: 0,
      totalRewardsClaimed: 0,
      unlockedCarIds: ["banshee_gt"],
      dailyReminderEnabled: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile isolation: owner create/update succeeds; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      driverName: "Viper88",
      selectedCarId: "banshee_gt",
      primaryPaintHex: "#FF3B30",
      wins: 0,
      racesCompleted: 0,
      totalDriftScore: 0,
      bestLapMs: 0,
      credits: 250,
      loginStreak: 0,
      longestStreak: 0,
      lastRewardClaimEpochDay: 0,
      totalRewardsClaimed: 0,
      unlockedCarIds: ["banshee_gt"],
      dailyReminderEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update for daily reward claim & garage unlock succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      credits: 500,
      loginStreak: 1,
      longestStreak: 1,
      lastRewardClaimEpochDay: 20803,
      totalRewardsClaimed: 1,
      unlockedCarIds: ["banshee_gt", "comet_rs"],
      selectedCarId: "comet_rs",
      wins: 1,
      racesCompleted: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative credits
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      credits: -50,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 2,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ wins: 99, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").get());
});

test("Leaderboard: filtered track query succeeds, owner create/update succeeds, cross-user update fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc("rec_1").set({
      userId: ALICE_UID,
      driverName: "Viper88",
      trackId: "downtown_grid",
      carId: "banshee_gt",
      bestLapMs: 28450,
      totalRaceMs: 88200,
      driftScore: 4250,
      raceMode: "multiplayer",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Track-scoped query succeeds
  await assertSucceeds(
    bobDb.collection("leaderboard").where("trackId", "==", "downtown_grid").get()
  );

  // User-scoped query succeeds
  await assertSucceeds(
    aliceDb.collection("leaderboard").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered list query denied
  await assertFails(bobDb.collection("leaderboard").get());

  // Cross-user overwrite denied
  await assertFails(
    bobDb.collection("leaderboard").doc("rec_1").update({
      bestLapMs: 12000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Multiplayer race room lifecycle: create, join, racer telemetry, finish, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Host creates waiting room
  await assertSucceeds(
    aliceDb.collection("race_rooms").doc("room_abc").set({
      roomCode: "VICE99",
      hostId: ALICE_UID,
      hostName: "Viper88",
      trackId: "vice_harbor",
      status: "waiting",
      maxPlayers: 4,
      totalLaps: 3,
      playerIds: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Waiting rooms query succeeds, unfiltered query fails
  await assertSucceeds(bobDb.collection("race_rooms").where("status", "==", "waiting").get());
  await assertFails(bobDb.collection("race_rooms").get());

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("race_rooms").doc("room_abc").update({
      playerIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Racers create & update their own telemetry docs
  await assertSucceeds(
    aliceDb.collection("race_rooms").doc("room_abc").collection("racers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomId: "room_abc",
      driverName: "Viper88",
      carId: "banshee_gt",
      paintHex: "#FF3B30",
      posX: 120.5,
      posY: 340.0,
      headingRad: 0.0,
      velX: 0.0,
      velY: 0.0,
      speedKmh: 0,
      drifting: false,
      lap: 1,
      checkpointIndex: 0,
      progressScore: 0.0,
      ready: true,
      finished: false,
      finishTimeMs: 0,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Cross-user telemetry tamper fails
  await assertFails(
    charlieDb.collection("race_rooms").doc("room_abc").collection("racers").doc(ALICE_UID).update({
      posX: 9999.0,
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Filtered racers query succeeds
  await assertSucceeds(
    bobDb.collection("race_rooms").doc("room_abc").collection("racers").where("roomId", "==", "room_abc").get()
  );

  // Host starts race
  await assertSucceeds(
    aliceDb.collection("race_rooms").doc("room_abc").update({
      status: "racing",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Non-member Charlie cannot join after race started
  await assertFails(
    charlieDb.collection("race_rooms").doc("room_abc").update({
      playerIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Participant finishes race
  await assertSucceeds(
    bobDb.collection("race_rooms").doc("room_abc").update({
      status: "finished",
      winnerId: BOB_UID,
      winnerName: "NitroBob",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: finished room cannot be mutated
  await assertFails(
    aliceDb.collection("race_rooms").doc("room_abc").update({
      status: "waiting",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
