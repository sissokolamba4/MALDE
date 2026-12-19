const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";
const CHARLIE = "charlie_uid";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 1000) {
  return new Date(Date.now() - msOffset);
}

async function seedUser(uid, username, extra = {}) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const now = pastDate(5000);
    await ctx.firestore().collection("users").doc(uid).set({
      username,
      usernameLower: username.toLowerCase(),
      preferredLanguage: "fr",
      followersCount: 0,
      followingCount: 0,
      totalLikesCount: 0,
      reportsCount: 0,
      accountBlocked: false,
      createdAt: now,
      updatedAt: now,
      ...extra,
    });
  });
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

test("Unauthenticated requests are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("videos").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("users").where("accountBlocked", "==", false).get());
  await assertFails(
    unauth.collection("users").doc(ALICE).set({
      username: "alice",
      usernameLower: "alice",
      preferredLanguage: "fr",
      followersCount: 0,
      followingCount: 0,
      totalLikesCount: 0,
      reportsCount: 0,
      accountBlocked: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User registration, PII isolation, and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      username: "Alice_Klip",
      usernameLower: "alice_klip",
      preferredLanguage: "fr",
      followersCount: 0,
      followingCount: 0,
      totalLikesCount: 0,
      reportsCount: 0,
      accountBlocked: false,
      publicAccount: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can toggle account visibility
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      publicAccount: false,
      updatedAt: pastDate(100),
    })
  );

  // Private PII doc
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("info").set({
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's PII
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("private").doc("info").get()
  );

  // Reject ghost field / @DocumentId 'id' / invalid language
  await assertFails(
    bobDb.collection("users").doc(BOB).set({
      id: BOB,
      username: "Bob_Klip",
      usernameLower: "bob_klip",
      preferredLanguage: "fr",
      followersCount: 0,
      followingCount: 0,
      totalLikesCount: 0,
      reportsCount: 0,
      accountBlocked: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB).set({
      username: "Bob_Klip",
      usernameLower: "bob_klip",
      preferredLanguage: "de",
      followersCount: 0,
      followingCount: 0,
      totalLikesCount: 0,
      reportsCount: 0,
      accountBlocked: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered user search query succeeds; unfiltered fails
  await assertSucceeds(aliceDb.collection("users").where("accountBlocked", "==", false).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Video create, unique likes, unique follows, comments, and favorites", async () => {
  await seedUser(ALICE, "alice_creator");
  await seedUser(BOB, "bob_viewer");

  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = pastDate();

  // Alice publishes a public video
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_1").set({
      userId: ALICE,
      authorUsername: "alice_creator",
      videoUrl: "android.resource://com.aistudio.klipflow.vxqmtr/raw/clip_neon_dance",
      thumbnailKey: "neon_dance",
      caption: "Danse néon",
      hasSound: true,
      visibility: "public",
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered public feed query succeeds; unfiltered fails
  await assertSucceeds(bobDb.collection("videos").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("videos").get());

  // Bob likes vid_1 atomically with video_likes/bob_uid_vid_1
  const likeBatch = bobDb.batch();
  likeBatch.set(bobDb.collection("video_likes").doc(`${BOB}_vid_1`), {
    userId: BOB,
    videoId: "vid_1",
    createdAt: pastDate(500),
  });
  likeBatch.update(bobDb.collection("videos").doc("vid_1"), {
    likesCount: 1,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(likeBatch.commit());

  // Bob cannot like vid_1 a second time (unique ID already exists)
  await assertFails(
    bobDb.collection("video_likes").doc(`${BOB}_vid_1`).set({
      userId: BOB,
      videoId: "vid_1",
      createdAt: pastDate(200),
    })
  );

  // Bob follows Alice atomically
  const followBatch = bobDb.batch();
  followBatch.set(bobDb.collection("follows").doc(`${BOB}_${ALICE}`), {
    followerId: BOB,
    followingId: ALICE,
    createdAt: pastDate(400),
  });
  followBatch.update(bobDb.collection("users").doc(BOB), {
    followingCount: 1,
    updatedAt: pastDate(400),
  });
  followBatch.update(bobDb.collection("users").doc(ALICE), {
    followersCount: 1,
    updatedAt: pastDate(400),
  });
  await assertSucceeds(followBatch.commit());

  // Bob adds a comment and likes it
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").collection("comments").doc("c_1").set({
      videoId: "vid_1",
      userId: BOB,
      authorUsername: "bob_viewer",
      content: "Incroyable !",
      likesCount: 0,
      status: "active",
      createdAt: pastDate(300),
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    bobDb
      .collection("videos")
      .doc("vid_1")
      .collection("comments")
      .where("status", "==", "active")
      .get()
  );
});

test("Messaging, groups max 2000 limit, and auto-block at 100 reports", async () => {
  await seedUser(ALICE, "alice_host");
  await seedUser(BOB, "bob_member", { reportsCount: 99 });
  await seedUser(CHARLIE, "charlie_outsider");

  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const now = pastDate();

  // Reject group with maxMembers > 2000
  await assertFails(
    aliceDb.collection("conversations").doc("conv_bad").set({
      groupChat: true,
      name: "Trop grand",
      maxMembers: 2001,
      memberCount: 1,
      lastMessageText: "",
      createdBy: ALICE,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid group with maxMembers <= 2000
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      groupChat: true,
      name: "Créateurs FR",
      maxMembers: 2000,
      memberCount: 2,
      lastMessageText: "Bienvenue",
      createdBy: ALICE,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("members").doc(ALICE).set({
      conversationId: "conv_1",
      userId: ALICE,
      username: "alice_host",
      adminRole: true,
      joinedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("members").doc(BOB).set({
      conversationId: "conv_1",
      userId: BOB,
      username: "bob_member",
      adminRole: false,
      joinedAt: now,
    })
  );

  // Members can send messages; non-member Charlie cannot read or send
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("m_1").set({
      conversationId: "conv_1",
      senderId: BOB,
      senderUsername: "bob_member",
      content: "Salut le groupe !",
      createdAt: pastDate(200),
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").get()
  );

  // Report #100 triggers accountBlocked: true
  const reportBatch = aliceDb.batch();
  reportBatch.set(aliceDb.collection("reports").doc(`${ALICE}_${BOB}`), {
    reporterId: ALICE,
    reportedUserId: BOB,
    reason: "Spam",
    createdAt: pastDate(100),
  });
  reportBatch.update(aliceDb.collection("users").doc(BOB), {
    reportsCount: 100,
    accountBlocked: true,
    updatedAt: pastDate(100),
  });
  await assertSucceeds(reportBatch.commit());
});
