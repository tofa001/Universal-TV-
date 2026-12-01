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

test("Unauthenticated user cannot list, read, or write remote_sources", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ref = unauthDb.collection("users").doc(ALICE_UID).collection("remote_sources");
  await assertFails(ref.get());
  await assertFails(
    ref.doc("src_1").set({
      userId: ALICE_UID,
      name: "Unauthorized Playlist",
      sourceType: "M3U",
      m3uUrl: "https://example.com/list.m3u",
      syncStatus: "PENDING",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create M3U & Xtream sources and update syncStatus", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("remote_sources");
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    col.doc("m3u_1").set({
      userId: ALICE_UID,
      name: "Living Room M3U",
      sourceType: "M3U",
      m3uUrl: "https://iptv.example.com/playlist.m3u8",
      epgUrl: "https://iptv.example.com/epg.xml",
      deviceLabel: "Living Room TV",
      syncStatus: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    col.doc("xtream_1").set({
      userId: ALICE_UID,
      name: "Main Xtream",
      sourceType: "XTREAM",
      serverUrl: "http://panel.example.com:8080",
      username: "user1",
      password: "secret",
      syncStatus: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("m3u_1").update({
      syncStatus: "IMPORTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Rejects cross-user reads/writes, ghost fields, extra id key, and immutable createdAt edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("remote_sources").doc("src_1").set({
      userId: ALICE_UID,
      name: "Alice Source",
      sourceType: "M3U",
      m3uUrl: "https://example.com/a.m3u",
      syncStatus: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("remote_sources").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("remote_sources").doc("src_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("remote_sources").doc("src_1").update({
      syncStatus: "IMPORTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & DocumentId `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("remote_sources").doc("src_2").set({
      id: "src_2",
      userId: ALICE_UID,
      name: "Ghost",
      sourceType: "M3U",
      syncStatus: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("remote_sources").doc("src_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid sourceType rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("remote_sources").doc("src_3").set({
      userId: ALICE_UID,
      name: "Invalid",
      sourceType: "OTHER",
      syncStatus: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );
});
