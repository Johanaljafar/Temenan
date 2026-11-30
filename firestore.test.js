const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice123";
const BOB_UID = "bob456";
const CHARLIE_UID = "charlie789";
const PRIVATE_CHAT_ID = `${ALICE_UID}_${BOB_UID}`;
const MAIN_STAGE_ID = "panggung-utama";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 2000) => new Date(Date.now() - offsetMs);
const futureDate = () => new Date(Date.now() + 60_000);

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

async function seedUsers(includeFriendship = false) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate(10_000);
    await db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      name: "Alice",
      status: "Siap naik panggung",
      pin: "ALICE123",
      online: true,
      lastSeen: ts,
      createdAt: ts,
    });
    await db.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      name: "Bob",
      status: "Di backstage",
      pin: "BOB12345",
      online: true,
      lastSeen: ts,
      createdAt: ts,
    });
    await db.collection("pins").doc("ALICE123").set({
      uid: ALICE_UID,
      createdAt: ts,
    });
    await db.collection("pins").doc("BOB12345").set({
      uid: BOB_UID,
      createdAt: ts,
    });
    if (includeFriendship) {
      await db
        .collection("users")
        .doc(ALICE_UID)
        .collection("friends")
        .doc(BOB_UID)
        .set({ uid: BOB_UID, addedAt: ts });
      await db
        .collection("users")
        .doc(BOB_UID)
        .collection("friends")
        .doc(ALICE_UID)
        .set({ uid: ALICE_UID, addedAt: ts });
    }
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  await seedUsers(true);
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("pins").doc("ALICE123").get());
  await assertFails(
    unauthDb
      .collection("statusPosts")
      .where("visibility", "==", "public")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("messages")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      name: "Hacker",
      status: "",
      online: true,
      lastSeen: pastDate(),
      createdAt: pastDate(),
    })
  );
});

