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

function validChannel(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    displayName: "Kênh DIY Việt",
    handle: "diy_viet",
    bio: "Chia sẻ video tự làm mỗi tuần",
    bannerPreset: "studio",
    discoverable: true,
    videosCount: 0,
    followersCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validVideo(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    channelName: "Kênh DIY Việt",
    channelHandle: "diy_viet",
    title: "Tự pha cà phê sữa đá Sài Gòn",
    description: "Hướng dẫn chi tiết từng bước",
    category: "AM_THUC",
    tags: ["caphe", "saigon", "diy"],
    visibility: "PUBLIC",
    durationSeconds: 185,
    thumbnailPreset: "saigon_coffee",
    viewsCount: 0,
    likesCount: 0,
    commentsCount: 0,
    sharesCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  await assertFails(unauthDb.collection("channels").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("channels").doc(ALICE_UID).set(validChannel(ALICE_UID)));
  await assertFails(unauthDb.collection("videos").doc("vid_1").set(validVideo(ALICE_UID)));
});

test("Channel creation, discovery query, update, and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("channels").doc(ALICE_UID).set(validChannel(ALICE_UID)));
  // Cannot create someone else's channel
  await assertFails(bobDb.collection("channels").doc(ALICE_UID).set(validChannel(ALICE_UID)));
  // Reject @DocumentId `id` field inside body
  await assertFails(bobDb.collection("channels").doc(BOB_UID).set(validChannel(BOB_UID, { id: BOB_UID })));
  // Reject future timestamp
  await assertFails(
    bobDb.collection("channels").doc(BOB_UID).set(validChannel(BOB_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Filtered discovery query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("channels").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("channels").get());

  // Owner updates bio & videosCount
  await assertSucceeds(
    aliceDb.collection("channels").doc(ALICE_UID).update({
      bio: "Mới cập nhật mô tả kênh",
      videosCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner cannot sneak ghost field
  await assertFails(
    aliceDb.collection("channels").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can increment followersCount by +1 only (not +100 and not bio)
  await assertSucceeds(
    bobDb.collection("channels").doc(ALICE_UID).update({
      followersCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("channels").doc(ALICE_UID).update({
      followersCount: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("channels").doc(ALICE_UID).update({
      bio: "Hacked bio",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Video upload, visibility isolation, engagement deltas, and client query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("videos").doc("vid_pub").set(validVideo(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("videos").doc("vid_priv").set(validVideo(ALICE_UID, { visibility: "PRIVATE", title: "Bản nháp riêng tư" })));

  // Reject ghost `id` field and invalid category
  await assertFails(aliceDb.collection("videos").doc("vid_bad1").set(validVideo(ALICE_UID, { id: "vid_bad1" })));
  await assertFails(aliceDb.collection("videos").doc("vid_bad2").set(validVideo(ALICE_UID, { category: "UNKNOWN" })));

  // Public query succeeds for Bob; unfiltered query fails
  await assertSucceeds(bobDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("videos").get());

  // Bob can read public video, cannot read or delete Alice's private video
  await assertSucceeds(bobDb.collection("videos").doc("vid_pub").get());
  await assertFails(bobDb.collection("videos").doc("vid_priv").get());
  await assertFails(bobDb.collection("videos").doc("vid_priv").delete());

  // Alice can query her own videos (all visibilities)
  await assertSucceeds(aliceDb.collection("videos").where("ownerId", "==", ALICE_UID).get());

  // Bob can increment likesCount/viewsCount/sharesCount by +1 only
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_pub").update({
      viewsCount: 1,
      likesCount: 1,
      sharesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_pub").update({
      viewsCount: 50,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_pub").update({
      title: "Hijacked title",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice updates metadata preserving createdAt
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_pub").update({
      title: "Cà phê sữa đá Sài Gòn chuẩn vị",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Immutable createdAt rejected
  await assertFails(
    aliceDb.collection("videos").doc("vid_pub").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Comments moderation, likes, following, and saved videos isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(aliceDb.collection("videos").doc("vid_1").set(validVideo(ALICE_UID)));

  // Bob posts comment
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").collection("comments").doc("c1").set({
      videoId: "vid_1",
      videoOwnerId: ALICE_UID,
      authorId: BOB_UID,
      authorName: "Minh Anh",
      content: "Video rất hữu ích!",
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot post pre-pinned comment
  await assertFails(
    bobDb.collection("videos").doc("vid_1").collection("comments").doc("c2").set({
      videoId: "vid_1",
      videoOwnerId: ALICE_UID,
      authorId: BOB_UID,
      authorName: "Minh Anh",
      content: "Fake pin",
      pinned: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Aligned comment query succeeds
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").collection("comments").where("videoId", "==", "vid_1").get()
  );

  // Video owner Alice can pin Bob's comment, cannot edit Bob's text
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_1").collection("comments").doc("c1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("videos").doc("vid_1").collection("comments").doc("c1").update({
      content: "Sửa lời người khác",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can like video; cannot write Alice's like
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_1").collection("likes").doc(ALICE_UID).set({
      userId: ALICE_UID,
      createdAt: now,
    })
  );

  // Private following & savedVideos strictly isolated per user
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID).set({
      channelId: ALICE_UID,
      channelName: "Kênh DIY Việt",
      channelHandle: "diy_viet",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("following").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("following").get());

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("savedVideos").doc("vid_1").set({
      videoId: "vid_1",
      title: "Tự pha cà phê sữa đá Sài Gòn",
      channelName: "Kênh DIY Việt",
      thumbnailPreset: "saigon_coffee",
      durationSeconds: 185,
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("savedVideos").get());

  // Video owner Alice can delete comment on her video
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_1").collection("comments").doc("c1").delete()
  );
});