test("Users, private info, and PIN mappings enforce ownership, immutability, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Valid create matching UserRepository.ensureUserProfileAndPin
  await assertSucceeds(
    aliceDb.collection("pins").doc("K9M2P4Q7").set({
      uid: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      name: "Alice Teater",
      status: "Siap naik panggung",
      pin: "K9M2P4Q7",
      photoUrl: "https://example.com/avatar.jpg",
      online: true,
      lastSeen: ts,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("info")
      .set({
        uid: ALICE_UID,
        email: "alice@example.com",
        updatedAt: ts,
      })
  );

  // Valid partial updates
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Alice Baru",
      status: "Fokus latihan",
      lastSeen: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      online: false,
      lastSeen: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("info")
      .update({
        email: "alice.new@example.com",
        updatedAt: pastDate(500),
      })
  );

  // Valid FCM token create, overwrite (.set), partial update, and delete
  const fcmToken1 = "fcm_token_valid_example_1234567890";
  const fcmToken2 = "fcm_token_refreshed_example_0987654321";
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .set({
        uid: ALICE_UID,
        token: fcmToken1,
        platform: "android",
        updatedAt: ts,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .set({
        uid: ALICE_UID,
        token: fcmToken2,
        platform: "android",
        updatedAt: pastDate(400),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .update({
        token: fcmToken1,
        platform: "android",
        updatedAt: pastDate(300),
      })
  );

  // Reject invalid FCM token (too short, wrong platform, unknown docId) & cross-user/list access
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("private")
      .doc("fcm")
      .set({
        uid: BOB_UID,
        token: "short",
        platform: "android",
        updatedAt: ts,
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("private")
      .doc("fcm")
      .set({
        uid: BOB_UID,
        token: fcmToken1,
        platform: "ios",
        updatedAt: ts,
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("private")
      .doc("other")
      .set({
        uid: BOB_UID,
        token: fcmToken1,
        platform: "android",
        updatedAt: ts,
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .set({
        uid: ALICE_UID,
        token: fcmToken1,
        platform: "android",
        updatedAt: ts,
      })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .delete()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("fcm")
      .delete()
  );

  // Reject future timestamp, @DocumentId field, immutable createdAt change, cross-user access
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      name: "Bob Future",
      status: "",
      online: true,
      lastSeen: futureDate(),
      createdAt: futureDate(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      docId: BOB_UID,
      uid: BOB_UID,
      name: "Bob ExtraKey",
      status: "",
      online: true,
      lastSeen: ts,
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      lastSeen: pastDate(100),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("info")
      .get()
  );
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("pins").get());
  await assertFails(bobDb.collection("pins").doc("K9M2P4Q7").delete());
});

test("PIN friend requests, filtered queries, atomic acceptance, and friend profile reads", async () => {
  await seedUsers(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const reqId = `${ALICE_UID}_${BOB_UID}`;
  const ts = pastDate(2000);

  // Alice looks up Bob's PIN and sends request
  await assertSucceeds(aliceDb.collection("pins").doc("BOB12345").get());
  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(reqId).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      fromName: "Alice",
      fromStatus: "Siap naik panggung",
      toPin: "BOB12345",
      createdAt: ts,
    })
  );

  // Replicate FriendRepository queries
  await assertSucceeds(
    bobDb.collection("friendRequests").where("toUid", "==", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("friendRequests").where("fromUid", "==", ALICE_UID).get()
  );

  // Unfiltered or unrelated queries & spoofed requests fail
  await assertFails(aliceDb.collection("friendRequests").get());
  await assertFails(
    charlieDb.collection("friendRequests").doc(reqId).get()
  );
  await assertFails(
    charlieDb.collection("friendRequests").doc(`${ALICE_UID}_${CHARLIE_UID}`).set({
      fromUid: ALICE_UID,
      toUid: CHARLIE_UID,
      fromName: "Spoof",
      fromStatus: "",
      toPin: "CHARLIE1",
      createdAt: ts,
    })
  );

  // Non-friends cannot read each other's profile
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());

  // Single-sided friend creation without deleting request & mutual link fails
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("friends")
      .doc(ALICE_UID)
      .set({ uid: ALICE_UID, addedAt: ts })
  );

  // Atomic batch acceptance matching FriendRepository.acceptFriendRequest
  const batch = bobDb.batch();
  batch.set(
    bobDb.collection("users").doc(BOB_UID).collection("friends").doc(ALICE_UID),
    { uid: ALICE_UID, addedAt: ts }
  );
  batch.set(
    bobDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID),
    { uid: BOB_UID, addedAt: ts }
  );
  batch.delete(bobDb.collection("friendRequests").doc(reqId));
  await assertSucceeds(batch.commit());

  // Now friends can read each other's user profiles & list own friends
  await assertSucceeds(aliceDb.collection("users").doc(BOB_UID).get());
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").get()
  );
  await assertFails(
    charlieDb.collection("users").doc(ALICE_UID).collection("friends").get()
  );
});

test("Blocked users subcollection enforces owner isolation and prevents self-blocking", async () => {
  await seedUsers(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(1000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blocked")
      .doc(BOB_UID)
      .set({
        uid: BOB_UID,
        blockedName: "Bob",
        blockedAt: ts,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blocked")
      .doc(ALICE_UID)
      .set({
        uid: ALICE_UID,
        blockedName: "Self",
        blockedAt: ts,
      })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("blocked").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blocked")
      .doc(BOB_UID)
      .delete()
  );
});

test("Main stage & private chat messages, read receipts, chunked files, typing, presence, and reports", async () => {
  await seedUsers(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(1500);

  // Main stage presence: upsert, filtered online query, reject unfiltered when offline exists
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("presence")
      .doc(ALICE_UID)
      .set({
        uid: ALICE_UID,
        name: "Alice",
        status: "Hadir",
        online: true,
        lastActiveAt: ts,
      })
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("presence")
      .where("online", "==", true)
      .get()
  );
  await assertFails(
    bobDb.collection("chats").doc(MAIN_STAGE_ID).collection("presence").get()
  );

  // Main stage text, image, audio, chunked file messages
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("messages")
      .doc("msg_stage_1")
      .set({
        uid: ALICE_UID,
        senderName: "Alice",
        type: "text",
        text: "Tirai panggung dibuka!",
        createdAt: ts,
      })
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("messages")
      .doc("msg_stage_img")
      .set({
        uid: BOB_UID,
        senderName: "Bob",
        type: "image",
        image: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
        createdAt: ts,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("messages")
      .doc("msg_stage_audio")
      .set({
        uid: ALICE_UID,
        senderName: "Alice",
        type: "audio",
        audioData: "data:audio/mp4;base64,AAAAIGZ0eXBtcDQy",
        audioDurationSec: 5,
        createdAt: ts,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("fileChunks")
      .doc("f_abc123_0")
      .set({
        uid: ALICE_UID,
        fileId: "f_abc123",
        chunkIndex: 0,
        totalChunks: 1,
        data: "SGVsbG8=",
        createdAt: ts,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("messages")
      .doc("msg_stage_file")
      .set({
        uid: ALICE_UID,
        senderName: "Alice",
        type: "file",
        fileName: "naskah.txt",
        fileMime: "text/plain",
        fileSize: 5,
        fileId: "f_abc123",
        fileChunkCount: 1,
        createdAt: ts,
      })
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("fileChunks")
      .doc("f_abc123_0")
      .get()
  );
  await assertFails(
    bobDb.collection("chats").doc(MAIN_STAGE_ID).collection("fileChunks").get()
  );

  // Private chat messages + read receipt + typing + participant isolation
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(PRIVATE_CHAT_ID)
      .collection("messages")
      .doc("msg_priv_1")
      .set({
        uid: ALICE_UID,
        senderName: "Alice",
        type: "text",
        text: "Halo Bob!",
        read: false,
        createdAt: ts,
      })
  );
  // Sender cannot mark own message read or edit text
  await assertFails(
    aliceDb
      .collection("chats")
      .doc(PRIVATE_CHAT_ID)
      .collection("messages")
      .doc("msg_priv_1")
      .update({ read: true })
  );
  // Recipient Bob marks read: true
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(PRIVATE_CHAT_ID)
      .collection("messages")
      .doc("msg_priv_1")
      .update({ read: true })
  );
  // Charlie cannot access private chat
  await assertFails(
    charlieDb
      .collection("chats")
      .doc(PRIVATE_CHAT_ID)
      .collection("messages")
      .get()
  );

  // Typing indicator
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(PRIVATE_CHAT_ID)
      .collection("typing")
      .doc(ALICE_UID)
      .set({
        uid: ALICE_UID,
        isTyping: true,
        updatedAt: ts,
      })
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(PRIVATE_CHAT_ID)
      .collection("typing")
      .doc(ALICE_UID)
      .get()
  );
  await assertFails(
    aliceDb
      .collection("chats")
      .doc(MAIN_STAGE_ID)
      .collection("typing")
      .doc(ALICE_UID)
      .set({
        uid: ALICE_UID,
        isTyping: true,
        updatedAt: ts,
      })
  );

  // Content report
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterUid: BOB_UID,
      reportedUid: ALICE_UID,
      chatId: MAIN_STAGE_ID,
      messageId: "msg_stage_1",
      reason: "spam",
      details: "Pesan berulang",
      createdAt: ts,
    })
  );
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
  await assertFails(
    aliceDb.collection("reports").doc("rep_self").set({
      reporterUid: ALICE_UID,
      reportedUid: ALICE_UID,
      chatId: MAIN_STAGE_ID,
      messageId: "msg_stage_1",
      reason: "spam",
      details: "Self",
      createdAt: ts,
    })
  );
});

test("StatusPosts feed enforces public visibility filter, embed URL validation, and owner deletion", async () => {
  await seedUsers(false);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("statusPosts").doc("st_1").set({
      uid: ALICE_UID,
      authorName: "Alice",
      text: "Latihan sore hari!",
      visibility: "public",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("statusPosts").doc("st_yt").set({
      uid: ALICE_UID,
      authorName: "Alice",
      text: "Cuplikan pentas",
      videoUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      videoPlatform: "youtube",
      videoId: "dQw4w9WgXcQ",
      videoKind: "video",
      visibility: "public",
      createdAt: ts,
    })
  );

  // Invalid video URL fails
  await assertFails(
    aliceDb.collection("statusPosts").doc("st_bad").set({
      uid: ALICE_UID,
      authorName: "Alice",
      text: "Bad link",
      videoUrl: "https://evil.example.com/video",
      videoPlatform: "youtube",
      videoId: "abc",
      videoKind: "video",
      visibility: "public",
      createdAt: ts,
    })
  );

  // Filtered public query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("statusPosts").where("visibility", "==", "public").get()
  );
  await assertFails(bobDb.collection("statusPosts").get());

  // Owner can delete, non-owner cannot
  await assertFails(bobDb.collection("statusPosts").doc("st_1").delete());
  await assertSucceeds(aliceDb.collection("statusPosts").doc("st_1").delete());
});

test("Voice call signaling and ICE candidate subcollections enforce call participants", async () => {
  await seedUsers(true);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      chatId: PRIVATE_CHAT_ID,
      status: "ringing",
      offer: { type: "offer", sdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n" },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Caller adds ICE candidate; callee lists incoming calls and callerCandidates
  await assertSucceeds(
    aliceDb
      .collection("calls")
      .doc("call_1")
      .collection("callerCandidates")
      .doc("cand_1")
      .set({
        uid: ALICE_UID,
        callerUid: ALICE_UID,
        calleeUid: BOB_UID,
        candidate: "candidate:1 1 UDP 2122252543 192.0.2.1 5000 typ host",
        sdpMid: "0",
        sdpMLineIndex: 0,
        createdAt: ts,
      })
  );
  await assertSucceeds(
    bobDb.collection("calls").where("calleeUid", "==", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb
      .collection("calls")
      .doc("call_1")
      .collection("callerCandidates")
      .where("calleeUid", "==", BOB_UID)
      .get()
  );

  // Non-participant & unfiltered list fail
  await assertFails(bobDb.collection("calls").get());
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertFails(
    charlieDb
      .collection("calls")
      .doc("call_1")
      .collection("callerCandidates")
      .get()
  );

  // Callee answers and posts callee ICE candidate
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      answer: { type: "answer", sdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n" },
      status: "active",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb
      .collection("calls")
      .doc("call_1")
      .collection("calleeCandidates")
      .doc("cand_2")
      .set({
        uid: BOB_UID,
        callerUid: ALICE_UID,
        calleeUid: BOB_UID,
        candidate: "candidate:2 1 UDP 2122252543 192.0.2.2 5001 typ host",
        sdpMid: "0",
        sdpMLineIndex: 0,
        createdAt: pastDate(900),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("calls")
      .doc("call_1")
      .collection("calleeCandidates")
      .where("callerUid", "==", ALICE_UID)
      .get()
  );

  // End call
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      updatedAt: pastDate(500),
    })
  );
});
